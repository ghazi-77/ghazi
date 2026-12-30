package com.example.export

import java.io.File
import java.nio.charset.StandardCharsets

class TxtExporter {
    fun export(document: ExportDocument, outputFile: File): File {
        outputFile.parentFile?.mkdirs()
        val isArabic = document.isRtl
        val content = buildString {
            // UTF-8 BOM for optimal Arabic RTL rendering in desktop text editors.
            append('\uFEFF')
            appendLine(document.title)
            appendLine("=".repeat(42))
            appendLine(if (isArabic) "المادة: ${document.courseName}" else "Course: ${document.courseName}")
            if (!document.lecturerName.isNullOrBlank()) {
                appendLine(if (isArabic) "الدكتور: ${document.lecturerName}" else "Lecturer: ${document.lecturerName}")
            }
            appendLine(if (isArabic) "التاريخ: ${document.dateLabel}" else "Date: ${document.dateLabel}")
            appendLine(if (isArabic) "المدة: ${document.durationLabel}" else "Duration: ${document.durationLabel}")
            appendLine(if (isArabic) "وضع التصدير: ${document.modeLabel}" else "Export Mode: ${document.modeLabel}")
            appendLine("=".repeat(42))
            appendLine()

            document.blocks.forEach { block ->
                val metaParts = buildList {
                    block.timestamp?.let { add("[$it]") }
                    block.speakerLabel?.let { add(it) }
                    add("(${block.categoryLabel})")
                }
                appendLine(metaParts.joinToString(" • "))
                appendLine(block.text)
                if (!block.reviewNote.isNullOrBlank()) {
                    appendLine(if (isArabic) "  ملاحظة مراجعة: ${block.reviewNote}" else "  Review note: ${block.reviewNote}")
                }
                appendLine()
            }
        }
        outputFile.writeText(content, StandardCharsets.UTF_8)
        return outputFile
    }
}
