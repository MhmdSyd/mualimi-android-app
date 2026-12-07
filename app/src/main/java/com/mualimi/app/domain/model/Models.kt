package com.mualimi.app.domain.model

/** Identity returned by the authentication provider (Google account, kept on this device). */
data class AuthUser(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String?,
)

/** Teacher profile. Shared contract: other features read this model. */
data class Teacher(
    val uid: String,
    val name: String,
    val email: String,
    val photoUrl: String?,
    val subject: String,
    val phone: String = "",
    val defaultMeetingLink: String = "",
)

/** Single source of truth for where the user is in the auth/onboarding flow. */
sealed interface SessionState {
    data object Loading : SessionState
    data object SignedOut : SessionState
    /** Signed in with Google but no teacher profile yet (first-time registration). */
    data class NeedsProfile(val user: AuthUser) : SessionState
    data class SignedIn(val teacher: Teacher) : SessionState
}
