package com.example.export

import com.example.data.local.LectureWithDetails
import com.example.domain.model.ExportMode
import com.example.domain.model.ExportOptions
import com.example.domain.model.SegmentCategory
import com.example.util.Formatters

data class FormattedExportBlock(
    val timestamp: String?,
    val speakerLabel: String?,
    val categoryLabel: String,
    val isLecturer: Boolean,
    val text: String,
    val reviewNote: String? = null
)

data class ExportDocument(
    val title: String,
    val courseName: String,
    val lecturerName: String?,
    val dateLabel: String,
    val durationLabel: String,
    val modeLabel: String,
    val isRtl: Boolean,
    val blocks: List<FormattedExportBlock>
)

object ExportFormatter {

    fun categoryLabel(category: SegmentCategory, isArabic: Boolean): String = if (isArabic) {
        when (category) {
            SegmentCategory.LECTURER_EXPLANATION -> "شرح الدكتور"
            SegmentCategory.STUDENT_QUESTION -> "سؤال الطالب"
            SegmentCategory.LECTURER_ANSWER -> "إجابة الدكتور"
            SegmentCategory.ACADEMIC_DISCUSSION -> "نقاش أكاديمي"
            SegmentCategory.SIDE_CHAT -> "حديث جانبي"
            SegmentCategory.UNCERTAIN -> "محتوى غير مؤكد (يحتاج مراجعة)"
        }
    } else {
        when (category) {
            SegmentCategory.LECTURER_EXPLANATION -> "Lecturer Explanation"
            SegmentCategory.STUDENT_QUESTION -> "Student Question"
            SegmentCategory.LECTURER_ANSWER -> "Lecturer Answer"
            SegmentCategory.ACADEMIC_DISCUSSION -> "Academic Discussion"
            SegmentCategory.SIDE_CHAT -> "Side Chat"
            SegmentCategory.UNCERTAIN -> "Uncertain (Needs Review)"
        }
    }

    fun modeLabel(mode: ExportMode, isArabic: Boolean): String = if (isArabic) {
        when (mode) {
            ExportMode.FULL_TRANSCRIPT -> "النص الكامل (التفريغ الخام)"
            ExportMode.LECTURER_ONLY -> "شرح الدكتور فقط"
            ExportMode.ACADEMIC_QA -> "المحاضرة الأكاديمية مع الأسئلة والأجوبة"
            ExportMode.WITH_TIMESTAMPS -> "النص مع الطوابع الزمنية"
        }
    } else {
        when (mode) {
            ExportMode.FULL_TRANSCRIPT -> "Full Transcript (Raw)"
            ExportMode.LECTURER_ONLY -> "Lecturer Explanation Only"
            ExportMode.ACADEMIC_QA -> "Academic Lecture with Q&A"
            ExportMode.WITH_TIMESTAMPS -> "Transcript with Timestamps"
        }
    }

    fun buildDocument(
        details: LectureWithDetails,
        options: ExportOptions,
        isArabic: Boolean = true
    ): ExportDocument {
        val lecture = details.lecture
        val speakers = details.speakers.associateBy { it.speakerKey }
        val sortedSegments = details.segments.sortedWith(
            compareBy({ it.startMs }, { it.sequenceIndex })
        )

        val filtered = when (options.mode) {
            ExportMode.FULL_TRANSCRIPT -> sortedSegments
            ExportMode.LECTURER_ONLY -> sortedSegments.filter { seg ->
                if (seg.isExcludedFromAcademic) return@filter false
                val sp = speakers[seg.speakerKey]
                seg.parsedCategory == SegmentCategory.LECTURER_EXPLANATION ||
                    seg.parsedCategory == SegmentCategory.LECTURER_ANSWER ||
                    sp?.isLecturer == true
            }
            ExportMode.ACADEMIC_QA -> sortedSegments.filter { seg ->
                !seg.isExcludedFromAcademic && seg.parsedCategory != SegmentCategory.SIDE_CHAT
            }
            ExportMode.WITH_TIMESTAMPS -> sortedSegments.filter { !it.isExcludedFromAcademic }
        }

        val showTimestamps = options.includeTimestamps || options.mode == ExportMode.WITH_TIMESTAMPS

        val blocks = if (filtered.isNotEmpty()) {
            filtered.map { seg ->
                val speaker = speakers[seg.speakerKey]
                val baseName = speaker?.displayName ?: seg.speakerKey
                val roleName = if (speaker?.isLecturer == true) {
                    if (isArabic) "$baseName (الدكتور)" else "$baseName (Lecturer)"
                } else baseName

                val textBody = if (options.mode == ExportMode.FULL_TRANSCRIPT) {
                    seg.rawText
                } else {
                    seg.effectiveText
                }

                FormattedExportBlock(
                    timestamp = if (showTimestamps) Formatters.formatDuration(seg.startMs) else null,
                    speakerLabel = if (options.includeSpeakerNames) roleName else null,
                    categoryLabel = categoryLabel(seg.parsedCategory, isArabic),
                    isLecturer = speaker?.isLecturer == true ||
                        seg.parsedCategory == SegmentCategory.LECTURER_EXPLANATION,
                    text = textBody,
                    reviewNote = seg.reviewNote
                )
            }
        } else {
            val fallbackText = if (options.mode == ExportMode.FULL_TRANSCRIPT) {
                lecture.rawTranscript
            } else {
                lecture.refinedTranscript.ifBlank { lecture.rawTranscript }
            }
            if (fallbackText.isNotBlank()) {
                fallbackText.split("\n\n", "\n")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .map { line ->
                        FormattedExportBlock(
                            timestamp = null,
                            speakerLabel = null,
                            categoryLabel = if (isArabic) "نص المحاضرة" else "Lecture Text",
                            isLecturer = false,
                            text = line
                        )
                    }
            } else {
                listOf(
                    FormattedExportBlock(
                        timestamp = null,
                        speakerLabel = null,
                        categoryLabel = if (isArabic) "تنبيه" else "Notice",
                        isLecturer = false,
                        text = if (isArabic) {
                            "لا يوجد نص مفرغ لهذه المحاضرة بعد. قم بتفريغ التسجيل الصوتي أولاً."
                        } else {
                            "No transcript is available for this lecture yet. Please transcribe the recording first."
                        }
                    )
                )
            }
        }

        val resolvedLecturer = lecture.lecturerName
            ?: details.speakers.firstOrNull { it.isLecturer }?.displayName

        return ExportDocument(
            title = lecture.title,
            courseName = lecture.courseName,
            lecturerName = resolvedLecturer,
            dateLabel = Formatters.formatDate(lecture.createdAtEpochMs, isArabic),
            durationLabel = Formatters.formatDuration(lecture.durationMs),
            modeLabel = modeLabel(options.mode, isArabic),
            isRtl = isArabic,
            blocks = blocks
        )
    }
}
