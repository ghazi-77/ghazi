package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LectureMindDatabase
import com.example.data.local.RecordingSessionEntity
import com.example.data.local.SpeakerEntity
import com.example.data.local.TranscriptSegmentEntity
import com.example.data.repository.LectureRepository
import com.example.domain.model.RecordingState
import com.example.domain.model.SegmentCategory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LectureDatabaseTest {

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

    @Test
    fun createSearchRenameAndDeleteLecture() = runTest {
        val tempAudio = File.createTempFile("lec_test_", ".m4a", repository.recordingsDir).apply {
            writeBytes(ByteArray(1024) { 1 })
        }
        val created = repository.createLectureFromRecording(
            title = "مقدمة في الخوارزميات",
            courseName = "علوم الحاسوب",
            lecturerName = null,
            audioFile = tempAudio,
            durationMs = 120_000L
        )
        val searchHits = repository.searchLectures("الخوارزميات").first()
        assertEquals(1, searchHits.size)

        val renamed = repository.updateLectureMetadata(
            lectureId = created.id,
            newTitle = "تحليل الخوارزميات المتقدم",
            newCourseName = "علوم الحاسوب 2",
            newLecturerName = "د. أحمد"
        )
        assertNotNull(renamed)
        assertEquals("تحليل الخوارزميات المتقدم", renamed?.title)
        assertEquals("د. أحمد", renamed?.lecturerName)

        repository.deleteLecture(created.id)
        assertNull(repository.getLectureById(created.id))
    }

    @Test
    fun assignLecturerManuallyNeverAssumesFirstSpeaker() = runTest {
        val tempAudio = File.createTempFile("spk_test_", ".m4a", repository.recordingsDir).apply {
            writeBytes(ByteArray(512) { 2 })
        }
        val lecture = repository.createLectureFromRecording(
            title = "شبكات الحاسوب",
            courseName = "Networks",
            lecturerName = null,
            audioFile = tempAudio,
            durationMs = 60_000L
        )
        val s1 = SpeakerEntity("s1", lecture.id, "S1", "المتحدث 1", isLecturer = false)
        val s2 = SpeakerEntity("s2", lecture.id, "S2", "المتحدث 2", isLecturer = false)
        db.lectureDao().insertSpeakersIgnore(listOf(s1, s2))

        val before = repository.getSpeakers(lecture.id)
        assertTrue(before.none { it.isLecturer })

        repository.assignLecturerManually(lecture.id, "s2")
        val after = repository.getSpeakers(lecture.id).associateBy { it.id }
        assertFalse(after["s1"]!!.isLecturer)
        assertTrue(after["s2"]!!.isLecturer)
    }

    @Test
    fun recoverInterruptedRecordingSessionRestoresLecture() = runTest {
        val tempAudio = File.createTempFile("rec_recover_", ".m4a", repository.recordingsDir).apply {
            writeBytes(ByteArray(2048) { 7 })
        }
        repository.saveRecordingSession(
            RecordingSessionEntity(
                lectureId = "recover-1",
                title = "محاضرة منقطعة",
                courseName = "فيزياء عامة",
                audioFilePath = tempAudio.absolutePath,
                state = RecordingState.RECORDING.name,
                startedAtEpochMs = 1_700_000_000_000L,
                accumulatedDurationMs = 95_000L,
                updatedAtEpochMs = 1_700_000_095_000L
            )
        )
        val recovered = repository.recoverInterruptedRecordingIfAny()
        assertNotNull(recovered)
        assertEquals("recover-1", recovered?.id)
        assertEquals(95_000L, recovered?.durationMs)
        assertNull(db.lectureDao().getRecordingSession())
    }

    @Test
    fun lowConfidenceSegmentEditPreservesRawTranscript() = runTest {
        val tempAudio = File.createTempFile("raw_keep_", ".m4a", repository.recordingsDir).apply {
            writeBytes(ByteArray(128))
        }
        val lecture = repository.createLectureFromRecording(
            title = "اختبار الحفاظ على الخام",
            courseName = "كيمياء",
            lecturerName = null,
            audioFile = tempAudio,
            durationMs = 30_000L
        )
        val seg = TranscriptSegmentEntity(
            id = "seg1",
            lectureId = lecture.id,
            chunkIndex = 0,
            sequenceIndex = 0,
            speakerKey = "S1",
            startMs = 0L,
            endMs = 5_000L,
            rawText = "النص الأصلي غير المؤكد",
            confidence = 0.4f,
            category = SegmentCategory.UNCERTAIN.code
        )
        db.lectureDao().upsertSegments(listOf(seg))
        repository.updateSegment(seg, SegmentCategory.LECTURER_EXPLANATION, "النص المنقح بعد السماع", false)

        val updated = repository.getLectureById(lecture.id)!!
        assertTrue(updated.rawTranscript.contains("النص الأصلي غير المؤكد"))
        assertTrue(updated.refinedTranscript.contains("النص المنقح بعد السماع"))
    }
}
