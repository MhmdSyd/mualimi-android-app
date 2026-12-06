package com.mualimi.app.presentation.features.settings

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mualimi.app.R
import com.mualimi.app.core.ui.AppCard
import com.mualimi.app.core.ui.AppOutlinedButton
import com.mualimi.app.core.ui.AppTextField
import com.mualimi.app.core.ui.ConfirmDialog
import com.mualimi.app.domain.backup.SyncError
import com.mualimi.app.domain.backup.SyncPhase
import com.mualimi.app.presentation.theme.AppColors
import java.text.DateFormat
import java.util.Date

private enum class Pending { Restore, Overwrite }

@Composable
fun BackupSection(teacherId: String, viewModel: BackupViewModel = hiltViewModel()) {
    LaunchedEffect(teacherId) { viewModel.bind(teacherId) }
    val ui by viewModel.state.collectAsStateWithLifecycle()
    var code by rememberSaveable { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Pending?>(null) }

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        viewModel.onConsent(it.resultCode == Activity.RESULT_OK, it.data)
    }
    LaunchedEffect(ui.consent) {
        ui.consent?.let {
            viewModel.consentLaunched()
            consent.launch(IntentSenderRequest.Builder(it.intentSender).build())
        }
    }

    val status = ui.status
    AppCard {
        Text(stringResource(R.string.backup_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(status.phase.label()), style = MaterialTheme.typography.bodyMedium)
        status.error?.let { Text(stringResource(it.label()), color = AppColors.LateFg) }
        status.lastBackupAt?.let {
            val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it))
            Text(stringResource(R.string.backup_last, date), style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
        }
        if (ui.connectFailed) Text(stringResource(R.string.backup_connect_failed), color = AppColors.LateFg)

        if (status.phase == SyncPhase.NOT_CONNECTED || status.error == SyncError.AUTHORIZATION) {
            AppOutlinedButton(text = stringResource(R.string.backup_connect), onClick = viewModel::connect)
        }
        if (status.phase != SyncPhase.NOT_CONNECTED && status.phase != SyncPhase.SYNCING) {
            AppOutlinedButton(text = stringResource(R.string.backup_now), onClick = viewModel::backupNow)
            AppOutlinedButton(text = stringResource(R.string.backup_restore), onClick = { confirm = Pending.Restore })
            AppTextField(value = code, onValueChange = { code = it }, label = stringResource(R.string.backup_code_input))
            if (status.phase == SyncPhase.CONFLICT) {
                AppOutlinedButton(text = stringResource(R.string.backup_keep_device), onClick = { confirm = Pending.Overwrite })
            }
            val shown = ui.recoveryCode
            if (shown == null) {
                AppOutlinedButton(text = stringResource(R.string.backup_show_code), onClick = viewModel::showRecoveryCode)
            } else {
                Text(stringResource(R.string.backup_code_warning), style = MaterialTheme.typography.bodySmall)
                SelectionContainer { Text(shown) }
            }
        }
    }

    confirm?.let { action ->
        ConfirmDialog(
            title = stringResource(if (action == Pending.Restore) R.string.backup_restore else R.string.backup_keep_device),
            body = stringResource(if (action == Pending.Restore) R.string.backup_restore_confirm else R.string.backup_overwrite_confirm),
            onConfirm = {
                confirm = null
                if (action == Pending.Restore) viewModel.restore(code) else viewModel.overwriteCloud()
            },
            onDismiss = { confirm = null },
        )
    }
}

private fun SyncPhase.label() = when (this) {
    SyncPhase.NOT_CONNECTED -> R.string.backup_not_connected
    SyncPhase.IDLE -> R.string.backup_idle
    SyncPhase.PENDING -> R.string.backup_pending
    SyncPhase.SYNCING -> R.string.backup_syncing
    SyncPhase.UP_TO_DATE -> R.string.backup_up_to_date
    SyncPhase.RESTORE_AVAILABLE -> R.string.backup_restore_available
    SyncPhase.CONFLICT -> R.string.backup_conflict
    SyncPhase.FAILED -> R.string.backup_failed
}

private fun SyncError.label() = when (this) {
    SyncError.NETWORK -> R.string.err_network
    SyncError.AUTHORIZATION -> R.string.backup_err_auth
    SyncError.WRONG_ACCOUNT -> R.string.backup_err_account
    SyncError.WRONG_RECOVERY_CODE -> R.string.backup_err_code
    SyncError.CORRUPT_BACKUP -> R.string.backup_err_corrupt
    SyncError.APP_TOO_OLD -> R.string.backup_err_old_app
    SyncError.UNKNOWN -> R.string.err_unknown
}
