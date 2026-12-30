package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudLecture(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val courseName: String = "",
    val lecturerName: String? = null,
    val durationMs: Long = 0L,
    val transcriptionStatus: String = "NOT_STARTED",
    val reviewStatus: String = "UNREVIEWED",
    val rawTranscript: String? = null,
    val refinedTranscript: String? = null,
    val segmentCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
