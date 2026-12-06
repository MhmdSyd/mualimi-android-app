package com.mualimi.app.domain.auth

import android.content.Context
import com.mualimi.app.core.result.AppResult

/** Obtains a Google ID token (needs an Activity context to show the account picker). */
interface GoogleIdTokenProvider {
    suspend fun fetchIdToken(activityContext: Context): AppResult<String>
    suspend fun clearState()
}
