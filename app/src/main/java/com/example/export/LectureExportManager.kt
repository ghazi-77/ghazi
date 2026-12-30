package com.example.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.local.LectureWithDetails
import com.example.domain.model.ExportFormat
import com.example.domain.model.ExportOptions
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class LectureExportManager(
    private val context: Context,
    private val exportsDir: File
) {
    private val txtExporter = TxtExporter()
    private val docxExporter = DocxExporter()
    private val pdfExporter = PdfExporter(context)

    suspend fun exportLecture(
        details: LectureWithDetails,
        options: ExportOptions,
        isArabic: Boolean
    ): File = withContext(Dispatchers.IO) {
        exportsDir.mkdirs()
        val document = ExportFormatter.buildDocument(details, options, isArabic)
        val safeTitle = Formatters.sanitizeFileName(details.lecture.title, "lecture")
        val fileName = "${safeTitle}_${options.mode.name.lowercase()}.${options.format.extension}"
        val target = File(exportsDir, fileName)

        when (options.format) {
            ExportFormat.TXT -> txtExporter.export(document, target)
            ExportFormat.DOCX -> docxExporter.export(document, target)
            ExportFormat.PDF -> pdfExporter.export(document, target)
        }
    }

    fun buildShareIntent(file: File, format: ExportFormat): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
