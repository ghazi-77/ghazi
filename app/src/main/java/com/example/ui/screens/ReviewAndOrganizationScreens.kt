package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.local.LectureWithDetails
import com.example.data.local.TranscriptSegmentEntity
import com.example.domain.model.ReviewStatus
import com.example.domain.model.SegmentCategory
import com.example.export.ExportFormatter
import com.example.ui.components.CategoryBadge
import com.example.ui.components.LectureTopBar
import com.example.ui.theme.EditorialAmber
import com.example.ui.theme.MonoFamily
import com.example.ui.theme.SignalGreen
import com.example.util.Formatters

private enum class ReviewFilter {
    ALL, LECTURER, QA, UNCERTAIN, EXCLUDED
}

@Composable
fun TranscriptReviewScreen(
    details: LectureWithDetails?,
    isArabic: Boolean,
    onUpdateSegment: (
        segment: TranscriptSegmentEntity,
        category: SegmentCategory,
        editedText: String?,
        excluded: Boolean
    ) -> Unit,
    onApproveReview: () -> Unit,
    onOpenExport: () -> Unit,
    onBack: () -> Unit
) {
    val lecture = details?.lecture
    val speakers = details?.speakers?.associateBy { it.speakerKey }.orEmpty()
    val allSegments = details?.segments.orEmpty().sortedWith(compareBy({ it.startMs }, { it.sequenceIndex }))
    var filter by remember { mutableStateOf(ReviewFilter.ALL) }
    var editingSegment by remember { mutableStateOf<TranscriptSegmentEntity?>(null) }

    val filtered = remember(allSegments, filter) {
        when (filter) {
            ReviewFilter.ALL -> allSegments
            ReviewFilter.LECTURER -> allSegments.filter { it.parsedCategory == SegmentCategory.LECTURER_EXPLANATION }
            ReviewFilter.QA -> allSegments.filter {
                it.parsedCategory == SegmentCategory.STUDENT_QUESTION ||
                    it.parsedCategory == SegmentCategory.LECTURER_ANSWER ||
                    it.parsedCategory == SegmentCategory.ACADEMIC_DISCUSSION
            }
            ReviewFilter.UNCERTAIN -> allSegments.filter {
                it.parsedCategory == SegmentCategory.UNCERTAIN || it.isLowConfidence
            }
            ReviewFilter.EXCLUDED -> allSegments.filter { it.isExcludedFromAcademic }
        }
    }

    Scaffold(
        topBar = {
            LectureTopBar(
                title = if (isArabic) "مراجعة النص وتنقيته" else "Review & Refine",
                subtitle = lecture?.title,
                onBack = onBack,
                actions = {
                    if (lecture != null) {
                        IconButton(
                            onClick = onApproveReview,
                            modifier = Modifier.testTag("review_approve_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = if (isArabic) "اعتماد المراجعة" else "Approve",
                                tint = if (lecture.parsedReviewStatus == ReviewStatus.APPROVED) SignalGreen
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReviewFilter.entries.forEach { rf ->
                    val label = when (rf) {
                        ReviewFilter.ALL -> if (isArabic) "الكل (${allSegments.size})" else "All (${allSegments.size})"
                        ReviewFilter.LECTURER -> if (isArabic) "الشرح" else "Lecturer"
                        ReviewFilter.QA -> if (isArabic) "الأسئلة والنقاش" else "Q&A"
                        ReviewFilter.UNCERTAIN -> if (isArabic) "غير مؤكد" else "Uncertain"
                        ReviewFilter.EXCLUDED -> if (isArabic) "مستبعد" else "Excluded"
                    }
                    FilterChip(
                        selected = filter == rf,
                        onClick = { filter = rf },
                        label = { Text(label) }
                    )
                }
            }

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isArabic) "لا توجد مقاطع في هذا التصنيف." else "No segments in this filter.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered, key = { it.id }) { seg ->
                        val speaker = speakers[seg.speakerKey]
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CategoryBadge(category = seg.parsedCategory, isArabic = isArabic)
                                        Text(
                                            text = Formatters.formatDuration(seg.startMs),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "${(seg.confidence * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                                        color = if (seg.isLowConfidence) EditorialAmber else SignalGreen
                                    )
                                }

                                Text(
                                    text = (speaker?.displayName ?: seg.speakerKey) +
                                        if (speaker?.isLecturer == true) (if (isArabic) " (الدكتور)" else " (Lecturer)") else "",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Text(
                                    text = seg.effectiveText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    textDecoration = if (seg.isExcludedFromAcademic) TextDecoration.LineThrough else null,
                                    color = if (seg.isExcludedFromAcademic) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )

                                if (!seg.reviewNote.isNullOrBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = seg.reviewNote,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { editingSegment = seg }) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isArabic) "تعديل وتصنيف" else "Edit")
                                    }
                                    TextButton(onClick = {
                                        onUpdateSegment(seg, seg.parsedCategory, seg.editedText, !seg.isExcludedFromAcademic)
                                    }) {
                                        Icon(
                                            imageVector = if (seg.isExcludedFromAcademic) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (seg.isExcludedFromAcademic) {
                                                if (isArabic) "إعادة إدراج" else "Include"
                                            } else {
                                                if (isArabic) "استبعاد من الأكاديمي" else "Exclude"
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onApproveReview,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(if (isArabic) "اعتماد المراجعة" else "Approve")
                    }
                    Button(
                        onClick = onOpenExport,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(if (isArabic) "تصدير الملف" else "Export")
                    }
                }
            }
        }
    }

    editingSegment?.let { seg ->
        var textValue by remember { mutableStateOf(seg.effectiveText) }
        var selectedCat by remember { mutableStateOf(seg.parsedCategory) }
        AlertDialog(
            onDismissRequest = { editingSegment = null },
            title = { Text(if (isArabic) "تعديل المقطع وتصنيفه" else "Edit Segment & Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = textValue,
                        onValueChange = { textValue = it },
                        label = { Text(if (isArabic) "النص المنقح (الأصلي الخام محفوظ دائماً)" else "Edited text (raw preserved)") },
                        minLines = 3,
                        maxLines = 6
                    )
                    Text(
                        text = if (isArabic) "التصنيف الأكاديمي:" else "Academic Category:",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SegmentCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCat == cat,
                                onClick = { selectedCat = cat },
                                label = { Text(ExportFormatter.categoryLabel(cat, isArabic)) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateSegment(seg, selectedCat, textValue, seg.isExcludedFromAcademic)
                    editingSegment = null
                }) {
                    Text(if (isArabic) "حفظ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSegment = null }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }
}

@Composable
fun LectureOrganizationScreen(
    details: LectureWithDetails?,
    isArabic: Boolean,
    onOpenExport: () -> Unit,
    onBack: () -> Unit
) {
    val lecture = details?.lecture
    val speakers = details?.speakers?.associateBy { it.speakerKey }.orEmpty()
    val segments = details?.segments.orEmpty().sortedWith(compareBy({ it.startMs }, { it.sequenceIndex }))
    var showRaw by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            LectureTopBar(
                title = if (isArabic) "تنظيم المحاضرة" else "Lecture Organization",
                subtitle = lecture?.title,
                onBack = onBack
            )
        }
    ) { padding ->
        if (lecture == null) return@Scaffold

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !showRaw,
                        onClick = { showRaw = false },
                        label = { Text(if (isArabic) "النسخة الأكاديمية المنظمة" else "Structured Academic") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = showRaw,
                        onClick = { showRaw = true },
                        label = { Text(if (isArabic) "التفريغ الخام الكامل" else "Raw Transcript") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (showRaw) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = lecture.rawTranscript.ifBlank {
                                if (isArabic) "لا يوجد تفريغ خام بعد." else "No raw transcript available yet."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                val academicSegments = segments.filter {
                    !it.isExcludedFromAcademic && it.parsedCategory != SegmentCategory.SIDE_CHAT
                }
                val groups = academicSegments.groupBy { it.parsedCategory }
                if (groups.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isArabic) "أكمل التفريغ الصوتي لإنشاء الهيكل الأكاديمي المنظم." else "Complete transcription to build the academic outline.",
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    SegmentCategory.entries.forEach { cat ->
                        val itemsInCat = groups[cat].orEmpty()
                        if (itemsInCat.isNotEmpty()) {
                            item {
                                Text(
                                    text = "${ExportFormatter.categoryLabel(cat, isArabic)} (${itemsInCat.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            items(itemsInCat, key = { "org_${it.id}" }) { seg ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${speakers[seg.speakerKey]?.displayName ?: seg.speakerKey} • ${Formatters.formatDuration(seg.startMs)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(seg.effectiveText, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = onOpenExport,
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text(if (isArabic) "الانتقال إلى التصدير" else "Proceed to Export")
                }
            }
        }
    }
}
