package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.LectureEntity
import com.example.domain.model.TranscriptionStatus
import com.example.ui.components.LectureTopBar

private enum class LectureFilter {
    ALL, LOCAL_ONLY, IN_PROGRESS, COMPLETED, FAILED
}

@Composable
fun LecturesListScreen(
    lectures: List<LectureEntity>,
    searchQuery: String,
    isArabic: Boolean,
    onSearchChange: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenRecord: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(LectureFilter.ALL) }
    val filtered = remember(lectures, selectedFilter) {
        when (selectedFilter) {
            LectureFilter.ALL -> lectures
            LectureFilter.LOCAL_ONLY -> lectures.filter {
                it.parsedTranscriptionStatus == TranscriptionStatus.NOT_STARTED ||
                    it.parsedTranscriptionStatus == TranscriptionStatus.AWAITING_CONSENT
            }
            LectureFilter.IN_PROGRESS -> lectures.filter {
                it.parsedTranscriptionStatus == TranscriptionStatus.IN_PROGRESS ||
                    it.parsedTranscriptionStatus == TranscriptionStatus.PAUSED ||
                    it.parsedTranscriptionStatus == TranscriptionStatus.PREPARING
            }
            LectureFilter.COMPLETED -> lectures.filter {
                it.parsedTranscriptionStatus == TranscriptionStatus.COMPLETED
            }
            LectureFilter.FAILED -> lectures.filter {
                it.parsedTranscriptionStatus == TranscriptionStatus.FAILED
            }
        }
    }

    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_empty_lectures) else null

    Scaffold(
        modifier = modifier,
        topBar = {
            LectureTopBar(
                title = if (isArabic) "المحاضرات" else "Lectures",
                subtitle = if (isArabic) "${lectures.size} محاضرة محفوظة محلياً" else "${lectures.size} stored locally"
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenRecord,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("lectures_fab_record")
            ) {
                Icon(Icons.Default.Add, contentDescription = if (isArabic) "تسجيل جديد" else "New recording")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(if (isArabic) "ابحث في العنوان أو المادة أو النص..." else "Search title, course, or transcript...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("lectures_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LectureFilter.entries.forEach { filter ->
                    val label = when (filter) {
                        LectureFilter.ALL -> if (isArabic) "الكل" else "All"
                        LectureFilter.LOCAL_ONLY -> if (isArabic) "محلي فقط" else "Local"
                        LectureFilter.IN_PROGRESS -> if (isArabic) "جارٍ/متوقف" else "Active"
                        LectureFilter.COMPLETED -> if (isArabic) "مكتمل" else "Done"
                        LectureFilter.FAILED -> if (isArabic) "فشل" else "Failed"
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(label) }
                    )
                }
            }

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    AsyncImage(
                        model = R.drawable.img_empty_lectures,
                        contentDescription = "No lectures",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(20.dp))
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = if (isArabic) "لا توجد نتائج مطابقة" else "No matching lectures",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onOpenRecord) {
                        Text(if (isArabic) "تسجيل محاضرة جديدة" else "Record a Lecture")
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { lecture ->
                        LectureCompactCard(
                            lecture = lecture,
                            isArabic = isArabic,
                            onClick = { onOpenDetail(lecture.id) }
                        )
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }
}
