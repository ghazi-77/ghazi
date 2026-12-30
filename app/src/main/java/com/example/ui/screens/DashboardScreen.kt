package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.LiveRecordingStatus
import com.example.data.local.LectureEntity
import com.example.domain.model.LectureDashboardStats
import com.example.domain.model.RecordingState
import com.example.domain.model.TranscriptionStatus
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AcademicNavy
import com.example.ui.theme.AcademicNavyLight
import com.example.ui.theme.MonoFamily
import com.example.ui.theme.StudioTealBright
import com.example.util.Formatters

@Composable
fun DashboardScreen(
    stats: LectureDashboardStats,
    lectures: List<LectureEntity>,
    recordingStatus: LiveRecordingStatus,
    bannerMessage: String?,
    isArabic: Boolean,
    onDismissBanner: () -> Unit,
    onOpenRecord: () -> Unit,
    onOpenLectures: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLectureDetail: (String) -> Unit,
    onOpenTranscription: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val recentLectures = lectures.take(4)
    val untranscribed = lectures.filter {
        it.parsedTranscriptionStatus in setOf(
            TranscriptionStatus.NOT_STARTED,
            TranscriptionStatus.AWAITING_CONSENT,
            TranscriptionStatus.FAILED
        )
    }.take(3)
    val activeOrPaused = lectures.filter {
        it.parsedTranscriptionStatus in setOf(
            TranscriptionStatus.PREPARING,
            TranscriptionStatus.IN_PROGRESS,
            TranscriptionStatus.PAUSED
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "LectureMind AI",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isArabic) "التسجيل محلي 100% — الرفع بموافقتك فقط" else "100% local recording — consent required",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("dashboard_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = if (isArabic) "الإعدادات" else "Settings"
                    )
                }
            }
        }

        // Recovery or Notice Banner
        if (!bannerMessage.isNullOrBlank()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bannerMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissBanner) {
                            Text(if (isArabic) "حسناً" else "OK")
                        }
                    }
                }
            }
        }

        // Primary Record Hero CTA Card
        item {
            val isLive = recordingStatus.state == RecordingState.RECORDING ||
                recordingStatus.state == RecordingState.PAUSED
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(listOf(AcademicNavy, AcademicNavyLight))
                    )
                    .clickable(onClick = onOpenRecord)
                    .padding(20.dp)
                    .testTag("dashboard_record_cta_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isLive) {
                                if (isArabic) "تسجيل جارٍ الآن" else "Recording in progress"
                            } else {
                                if (isArabic) "ابدأ تسجيل محاضرة جديدة" else "Record a New Lecture"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isLive) {
                                "${recordingStatus.title} • ${Formatters.formatDuration(recordingStatus.elapsedMs)}"
                            } else {
                                if (isArabic) {
                                    "M4A/AAC • يعمل مع إطفاء الشاشة • يحفظ محلياً"
                                } else {
                                    "M4A/AAC • Works with screen off • Saved locally"
                                }
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = if (isLive) MonoFamily else MaterialTheme.typography.bodySmall.fontFamily
                            ),
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = onOpenRecord,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioTealBright,
                                contentColor = AcademicNavy
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("dashboard_record_button")
                        ) {
                            Icon(
                                imageVector = if (isLive) Icons.Default.GraphicEq else Icons.Default.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                text = if (isLive) {
                                    if (isArabic) "العودة للتسجيل" else "Open Recorder"
                                } else {
                                    if (isArabic) "تسجيل محاضرة" else "Start Recording"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                    Surface(
                        color = StudioTealBright.copy(alpha = 0.16f),
                        shape = CircleShape,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isLive) Icons.Default.GraphicEq else Icons.Default.Mic,
                                contentDescription = null,
                                tint = StudioTealBright,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
            }
        }

        // Stats Bento Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        title = if (isArabic) "المحاضرات" else "Lectures",
                        value = stats.totalLectures.toString(),
                        icon = Icons.Default.LibraryBooks,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        title = if (isArabic) "إجمالي الساعات" else "Total Hours",
                        value = Formatters.formatTotalHours(stats.totalDurationMs, isArabic),
                        icon = Icons.Default.Schedule,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        title = if (isArabic) "غير مفرّغة" else "Untranscribed",
                        value = stats.untranscribedCount.toString(),
                        icon = Icons.Default.CloudOff,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        title = if (isArabic) "جارية / متوقفة" else "Active / Paused",
                        value = stats.activeOrPausedJobsCount.toString(),
                        icon = Icons.Default.Sync,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Active or Paused Transcription Jobs
        if (activeOrPaused.isNotEmpty()) {
            item {
                SectionHeader(
                    title = if (isArabic) "عمليات التفريغ الجارية أو المتوقفة" else "Active or Paused Transcriptions"
                )
            }
            items(activeOrPaused, key = { "active_${it.id}" }) { lecture ->
                LectureCompactCard(
                    lecture = lecture,
                    isArabic = isArabic,
                    onClick = { onOpenTranscription(lecture.id) }
                )
            }
        }

        // Untranscribed Recordings
        if (untranscribed.isNotEmpty()) {
            item {
                SectionHeader(
                    title = if (isArabic) "تسجيلات غير مفرّغة" else "Untranscribed Recordings"
                )
            }
            items(untranscribed, key = { "untrans_${it.id}" }) { lecture ->
                LectureCompactCard(
                    lecture = lecture,
                    isArabic = isArabic,
                    onClick = { onOpenTranscription(lecture.id) }
                )
            }
        }

        // Recent Lectures
        item {
            SectionHeader(
                title = if (isArabic) "المحاضرات الأخيرة" else "Recent Lectures",
                actionLabel = if (isArabic) "عرض الكل" else "See all",
                onAction = onOpenLectures
            )
        }

        if (recentLectures.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (isArabic) "لا توجد محاضرات مسجّلة بعد" else "No lectures recorded yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (isArabic) {
                                "اضغط على «تسجيل محاضرة» لحفظ أول محاضرة على جهازك بأمان."
                            } else {
                                "Tap 'Start Recording' to securely save your first lecture on device."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(recentLectures, key = { it.id }) { lecture ->
                LectureCompactCard(
                    lecture = lecture,
                    isArabic = isArabic,
                    onClick = { onOpenLectureDetail(lecture.id) }
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun StatTile(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFamily),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun LectureCompactCard(
    lecture: LectureEntity,
    isArabic: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("lecture_card_${lecture.id}")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = lecture.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(lecture.courseName)
                            if (!lecture.lecturerName.isNullOrBlank()) {
                                append(" • ")
                                append(lecture.lecturerName)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.size(8.dp))
                StatusBadge(status = lecture.parsedTranscriptionStatus, isArabic = isArabic)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = Formatters.formatDuration(lecture.durationMs),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${Formatters.formatFileSize(lecture.audioFileSizeBytes)} • ${Formatters.formatDate(lecture.createdAtEpochMs, isArabic)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
