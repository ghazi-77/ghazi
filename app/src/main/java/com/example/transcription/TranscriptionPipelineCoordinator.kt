package com.example.transcription

import android.util.Log
import com.example.audio.AudioChunker
import com.example.data.local.AudioChunkEntity
import com.example.data.local.SpeakerEntity
import com.example.data.local.TranscriptSegmentEntity
import com.example.data.repository.LectureRepository
import com.example.domain.model.ChunkStatus
import com.example.domain.model.TranscriptionStatus
import kotlinx.coroutines.CancellationException
import java.io.File
import java.util.UUID

data class PipelineProgress(
    val lectureId: String,
    val totalChunks: Int,
    val completedChunks: Int,
    val failedChunkIndex: Int? = null,
    val errorMessage: String? = null
)

class TranscriptionPipelineCoordinator(
    private val repository: LectureRepository,
    private val chunker: AudioChunker,
    private val providerResolver: () -> TranscriptionProvider,
    private val dialectHintProvider: suspend () -> String,
    private val maxChunkBytesProvider: suspend () -> Long
) {
    /**
     * Executes the resumable transcription pipeline for a lecture.
     * Enforces explicit consent (`lastConsentEpochMs != null`) before touching any network provider.
     */
    suspend fun processLecture(
        lectureId: String,
        explicitConsentVerified: Boolean,
        onProgress: (PipelineProgress) -> Unit = {}
    ): PipelineProgress {
        val lecture = repository.getLectureById(lectureId)
            ?: throw IllegalArgumentException("المحاضرة غير موجودة.")

        if (!explicitConsentVerified || lecture.lastConsentEpochMs == null) {
            throw ConsentRequiredException("لا يمكن رفع التسجيل الصوتي دون موافقة صريحة من المستخدم.")
        }

        val provider = providerResolver()
        val sourceFile = File(lecture.audioFilePath)
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            val msg = "ملف التسجيل الأصلي غير موجود على الجهاز."
            repository.updateTranscriptionStatus(lectureId, TranscriptionStatus.FAILED, msg)
            throw IllegalStateException(msg)
        }

        repository.updateTranscriptionStatus(lectureId, TranscriptionStatus.PREPARING, null)

        var chunks = repository.getChunks(lectureId)
        if (chunks.isEmpty()) {
            chunks = chunker.chunkLectureAudio(
                lectureId = lectureId,
                sourceFile = sourceFile,
                durationMs = lecture.durationMs,
                maxChunkBytes = maxChunkBytesProvider()
            )
            repository.saveChunks(chunks)
        }

        if (chunks.isEmpty()) {
            val msg = "تعذّر تجهيز مقاطع الصوت للمعالجة."
            repository.updateTranscriptionStatus(lectureId, TranscriptionStatus.FAILED, msg)
            throw IllegalStateException(msg)
        }

        repository.updateTranscriptionStatus(lectureId, TranscriptionStatus.IN_PROGRESS, null)
        val dialectHint = dialectHintProvider()
        var completedCount = chunks.count { it.parsedStatus == ChunkStatus.TRANSCRIBED }
        onProgress(PipelineProgress(lectureId, chunks.size, completedCount))

        var nextSequence = repository.getSegments(lectureId).size

        for (chunk in chunks.sortedBy { it.chunkIndex }) {
            // Skip already completed chunks to avoid duplicate processing or charges.
            if (chunk.parsedStatus == ChunkStatus.TRANSCRIBED) continue

            val chunkFile = File(chunk.filePath)
            if (!chunkFile.exists() || chunkFile.length() == 0L) {
                val missingMsg = "المقطع الصوتي رقم ${chunk.chunkIndex + 1} مفقود."
                repository.updateChunk(
                    chunk.copy(
                        status = ChunkStatus.FAILED.name,
                        attemptCount = chunk.attemptCount + 1,
                        errorMessage = missingMsg
                    )
                )
                repository.updateTranscriptionStatus(lectureId, TranscriptionStatus.PAUSED, missingMsg)
                return PipelineProgress(
                    lectureId = lectureId,
                    totalChunks = chunks.size,
                    completedChunks = completedCount,
                    failedChunkIndex = chunk.chunkIndex,
                    errorMessage = missingMsg
                )
            }

            val uploadingChunk = chunk.copy(
                status = ChunkStatus.UPLOADING.name,
                attemptCount = chunk.attemptCount + 1,
                errorMessage = null
            )
            repository.updateChunk(uploadingChunk)

            try {
                val result = provider.transcribeChunk(
                    ChunkTranscriptionRequest(
                        lectureId = lectureId,
                        chunkIndex = chunk.chunkIndex,
                        audioFile = chunkFile,
                        startOffsetMs = chunk.startOffsetMs,
                        endOffsetMs = chunk.endOffsetMs,
                        courseName = lecture.courseName,
                        lecturerHint = lecture.lecturerName,
                        dialectHint = dialectHint
                    )
                )

                val mapped = mapResultToEntities(
                    lectureId = lectureId,
                    chunk = chunk,
                    startingSequence = nextSequence,
                    parsed = result.segments
                )
                nextSequence += mapped.segments.size

                repository.saveChunkResult(
                    lectureId = lectureId,
                    chunk = uploadingChunk,
                    rawJson = result.rawJson,
                    newSegments = mapped.segments,
                    discoveredSpeakers = mapped.speakers
                )
                completedCount++
                onProgress(PipelineProgress(lectureId, chunks.size, completedCount))
            } catch (e: CancellationException) {
                repository.updateChunk(uploadingChunk.copy(status = ChunkStatus.PENDING.name))
                repository.updateTranscriptionStatus(
                    lectureId,
                    TranscriptionStatus.PAUSED,
                    "تم إيقاف التفريغ مؤقتاً ويمكن استئنافه بعد الموافقة."
                )
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chunk ${chunk.chunkIndex} transcription failed", e)
                val errMsg = e.localizedMessage ?: "تعذّر تفريغ المقطع الصوتي رقم ${chunk.chunkIndex + 1}."
                repository.updateChunk(
                    uploadingChunk.copy(
                        status = ChunkStatus.FAILED.name,
                        errorMessage = errMsg
                    )
                )
                repository.updateTranscriptionStatus(lectureId, TranscriptionStatus.FAILED, errMsg)
                return PipelineProgress(
                    lectureId = lectureId,
                    totalChunks = chunks.size,
                    completedChunks = completedCount,
                    failedChunkIndex = chunk.chunkIndex,
                    errorMessage = errMsg
                )
            }
        }

        repository.updateTranscriptionStatus(lectureId, TranscriptionStatus.COMPLETED, null)
        return PipelineProgress(
            lectureId = lectureId,
            totalChunks = chunks.size,
            completedChunks = chunks.size
        )
    }

    private data class MappedChunkOutput(
        val segments: List<TranscriptSegmentEntity>,
        val speakers: List<SpeakerEntity>
    )

    private fun mapResultToEntities(
        lectureId: String,
        chunk: AudioChunkEntity,
        startingSequence: Int,
        parsed: List<ParsedSegment>
    ): MappedChunkOutput {
        val ids = parsed.map { UUID.randomUUID().toString() }
        val speakerMap = linkedMapOf<String, SpeakerEntity>()

        val entities = parsed.mapIndexed { idx, seg ->
            if (!speakerMap.containsKey(seg.speakerKey)) {
                speakerMap[seg.speakerKey] = SpeakerEntity(
                    id = UUID.randomUUID().toString(),
                    lectureId = lectureId,
                    speakerKey = seg.speakerKey,
                    displayName = seg.speakerSuggestedLabel.ifBlank { "المتحدث ${speakerMap.size + 1}" },
                    isLecturer = false // Always assigned manually by user.
                )
            }
            val linkedQuestionId = seg.linkedQuestionLocalIndex
                ?.takeIf { it in ids.indices && it != idx }
                ?.let { ids[it] }

            TranscriptSegmentEntity(
                id = ids[idx],
                lectureId = lectureId,
                chunkIndex = chunk.chunkIndex,
                sequenceIndex = startingSequence + idx,
                speakerKey = seg.speakerKey,
                startMs = chunk.startOffsetMs + seg.relativeStartMs,
                endMs = chunk.startOffsetMs + seg.relativeEndMs,
                rawText = seg.text,
                confidence = seg.confidence,
                category = seg.category.code,
                isExcludedFromAcademic = false,
                linkedQuestionSegmentId = linkedQuestionId,
                reviewNote = seg.reviewNote
            )
        }
        return MappedChunkOutput(entities, speakerMap.values.toList())
    }

    companion object {
        private const val TAG = "TranscriptionPipeline"
    }
}
