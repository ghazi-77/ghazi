package com.example.data.cloud

import com.example.data.local.LectureEntity
import com.example.domain.model.ReviewStatus
import com.example.domain.model.TranscriptionStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudLectureRepository(
    private val firestore: FirebaseFirestore
) {
    private val validIdRegex = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

    private fun requireUserId(): String =
        Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing cloud lectures.")

    private fun userLecturesRef(userId: String) =
        firestore.collection("users")
            .document(userId)
            .collection("lectures")

    private fun ensureValidLectureId(lectureId: String): String {
        val trimmed = lectureId.trim()
        require(validIdRegex.matches(trimmed)) {
            "Invalid lecture identifier for cloud sync."
        }
        return trimmed
    }

    fun observeCloudLectures(): Flow<List<CloudLecture>> {
        val userId = requireUserId()
        val path = "users/$userId/lectures"
        return userLecturesRef(userId)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CloudLecture::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, path)
                throw error
            }
    }

    suspend fun syncLecture(lecture: LectureEntity, segmentCount: Int): Result<Unit> {
        val userId = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val lectureId = runCatching { ensureValidLectureId(lecture.id) }.getOrElse { return Result.failure(it) }
        val path = "users/$userId/lectures/$lectureId"
        val docRef = userLecturesRef(userId).document(lectureId)

        val safeTitle = lecture.title.trim().ifEmpty { "Untitled Lecture" }.take(200)
        val safeCourse = lecture.courseName.trim().ifEmpty { "General" }.take(120)
        val safeLecturer = lecture.lecturerName?.trim()?.takeIf { it.isNotEmpty() }?.take(120)
        val safeDurationMs = lecture.durationMs.coerceIn(0L, 86_400_000L)
        val safeSegmentCount = segmentCount.coerceIn(0, 50_000)
        val safeTranscriptionStatus = runCatching {
            TranscriptionStatus.valueOf(lecture.transcriptionStatus).name
        }.getOrDefault(TranscriptionStatus.NOT_STARTED.name)
        val safeReviewStatus = runCatching {
            ReviewStatus.valueOf(lecture.reviewStatus).name
        }.getOrDefault(ReviewStatus.UNREVIEWED.name)
        val safeRaw = lecture.rawTranscript.takeIf { it.isNotBlank() }?.take(150_000)
        val safeRefined = lecture.refinedTranscript.takeIf { it.isNotBlank() }?.take(150_000)

        return try {
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "title" to safeTitle,
                    "courseName" to safeCourse,
                    "durationMs" to safeDurationMs,
                    "transcriptionStatus" to safeTranscriptionStatus,
                    "reviewStatus" to safeReviewStatus,
                    "segmentCount" to safeSegmentCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                updates["lecturerName"] = safeLecturer ?: FieldValue.delete()
                updates["rawTranscript"] = safeRaw ?: FieldValue.delete()
                updates["refinedTranscript"] = safeRefined ?: FieldValue.delete()

                docRef.update(updates).await()
            } else {
                val createPayload = mapOf<String, Any?>(
                    "userId" to userId,
                    "title" to safeTitle,
                    "courseName" to safeCourse,
                    "lecturerName" to safeLecturer,
                    "durationMs" to safeDurationMs,
                    "transcriptionStatus" to safeTranscriptionStatus,
                    "reviewStatus" to safeReviewStatus,
                    "rawTranscript" to safeRaw,
                    "refinedTranscript" to safeRefined,
                    "segmentCount" to safeSegmentCount,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val userMessage = handleFirestoreError(
                exception = e,
                operationType = OperationType.WRITE,
                path = path
            )
            Result.failure(Exception(userMessage, e))
        }
    }

    suspend fun deleteCloudLecture(lectureId: String): Result<Unit> {
        val userId = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val safeId = runCatching { ensureValidLectureId(lectureId) }.getOrElse { return Result.failure(it) }
        val path = "users/$userId/lectures/$safeId"

        return try {
            userLecturesRef(userId).document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val userMessage = handleFirestoreError(
                exception = e,
                operationType = OperationType.DELETE,
                path = path
            )
            Result.failure(Exception(userMessage, e))
        }
    }
}
