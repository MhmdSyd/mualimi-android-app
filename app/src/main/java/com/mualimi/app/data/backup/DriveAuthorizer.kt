package com.mualimi.app.data.backup

import android.accounts.Account
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.mualimi.app.data.backup.core.DriveAuthException
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.tasks.await

/**
 * Incremental authorization for the single scope drive.appdata, separate from sign-in.
 * Access tokens are requested from Google Play services when needed and never persisted.
 */
@Singleton
class DriveAuthorizer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    sealed interface Result {
        class Granted(val accessToken: String) : Result
        class NeedsConsent(val intent: PendingIntent) : Result
    }

    suspend fun authorize(email: String): Result {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(SCOPE)))
            .setAccount(Account(email, "com.google"))
            .build()
        val result = Identity.getAuthorizationClient(context).authorize(request).await()
        val consent = result.pendingIntent
        return if (result.hasResolution() && consent != null) {
            Result.NeedsConsent(consent)
        } else {
            Result.Granted(result.accessToken ?: throw DriveAuthException())
        }
    }

    /** Throws if the consent screen result does not carry an access grant. */
    fun confirmConsent(data: Intent?) {
        Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data).accessToken
            ?: throw DriveAuthException()
    }

    /** For background work: never shows UI. */
    suspend fun silentToken(email: String): String =
        (authorize(email) as? Result.Granted)?.accessToken ?: throw DriveAuthException()

    companion object {
        const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    }
}
