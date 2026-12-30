package com.example.export

import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates a valid OOXML (.docx) ZIP archive with proper Arabic RTL paragraph direction (<w:bidi/>)
 * and run direction (<w:rtl/>) without requiring heavy Apache POI dependencies.
 */
class DocxExporter {

    fun export(document: ExportDocument, outputFile: File): File {
        outputFile.parentFile?.mkdirs()
        ZipOutputStream(FileOutputStream(outputFile)).use { zos ->
            writeEntry(zos, "[Content_Types].xml", contentTypesXml())
            writeEntry(zos, "_rels/.rels", rootRelsXml())
            writeEntry(zos, "word/_rels/document.xml.rels", wordRelsXml())
            writeEntry(zos, "word/styles.xml", stylesXml(document.isRtl))
            writeEntry(zos, "word/document.xml", buildDocumentXml(document))
        }
        return outputFile
    }

    private fun writeEntry(zos: ZipOutputStream, name: String, content: String) {
        val entry = ZipEntry(name)
        zos.putNextEntry(entry)
        zos.write(content.toByteArray(StandardCharsets.UTF_8))
        zos.closeEntry()
    }

    private fun escapeXml(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                '\u0000', '\u0001', '\u0002', '\u0003', '\u0004', '\u0005', '\u0006', '\u0007',
                '\u0008', '\u000B', '\u000C', '\u000E', '\u000F' -> {}
                else -> append(ch)
            }
        }
    }

    private fun paragraphXml(
        text: String,
        isRtl: Boolean,
        bold: Boolean = false,
        colorHex: String = "1E293B",
        sizeHalfPt: Int = 24,
        spaceAfter: Int = 120,
        shadingFill: String? = null
    ): String {
        val bidiTag = if (isRtl) "<w:bidi/>" else ""
        val jcTag = if (isRtl) "<w:jc w:val=\"right\"/>" else "<w:jc w:val=\"left\"/>"
        val rtlRunTag = if (isRtl) "<w:rtl/>" else ""
        val boldTag = if (bold) "<w:b/><w:bCs/>" else ""
        val shdTag = shadingFill?.let { "<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"$it\"/>" } ?: ""
        val safeText = escapeXml(text)
        return """
            <w:p>
              <w:pPr>
                $bidiTag
                $jcTag
                $shdTag
                <w:spacing w:after="$spaceAfter" w:line="320" w:lineRule="auto"/>
              </w:pPr>
              <w:r>
                <w:rPr>
                  <w:rFonts w:ascii="IBM Plex Sans Arabic" w:hAnsi="IBM Plex Sans Arabic" w:cs="IBM Plex Sans Arabic"/>
                  $boldTag
                  $rtlRunTag
                  <w:color w:val="$colorHex"/>
                  <w:sz w:val="$sizeHalfPt"/>
                  <w:szCs w:val="$sizeHalfPt"/>
                </w:rPr>
                <w:t xml:space="preserve">$safeText</w:t>
              </w:r>
            </w:p>
        """.trimIndent()
    }

    private fun buildDocumentXml(doc: ExportDocument): String {
        val isRtl = doc.isRtl
        val body = buildString {
            append(
                paragraphXml(
                    text = doc.title,
                    isRtl = isRtl,
                    bold = true,
                    colorHex = "0D253F",
                    sizeHalfPt = 36,
                    spaceAfter = 140
                )
            )
            append(
                paragraphXml(
                    text = if (isRtl) "المادة: ${doc.courseName}" else "Course: ${doc.courseName}",
                    isRtl = isRtl,
                    bold = true,
                    colorHex = "0F766E",
                    sizeHalfPt = 24,
                    spaceAfter = 60,
                    shadingFill = "F0FDFA"
                )
            )
            if (!doc.lecturerName.isNullOrBlank()) {
                append(
                    paragraphXml(
                        text = if (isRtl) "الدكتور: ${doc.lecturerName}" else "Lecturer: ${doc.lecturerName}",
                        isRtl = isRtl,
                        colorHex = "334155",
                        sizeHalfPt = 22,
                        spaceAfter = 60,
                        shadingFill = "F0FDFA"
                    )
                )
            }
            append(
                paragraphXml(
                    text = if (isRtl) {
                        "التاريخ: ${doc.dateLabel}   |   المدة: ${doc.durationLabel}   |   ${doc.modeLabel}"
                    } else {
                        "Date: ${doc.dateLabel}   |   Duration: ${doc.durationLabel}   |   ${doc.modeLabel}"
                    },
                    isRtl = isRtl,
                    colorHex = "475569",
                    sizeHalfPt = 20,
                    spaceAfter = 240,
                    shadingFill = "F0FDFA"
                )
            )

            doc.blocks.forEach { block ->
                val header = buildList {
                    block.timestamp?.let { add("[$it]") }
                    block.speakerLabel?.let { add(it) }
                    add(block.categoryLabel)
                }.joinToString(" • ")

                append(
                    paragraphXml(
                        text = header,
                        isRtl = isRtl,
                        bold = true,
                        colorHex = if (block.isLecturer) "0F766E" else "0D253F",
                        sizeHalfPt = 20,
                        spaceAfter = 40
                    )
                )
                append(
                    paragraphXml(
                        text = block.text,
                        isRtl = isRtl,
                        colorHex = "1E293B",
                        sizeHalfPt = 24,
                        spaceAfter = if (block.reviewNote.isNullOrBlank()) 160 else 40
                    )
                )
                if (!block.reviewNote.isNullOrBlank()) {
                    append(
                        paragraphXml(
                            text = if (isRtl) "ملاحظة مراجعة: ${block.reviewNote}" else "Review note: ${block.reviewNote}",
                            isRtl = isRtl,
                            colorHex = "B45309",
                            sizeHalfPt = 18,
                            spaceAfter = 140,
                            shadingFill = "FFFBEB"
                        )
                    )
                }
            }
        }

        val sectBidi = if (isRtl) "<w:bidi/>" else ""
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $body
    <w:sectPr>
      $sectBidi
      <w:pgSz w:w="11906" w:h="16838"/>
      <w:pgMar w:top="1080" w:right="1080" w:bottom="1080" w:left="1080"/>
    </w:sectPr>
  </w:body>
</w:document>"""
    }

    private fun contentTypesXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
</Types>"""

    private fun rootRelsXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

    private fun wordRelsXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private fun stylesXml(isRtl: Boolean): String {
        val bidi = if (isRtl) "<w:bidi/>" else ""
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:docDefaults>
    <w:rPrDefault>
      <w:rPr>
        <w:rFonts w:ascii="IBM Plex Sans Arabic" w:hAnsi="IBM Plex Sans Arabic" w:cs="IBM Plex Sans Arabic"/>
        <w:sz w:val="24"/>
        <w:szCs w:val="24"/>
      </w:rPr>
    </w:rPrDefault>
    <w:pPrDefault>
      <w:pPr>$bidi</w:pPr>
    </w:pPrDefault>
  </w:docDefaults>
</w:styles>"""
    }
}
