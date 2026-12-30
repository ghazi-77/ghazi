package com.example.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import java.io.File
import java.io.FileOutputStream

/**
 * Generates multi-page A4 PDF documents using Android PdfDocument + StaticLayout
 * with proper Arabic RTL shaping via the bundled IBM Plex Sans Arabic typeface.
 */
class PdfExporter(private val context: Context) {

    fun export(document: ExportDocument, outputFile: File): File {
        outputFile.parentFile?.mkdirs()

        val arabicTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic)
        }.getOrNull() ?: Typeface.DEFAULT

        val pdf = PdfDocument()
        val pageWidth = 595 // A4 points (72 dpi)
        val pageHeight = 842
        val marginH = 40f
        val marginTop = 44f
        val marginBottom = 46f
        val contentWidth = (pageWidth - marginH * 2).toInt()

        val isRtl = document.isRtl
        val alignment = Layout.Alignment.ALIGN_NORMAL
        val direction = if (isRtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D253F")
            textSize = 18f
            typeface = Typeface.create(arabicTypeface, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 10.5f
            typeface = arabicTypeface
        }
        val headerTagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F766E")
            textSize = 10f
            typeface = Typeface.create(arabicTypeface, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 11.5f
            typeface = arabicTypeface
        }
        val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#92400E")
            textSize = 9.5f
            typeface = arabicTypeface
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 9f
            textAlign = Paint.Align.CENTER
            typeface = arabicTypeface
        }
        val boxBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F0FDFA")
        }
        val boxBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#99F6E4")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val noteBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFBEB")
        }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var cursorY = marginTop

        fun finishPage() {
            canvas.drawText(
                "LectureMind AI  •  $pageNumber",
                pageWidth / 2f,
                pageHeight - 20f,
                footerPaint
            )
            pdf.finishPage(page)
        }

        fun newPage() {
            finishPage()
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            cursorY = marginTop
        }

        fun buildLayout(text: String, paint: TextPaint, width: Int): StaticLayout =
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(alignment)
                .setTextDirection(direction)
                .setLineSpacing(2f, 1.18f)
                .setIncludePad(true)
                .build()

        fun drawLayout(layout: StaticLayout, c: Canvas, x: Float, y: Float) {
            c.save()
            c.translate(x, y)
            layout.draw(c)
            c.restore()
        }

        // Title & Metadata Header
        val titleLayout = buildLayout(document.title, titlePaint, contentWidth)
        drawLayout(titleLayout, canvas, marginH, cursorY)
        cursorY += titleLayout.height + 10f

        val metaText = buildString {
            append(if (isRtl) "المادة: ${document.courseName}" else "Course: ${document.courseName}")
            if (!document.lecturerName.isNullOrBlank()) {
                append("\n")
                append(if (isRtl) "الدكتور: ${document.lecturerName}" else "Lecturer: ${document.lecturerName}")
            }
            append("\n")
            append(
                if (isRtl) {
                    "التاريخ: ${document.dateLabel}  •  المدة: ${document.durationLabel}\nوضع التصدير: ${document.modeLabel}"
                } else {
                    "Date: ${document.dateLabel}  •  Duration: ${document.durationLabel}\nMode: ${document.modeLabel}"
                }
            )
        }
        val metaLayout = buildLayout(metaText, metaPaint, contentWidth - 20)
        val metaRect = RectF(marginH, cursorY, pageWidth - marginH, cursorY + metaLayout.height + 16f)
        canvas.drawRoundRect(metaRect, 8f, 8f, boxBgPaint)
        canvas.drawRoundRect(metaRect, 8f, 8f, boxBorderPaint)
        drawLayout(metaLayout, canvas, marginH + 10f, cursorY + 8f)
        cursorY = metaRect.bottom + 18f

        // Body Blocks
        document.blocks.forEach { block ->
            val headerStr = buildList {
                block.timestamp?.let { add("[$it]") }
                block.speakerLabel?.let { add(it) }
                add(block.categoryLabel)
            }.joinToString(" • ")

            val headerPaint = TextPaint(headerTagPaint).apply {
                color = if (block.isLecturer) Color.parseColor("#0F766E") else Color.parseColor("#0D253F")
            }
            val headerLayout = buildLayout(headerStr, headerPaint, contentWidth)
            val bodyLayout = buildLayout(block.text, bodyPaint, contentWidth)
            val noteLayout = block.reviewNote?.takeIf { it.isNotBlank() }?.let { note ->
                buildLayout(
                    if (isRtl) "ملاحظة مراجعة: $note" else "Review note: $note",
                    notePaint,
                    contentWidth - 16
                )
            }
            val totalBlockHeight = headerLayout.height + bodyLayout.height +
                (noteLayout?.let { it.height + 14f } ?: 0f) + 16f

            if (cursorY + totalBlockHeight > pageHeight - marginBottom && cursorY > marginTop + 20f) {
                newPage()
            }

            drawLayout(headerLayout, canvas, marginH, cursorY)
            cursorY += headerLayout.height + 2f
            drawLayout(bodyLayout, canvas, marginH, cursorY)
            cursorY += bodyLayout.height + 4f

            if (noteLayout != null) {
                val rect = RectF(marginH, cursorY, pageWidth - marginH, cursorY + noteLayout.height + 10f)
                canvas.drawRoundRect(rect, 6f, 6f, noteBgPaint)
                drawLayout(noteLayout, canvas, marginH + 8f, cursorY + 5f)
                cursorY = rect.bottom + 6f
            }

            cursorY += 10f
        }

        finishPage()
        FileOutputStream(outputFile).use { pdf.writeTo(it) }
        pdf.close()
        return outputFile
    }
}
