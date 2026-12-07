package com.mualimi.app.core.result

/** Domain-level, UI-agnostic errors. Presentation maps them to Arabic messages. */
sealed interface AppError {
    data object Network : AppError
    data object Cancelled : AppError
    data object NoGoogleAccount : AppError
    data object NotConfigured : AppError
    data object InvalidCredential : AppError
    data class Validation(val field: ProfileField) : AppError
    /** A payment amount that is zero, negative or missing. */
    data object InvalidAmount : AppError
    /** The student (or payment record) no longer exists for this teacher. */
    data object NotFound : AppError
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
