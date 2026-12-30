package com.example.data.cloud

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

private fun formatUserFriendlyMessage(exception: Throwable): String {
    val firestoreException = exception as? FirebaseFirestoreException
    return when (firestoreException?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Permission denied. Please verify your Google account session."
        FirebaseFirestoreException.Code.UNAUTHENTICATED ->
            "Please sign in with Google to access the cloud archive."
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
            "Cloud archive is temporarily unreachable. Your local lectures remain safe."
        FirebaseFirestoreException.Code.NOT_FOUND ->
            "Requested cloud lecture was not found."
        FirebaseFirestoreException.Code.INVALID_ARGUMENT ->
            "Lecture data did not match the cloud archive format."
        else -> exception.localizedMessage ?: "Cloud sync operation failed."
    }
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String
): String {
    val currentUser = try {
        Firebase.auth.currentUser
    } catch (_: IllegalStateException) {
        null
    }

    val message = exception.message ?: exception.toString()
    val payload = JSONObject().apply {
        put("error", message)
        put("operationType", operationType.value)
        put("path", path)
        if (currentUser != null) {
            put(
                "authInfo",
                JSONObject().apply {
                    put("userId", currentUser.uid)
                    put("email", currentUser.email ?: JSONObject.NULL)
                    put("emailVerified", currentUser.isEmailVerified)
                }
            )
        }
    }

    Log.e("FirestoreError", payload.toString(), exception)
    return formatUserFriendlyMessage(exception)
}
