package com.example.transcription

import android.util.Log
import com.example.data.local.TranscriptSegmentEntity
import com.example.domain.model.SegmentCategory
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class FirebaseAiTranscriptionProvider : TranscriptionProvider {

    override val providerId: String = "firebase_gemini"
    override val displayNameAr: String = "Firebase AI Logic (Gemini)"
    override val displayNameEn: String = "Firebase AI Logic (Gemini)"

    private val segmentSchema = Schema.obj(
        properties = mapOf(
            "segments" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "speakerKey" to Schema.string(description = "Neutral speaker key like S1, S2, S3"),
                        "speakerLabel" to Schema.string(description = "Neutral label in Arabic like المتحدث 1"),
                        "startMs" to Schema.integer(description = "Start offset in milliseconds relative to this audio chunk"),
                        "endMs" to Schema.integer(description = "End offset in milliseconds relative to this audio chunk"),
                        "text" to Schema.string(description = "Accurate verbatim-faithful Arabic/English academic text without hallucination"),
                        "confidence" to Schema.double(description = "Confidence score from 0.0 to 1.0"),
                        "category" to Schema.enumeration(
                            values = SegmentCategory.entries.map { it.code },
                            description = "Academic classification category"
                        ),
                        "linkedQuestionIndex" to Schema.integer(
                            description = "Optional zero-based index in this chunk if this segment answers a prior STUDENT_QUESTION",
                            nullable = true
                        ),
                        "reviewNote" to Schema.string(
                            description = "Brief Arabic explanation when confidence is low or classification is uncertain",
                            nullable = true
                        )
                    ),
                    optionalProperties = listOf("linkedQuestionIndex", "reviewNote")
                ),
                description = "Chronologically ordered diarized transcript segments"
            )
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are an expert Arabic & English academic lecture transcription and intelligence engine.
            Pay special attention to Modern Standard Arabic, Yemeni Arabic dialect expressions, and embedded English scientific/technical terms.
            CRITICAL RULES:
            1. NEVER invent, summarize away, or fabricate content that is not in the audio. Preserve original academic meaning completely.
            2. Preserve English technical terms in Latin script when clearly spoken in English (e.g., Polymorphism, Neural Network, Insulin, TCP/IP).
            3. Use neutral speaker keys (S1, S2, S3...). Do NOT assume S1 is the lecturer. Use neutral speakerLabel values like "المتحدث 1", "المتحدث 2".
            4. Classify each segment carefully into one of:
               - LECTURER_EXPLANATION
               - STUDENT_QUESTION (keep academic questions even if asked by a student)
               - LECTURER_ANSWER (set linkedQuestionIndex when directly answering a previous STUDENT_QUESTION in the same chunk)
               - ACADEMIC_DISCUSSION
               - SIDE_CHAT (off-topic chatter)
               - UNCERTAIN (whenever audio is muffled, overlapping, dialect is ambiguous, or confidence < 0.65)
            5. NEVER drop low-confidence speech; emit it with low confidence and category UNCERTAIN plus a brief Arabic reviewNote.
            6. Timestamps startMs and endMs must be relative to the beginning of the provided audio chunk.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = segmentSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    override suspend fun transcribeChunk(
        request: ChunkTranscriptionRequest
    ): ProviderTranscriptionResult {
        if (!request.audioFile.exists() || request.audioFile.length() == 0L) {
            throw IllegalArgumentException("ملف المقطع الصوتي غير موجود أو فارغ.")
        }
        if (request.audioFile.length() > MAX_INLINE_AUDIO_BYTES) {
            throw IllegalStateException("حجم المقطع يتجاوز الحد الآمن (18MB). يرجى تقليل حجم المقطع في الإعدادات.")
        }

        val audioBytes = request.audioFile.readBytes()
        val promptContent = content {
            inlineData(audioBytes, request.mimeType)
            text(
                buildString {
                    appendLine("Course: ${request.courseName}")
                    appendLine("Dialect focus: ${request.dialectHint}")
                    appendLine("Chunk index: ${request.chunkIndex}")
                    appendLine("Chunk window (ms): ${request.startOffsetMs}..${request.endOffsetMs}")
                    if (!request.lecturerHint.isNullOrBlank()) {
                        appendLine("Lecturer name hint (user-entered): ${request.lecturerHint}")
                    }
                    append("Transcribe, diarize speakers neutrally, and classify every segment faithfully.")
                }
            )
        }

        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("أعاد محرك التفريغ استجابة فارغة لهذا المقطع.")
        }

        val segments = parseSegmentsJson(rawJson)
        return ProviderTranscriptionResult(
            rawJson = rawJson,
            segments = segments,
            providerName = displayNameAr
        )
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    companion object {
        private const val TAG = "FirebaseAiSTT"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val MAX_INLINE_AUDIO_BYTES = 18L * 1024L * 1024L

        private val TRANSIENT_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )

        fun parseSegmentsJson(rawJson: String): List<ParsedSegment> {
            val root = JSONObject(rawJson)
            val arr = root.optJSONArray("segments") ?: return emptyList()
            val parsed = mutableListOf<ParsedSegment>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val text = obj.optString("text").trim()
                if (text.isEmpty()) continue
                val confidence = obj.optDouble("confidence", 0.5).toFloat().coerceIn(0f, 1f)
                val rawCategory = SegmentCategory.fromCode(obj.optString("category"))
                // Safety rule: never auto-hide or mislabel low-confidence content as settled fact.
                val finalCategory = if (confidence < TranscriptSegmentEntity.LOW_CONFIDENCE_THRESHOLD) {
                    SegmentCategory.UNCERTAIN
                } else {
                    rawCategory
                }
                val startMs = obj.optLong("startMs", 0L).coerceAtLeast(0L)
                val endMs = obj.optLong("endMs", startMs).coerceAtLeast(startMs)
                val speakerKey = obj.optString("speakerKey").ifBlank { "S1" }.trim()
                val speakerLabel = obj.optString("speakerLabel").ifBlank { "المتحدث $speakerKey" }.trim()
                val linkedIndex = if (obj.has("linkedQuestionIndex") && !obj.isNull("linkedQuestionIndex")) {
                    obj.optInt("linkedQuestionIndex", -1).takeIf { it >= 0 }
                } else null
                val note = if (obj.has("reviewNote") && !obj.isNull("reviewNote")) {
                    obj.optString("reviewNote").takeIf { it.isNotBlank() }
                } else if (confidence < TranscriptSegmentEntity.LOW_CONFIDENCE_THRESHOLD) {
                    "مقطع منخفض الثقة — يحتاج مراجعة يدوية مع الصوت الأصلي."
                } else null

                parsed.add(
                    ParsedSegment(
                        speakerKey = speakerKey,
                        speakerSuggestedLabel = speakerLabel,
                        relativeStartMs = startMs,
                        relativeEndMs = endMs,
                        text = text,
                        confidence = confidence,
                        category = finalCategory,
                        linkedQuestionLocalIndex = linkedIndex,
                        reviewNote = note
                    )
                )
            }
            return parsed
        }
    }
}
