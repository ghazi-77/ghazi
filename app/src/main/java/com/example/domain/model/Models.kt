package com.example.domain.model

enum class TranscriptionStatus {
    NOT_STARTED,
    PREPARING,
    AWAITING_CONSENT,
    IN_PROGRESS,
    PAUSED,
    COMPLETED,
    FAILED
}

enum class ReviewStatus {
    UNREVIEWED,
    IN_REVIEW,
    APPROVED
}

enum class SegmentCategory(val code: String) {
    LECTURER_EXPLANATION("LECTURER_EXPLANATION"),
    STUDENT_QUESTION("STUDENT_QUESTION"),
    LECTURER_ANSWER("LECTURER_ANSWER"),
    ACADEMIC_DISCUSSION("ACADEMIC_DISCUSSION"),
    SIDE_CHAT("SIDE_CHAT"),
    UNCERTAIN("UNCERTAIN");

    companion object {
        fun fromCode(raw: String?): SegmentCategory {
            val normalized = raw?.trim()?.uppercase()
            return entries.firstOrNull { it.code == normalized } ?: UNCERTAIN
        }
    }
}

enum class ChunkStatus {
    PENDING,
    UPLOADING,
    TRANSCRIBED,
    FAILED
}

enum class RecordingState {
    IDLE,
    RECORDING,
    PAUSED,
    INTERRUPTED
}

enum class ExportFormat(val extension: String, val mimeType: String) {
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    PDF("pdf", "application/pdf"),
    TXT("txt", "text/plain")
}

enum class ExportMode {
    FULL_TRANSCRIPT,
    LECTURER_ONLY,
    ACADEMIC_QA,
    WITH_TIMESTAMPS
}

enum class AppLanguage(val code: String, val isRtl: Boolean) {
    ARABIC("ar", true),
    ENGLISH("en", false);

    companion object {
        fun fromCode(code: String?): AppLanguage =
            if (code == ENGLISH.code) ENGLISH else ARABIC
    }
}

enum class ProviderType(val id: String) {
    FIREBASE_GEMINI("firebase_gemini"),
    CUSTOM_HTTPS("custom_https");

    companion object {
        fun fromId(id: String?): ProviderType =
            if (id == CUSTOM_HTTPS.id) CUSTOM_HTTPS else FIREBASE_GEMINI
    }
}

data class LectureDashboardStats(
    val totalLectures: Int = 0,
    val totalDurationMs: Long = 0L,
    val untranscribedCount: Int = 0,
    val activeOrPausedJobsCount: Int = 0,
    val totalStorageBytes: Long = 0L
)

data class StorageSummary(
    val recordingsBytes: Long = 0L,
    val chunksBytes: Long = 0L,
    val exportsBytes: Long = 0L,
    val availableDeviceBytes: Long = 0L,
    val recordingFileCount: Int = 0,
    val chunkFileCount: Int = 0,
    val exportFileCount: Int = 0
) {
    val totalAppBytes: Long get() = recordingsBytes + chunksBytes + exportsBytes
}

data class ExportOptions(
    val format: ExportFormat = ExportFormat.DOCX,
    val mode: ExportMode = ExportMode.ACADEMIC_QA,
    val includeSpeakerNames: Boolean = true,
    val includeTimestamps: Boolean = true
)

data class UserPreferences(
    val language: AppLanguage = AppLanguage.ARABIC,
    val darkTheme: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val providerType: ProviderType = ProviderType.FIREBASE_GEMINI,
    val chunkMaxMb: Int = 12,
    val customEndpointUrl: String = "",
    val dialectHint: String = "العربية الفصحى واللهجة اليمنية والمصطلحات الإنجليزية العلمية"
)
