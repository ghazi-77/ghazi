package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

suspend fun attemptAutoSignIn(context: Context): Result<Unit> {
    val activity = context.findActivity() ?: return Result.failure(
        IllegalStateException("Unable to access screen context for sign-in.")
    )
    return try {
        val credentialManager = CredentialManager.create(context)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(context.getString(R.string.default_web_client_id))
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        val result = credentialManager.getCredential(activity, request)
        handleGoogleCredentialResult(result.credential)
    } catch (e: GetCredentialCancellationException) {
        Log.w("Auth", "Auto sign-in cancelled by user or system", e)
        Result.failure(e)
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialException) {
        Log.d("Auth", "Silent auto sign-in unavailable: ${e.type}")
        Result.failure(e)
    } catch (e: Exception) {
        Log.e("Auth", "Silent auto sign-in failed", e)
        Result.failure(e)
    }
}

suspend fun signInWithGoogleInteractive(context: Context): Result<Unit> {
    val activity = context.findActivity() ?: return Result.failure(
        IllegalStateException("Unable to access screen context for Google Sign-In.")
    )
    return try {
        val credentialManager = CredentialManager.create(context)
        val signInOption = GetSignInWithGoogleOption.Builder(
            serverClientId = context.getString(R.string.default_web_client_id)
        ).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        val result = credentialManager.getCredential(activity, request)
        handleGoogleCredentialResult(result.credential)
    } catch (e: GetCredentialCancellationException) {
        Log.w("Auth", "Google Sign-In cancelled by user", e)
        Result.failure(Exception("SIGN_IN_CANCELLED", e))
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialException) {
        Log.e("Auth", "Google Sign-In credential error: ${e.type}", e)
        Result.failure(Exception(e.localizedMessage ?: "Google Sign-In failed.", e))
    } catch (e: Exception) {
        Log.e("Auth", "Google Sign-In unexpected error", e)
        Result.failure(e)
    }
}

private suspend fun handleGoogleCredentialResult(
    credential: androidx.credentials.Credential
): Result<Unit> {
    return if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
        val tokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
        val authCredential = GoogleAuthProvider.getCredential(tokenCredential.idToken, null)
        Firebase.auth.signInWithCredential(authCredential).await()
        Result.success(Unit)
    } else {
        Result.failure(IllegalStateException("Unexpected credential type returned."))
    }
}

suspend fun signOutWithCleanup(context: Context) {
    withContext(NonCancellable) {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.w("Auth", "Failed to clear credential state on sign-out", e)
        } finally {
            Firebase.auth.signOut()
        }
    }
}
