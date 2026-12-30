package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppLanguage
import com.example.domain.model.ProviderType
import com.example.domain.model.StorageSummary
import com.example.domain.model.UserPreferences
import com.example.ui.components.LectureTopBar
import com.example.ui.theme.MonoFamily
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalRed
import com.example.util.Formatters

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    userEmail: String? = null,
    userDisplayName: String? = null,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetChunkMaxMb: (Int) -> Unit,
    onSetDialectHint: (String) -> Unit,
    onOpenStorage: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenCloudArchive: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onBack: () -> Unit
) {
    val isArabic = prefs.language.isRtl
    var dialectDraft by remember(prefs.dialectHint) { mutableStateOf(prefs.dialectHint) }

    Scaffold(
        topBar = {
            LectureTopBar(
                title = if (isArabic) "الإعدادات" else "Settings",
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
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = userDisplayName?.takeIf { it.isNotBlank() }
                                        ?: (if (isArabic) "حساب Google" else "Google Account"),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                if (!userEmail.isNullOrBlank()) {
                                    Text(
                                        text = userEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("settings_sign_out_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = if (isArabic) "تسجيل الخروج" else "Sign out",
                                    tint = SignalRed
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isArabic) "خروج" else "Sign out",
                                    color = SignalRed
                                )
                            }
                        }
                    }
                }
            }

            item {
                SettingsNavCard(
                    icon = Icons.Default.CloudQueue,
                    title = if (isArabic) "الأرشيف السحابي (Firestore)" else "Cloud Archive (Firestore)",
                    subtitle = if (isArabic) "عرض ومزامنة بيانات ونصوص المحاضرات فقط" else "View & sync lecture metadata and transcripts only",
                    onClick = onOpenCloudArchive,
                    testTag = "settings_open_cloud_archive"
                )
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(if (isArabic) "اللغة والاتجاه" else "Language & Direction", style = MaterialTheme.typography.titleMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = prefs.language == AppLanguage.ARABIC,
                                onClick = { onSetLanguage(AppLanguage.ARABIC) },
                                label = { Text("العربية (RTL)") },
                                modifier = Modifier.testTag("settings_lang_ar")
                            )
                            FilterChip(
                                selected = prefs.language == AppLanguage.ENGLISH,
                                onClick = { onSetLanguage(AppLanguage.ENGLISH) },
                                label = { Text("English (LTR)") },
                                modifier = Modifier.testTag("settings_lang_en")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (isArabic) "الوضع الداكن" else "Dark Theme")
                            Switch(checked = prefs.darkTheme, onCheckedChange = onSetDarkTheme)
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
                        Text(
                            text = if (isArabic) "الحد الأقصى لحجم المقطع الصوتي: ${prefs.chunkMaxMb} MB" else "Max Audio Chunk Size: ${prefs.chunkMaxMb} MB",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Slider(
                            value = prefs.chunkMaxMb.toFloat(),
                            onValueChange = { onSetChunkMaxMb(it.toInt()) },
                            valueRange = 4f..16f,
                            steps = 11
                        )
                        OutlinedTextField(
                            value = dialectDraft,
                            onValueChange = { dialectDraft = it },
                            label = { Text(if (isArabic) "تلميح اللهجة والمصطلحات" else "Dialect & terminology hint") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = { onSetDialectHint(dialectDraft) },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text(if (isArabic) "حفظ التلميح" else "Save Hint")
                        }
                    }
                }
            }

            item {
                SettingsNavCard(
                    icon = Icons.Default.Storage,
                    title = if (isArabic) "إدارة التخزين" else "Storage Management",
                    subtitle = if (isArabic) "مساحة التسجيلات، المقاطع المؤقتة، والملفات المصدرة" else "Recordings, chunk cache & exports",
                    onClick = onOpenStorage,
                    testTag = "settings_open_storage"
                )
            }
            item {
                SettingsNavCard(
                    icon = Icons.Default.CloudDone,
                    title = if (isArabic) "إدارة خدمات التفريغ والاتصال" else "Transcription Providers & Connectivity",
                    subtitle = if (isArabic) "Firebase AI Logic أو خادم HTTPS مخصص" else "Firebase AI Logic or custom HTTPS server",
                    onClick = onOpenProviders,
                    testTag = "settings_open_providers"
                )
            }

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
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            text = if (isArabic) {
                                "الخصوصية: لا توجد مفاتيح API داخل APK، لا تتبّع إعلاني، والتسجيلات محفوظة محلياً ولا تُرفع إلا بموافقتك الصريحة."
                            } else {
                                "Privacy: No API keys embedded in APK, no ad tracking, and recordings stay local unless you explicitly consent to upload."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsNavCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun StorageScreen(
    summary: StorageSummary,
    isArabic: Boolean,
    onRefresh: () -> Unit,
    onClearChunks: () -> Unit,
    onClearExports: () -> Unit,
    onDeleteAll: () -> Unit,
    onBack: () -> Unit
) {
    var confirmDeleteAll by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { onRefresh() }

    Scaffold(
        topBar = {
            LectureTopBar(
                title = if (isArabic) "إدارة التخزين" else "Storage Management",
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
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isArabic) "إجمالي استخدام التطبيق" else "Total App Storage",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = Formatters.formatFileSize(summary.totalAppBytes),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isArabic) {
                                "المساحة المتاحة على الجهاز: ${Formatters.formatFileSize(summary.availableDeviceBytes)}"
                            } else {
                                "Available on device: ${Formatters.formatFileSize(summary.availableDeviceBytes)}"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val totalDenom = (summary.totalAppBytes + summary.availableDeviceBytes).coerceAtLeast(1L)
                        LinearProgressIndicator(
                            progress = { (summary.totalAppBytes.toFloat() / totalDenom).coerceIn(0.01f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp)
                        )
                    }
                }
            }

            item {
                StorageRowCard(
                    title = if (isArabic) "التسجيلات الأصلية (${summary.recordingFileCount})" else "Original Recordings (${summary.recordingFileCount})",
                    sizeText = Formatters.formatFileSize(summary.recordingsBytes),
                    note = if (isArabic) "لا تُحذف تلقائياً بعد التفريغ" else "Never auto-deleted after transcription"
                )
            }
            item {
                StorageRowCard(
                    title = if (isArabic) "المقاطع المؤقتة (${summary.chunkFileCount})" else "Chunk Cache (${summary.chunkFileCount})",
                    sizeText = Formatters.formatFileSize(summary.chunksBytes),
                    actionLabel = if (isArabic) "تنظيف المقاطع" else "Clear Chunks",
                    onAction = onClearChunks
                )
            }
            item {
                StorageRowCard(
                    title = if (isArabic) "الملفات المصدّرة (${summary.exportFileCount})" else "Exported Files (${summary.exportFileCount})",
                    sizeText = Formatters.formatFileSize(summary.exportsBytes),
                    actionLabel = if (isArabic) "مسح المصدّرات" else "Clear Exports",
                    onAction = onClearExports
                )
            }

            item {
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = { confirmDeleteAll = true },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalRed),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("storage_delete_all_button")
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isArabic) "حذف جميع المحاضرات والبيانات" else "Delete All Lectures & Data")
                }
            }
        }
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text(if (isArabic) "تأكيد الحذف الكامل" else "Confirm Delete All") },
            text = {
                Text(
                    if (isArabic) "سيؤدي هذا إلى حذف كافة التسجيلات الصوتية والنصوص والبيانات المحلية نهائياً."
                    else "This permanently deletes all local recordings, transcripts, and exports."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteAll = false
                        onDeleteAll()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalRed)
                ) {
                    Text(if (isArabic) "حذف الكل" else "Delete All")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun StorageRowCard(
    title: String,
    sizeText: String,
    note: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(sizeText, style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFamily), color = MaterialTheme.colorScheme.primary)
                if (!note.isNullOrBlank()) {
                    Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

@Composable
fun ProvidersScreen(
    prefs: UserPreferences,
    isOnline: Boolean,
    onSetProviderType: (ProviderType) -> Unit,
    onSetCustomUrl: (String) -> Unit,
    onSetSessionToken: (String) -> Unit,
    onBack: () -> Unit
) {
    val isArabic = prefs.language.isRtl
    var urlDraft by remember(prefs.customEndpointUrl) { mutableStateOf(prefs.customEndpointUrl) }
    var tokenDraft by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            LectureTopBar(
                title = if (isArabic) "خدمات التفريغ والاتصال" else "Providers & Connectivity",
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
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isOnline) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isOnline) Icons.Default.Wifi else Icons.Default.WifiOff,
                            contentDescription = null,
                            tint = if (isOnline) SignalGreen else SignalRed
                        )
                        Text(
                            text = if (isOnline) {
                                if (isArabic) "متصل بالإنترنت — جاهز للتفريغ عند موافقتك" else "Online — ready for consent-gated transcription"
                            } else {
                                if (isArabic) "غير متصل — التسجيل والتشغيل يعملان محلياً" else "Offline — recording & playback work locally"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = prefs.providerType == ProviderType.FIREBASE_GEMINI,
                                onClick = { onSetProviderType(ProviderType.FIREBASE_GEMINI) }
                            )
                            Column {
                                Text("Firebase AI Logic (Gemini)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (isArabic) {
                                        "موثّق بـ App Check بدون أي مفاتيح API داخل التطبيق (gemini-4-hydrogen + fallback gemini-3.5-flash-lite)."
                                    } else {
                                        "Secured via App Check with no embedded API keys (gemini-4-hydrogen + gemini-3.5-flash-lite fallback)."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = prefs.providerType == ProviderType.CUSTOM_HTTPS,
                                onClick = { onSetProviderType(ProviderType.CUSTOM_HTTPS) }
                            )
                            Column {
                                Text(
                                    if (isArabic) "خادم HTTPS مخصص (STT)" else "Custom HTTPS STT Server",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (isArabic) {
                                        "للمؤسسات والجامعات التي تستضيف خادم تفريغ خاصاً عبر HTTPS."
                                    } else {
                                        "For universities/organizations hosting a private HTTPS STT endpoint."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (prefs.providerType == ProviderType.CUSTOM_HTTPS) {
                            OutlinedTextField(
                                value = urlDraft,
                                onValueChange = { urlDraft = it },
                                label = { Text("https://example.edu/transcribe") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = tokenDraft,
                                onValueChange = { tokenDraft = it },
                                label = {
                                    Text(
                                        if (isArabic) "رمز تفويض للجلسة فقط (لا يُحفظ على القرص)"
                                        else "Session-only Bearer token (never persisted)"
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onSetCustomUrl(urlDraft)
                                    onSetSessionToken(tokenDraft)
                                },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text(if (isArabic) "تطبيق الإعدادات" else "Apply Settings")
                            }
                        }
                    }
                }
            }
        }
    }
}
