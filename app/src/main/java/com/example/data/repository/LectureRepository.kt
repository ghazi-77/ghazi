package com.example.data.repository

import android.content.Context
import android.os.StatFs
import com.example.data.local.AudioChunkEntity
import com.example.data.local.LectureDao
import com.example.data.local.LectureEntity
import com.example.data.local.LectureWithDetails
import com.example.data.local.RecordingSessionEntity
import com.example.data.local.SpeakerEntity
import com.example.data.local.TranscriptSegmentEntity
import com.example.domain.model.ChunkStatus
import com.example.domain.model.LectureDashboardStats
import com.example.domain.model.RecordingState
import com.example.domain.model.ReviewStatus
import com.example.domain.model.SegmentCategory
import com.example.domain.model.StorageSummary
import com.example.domain.model.TranscriptionStatus
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class LectureRepository(
    private val context: Context,
    private val dao: LectureDao
) {
    val recordingsDir: File
        get() = File(context.filesDir, "recordings").apply { if (!exists()) mkdirs() }

    val chunksDir: File
        get() = File(context.filesDir, "chunks").apply { if (!exists()) mkdirs() }

    val exportsDir: File
        get() = File(context.filesDir, "exports").apply { if (!exists()) mkdirs() }

    val allLectures: Flow<List<LectureEntity>> = dao.observeAllLectures()

    val dashboardStats: Flow<LectureDashboardStats> = dao.observeAllLectures().map { lectures ->
        LectureDashboardStats(
            totalLectures = lectures.size,
            totalDurationMs = lectures.sumOf { it.durationMs },
            untranscribedCount = lectures.count {
                it.parsedTranscriptionStatus in setOf(
                    TranscriptionStatus.NOT_STARTED,
                    TranscriptionStatus.AWAITING_CONSENT,
                    TranscriptionStatus.FAILED
                )
            },
            activeOrPausedJobsCount = lectures.count {
                it.parsedTranscriptionStatus in setOf(
                    TranscriptionStatus.PREPARING,
                    TranscriptionStatus.IN_PROGRESS,
                    TranscriptionStatus.PAUSED
                )
            },
            totalStorageBytes = lectures.sumOf { it.audioFileSizeBytes }
        )
    }

    val recordingSession: Flow<RecordingSessionEntity?> = dao.observeRecordingSession()

    fun searchLectures(query: String): Flow<List<LectureEntity>> =
        if (query.isBlank()) dao.observeAllLectures() else dao.searchLectures(query.trim())

    fun observeLecture(lectureId: String): Flow<LectureEntity?> = dao.observeLectureById(lectureId)

    fun observeLectureWithDetails(lectureId: String): Flow<LectureWithDetails?> =
        dao.observeLectureWithDetails(lectureId)

    suspend fun getLectureWithDetails(lectureId: String): LectureWithDetails? =
        dao.getLectureWithDetails(lectureId)

    suspend fun getLectureById(lectureId: String): LectureEntity? = dao.getLectureById(lectureId)

    fun observeChunks(lectureId: String): Flow<List<AudioChunkEntity>> = dao.observeChunks(lectureId)

    suspend fun getChunks(lectureId: String): List<AudioChunkEntity> = dao.getChunks(lectureId)

    suspend fun getSpeakers(lectureId: String): List<SpeakerEntity> = dao.getSpeakers(lectureId)

    suspend fun getSegments(lectureId: String): List<TranscriptSegmentEntity> =
        dao.getSegments(lectureId)

    suspend fun createLectureFromRecording(
        id: String = UUID.randomUUID().toString(),
        title: String,
        courseName: String,
        lecturerName: String?,
        audioFile: File,
        durationMs: Long,
        createdAtEpochMs: Long = System.currentTimeMillis()
    ): LectureEntity = withContext(Dispatchers.IO) {
        val entity = LectureEntity(
            id = id,
            title = title.trim().ifBlank { "محاضرة جديدة" },
            courseName = courseName.trim().ifBlank { "عام" },
            lecturerName = lecturerName?.trim()?.takeIf { it.isNotBlank() },
            createdAtEpochMs = createdAtEpochMs,
            durationMs = durationMs.coerceAtLeast(0L),
            audioFilePath = audioFile.absolutePath,
            audioFileSizeBytes = if (audioFile.exists()) audioFile.length() else 0L
        )
        dao.upsertLecture(entity)
        entity
    }

    suspend fun updateLectureMetadata(
        lectureId: String,
        newTitle: String,
        newCourseName: String,
        newLecturerName: String?,
        renameAudioFile: Boolean = true
    ): LectureEntity? = withContext(Dispatchers.IO) {
        val current = dao.getLectureById(lectureId) ?: return@withContext null
        val sanitizedTitle = newTitle.trim().ifBlank { current.title }
        var updatedPath = current.audioFilePath
        var updatedSize = current.audioFileSizeBytes

        if (renameAudioFile && sanitizedTitle != current.title) {
            val oldFile = File(current.audioFilePath)
            if (oldFile.exists()) {
                val safeName = Formatters.sanitizeFileName(sanitizedTitle, lectureId.take(8))
                val targetFile = File(
                    oldFile.parentFile ?: recordingsDir,
                    "${safeName}_${lectureId.take(6)}.m4a"
                )
                if (oldFile.absolutePath != targetFile.absolutePath && oldFile.renameTo(targetFile)) {
                    updatedPath = targetFile.absolutePath
                    updatedSize = targetFile.length()
                }
            }
        }

        val updated = current.copy(
            title = sanitizedTitle,
            courseName = newCourseName.trim().ifBlank { current.courseName },
            lecturerName = newLecturerName?.trim()?.takeIf { it.isNotBlank() },
            audioFilePath = updatedPath,
            audioFileSizeBytes = updatedSize
        )
        dao.updateLecture(updated)
        updated
    }

    suspend fun recordConsentAndStartStatus(
        lectureId: String,
        providerLabel: String,
        consentEpochMs: Long = System.currentTimeMillis()
    ) {
        val current = dao.getLectureById(lectureId) ?: return
        dao.updateLecture(
            current.copy(
                transcriptionStatus = TranscriptionStatus.PREPARING.name,
                lastConsentEpochMs = consentEpochMs,
                lastConsentProvider = providerLabel,
                lastErrorMessage = null
            )
        )
    }

    suspend fun updateTranscriptionStatus(
        lectureId: String,
        status: TranscriptionStatus,
        errorMessage: String? = null
    ) {
        val current = dao.getLectureById(lectureId) ?: return
        dao.updateLecture(
            current.copy(
                transcriptionStatus = status.name,
                lastErrorMessage = errorMessage
            )
        )
    }

    suspend fun updateReviewStatus(lectureId: String, status: ReviewStatus) {
        val current = dao.getLectureById(lectureId) ?: return
        dao.updateLecture(current.copy(reviewStatus = status.name))
    }

    suspend fun saveChunks(chunks: List<AudioChunkEntity>) {
        dao.upsertChunks(chunks)
    }

    suspend fun updateChunk(chunk: AudioChunkEntity) {
        dao.updateChunk(chunk)
    }

    suspend fun saveChunkResult(
        lectureId: String,
        chunk: AudioChunkEntity,
        rawJson: String,
        newSegments: List<TranscriptSegmentEntity>,
        discoveredSpeakers: List<SpeakerEntity>
    ) {
        dao.updateChunk(
            chunk.copy(
                status = ChunkStatus.TRANSCRIBED.name,
                rawJsonResponse = rawJson,
                errorMessage = null
            )
        )
        if (discoveredSpeakers.isNotEmpty()) {
            dao.insertSpeakersIgnore(discoveredSpeakers)
        }
        dao.deleteSegmentsForChunk(lectureId, chunk.chunkIndex)
        if (newSegments.isNotEmpty()) {
            dao.upsertSegments(newSegments)
        }
        rebuildLectureTranscripts(lectureId)
    }

    suspend fun rebuildLectureTranscripts(lectureId: String) {
        val current = dao.getLectureById(lectureId) ?: return
        val segments = dao.getSegments(lectureId)
            .sortedWith(compareBy<TranscriptSegmentEntity> { it.startMs }.thenBy { it.sequenceIndex })
        val speakersByKey = dao.getSpeakers(lectureId).associateBy { it.speakerKey }

        // Always keep immutable raw transcript ordered chronologically.
        val raw = buildString {
            segments.forEachIndexed { idx, seg ->
                if (idx > 0) append("\n")
                val speakerLabel = speakersByKey[seg.speakerKey]?.displayName ?: seg.speakerKey
                append("[${Formatters.formatDuration(seg.startMs)}] $speakerLabel: ${seg.rawText}")
            }
        }

        // Academic refined transcript excludes only segments explicitly marked as excluded.
        val refined = buildString {
            segments.filter { !it.isExcludedFromAcademic }.forEachIndexed { idx, seg ->
                if (idx > 0) append("\n\n")
                val speaker = speakersByKey[seg.speakerKey]
                val speakerLabel = speaker?.displayName ?: seg.speakerKey
                val roleSuffix = if (speaker?.isLecturer == true) " (الدكتور)" else ""
                append("[${Formatters.formatDuration(seg.startMs)}] $speakerLabel$roleSuffix — ${seg.parsedCategory.code}:\n${seg.effectiveText}")
            }
        }

        dao.updateLecture(
            current.copy(
                rawTranscript = raw,
                refinedTranscript = refined
            )
        )
    }

    suspend fun assignLecturerManually(lectureId: String, speakerId: String) {
        dao.clearLecturerFlag(lectureId)
        dao.markSpeakerAsLecturer(lectureId, speakerId)
        val speaker = dao.getSpeakers(lectureId).firstOrNull { it.id == speakerId }
        if (speaker != null) {
            val current = dao.getLectureById(lectureId)
            if (current != null && current.lecturerName.isNullOrBlank()) {
                dao.updateLecture(current.copy(lecturerName = speaker.displayName))
            }
        }
        rebuildLectureTranscripts(lectureId)
    }

    suspend fun renameSpeaker(lectureId: String, speakerId: String, newName: String) {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) return
        dao.renameSpeaker(speakerId, cleaned)
        rebuildLectureTranscripts(lectureId)
    }

    suspend fun updateSegment(
        segment: TranscriptSegmentEntity,
        newCategory: SegmentCategory = segment.parsedCategory,
        newEditedText: String? = segment.editedText,
        excludeFromAcademic: Boolean = segment.isExcludedFromAcademic,
        reviewNote: String? = segment.reviewNote
    ) {
        // Safety invariant: low-confidence segments cannot be permanently deleted; only flagged.
        dao.updateSegment(
            segment.copy(
                category = newCategory.code,
                editedText = newEditedText?.trim()?.takeIf { it.isNotBlank() },
                isExcludedFromAcademic = excludeFromAcademic,
                reviewNote = reviewNote
            )
        )
        rebuildLectureTranscripts(segment.lectureId)
    }

    suspend fun saveRecordingSession(session: RecordingSessionEntity) {
        dao.upsertRecordingSession(session)
    }

    suspend fun clearRecordingSession() {
        dao.clearRecordingSession()
    }

    suspend fun recoverInterruptedRecordingIfAny(): LectureEntity? = withContext(Dispatchers.IO) {
        val session = dao.getRecordingSession() ?: return@withContext null
        val filePath = session.audioFilePath
        if (session.parsedState == RecordingState.RECORDING ||
            session.parsedState == RecordingState.PAUSED ||
            session.parsedState == RecordingState.INTERRUPTED
        ) {
            val file = filePath?.let { File(it) }
            if (file != null && file.exists() && file.length() > 0L) {
                val recovered = createLectureFromRecording(
                    id = session.lectureId ?: UUID.randomUUID().toString(),
                    title = session.title.ifBlank { "تسجيل مستعاد" },
                    courseName = session.courseName.ifBlank { "عام" },
                    lecturerName = session.lecturerName,
                    audioFile = file,
                    durationMs = session.accumulatedDurationMs,
                    createdAtEpochMs = session.startedAtEpochMs.takeIf { it > 0L }
                        ?: System.currentTimeMillis()
                )
                dao.clearRecordingSession()
                return@withContext recovered
            }
            dao.clearRecordingSession()
        }
        null
    }

    suspend fun deleteLecture(lectureId: String) = withContext(Dispatchers.IO) {
        val lecture = dao.getLectureById(lectureId)
        val chunks = dao.getChunks(lectureId)
        chunks.forEach { chunk ->
            runCatching {
                val f = File(chunk.filePath)
                if (f.exists() && f.absolutePath != lecture?.audioFilePath) {
                    f.delete()
                }
            }
        }
        lecture?.let {
            runCatching {
                val f = File(it.audioFilePath)
                if (f.exists()) f.delete()
            }
        }
        dao.deleteLectureById(lectureId)
    }

    suspend fun computeStorageSummary(): StorageSummary = withContext(Dispatchers.IO) {
        val recFiles = recordingsDir.walkTopDown().filter { it.isFile }.toList()
        val chunkFiles = chunksDir.walkTopDown().filter { it.isFile }.toList()
        val exportFiles = exportsDir.walkTopDown().filter { it.isFile }.toList()
        val availableBytes = runCatching {
            val stat = StatFs(context.filesDir.absolutePath)
            stat.availableBlocksLong * stat.blockSizeLong
        }.getOrDefault(0L)

        StorageSummary(
            recordingsBytes = recFiles.sumOf { it.length() },
            chunksBytes = chunkFiles.sumOf { it.length() },
            exportsBytes = exportFiles.sumOf { it.length() },
            availableDeviceBytes = availableBytes,
            recordingFileCount = recFiles.size,
            chunkFileCount = chunkFiles.size,
            exportFileCount = exportFiles.size
        )
    }

    suspend fun clearChunkCache(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        chunksDir.walkTopDown().filter { it.isFile }.forEach { f ->
            val len = f.length()
            if (f.delete()) freed += len
        }
        freed
    }

    suspend fun clearExportFiles(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        exportsDir.walkTopDown().filter { it.isFile }.forEach { f ->
            val len = f.length()
            if (f.delete()) freed += len
        }
        freed
    }

    suspend fun deleteAllData() = withContext(Dispatchers.IO) {
        dao.deleteAllLectures()
        dao.clearRecordingSession()
        recordingsDir.deleteRecursively()
        chunksDir.deleteRecursively()
        exportsDir.deleteRecursively()
        recordingsDir.mkdirs()
        chunksDir.mkdirs()
        exportsDir.mkdirs()
    }
}
