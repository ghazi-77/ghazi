package com.example

import com.example.domain.model.SegmentCategory
import com.example.transcription.ChunkTranscriptionRequest
import com.example.transcription.CustomHttpsSttProvider
import com.example.transcription.FirebaseAiTranscriptionProvider
import com.example.util.Formatters
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FormattersAndSecurityTest {

    @Test
    fun parseSegmentsJsonForcesLowConfidenceToUncertain() {
        val json = """
            {
              "segments": [
                {
                  "speakerKey": "S1",
                  "speakerLabel": "المتحدث 1",
                  "startMs": 0,
                  "endMs": 4000,
                  "text": "كلمة غير واضحة في القاعة",
                  "confidence": 0.42,
                  "category": "LECTURER_EXPLANATION"
                }
              ]
            }
        """.trimIndent()
        val parsed = FirebaseAiTranscriptionProvider.parseSegmentsJson(json)
        assertEquals(1, parsed.size)
        assertEquals(SegmentCategory.UNCERTAIN, parsed.first().category)
        assertTrue(!parsed.first().reviewNote.isNullOrBlank())
    }

    @Test(expected = SecurityException::class)
    fun customHttpsProviderRejectsCleartextHttp() = runTest {
        val provider = CustomHttpsSttProvider(endpointUrlProvider = { "http://insecure.example.com/stt" })
        val f = File.createTempFile("http_block_", ".m4a").apply { writeBytes(ByteArray(32)) }
        provider.transcribeChunk(
            ChunkTranscriptionRequest(
                lectureId = "1",
                chunkIndex = 0,
                audioFile = f,
                startOffsetMs = 0L,
                endOffsetMs = 1000L,
                courseName = "CS",
                lecturerHint = null,
                dialectHint = "Arabic"
            )
        )
    }

    @Test
    fun formattersProduceExpectedOutput() {
        assertEquals("01:05:09", Formatters.formatDuration(3_909_000L))
        assertEquals("02:30", Formatters.formatDuration(150_000L))
        assertEquals("1.5 MB", Formatters.formatFileSize((1.5 * 1024 * 1024).toLong()))
        assertEquals("محاضرة_1", Formatters.sanitizeFileName("محاضرة/1"))
    }
}
