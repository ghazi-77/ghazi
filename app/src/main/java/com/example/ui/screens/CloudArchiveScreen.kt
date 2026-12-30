package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.cloud.CloudLecture
import com.example.domain.model.TranscriptionStatus
import com.example.ui.components.LectureTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFamily
import com.example.ui.theme.SignalRed
import com.example.ui.viewmodel.CloudUiState
import com.example.util.Formatters

@Composable
fun CloudArchiveScreen(
    userEmail: String?,
    cloudState: CloudUiState,
    isSyncing: Boolean,
    syncMessage: String?,
    isArabic: Boolean,
    onDismissMessage: () -> Unit,
    onSyncAll: () -> Unit,
    onDeleteCloudLecture: (String) -> Unit,
    onBack: () -> Unit
) {
    var pendingDelete by remember { mutableStateOf<CloudLecture?>(null) }

    Scaffold(
        topBar = {
            LectureTopBar(
                title = if (isArabic) "الأرشيف السحابي" else "Cloud Archive",
                subtitle = userEmail,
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
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (isArabic) {
                                "يتم حفظ بيانات المحاضرات والنصوص فقط في أرشيفك الخاص على Firestore. ملفات الصوت (.m4a) تبقى محلية بالكامل على هاتفك."
                            } else {
                                "Only lecture metadata and transcripts are stored in your private Firestore archive. Audio files (.m4a) remain strictly local on your device."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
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
                            TextButton(onClick = onDismissMessage) {
                                Text(if (isArabic) "إغلاق" else "Dismiss")
                            }
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = onSyncAll,
                    enabled = !isSyncing,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cloud_sync_all_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isArabic) "مزامنة جميع المحاضرات المحلية" else "Sync All Local Lectures"
                    )
                }
            }

            when (cloudState) {
                is CloudUiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is CloudUiState.Error -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = cloudState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is CloudUiState.Success -> {
                    if (cloudState.lectures.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.CloudDone,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        text = if (isArabic) "الأرشيف السحابي فارغ" else "Cloud Archive is empty",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (isArabic) {
                                            "اضغط على زر المزامنة أعلاه لنسخ بيانات ونصوص محاضراتك."
                                        } else {
                                            "Tap Sync above to back up your lecture metadata and transcripts."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(cloudState.lectures, key = { it.id }) { item ->
                            CloudLectureCard(
                                lecture = item,
                                isArabic = isArabic,
                                onRequestDelete = { pendingDelete = item }
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = {
                Text(if (isArabic) "حذف من الأرشيف السحابي؟" else "Delete from Cloud Archive?")
            },
            text = {
                Text(
                    if (isArabic) "سيتم حذف «${target.title}» من السحابة فقط. التسجيل المحلي سيبقى محفوظاً."
                    else "Only the cloud copy of '${target.title}' will be deleted. Your local recording stays safe."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCloudLecture(target.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalRed)
                ) {
                    Text(if (isArabic) "حذف السحابة" else "Delete Cloud Copy")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun CloudLectureCard(
    lecture: CloudLecture,
    isArabic: Boolean,
    onRequestDelete: () -> Unit
) {
    val parsedStatus = runCatching {
        TranscriptionStatus.valueOf(lecture.transcriptionStatus)
    }.getOrDefault(TranscriptionStatus.NOT_STARTED)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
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
                StatusBadge(status = parsedStatus, isArabic = isArabic)
                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.testTag("cloud_delete_${lecture.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = if (isArabic) "حذف من السحابة" else "Delete from cloud",
                        tint = SignalRed
                    )
                }
            }

            Text(
                text = lecture.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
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
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = Formatters.formatDuration(lecture.durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (isArabic) "المقاطع: ${lecture.segmentCount}" else "Segments: ${lecture.segmentCount}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val snippet = lecture.refinedTranscript?.takeIf { it.isNotBlank() }
                ?: lecture.rawTranscript?.takeIf { it.isNotBlank() }
            if (snippet != null) {
                Text(
                    text = snippet,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
