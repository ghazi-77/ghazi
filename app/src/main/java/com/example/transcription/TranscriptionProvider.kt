package com.example.transcription

import com.example.domain.model.SegmentCategory
import java.io.File

class ConsentRequiredException(message: String) : IllegalStateException(message)

data class ChunkTranscriptionRequest(
    val lectureId: String,
    val chunkIndex: Int,
    val audioFile: File,
    val mimeType: String = "audio/mp4",
    val startOffsetMs: Long,
    val endOffsetMs: Long,
    val courseName: String,
    val lecturerHint: String?,
    val dialectHint: String
)

data class ParsedSegment(
    val speakerKey: String,
    val speakerSuggestedLabel: String,
    val relativeStartMs: Long,
    val relativeEndMs: Long,
    val text: String,
    val confidence: Float,
    val category: SegmentCategory,
    val linkedQuestionLocalIndex: Int? = null,
    val reviewNote: String? = null
)

data class ProviderTranscriptionResult(
    val rawJson: String,
    val segments: List<ParsedSegment>,
    val providerName: String
)

interface TranscriptionProvider {
    val providerId: String
    val displayNameAr: String
    val displayNameEn: String

    suspend fun transcribeChunk(request: ChunkTranscriptionRequest): ProviderTranscriptionResult
}
