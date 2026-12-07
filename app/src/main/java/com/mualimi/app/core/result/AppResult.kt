package com.mualimi.app.core.result

/** Domain-level, UI-agnostic errors. Presentation maps them to Arabic messages. */
sealed interface AppError {
    data object Network : AppError
    data object Cancelled : AppError
    data object NoGoogleAccount : AppError
    data object NotConfigured : AppError
    data object InvalidCredential : AppError
    data object MeetUnavailable : AppError
    data object InvalidBackupKey : AppError
    data object CorruptBackup : AppError
    data object WeakPassword : AppError
    data object NotSignedIn : AppError
    data class Validation(val field: ProfileField) : AppError
    data class Unknown(val cause: Throwable? = null) : AppError
}

enum class ProfileField { Name, Subject, Phone }

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Failure(val error: AppError) : AppResult<Nothing>
}

inline fun <T> AppResult<T>.onSuccess(block: (T) -> Unit): AppResult<T> {
    if (this is AppResult.Success) block(data)
    return this
}

inline fun <T> AppResult<T>.onFailure(block: (AppError) -> Unit): AppResult<T> {
    if (this is AppResult.Failure) block(error)
    return this
}
