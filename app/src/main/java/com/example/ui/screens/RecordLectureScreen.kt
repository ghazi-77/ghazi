package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.audio.LiveRecordingStatus
import com.example.domain.model.RecordingState
import com.example.ui.components.LectureTopBar
import com.example.ui.components.LiveWaveformVisualizer
import com.example.ui.theme.MonoFamily
import com.example.ui.theme.SignalRed
import com.example.util.Formatters

@Composable
fun RecordLectureScreen(
    status: LiveRecordingStatus,
    isArabic: Boolean,
    onStart: (title: String, course: String, lecturer: String?) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStopAndSave: () -> Unit,
    onDiscard: () -> Unit,
    onSavedLecture: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var course by remember { mutableStateOf("") }
    var lecturer by remember { mutableStateOf("") }
    var permissionDeniedMessage by remember { mutableStateOf<String?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val waveHistory = remember { mutableStateListOf<Float>().apply { repeat(32) { add(0.1f) } } }

    LaunchedEffect(status.amplitude, status.state, status.elapsedMs) {
        if (status.state == RecordingState.RECORDING) {
            if (waveHistory.size >= 32) waveHistory.removeAt(0)
            waveHistory.add((status.amplitude * 1.8f).coerceIn(0.08f, 1f))
        }
    }

    LaunchedEffect(status.lastSavedLectureId) {
        val savedId = status.lastSavedLectureId
        if (!savedId.isNullOrBlank()) {
            onSavedLecture(savedId)
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val micGranted = result[Manifest.permission.RECORD_AUDIO] == true
        if (micGranted) {
            permissionDeniedMessage = null
            onStart(title, course, lecturer.takeIf { it.isNotBlank() })
        } else {
            permissionDeniedMessage = if (isArabic) {
                "إذن الميكروفون مطلوب لتسجيل المحاضرة وحفظها محلياً على جهازك."
            } else {
                "Microphone permission is required to record lectures locally."
            }
        }
    }

    fun requestAndStart() {
        val hasMic = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            onStart(title, course, lecturer.takeIf { it.isNotBlank() })
        } else {
            val perms = buildList {
                add(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
            permissionsLauncher.launch(perms)
        }
    }

    val isActive = status.state == RecordingState.RECORDING || status.state == RecordingState.PAUSED

    Scaffold(
        topBar = {
            LectureTopBar(
                title = if (isArabic) "تسجيل المحاضرة" else "Record Lecture",
                subtitle = if (isArabic) "صيغة M4A/AAC • تسجيل محلي" else "M4A/AAC • Local recording",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Privacy Pill
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isArabic) "يُحفظ على الهاتف فقط • لا يوجد رفع تلقائي" else "Stored on device only • No auto upload",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // Live Waveform & Timer Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = Formatters.formatDuration(status.elapsedMs),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = MonoFamily,
                            fontSize = 42.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (status.state == RecordingState.RECORDING) {
                            SignalRed
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.testTag("recording_timer_text")
                    )

                    Text(
                        text = when (status.state) {
                            RecordingState.RECORDING -> if (isArabic) "جارٍ التسجيل — يستمر عند إطفاء الشاشة" else "Recording — continues with screen off"
                            RecordingState.PAUSED -> if (isArabic) "التسجيل متوقف مؤقتاً" else "Recording paused"
                            RecordingState.INTERRUPTED -> if (isArabic) "توقف التسجيل مؤقتاً وتم حفظ البيانات" else "Interrupted — audio preserved"
                            RecordingState.IDLE -> if (isArabic) "جاهز للبدء" else "Ready to record"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    LiveWaveformVisualizer(
                        amplitudes = waveHistory,
                        isActive = status.state == RecordingState.RECORDING,
                        barColor = if (status.state == RecordingState.RECORDING) SignalRed else MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isArabic) "حجم الملف:" else "File size:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = Formatters.formatFileSize(status.fileSizeBytes),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Metadata inputs (before starting)
            if (!isActive) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text(if (isArabic) "عنوان المحاضرة" else "Lecture title") },
                            placeholder = { Text(if (isArabic) "مثال: مقدمة في هياكل البيانات" else "e.g., Intro to Data Structures") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("record_title_input")
                        )
                        OutlinedTextField(
                            value = course,
                            onValueChange = { course = it },
                            label = { Text(if (isArabic) "اسم المادة" else "Course name") },
                            placeholder = { Text(if (isArabic) "مثال: علوم الحاسوب" else "e.g., Computer Science") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("record_course_input")
                        )
                        OutlinedTextField(
                            value = lecturer,
                            onValueChange = { lecturer = it },
                            label = { Text(if (isArabic) "اسم الدكتور (اختياري)" else "Lecturer name (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("record_lecturer_input")
                        )
                    }
                }
            }

            // Errors
            val err = permissionDeniedMessage ?: status.errorMessage
            if (!err.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // Controls
            if (!isActive) {
                Button(
                    onClick = { requestAndStart() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("start_recording_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SignalRed)
                ) {
                    Icon(imageVector = Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isArabic) "بدء التسجيل" else "Start Recording",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = { showDiscardConfirm = true },
                        modifier = Modifier.size(56.dp).testTag("discard_recording_button"),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = if (isArabic) "تجاهل" else "Discard")
                    }

                    Button(
                        onClick = { if (status.state == RecordingState.PAUSED) onResume() else onPause() },
                        shape = CircleShape,
                        modifier = Modifier.size(80.dp).testTag("pause_resume_recording_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(
                            imageVector = if (status.state == RecordingState.PAUSED) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (status.state == RecordingState.PAUSED) "Resume" else "Pause",
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    FilledTonalIconButton(
                        onClick = onStopAndSave,
                        modifier = Modifier.size(56.dp).testTag("stop_save_recording_button"),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = SignalRed,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = if (isArabic) "حفظ وإنهاء" else "Stop & Save")
                    }
                }

                OutlinedButton(
                    onClick = onStopAndSave,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(if (isArabic) "حفظ التسجيل وإنهاء" else "Save Recording & Finish")
                }
            }
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text(if (isArabic) "تجاهل التسجيل الحالي؟" else "Discard current recording?") },
            text = {
                Text(
                    if (isArabic) "سيتم حذف الملف الصوتي غير المكتمل نهائياً."
                    else "The incomplete audio file will be permanently deleted."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardConfirm = false
                        onDiscard()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalRed)
                ) {
                    Text(if (isArabic) "حذف" else "Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }
}
