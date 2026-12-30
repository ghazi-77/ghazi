package com.example.transcription

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.LectureMindApp

class TranscriptionWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val lectureId = inputData.getString(KEY_LECTURE_ID) ?: return Result.failure()
        val consentGranted = inputData.getBoolean(KEY_EXPLICIT_CONSENT, false)
        if (!consentGranted) {
            return Result.failure(
                Data.Builder().putString(KEY_ERROR, "لم تُمنح موافقة صريحة لرفع التسجيل.").build()
            )
        }

        val app = applicationContext as LectureMindApp
        return try {
            val progress = app.container.pipelineCoordinator.processLecture(
                lectureId = lectureId,
                explicitConsentVerified = true
            ) { p ->
                setProgressAsync(
                    Data.Builder()
                        .putInt(KEY_COMPLETED_CHUNKS, p.completedChunks)
                        .putInt(KEY_TOTAL_CHUNKS, p.totalChunks)
                        .build()
                )
            }

            if (progress.failedChunkIndex != null) {
                Result.failure(
                    Data.Builder()
                        .putString(KEY_ERROR, progress.errorMessage ?: "فشل تفريغ أحد المقاطع.")
                        .build()
                )
            } else {
                Result.success()
            }
        } catch (e: ConsentRequiredException) {
            Log.e(TAG, "Consent missing", e)
            Result.failure(Data.Builder().putString(KEY_ERROR, e.message).build())
        } catch (e: Exception) {
            Log.e(TAG, "Transcription worker failed", e)
            Result.failure(
                Data.Builder().putString(KEY_ERROR, e.localizedMessage ?: "خطأ غير متوقع أثناء التفريغ.").build()
            )
        }
    }

    companion object {
        private const val TAG = "TranscriptionWorker"
        const val KEY_LECTURE_ID = "lecture_id"
        const val KEY_EXPLICIT_CONSENT = "explicit_consent"
        const val KEY_COMPLETED_CHUNKS = "completed_chunks"
        const val KEY_TOTAL_CHUNKS = "total_chunks"
        const val KEY_ERROR = "error_message"

        fun uniqueWorkName(lectureId: String) = "lecturemind_transcribe_$lectureId"

        fun enqueueAfterConsent(context: Context, lectureId: String) {
            val request = OneTimeWorkRequestBuilder<TranscriptionWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setInputData(
                    Data.Builder()
                        .putString(KEY_LECTURE_ID, lectureId)
                        .putBoolean(KEY_EXPLICIT_CONSENT, true)
                        .build()
                )
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                uniqueWorkName(lectureId),
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun cancel(context: Context, lectureId: String) {
            WorkManager.getInstance(context).cancelUniqueWork(uniqueWorkName(lectureId))
        }
    }
}
