package com.example.audio

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import com.example.data.local.AudioChunkEntity
import com.example.domain.model.ChunkStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.util.UUID

/**
 * Splits long M4A/AAC lecture recordings into ordered chunks under the safe inline upload limit
 * while preserving original timestamps (`startOffsetMs` / `endOffsetMs`) without re-encoding.
 */
class AudioChunker(private val chunksRootDir: File) {

    suspend fun chunkLectureAudio(
        lectureId: String,
        sourceFile: File,
        durationMs: Long,
        maxChunkBytes: Long = DEFAULT_MAX_CHUNK_BYTES,
        maxChunkDurationMs: Long = DEFAULT_MAX_CHUNK_DURATION_MS
    ): List<AudioChunkEntity> = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext emptyList()
        }

        // Fast path: small file fits cleanly inside a single chunk.
        if (sourceFile.length() <= maxChunkBytes && (durationMs <= maxChunkDurationMs || durationMs == 0L)) {
            return@withContext listOf(
                AudioChunkEntity(
                    id = UUID.randomUUID().toString(),
                    lectureId = lectureId,
                    chunkIndex = 0,
                    startOffsetMs = 0L,
                    endOffsetMs = durationMs.coerceAtLeast(1L),
                    filePath = sourceFile.absolutePath,
                    fileSizeBytes = sourceFile.length(),
                    status = ChunkStatus.PENDING.name
                )
            )
        }

        val lectureChunkDir = File(chunksRootDir, lectureId).apply { mkdirs() }
        val extractor = MediaExtractor()
        val result = mutableListOf<AudioChunkEntity>()
        try {
            extractor.setDataSource(sourceFile.absolutePath)
            val audioTrackIndex = (0 until extractor.trackCount).firstOrNull { i ->
                extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return@withContext listOf(singleChunkFallback(lectureId, sourceFile, durationMs))

            extractor.selectTrack(audioTrackIndex)
            val format = extractor.getTrackFormat(audioTrackIndex)
            val bufferSize = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(64 * 1024)
            } else {
                256 * 1024
            }
            val buffer = ByteBuffer.allocate(bufferSize)
            val bufferInfo = MediaCodec.BufferInfo()

            val maxChunkUs = maxChunkDurationMs * 1000L
            var chunkIndex = 0
            var chunkStartUs = 0L
            var lastSampleUs = 0L
            var writtenBytes = 0L
            var muxer: MediaMuxer? = null
            var muxerTrack = -1
            var chunkFile: File? = null

            fun startNewMuxer() {
                val file = File(lectureChunkDir, "chunk_${chunkIndex.toString().padStart(3, '0')}.m4a")
                chunkFile = file
                val m = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                muxerTrack = m.addTrack(format)
                m.start()
                muxer = m
                writtenBytes = 0L
            }

            fun finishCurrentMuxer(endUs: Long) {
                val m = muxer ?: return
                runCatching { m.stop() }
                runCatching { m.release() }
                val f = chunkFile
                if (f != null && f.exists() && f.length() > 0L) {
                    result.add(
                        AudioChunkEntity(
                            id = UUID.randomUUID().toString(),
                            lectureId = lectureId,
                            chunkIndex = chunkIndex,
                            startOffsetMs = (chunkStartUs / 1000L).coerceAtLeast(0L),
                            endOffsetMs = (endUs / 1000L).coerceAtLeast((chunkStartUs / 1000L) + 1L),
                            filePath = f.absolutePath,
                            fileSizeBytes = f.length(),
                            status = ChunkStatus.PENDING.name
                        )
                    )
                    chunkIndex++
                }
                muxer = null
                chunkFile = null
            }

            while (true) {
                buffer.clear()
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break

                val sampleTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                if (muxer == null) {
                    chunkStartUs = sampleTimeUs
                    startNewMuxer()
                } else if (
                    (sampleTimeUs - chunkStartUs) >= maxChunkUs ||
                    writtenBytes + sampleSize >= (maxChunkBytes * 9L / 10L)
                ) {
                    finishCurrentMuxer(lastSampleUs)
                    chunkStartUs = sampleTimeUs
                    startNewMuxer()
                }

                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = (sampleTimeUs - chunkStartUs).coerceAtLeast(0L)
                bufferInfo.flags = extractor.sampleFlags
                muxer?.writeSampleData(muxerTrack, buffer, bufferInfo)
                writtenBytes += sampleSize
                lastSampleUs = sampleTimeUs
                extractor.advance()
            }

            finishCurrentMuxer(lastSampleUs)
        } catch (e: Exception) {
            Log.e(TAG, "Chunking failed; falling back to single file chunk", e)
            return@withContext listOf(singleChunkFallback(lectureId, sourceFile, durationMs))
        } finally {
            runCatching { extractor.release() }
        }

        if (result.isEmpty()) listOf(singleChunkFallback(lectureId, sourceFile, durationMs)) else result
    }

    private fun singleChunkFallback(lectureId: String, sourceFile: File, durationMs: Long) =
        AudioChunkEntity(
            id = UUID.randomUUID().toString(),
            lectureId = lectureId,
            chunkIndex = 0,
            startOffsetMs = 0L,
            endOffsetMs = durationMs.coerceAtLeast(1L),
            filePath = sourceFile.absolutePath,
            fileSizeBytes = sourceFile.length(),
            status = ChunkStatus.PENDING.name
        )

    companion object {
        private const val TAG = "AudioChunker"
        const val DEFAULT_MAX_CHUNK_BYTES = 12L * 1024L * 1024L // <20MB Firebase AI inline limit
        const val DEFAULT_MAX_CHUNK_DURATION_MS = 10L * 60L * 1000L // 10 minutes
    }
}
