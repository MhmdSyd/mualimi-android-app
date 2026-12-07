package com.mualimi.app.core.ui

import androidx.annotation.StringRes
import com.mualimi.app.R
import com.mualimi.app.core.result.AppError

/** Maps domain errors to Arabic strings. Feature agents: extend here for new AppError types. */
@StringRes
fun AppError.toMessageRes(): Int = when (this) {
    AppError.Network -> R.string.err_network
    AppError.NoGoogleAccount -> R.string.err_no_google_account
    AppError.NotConfigured -> R.string.err_not_configured
    AppError.InvalidCredential -> R.string.err_invalid_credential
    AppError.InvalidAmount -> R.string.err_invalid_amount
    AppError.NotFound -> R.string.err_payment_not_found
    AppError.Cancelled, is AppError.Validation, is AppError.Unknown -> R.string.err_unknown
}
