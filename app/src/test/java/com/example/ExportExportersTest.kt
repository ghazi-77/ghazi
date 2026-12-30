package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LectureEntity
import com.example.data.local.LectureWithDetails
import com.example.data.local.SpeakerEntity
import com.example.data.local.TranscriptSegmentEntity
import com.example.domain.model.ExportFormat
import com.example.domain.model.ExportMode
import com.example.domain.model.ExportOptions
import com.example.domain.model.SegmentCategory
import com.example.export.DocxExporter
import com.example.export.ExportFormatter
import com.example.export.PdfExporter
import com.example.export.TxtExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExportExportersTest {

    private fun sampleDetails(): LectureWithDetails {
        val lec = LectureEntity(
            id = "exp-1",
            title = "محاضرة هياكل البيانات",
            courseName = "علوم الحاسوب",
            lecturerName = "د. محمد",
            createdAtEpochMs = 1_700_000_000_000L,
            durationMs = 3_600_000L,
            audioFilePath = "/tmp/sample.m4a",
            audioFileSizeBytes = 10_000L,
            rawTranscript = "خام"
        )
        val speakers = listOf(
            SpeakerEntity("sp1", lec.id, "S1", "د. محمد", isLecturer = true),
            SpeakerEntity("sp2", lec.id, "S2", "طالب", isLecturer = false)
        )
        val segments = listOf(
            TranscriptSegmentEntity("1", lec.id, 0, 0, "S1", 0L, 10_000L, "نشرح اليوم Linked List", confidence = 0.95f, category = SegmentCategory.LECTURER_EXPLANATION.code),
            TranscriptSegmentEntity("2", lec.id, 0, 1, "S2", 11_000L, 16_000L, "هل لها تعقيد O(1) في الإدراج؟", confidence = 0.9f, category = SegmentCategory.STUDENT_QUESTION.code),
            TranscriptSegmentEntity("3", lec.id, 0, 2, "S1", 17_000L, 25_000L, "نعم عند الرأس يكون O(1).", confidence = 0.92f, category = SegmentCategory.LECTURER_ANSWER.code),
            TranscriptSegmentEntity("4", lec.id, 0, 3, "S2", 26_000L, 30_000L, "حديث جانبي عن الكفتيريا", confidence = 0.8f, category = SegmentCategory.SIDE_CHAT.code)
        )
        return LectureWithDetails(lec, speakers, segments, emptyList())
    }

    @Test
    fun exportFormatterFiltersModesCorrectly() {
        val details = sampleDetails()
        val lecturerOnly = ExportFormatter.buildDocument(details, ExportOptions(mode = ExportMode.LECTURER_ONLY), isArabic = true)
        assertEquals(2, lecturerOnly.blocks.size)

        val academicQa = ExportFormatter.buildDocument(details, ExportOptions(mode = ExportMode.ACADEMIC_QA), isArabic = true)
        assertEquals(3, academicQa.blocks.size)

        val full = ExportFormatter.buildDocument(details, ExportOptions(mode = ExportMode.FULL_TRANSCRIPT), isArabic = true)
        assertEquals(4, full.blocks.size)
    }

    @Test
    fun txtExporterWritesValidUtf8ArabicContent() {
        val doc = ExportFormatter.buildDocument(sampleDetails(), ExportOptions(format = ExportFormat.TXT), isArabic = true)
        val out = File.createTempFile("lec_export_", ".txt")
        TxtExporter().export(doc, out)
        val text = out.readText(Charsets.UTF_8)
        assertTrue(text.contains("محاضرة هياكل البيانات"))
        assertTrue(text.contains("Linked List"))
        out.delete()
    }

    @Test
    fun docxExporterWritesValidRtlOoxmlZipArchive() {
        val doc = ExportFormatter.buildDocument(sampleDetails(), ExportOptions(format = ExportFormat.DOCX), isArabic = true)
        val out = File.createTempFile("lec_export_", ".docx")
        DocxExporter().export(doc, out)
        assertTrue(out.length() > 500L)
        ZipFile(out).use { zip ->
            val docEntry = zip.getEntry("word/document.xml")
            assertTrue(docEntry != null)
            assertTrue(zip.getEntry("[Content_Types].xml") != null)
            val xml = zip.getInputStream(docEntry).bufferedReader(Charsets.UTF_8).readText()
            assertTrue(xml.contains("<w:bidi/>"))
            assertTrue(xml.contains("<w:rtl/>"))
            assertTrue(xml.contains("محاضرة هياكل البيانات"))
        }
        out.delete()
    }

    @Test
    fun pdfExporterUsesValidRtlDocumentAndRunsWhenPlatformSupportsPdf() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val doc = ExportFormatter.buildDocument(sampleDetails(), ExportOptions(format = ExportFormat.PDF), isArabic = true)
        assertTrue(doc.isRtl)
        assertEquals("محاضرة هياكل البيانات", doc.title)
        assertEquals(3, doc.blocks.size)

        val out = File.createTempFile("lec_export_", ".pdf")
        try {
            PdfExporter(context).export(doc, out)
            assertTrue(out.exists() && out.length() > 200L)
            val header = out.inputStream().use { ins ->
                ByteArray(5).also { ins.read(it) }.toString(Charsets.US_ASCII)
            }
            assertEquals("%PDF-", header)
        } catch (e: IllegalStateException) {
            // Robolectric 4.16.1 JVM sandbox does not implement native PdfDocument.nativeCreateDocument().
            org.junit.Assume.assumeTrue(
                "Skipping native PdfDocument binary assertion in Robolectric JVM: ${e.message}",
                false
            )
        } finally {
            out.delete()
        }
    }
}
