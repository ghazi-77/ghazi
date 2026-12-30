package com.example.transcription

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.util.concurrent.TimeUnit

/**
 * Configurable HTTPS-only adapter for institutional or self-hosted STT endpoints (e.g., Whisper servers).
 * Never embeds API keys in the APK; bearer tokens may optionally be supplied in memory per session only.
 */
class CustomHttpsSttProvider(
    private val endpointUrlProvider: () -> String,
    private val sessionBearerTokenProvider: () -> String? = { null },
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
) : TranscriptionProvider {

    override val providerId: String = "custom_https"
    override val displayNameAr: String = "خادم HTTPS مخصص (STT)"
    override val displayNameEn: String = "Custom HTTPS STT Server"

    override suspend fun transcribeChunk(
        request: ChunkTranscriptionRequest
    ): ProviderTranscriptionResult = withContext(Dispatchers.IO) {
        val url = endpointUrlProvider().trim()
        if (url.isBlank()) {
            throw IllegalStateException("لم يتم ضبط رابط خادم التفريغ المخصص في شاشة إدارة الخدمات.")
        }
        if (!url.startsWith("https://", ignoreCase = true)) {
            throw SecurityException("لأسباب أمنية، يجب أن يستخدم الخادم المخصص بروتوكول HTTPS فقط.")
        }

        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                request.audioFile.name,
                request.audioFile.asRequestBody(request.mimeType.toMediaType())
            )
            .addFormDataPart("course", request.courseName)
            .addFormDataPart("dialect_hint", request.dialectHint)
            .addFormDataPart("chunk_index", request.chunkIndex.toString())
            .addFormDataPart("start_offset_ms", request.startOffsetMs.toString())
            .build()

        val reqBuilder = Request.Builder()
            .url(url)
            .post(multipart)

        sessionBearerTokenProvider()?.takeIf { it.isNotBlank() }?.let { token ->
            reqBuilder.header("Authorization", "Bearer $token")
        }

        client.newCall(reqBuilder.build()).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("فشل خادم التفريغ (${response.code}): ${bodyStr.take(240)}")
            }
            val segments = FirebaseAiTranscriptionProvider.parseSegmentsJson(bodyStr)
            ProviderTranscriptionResult(
                rawJson = bodyStr,
                segments = segments,
                providerName = displayNameAr
            )
        }
    }
}
