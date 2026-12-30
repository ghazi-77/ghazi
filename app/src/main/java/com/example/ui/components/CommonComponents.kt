package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.SegmentCategory
import com.example.domain.model.TranscriptionStatus
import com.example.ui.theme.EditorialAmber
import com.example.ui.theme.EditorialAmberContainer
import com.example.ui.theme.EditorialAmberOnContainer
import com.example.ui.theme.MonoFamily
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalGreenContainer
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SignalRedContainer
import com.example.ui.theme.StudioTeal
import com.example.ui.theme.StudioTealContainer
import com.example.ui.theme.StudioTealOnContainer
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LectureTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("topbar_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}

@Composable
fun StatusBadge(
    status: TranscriptionStatus,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val (label, bg, fg, icon) = when (status) {
        TranscriptionStatus.NOT_STARTED -> Quad(
            if (isArabic) "محلي فقط" else "Local Only",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Default.Lock
        )
        TranscriptionStatus.PREPARING, TranscriptionStatus.AWAITING_CONSENT -> Quad(
            if (isArabic) "بانتظار الموافقة" else "Awaiting Consent",
            EditorialAmberContainer,
            EditorialAmberOnContainer,
            Icons.Default.Schedule
        )
        TranscriptionStatus.IN_PROGRESS -> Quad(
            if (isArabic) "جارٍ التفريغ" else "Transcribing",
            StudioTealContainer,
            StudioTealOnContainer,
            Icons.Default.Sync
        )
        TranscriptionStatus.PAUSED -> Quad(
            if (isArabic) "متوقف مؤقتاً" else "Paused",
            EditorialAmberContainer,
            EditorialAmberOnContainer,
            Icons.Default.PauseCircleOutline
        )
        TranscriptionStatus.COMPLETED -> Quad(
            if (isArabic) "مكتمل" else "Completed",
            SignalGreenContainer,
            SignalGreen,
            Icons.Default.CheckCircle
        )
        TranscriptionStatus.FAILED -> Quad(
            if (isArabic) "فشل التفريغ" else "Failed",
            SignalRedContainer,
            SignalRed,
            Icons.Default.ErrorOutline
        )
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
        }
    }
}

@Composable
fun CategoryBadge(
    category: SegmentCategory,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val (label, bg, fg) = when (category) {
        SegmentCategory.LECTURER_EXPLANATION -> Triple(
            if (isArabic) "شرح الدكتور" else "Lecturer",
            StudioTealContainer,
            StudioTealOnContainer
        )
        SegmentCategory.STUDENT_QUESTION -> Triple(
            if (isArabic) "سؤال الطالب" else "Student Q",
            Color(0xFFDBEAFE),
            Color(0xFF1E40AF)
        )
        SegmentCategory.LECTURER_ANSWER -> Triple(
            if (isArabic) "إجابة الدكتور" else "Answer",
            Color(0xFFDCFCE7),
            Color(0xFF166534)
        )
        SegmentCategory.ACADEMIC_DISCUSSION -> Triple(
            if (isArabic) "نقاش أكاديمي" else "Discussion",
            Color(0xFFEDE9FE),
            Color(0xFF5B21B6)
        )
        SegmentCategory.SIDE_CHAT -> Triple(
            if (isArabic) "حديث جانبي" else "Side Chat",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        SegmentCategory.UNCERTAIN -> Triple(
            if (isArabic) "غير مؤكد" else "Uncertain",
            EditorialAmberContainer,
            EditorialAmberOnContainer
        )
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
    }
}

@Composable
fun LiveWaveformVisualizer(
    amplitudes: List<Float>,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    barColor: Color = StudioTeal
) {
    val targetAlpha by animateFloatAsState(if (isActive) 1f else 0.35f, label = "wave_alpha")
    Canvas(modifier = modifier) {
        val count = amplitudes.size.coerceAtLeast(1)
        val totalSpacing = size.width * 0.42f
        val barWidth = ((size.width - totalSpacing) / count).coerceAtLeast(3f)
        val gap = if (count > 1) totalSpacing / (count - 1) else 0f
        val centerY = size.height / 2f

        amplitudes.forEachIndexed { idx, amp ->
            val clamped = amp.coerceIn(0.08f, 1f)
            val barH = size.height * clamped * 0.9f
            val x = idx * (barWidth + gap)
            drawRoundRect(
                color = barColor.copy(alpha = targetAlpha * (0.45f + 0.55f * clamped)),
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun UploadConsentDialog(
    lectureTitle: String,
    fileSizeBytes: Long,
    chunkCount: Int,
    providerLabel: String,
    isArabic: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = if (isArabic) "موافقة صريحة قبل رفع التسجيل" else "Explicit Upload Consent",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isArabic) {
                        "لا يرفع LectureMind AI أي صوت تلقائياً. بالموافقة سيتم إرسال الملف التالي عبر اتصال HTTPS مشفّر فقط لأغراض التفريغ الصوتي:"
                    } else {
                        "LectureMind AI never uploads audio automatically. By confirming, the following audio file will be sent over encrypted HTTPS strictly for transcription:"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(lectureTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (isArabic) {
                                "الحجم: ${Formatters.formatFileSize(fileSizeBytes)}  •  المقاطع: ${chunkCount.coerceAtLeast(1)}"
                            } else {
                                "Size: ${Formatters.formatFileSize(fileSizeBytes)}  •  Chunks: ${chunkCount.coerceAtLeast(1)}"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily)
                        )
                        Text(
                            text = if (isArabic) "الجهة المستقبلة: $providerLabel" else "Recipient: $providerLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Text(
                    text = if (isArabic) {
                        "• سيبقى تسجيلك الأصلي محفوظاً على جهازك ولن يُحذف بعد التفريغ."
                    } else {
                        "• Your original recording stays safely on your device and will not be deleted."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_upload_consent_button"),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(if (isArabic) "أوافق على الرفع" else "I Agree & Upload")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("decline_upload_consent_button")
            ) {
                Text(if (isArabic) "رفض وإلغاء" else "Decline")
            }
        }
    )
}

@Composable
fun MonoMetricText(text: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily),
        color = color
    )
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
