package com.mualimi.app.data.auth

import android.app.AlertDialog
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.mualimi.app.BuildConfig
import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.auth.GoogleIdTokenProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/** Google Sign-In through Android Credential Manager (replaces legacy Google Sign-In). */
@Singleton
class CredentialManagerTokenProvider @Inject constructor(
    @ApplicationContext private val appContext: Context,
) : GoogleIdTokenProvider {

    override suspend fun fetchIdToken(activityContext: Context): AppResult<String> {
        if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isBlank()) return AppResult.Failure(AppError.NotConfigured)
        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val credential = CredentialManager.create(activityContext)
                .getCredential(activityContext, request).credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                AppResult.Success(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            } else {
                AppResult.Failure(AppError.InvalidCredential)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            showDebugError(activityContext, e)
            AppResult.Failure(AppError.Cancelled)
        } catch (e: NoCredentialException) {
            showDebugError(activityContext, e)
            AppResult.Failure(AppError.NoGoogleAccount)
        } catch (e: GoogleIdTokenParsingException) {
            AppResult.Failure(AppError.InvalidCredential)
        } catch (e: GetCredentialException) {
            showDebugError(activityContext, e)
            AppResult.Failure(AppError.Unknown(e))
        }
    }

    // Temporary: shows the real error on screen in debug builds only.
    private fun showDebugError(context: Context, e: GetCredentialException) {
        if (!BuildConfig.DEBUG) return
        runCatching {
            AlertDialog.Builder(context)
                .setTitle("Sign-in error")
                .setMessage("${e.javaClass.simpleName}\n${e.type}\n${e.message}")
                .setPositiveButton("OK", null)
                .show()
        }
    }

    override suspend fun clearState() {
        try {
            CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best effort: Firebase sign-out already ended the app session.
        }
    }
}
