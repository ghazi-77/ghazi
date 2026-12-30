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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.LectureWithDetails
import com.example.domain.model.ExportFormat
import com.example.domain.model.ExportMode
import com.example.domain.model.ExportOptions
import com.example.export.ExportFormatter
import com.example.ui.components.LectureTopBar
import com.example.ui.theme.MonoFamily
import com.example.ui.theme.SignalGreen
import com.example.ui.viewmodel.ExportUiState
import com.example.util.Formatters
import java.io.File

@Composable
fun ExportScreen(
    details: LectureWithDetails?,
    exportState: ExportUiState,
    isArabic: Boolean,
    onExport: (ExportOptions) -> Unit,
    onShareFile: (File, ExportOptions) -> Unit,
    onBack: () -> Unit
) {
    val lecture = details?.lecture
    var format by remember { mutableStateOf(ExportFormat.DOCX) }
    var mode by remember { mutableStateOf(ExportMode.ACADEMIC_QA) }
    var includeSpeakers by remember { mutableStateOf(true) }
    var includeTimestamps by remember { mutableStateOf(true) }

    Scaffold(
        topBar = {
            LectureTopBar(
                title = if (isArabic) "تصدير الملفات" else "Export Lecture",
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isArabic) "صيغة الملف (مع دعم RTL العربي)" else "File Format (Arabic RTL Supported)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExportFormat.entries.forEach { f ->
                                FilterChip(
                                    selected = format == f,
                                    onClick = { format = f },
                                    label = { Text(f.name, fontFamily = MonoFamily) },
                                    modifier = Modifier.testTag("export_format_${f.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isArabic) "محتوى التصدير" else "Export Content Mode",
                            style = MaterialTheme.typography.titleMedium
                        )
                        ExportMode.entries.forEach { m ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = mode == m,
                                    onClick = { mode = m }
                                )
                                Text(
                                    text = ExportFormatter.modeLabel(m, isArabic),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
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
                            Text(if (isArabic) "تمييز أسماء المتحدثين" else "Highlight Speaker Names")
                            Switch(checked = includeSpeakers, onCheckedChange = { includeSpeakers = it })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (isArabic) "إدراج الطوابع الزمنية" else "Include Timestamps")
                            Switch(checked = includeTimestamps, onCheckedChange = { includeTimestamps = it })
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        onExport(
                            ExportOptions(
                                format = format,
                                mode = mode,
                                includeSpeakerNames = includeSpeakers,
                                includeTimestamps = includeTimestamps
                            )
                        )
                    },
                    enabled = exportState !is ExportUiState.Exporting,
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("export_generate_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (exportState is ExportUiState.Exporting) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(Icons.Default.FileDownload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isArabic) "توليد ملف ${format.name}" else "Generate ${format.name} File")
                    }
                }
            }

            when (exportState) {
                is ExportUiState.Success -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SignalGreen)
                                    Text(
                                        text = if (isArabic) "تم إنشاء الملف بنجاح" else "File Generated Successfully",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                Text(
                                    text = "${exportState.file.name} (${Formatters.formatFileSize(exportState.file.length())})",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily)
                                )
                                Button(
                                    onClick = { onShareFile(exportState.file, exportState.options) },
                                    modifier = Modifier.fillMaxWidth().testTag("export_share_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (isArabic) "مشاركة / حفظ الملف" else "Share / Save File")
                                }
                            }
                        }
                    }
                }
                is ExportUiState.Error -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = exportState.message,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
                else -> {}
            }
        }
    }
}
