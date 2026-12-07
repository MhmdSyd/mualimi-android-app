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
    AppError.MeetUnavailable -> R.string.err_meet
    AppError.InvalidBackupKey -> R.string.err_backup_key
    AppError.CorruptBackup -> R.string.err_backup_corrupt
    AppError.WeakPassword -> R.string.err_weak_password
    AppError.NotSignedIn -> R.string.err_not_signed_in
    AppError.Cancelled, is AppError.Validation, is AppError.Unknown -> R.string.err_unknown
}
