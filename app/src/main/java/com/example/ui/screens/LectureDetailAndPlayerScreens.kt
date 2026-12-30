package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Transcribe
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.PlaybackUiState
import com.example.data.local.LectureWithDetails
import com.example.ui.components.LectureTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFamily
import com.example.ui.theme.SignalRed
import com.example.util.Formatters

@Composable
fun LectureDetailScreen(
    details: LectureWithDetails?,
    isArabic: Boolean,
    onBack: () -> Unit,
    onRename: (title: String, course: String, lecturer: String?) -> Unit,
    onDelete: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenTranscription: () -> Unit,
    onOpenSpeakers: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenOrganization: () -> Unit,
    onOpenExport: () -> Unit,
    isSyncing: Boolean = false,
    syncMessage: String? = null,
    onDismissSyncMessage: () -> Unit = {},
    onSyncToCloud: () -> Unit = {}
) {
    val lecture = details?.lecture
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            LectureTopBar(
                title = lecture?.title ?: (if (isArabic) "تفاصيل المحاضرة" else "Lecture Details"),
                subtitle = lecture?.courseName,
                onBack = onBack,
                actions = {
                    if (lecture != null) {
                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.testTag("lecture_edit_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = if (isArabic) "تعديل" else "Edit")
                        }
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier.testTag("lecture_delete_button")
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = if (isArabic) "حذف" else "Delete",
                                tint = SignalRed
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (lecture == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(if (isArabic) "المحاضرة غير موجودة" else "Lecture not found")
            }
            return@Scaffold
        }

        val uncertainCount = details.segments.count { it.isLowConfidence }
        val lecturerAssigned = details.speakers.any { it.isLecturer }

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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusBadge(status = lecture.parsedTranscriptionStatus, isArabic = isArabic)
                            Text(
                                text = Formatters.formatDuration(lecture.durationMs),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(lecture.title, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = buildString {
                                append(if (isArabic) "المادة: ${lecture.courseName}" else "Course: ${lecture.courseName}")
                                if (!lecture.lecturerName.isNullOrBlank()) {
                                    append(" • ")
                                    append(if (isArabic) "الدكتور: ${lecture.lecturerName}" else "Lecturer: ${lecture.lecturerName}")
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${Formatters.formatFileSize(lecture.audioFileSizeBytes)} • ${Formatters.formatDate(lecture.createdAtEpochMs, isArabic)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (isArabic) {
                                "المقاطع: ${details.segments.size}  •  المتحدثون: ${details.speakers.size}  •  تحتاج مراجعة: $uncertainCount"
                            } else {
                                "Segments: ${details.segments.size}  •  Speakers: ${details.speakers.size}  •  Needs review: $uncertainCount"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item {
                ActionTile(
                    icon = Icons.Default.PlayArrow,
                    title = if (isArabic) "مشغل الصوت" else "Audio Player",
                    subtitle = if (isArabic) "الاستماع مع التحكم بالسرعة والتقديم" else "Listen with speed & seek controls",
                    onClick = onOpenPlayer,
                    testTag = "detail_open_player"
                )
            }
            item {
                ActionTile(
                    icon = Icons.Default.Transcribe,
                    title = if (isArabic) "التفريغ الصوتي" else "Transcription",
                    subtitle = if (isArabic) "موافقة صريحة، تقسيم ذكي، واستئناف عند الانقطاع" else "Explicit consent, chunking & resume",
                    onClick = onOpenTranscription,
                    testTag = "detail_open_transcription"
                )
            }
            item {
                ActionTile(
                    icon = Icons.Default.RecordVoiceOver,
                    title = if (isArabic) "تحديد المتحدثين والدكتور" else "Speakers & Lecturer",
                    subtitle = when {
                        details.speakers.isEmpty() -> if (isArabic) "يتوفر بعد اكتمال التفريغ" else "Available after transcription"
                        lecturerAssigned -> if (isArabic) "تم تحديد الدكتور يدوياً" else "Lecturer assigned manually"
                        else -> if (isArabic) "يرجى تحديد الدكتور يدوياً" else "Please assign the lecturer manually"
                    },
                    onClick = onOpenSpeakers,
                    testTag = "detail_open_speakers"
                )
            }
            item {
                ActionTile(
                    icon = Icons.Default.RateReview,
                    title = if (isArabic) "مراجعة النص وتنقيته" else "Review & Refine",
                    subtitle = if (isArabic) "تصنيف الشرح، الأسئلة، الإجابات، والمقاطع غير المؤكدة" else "Classify explanations, Q&A & uncertain audio",
                    onClick = onOpenReview,
                    testTag = "detail_open_review"
                )
            }
            item {
                ActionTile(
                    icon = Icons.Default.AccountTree,
                    title = if (isArabic) "تنظيم المحاضرة" else "Lecture Organization",
                    subtitle = if (isArabic) "عرض منظم مع مقارنة بالتفريغ الخام" else "Structured outline & raw comparison",
                    onClick = onOpenOrganization,
                    testTag = "detail_open_organization"
                )
            }
            item {
                ActionTile(
                    icon = Icons.Default.FileDownload,
                    title = if (isArabic) "تصدير الملفات (DOCX / PDF / TXT)" else "Export (DOCX / PDF / TXT)",
                    subtitle = if (isArabic) "تصدير حقيقي يدعم العربية واتجاه RTL" else "Real Arabic RTL document exports",
                    onClick = onOpenExport,
                    testTag = "detail_open_export"
                )
            }
            item {
                ActionTile(
                    icon = Icons.Default.CloudUpload,
                    title = if (isSyncing) {
                        if (isArabic) "جارٍ المزامنة مع الأرشيف السحابي..." else "Syncing to Cloud Archive..."
                    } else {
                        if (isArabic) "مزامنة للأرشيف السحابي" else "Sync to Cloud Archive"
                    },
                    subtitle = if (isArabic) {
                        "حفظ البيانات والنصوص فقط في حسابك — الصوت يبقى محلياً"
                    } else {
                        "Backs up metadata & transcripts only — audio stays local"
                    },
                    onClick = { if (!isSyncing) onSyncToCloud() },
                    testTag = "detail_sync_to_cloud"
                )
            }
            if (syncMessage != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = syncMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onDismissSyncMessage) {
                                Text(if (isArabic) "إغلاق" else "Dismiss")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog && lecture != null) {
        var newTitle by remember { mutableStateOf(lecture.title) }
        var newCourse by remember { mutableStateOf(lecture.courseName) }
        var newLecturer by remember { mutableStateOf(lecture.lecturerName.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(if (isArabic) "تعديل بيانات المحاضرة" else "Edit Lecture Info") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text(if (isArabic) "العنوان" else "Title") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newCourse,
                        onValueChange = { newCourse = it },
                        label = { Text(if (isArabic) "المادة" else "Course") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newLecturer,
                        onValueChange = { newLecturer = it },
                        label = { Text(if (isArabic) "الدكتور (اختياري)" else "Lecturer (optional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRename(newTitle, newCourse, newLecturer.takeIf { it.isNotBlank() })
                    showEditDialog = false
                }) {
                    Text(if (isArabic) "حفظ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }

    if (showDeleteDialog && lecture != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(if (isArabic) "حذف المحاضرة نهائياً؟" else "Delete lecture permanently?") },
            text = {
                Text(
                    if (isArabic) "سيتم حذف التسجيل الصوتي الأصلي وكافة بيانات التفريغ لـ «${lecture.title}»."
                    else "The original audio file and all transcript data for '${lecture.title}' will be deleted."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalRed)
                ) {
                    Text(if (isArabic) "تأكيد الحذف" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun ActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(10.dp).size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AudioPlayerScreen(
    details: LectureWithDetails?,
    playbackState: PlaybackUiState,
    isArabic: Boolean,
    onLoadAudio: (String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onBack: () -> Unit
) {
    val lecture = details?.lecture
    LaunchedEffect(lecture?.audioFilePath) {
        lecture?.audioFilePath?.let { onLoadAudio(it) }
    }

    val totalMs = playbackState.durationMs.takeIf { it > 0L } ?: lecture?.durationMs ?: 0L
    val currentMs = playbackState.positionMs.coerceIn(0L, totalMs.coerceAtLeast(1L))
    val activeSegment = details?.segments?.firstOrNull { currentMs in it.startMs..it.endMs }
    val speakers = details?.speakers?.associateBy { it.speakerKey }.orEmpty()

    Scaffold(
        topBar = {
            LectureTopBar(
                title = if (isArabic) "مشغل الصوت" else "Audio Player",
                subtitle = lecture?.title,
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = lecture?.title.orEmpty(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (lecture != null) {
                            "${Formatters.formatFileSize(lecture.audioFileSizeBytes)} • M4A/AAC"
                        } else "",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Slider(
                        value = if (totalMs > 0L) currentMs.toFloat() / totalMs.toFloat() else 0f,
                        onValueChange = { ratio -> onSeekTo((ratio * totalMs).toLong()) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            Formatters.formatDuration(currentMs),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily)
                        )
                        Text(
                            Formatters.formatDuration(totalMs),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onSeekBy(-10_000L) }) {
                            Icon(Icons.Default.Replay10, contentDescription = "-10s", modifier = Modifier.size(32.dp))
                        }
                        Button(
                            onClick = onTogglePlayPause,
                            shape = CircleShape,
                            modifier = Modifier.size(72.dp).testTag("player_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        IconButton(onClick = { onSeekBy(10_000L) }) {
                            Icon(Icons.Default.Forward10, contentDescription = "+10s", modifier = Modifier.size(32.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                            FilterChip(
                                selected = playbackState.playbackSpeed == speed,
                                onClick = { onSetSpeed(speed) },
                                label = { Text("${speed}x", fontFamily = MonoFamily) }
                            )
                        }
                    }
                }
            }

            if (!playbackState.errorMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = playbackState.errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (activeSegment != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${speakers[activeSegment.speakerKey]?.displayName ?: activeSegment.speakerKey} • ${Formatters.formatDuration(activeSegment.startMs)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = activeSegment.effectiveText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}
