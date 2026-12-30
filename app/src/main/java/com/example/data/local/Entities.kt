package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.domain.model.ChunkStatus
import com.example.domain.model.RecordingState
import com.example.domain.model.ReviewStatus
import com.example.domain.model.SegmentCategory
import com.example.domain.model.TranscriptionStatus

@Entity(tableName = "lectures")
data class LectureEntity(
    @PrimaryKey val id: String,
    val title: String,
    val courseName: String,
    val lecturerName: String? = null,
    val createdAtEpochMs: Long,
    val durationMs: Long,
    val audioFilePath: String,
    val audioFileSizeBytes: Long,
    val transcriptionStatus: String = TranscriptionStatus.NOT_STARTED.name,
    val reviewStatus: String = ReviewStatus.UNREVIEWED.name,
    val rawTranscript: String = "",
    val refinedTranscript: String = "",
    val lastConsentEpochMs: Long? = null,
    val lastConsentProvider: String? = null,
    val lastErrorMessage: String? = null
) {
    val parsedTranscriptionStatus: TranscriptionStatus
        get() = runCatching { TranscriptionStatus.valueOf(transcriptionStatus) }
            .getOrDefault(TranscriptionStatus.NOT_STARTED)

    val parsedReviewStatus: ReviewStatus
        get() = runCatching { ReviewStatus.valueOf(reviewStatus) }
            .getOrDefault(ReviewStatus.UNREVIEWED)
}

@Entity(
    tableName = "audio_chunks",
    foreignKeys = [
        ForeignKey(
            entity = LectureEntity::class,
            parentColumns = ["id"],
            childColumns = ["lectureId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("lectureId"), Index(value = ["lectureId", "chunkIndex"], unique = true)]
)
data class AudioChunkEntity(
    @PrimaryKey val id: String,
    val lectureId: String,
    val chunkIndex: Int,
    val startOffsetMs: Long,
    val endOffsetMs: Long,
    val filePath: String,
    val fileSizeBytes: Long,
    val status: String = ChunkStatus.PENDING.name,
    val rawJsonResponse: String? = null,
    val attemptCount: Int = 0,
    val errorMessage: String? = null
) {
    val parsedStatus: ChunkStatus
        get() = runCatching { ChunkStatus.valueOf(status) }.getOrDefault(ChunkStatus.PENDING)
}

@Entity(
    tableName = "speakers",
    foreignKeys = [
        ForeignKey(
            entity = LectureEntity::class,
            parentColumns = ["id"],
            childColumns = ["lectureId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("lectureId"), Index(value = ["lectureId", "speakerKey"], unique = true)]
)
data class SpeakerEntity(
    @PrimaryKey val id: String,
    val lectureId: String,
    val speakerKey: String,
    val displayName: String,
    // Invariant: NEVER assume the first speaker is the lecturer; user assigns manually.
    val isLecturer: Boolean = false
)

@Entity(
    tableName = "transcript_segments",
    foreignKeys = [
        ForeignKey(
            entity = LectureEntity::class,
            parentColumns = ["id"],
            childColumns = ["lectureId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("lectureId"), Index(value = ["lectureId", "sequenceIndex"])]
)
data class TranscriptSegmentEntity(
    @PrimaryKey val id: String,
    val lectureId: String,
    val chunkIndex: Int,
    val sequenceIndex: Int,
    val speakerKey: String,
    val startMs: Long,
    val endMs: Long,
    val rawText: String,
    val editedText: String? = null,
    val confidence: Float = 0.0f,
    val category: String = SegmentCategory.UNCERTAIN.code,
    val isExcludedFromAcademic: Boolean = false,
    val linkedQuestionSegmentId: String? = null,
    val reviewNote: String? = null
) {
    val parsedCategory: SegmentCategory
        get() = SegmentCategory.fromCode(category)

    val effectiveText: String
        get() = editedText?.takeIf { it.isNotBlank() } ?: rawText

    val isLowConfidence: Boolean
        get() = confidence < LOW_CONFIDENCE_THRESHOLD

    companion object {
        const val LOW_CONFIDENCE_THRESHOLD = 0.65f
    }
}

@Entity(tableName = "recording_sessions")
data class RecordingSessionEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val lectureId: String? = null,
    val title: String = "",
    val courseName: String = "",
    val lecturerName: String? = null,
    val audioFilePath: String? = null,
    val state: String = RecordingState.IDLE.name,
    val startedAtEpochMs: Long = 0L,
    val accumulatedDurationMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
) {
    val parsedState: RecordingState
        get() = runCatching { RecordingState.valueOf(state) }.getOrDefault(RecordingState.IDLE)

    companion object {
        const val SINGLETON_ID = 1
    }
}

data class LectureWithDetails(
    @Embedded val lecture: LectureEntity,
    @Relation(parentColumn = "id", entityColumn = "lectureId")
    val speakers: List<SpeakerEntity> = emptyList(),
    @Relation(parentColumn = "id", entityColumn = "lectureId")
    val segments: List<TranscriptSegmentEntity> = emptyList(),
    @Relation(parentColumn = "id", entityColumn = "lectureId")
    val chunks: List<AudioChunkEntity> = emptyList()
)
