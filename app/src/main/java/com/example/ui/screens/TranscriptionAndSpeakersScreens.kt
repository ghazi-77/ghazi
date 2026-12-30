package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.unit.dp
import com.example.data.local.LectureWithDetails
import com.example.data.local.SpeakerEntity
import com.example.domain.model.ChunkStatus
import com.example.domain.model.TranscriptionStatus
import com.example.ui.components.LectureTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.components.UploadConsentDialog
import com.example.ui.theme.EditorialAmber
import com.example.ui.theme.MonoFamily
import com.example.ui.theme.SignalGreen
import com.example.util.Formatters

@Composable
fun TranscriptionScreen(
    details: LectureWithDetails?,
    providerLabel: String,
    isArabic: Boolean,
    onStartWithConsent: () -> Unit,
    onCancel: () -> Unit,
    onOpenSpeakers: () -> Unit,
    onOpenReview: () -> Unit,
    onBack: () -> Unit
) {
    val lecture = details?.lecture
    val chunks = details?.chunks.orEmpty().sortedBy { it.chunkIndex }
    var showConsentDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            LectureTopBar(
                title = if (isArabic) "التفريغ الصوتي" else "Transcription",
                subtitle = lecture?.title,
                onBack = onBack
            )
        }
    ) { padding ->
        if (lecture == null) return@Scaffold

        val isRunning = lecture.parsedTranscriptionStatus == TranscriptionStatus.IN_PROGRESS ||
            lecture.parsedTranscriptionStatus == TranscriptionStatus.PREPARING
        val completedChunks = chunks.count { it.parsedStatus == ChunkStatus.TRANSCRIBED }
        val progressRatio = if (chunks.isNotEmpty()) completedChunks.toFloat() / chunks.size else 0f

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusBadge(status = lecture.parsedTranscriptionStatus, isArabic = isArabic)
                            Text(
                                text = Formatters.formatFileSize(lecture.audioFileSizeBytes),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFamily)
                            )
                        }
                        Text(
                            text = if (isArabic) "مزود التفريغ النشط: $providerLabel" else "Active provider: $providerLabel",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (isArabic) {
                                "يدعم العربية الفصحى، اللهجة اليمنية، والمصطلحات الإنجليزية العلمية. لا يتم رفع أي مقطع قبل موافقتك الصريحة."
                            } else {
                                "Supports Modern Standard Arabic, Yemeni dialect, and English scientific terms. Explicit consent is required before every upload."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (isRunning || chunks.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { if (isRunning && chunks.isEmpty()) 0.1f else progressRatio },
                                modifier = Modifier.fillMaxWidth().height(8.dp)
                            )
                            Text(
                                text = if (isArabic) {
                                    "تقدّم المقاطع: $completedChunks / ${chunks.size.coerceAtLeast(1)}"
                                } else {
                                    "Chunks completed: $completedChunks / ${chunks.size.coerceAtLeast(1)}"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily)
                            )
                        }
                    }
                }
            }

            if (!lecture.lastErrorMessage.isNullOrBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = lecture.lastErrorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            item {
                if (isRunning) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("transcription_cancel_button")
                    ) {
                        Icon(Icons.Default.Pause, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isArabic) "إيقاف التفريغ مؤقتاً" else "Pause Transcription")
                    }
                } else {
                    Button(
                        onClick = { showConsentDialog = true },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("transcription_start_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when (lecture.parsedTranscriptionStatus) {
                                TranscriptionStatus.PAUSED, TranscriptionStatus.FAILED ->
                                    if (isArabic) "استئناف / إعادة المحاولة (بموافقة)" else "Resume / Retry (with Consent)"
                                TranscriptionStatus.COMPLETED ->
                                    if (isArabic) "إعادة تفريغ المحاضرة (بموافقة)" else "Re-transcribe (with Consent)"
                                else ->
                                    if (isArabic) "بدء التفريغ الصوتي" else "Start Transcription"
                            }
                        )
                    }
                }
            }

            if (lecture.parsedTranscriptionStatus == TranscriptionStatus.COMPLETED || details.segments.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenSpeakers,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text(if (isArabic) "تحديد الدكتور" else "Assign Lecturer")
                        }
                        Button(
                            onClick = onOpenReview,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text(if (isArabic) "مراجعة النص" else "Review Text")
                        }
                    }
                }
            }

            if (chunks.isNotEmpty()) {
                item {
                    Text(
                        text = if (isArabic) "حالة المقاطع الصوتية" else "Audio Chunks Status",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(chunks, key = { it.id }) { chunk ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (isArabic) "مقطع #${chunk.chunkIndex + 1}" else "Chunk #${chunk.chunkIndex + 1}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${Formatters.formatDuration(chunk.startOffsetMs)} → ${Formatters.formatDuration(chunk.endOffsetMs)} • ${Formatters.formatFileSize(chunk.fileSizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = when (chunk.parsedStatus) {
                                    ChunkStatus.PENDING -> if (isArabic) "بانتظار" else "Pending"
                                    ChunkStatus.UPLOADING -> if (isArabic) "جارٍ الرفع" else "Uploading"
                                    ChunkStatus.TRANSCRIBED -> if (isArabic) "تم" else "Done"
                                    ChunkStatus.FAILED -> if (isArabic) "فشل" else "Failed"
                                },
                                color = when (chunk.parsedStatus) {
                                    ChunkStatus.TRANSCRIBED -> SignalGreen
                                    ChunkStatus.FAILED -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.primary
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showConsentDialog && lecture != null) {
        UploadConsentDialog(
            lectureTitle = lecture.title,
            fileSizeBytes = lecture.audioFileSizeBytes,
            chunkCount = chunks.size.coerceAtLeast(1),
            providerLabel = providerLabel,
            isArabic = isArabic,
            onConfirm = {
                showConsentDialog = false
                onStartWithConsent()
            },
            onDismiss = { showConsentDialog = false }
        )
    }
}

@Composable
fun SpeakersScreen(
    details: LectureWithDetails?,
    isArabic: Boolean,
    onAssignLecturer: (speakerId: String) -> Unit,
    onRenameSpeaker: (speakerId: String, newName: String) -> Unit,
    onBack: () -> Unit
) {
    val speakers = details?.speakers.orEmpty()
    val segments = details?.segments.orEmpty()
    var editingSpeaker by remember { mutableStateOf<SpeakerEntity?>(null) }

    Scaffold(
        topBar = {
            LectureTopBar(
                title = if (isArabic) "تحديد المتحدثين" else "Speaker Diarization",
                subtitle = if (isArabic) "حدد الدكتور يدوياً — لا يُفترض أبداً" else "Assign lecturer manually",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.School, contentDescription = null, tint = EditorialAmber)
                        Text(
                            text = if (isArabic) {
                                "قاعدة دقة: لا يفترض النظام أن المتحدث الأول هو الدكتور. اختر المتحدث الذي يمثل الدكتور يدوياً."
                            } else {
                                "Accuracy rule: The app never assumes Speaker 1 is the lecturer. Select the lecturer manually below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            if (speakers.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isArabic) {
                                "لم يُكتشف متحدثون بعد. أكمل التفريغ الصوتي أولاً لتمييز المتحدثين."
                            } else {
                                "No speakers detected yet. Complete transcription first to diarize speakers."
                            },
                            modifier = Modifier.padding(20.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                items(speakers, key = { it.id }) { speaker ->
                    val segCount = segments.count { it.speakerKey == speaker.speakerKey }
                    val sampleLine = segments.firstOrNull { it.speakerKey == speaker.speakerKey }?.effectiveText
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (speaker.isLecturer) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = speaker.isLecturer,
                                    onClick = { onAssignLecturer(speaker.id) },
                                    modifier = Modifier.testTag("assign_lecturer_${speaker.speakerKey}")
                                )
                                Icon(
                                    imageVector = if (speaker.isLecturer) Icons.Default.School else Icons.Default.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = speaker.displayName,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (isArabic) {
                                            "${speaker.speakerKey} • $segCount مقطع" + if (speaker.isLecturer) " • الدكتور" else ""
                                        } else {
                                            "${speaker.speakerKey} • $segCount segments" + if (speaker.isLecturer) " • Lecturer" else ""
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (speaker.isLecturer) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SignalGreen)
                                }
                                IconButton(onClick = { editingSpeaker = speaker }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Rename")
                                }
                            }
                            if (!sampleLine.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "«${sampleLine.take(140)}»",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingSpeaker?.let { sp ->
        var newName by remember { mutableStateOf(sp.displayName) }
        AlertDialog(
            onDismissRequest = { editingSpeaker = null },
            title = { Text(if (isArabic) "تعديل اسم المتحدث" else "Rename Speaker") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(if (isArabic) "الاسم" else "Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameSpeaker(sp.id, newName)
                    editingSpeaker = null
                }) {
                    Text(if (isArabic) "حفظ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSpeaker = null }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }
}
