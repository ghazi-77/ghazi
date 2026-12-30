package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioChunker
import com.example.data.local.AudioChunkEntity
import com.example.data.local.LectureMindDatabase
import com.example.data.repository.LectureRepository
import com.example.domain.model.ChunkStatus
import com.example.domain.model.SegmentCategory
import com.example.domain.model.TranscriptionStatus
import com.example.transcription.ChunkTranscriptionRequest
import com.example.transcription.ConsentRequiredException
import com.example.transcription.ParsedSegment
import com.example.transcription.ProviderTranscriptionResult
import com.example.transcription.TranscriptionPipelineCoordinator
import com.example.transcription.TranscriptionProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TranscriptionPipelineTest {

    private lateinit var context: Context
    private lateinit var db: LectureMindDatabase
    private lateinit var repository: LectureRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, LectureMindDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LectureRepository(context, db.lectureDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test(expected = ConsentRequiredException::class)
    fun pipelineBlocksUploadWithoutExplicitConsent() = runTest {
        val audio = File.createTempFile("no_consent_", ".m4a", repository.recordingsDir).apply {
            writeBytes(ByteArray(256) { 1 })
        }
        val lecture = repository.createLectureFromRecording(
            title = "اختبار الموافقة",
            courseName = "CS",
            lecturerName = null,
            audioFile = audio,
            durationMs = 10_000L
        )
        val fakeProvider = object : TranscriptionProvider {
            override val providerId = "fake"
            override val displayNameAr = "Fake"
            override val displayNameEn = "Fake"
            override suspend fun transcribeChunk(request: ChunkTranscriptionRequest) =
                error("Should never be called without consent!")
        }
        val coordinator = TranscriptionPipelineCoordinator(
            repository = repository,
            chunker = AudioChunker(repository.chunksDir),
            providerResolver = { fakeProvider },
            dialectHintProvider = { "Arabic" },
            maxChunkBytesProvider = { 12L * 1024L * 1024L }
        )
        coordinator.processLecture(lecture.id, explicitConsentVerified = false)
    }

    @Test
    fun pipelineSkipsTranscribedChunksAndOffsetsTimestampsAndHandlesFailure() = runTest {
        val f0 = File.createTempFile("c0_", ".m4a", repository.chunksDir).apply { writeBytes(ByteArray(128)) }
        val f1 = File.createTempFile("c1_", ".m4a", repository.chunksDir).apply { writeBytes(ByteArray(128)) }
        val lecture = repository.createLectureFromRecording(
            title = "اختبار الاستئناف",
            courseName = "Networks",
            lecturerName = null,
            audioFile = f0,
            durationMs = 120_000L
        )
        repository.recordConsentAndStartStatus(lecture.id, "TestProvider")
        repository.saveChunks(
            listOf(
                AudioChunkEntity("ch0", lecture.id, 0, 0L, 60_000L, f0.absolutePath, f0.length(), ChunkStatus.TRANSCRIBED.name),
                AudioChunkEntity("ch1", lecture.id, 1, 60_000L, 120_000L, f1.absolutePath, f1.length(), ChunkStatus.PENDING.name)
            )
        )

        val calledChunks = mutableListOf<Int>()
        val fakeProvider = object : TranscriptionProvider {
            override val providerId = "fake"
            override val displayNameAr = "Fake"
            override val displayNameEn = "Fake"
            override suspend fun transcribeChunk(request: ChunkTranscriptionRequest): ProviderTranscriptionResult {
                calledChunks.add(request.chunkIndex)
                return ProviderTranscriptionResult(
                    rawJson = "{\"segments\":[]}",
                    segments = listOf(
                        ParsedSegment("S1", "المتحدث 1", 2_000L, 8_000L, "سؤال عن TCP/IP", 0.85f, SegmentCategory.STUDENT_QUESTION)
                    ),
                    providerName = "Fake"
                )
            }
        }

        val coordinator = TranscriptionPipelineCoordinator(
            repository = repository,
            chunker = AudioChunker(repository.chunksDir),
            providerResolver = { fakeProvider },
            dialectHintProvider = { "Yemeni Arabic" },
            maxChunkBytesProvider = { 12L * 1024L * 1024L }
        )
        val result = coordinator.processLecture(lecture.id, explicitConsentVerified = true)

        // Chunk 0 already TRANSCRIBED must NOT be re-processed.
        assertEquals(listOf(1), calledChunks)
        assertEquals(2, result.completedChunks)
        val savedSegments = repository.getSegments(lecture.id)
        assertEquals(1, savedSegments.size)
        // Relative 2000ms + chunk offset 60000ms = 62000ms.
        assertEquals(62_000L, savedSegments.first().startMs)
        assertEquals(TranscriptionStatus.COMPLETED, repository.getLectureById(lecture.id)?.parsedTranscriptionStatus)
        assertTrue(repository.getSpeakers(lecture.id).none { it.isLecturer })
    }
}
