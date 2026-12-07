package com.mualimi.app.presentation.features.settings

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mualimi.app.R
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.core.ui.toMessageRes
import com.mualimi.app.data.backup.BackupFileIO
import com.mualimi.app.domain.usecase.CreateBackupUseCase
import com.mualimi.app.domain.usecase.RestoreBackupUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class BackupUiState(
    val busy: Boolean = false,
    @StringRes val messageRes: Int? = null,
    val isError: Boolean = false,
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val createBackup: CreateBackupUseCase,
    private val restoreBackup: RestoreBackupUseCase,
    private val io: BackupFileIO,
) : ViewModel() {

    private val _state = MutableStateFlow(BackupUiState())
    val state: StateFlow<BackupUiState> = _state.asStateFlow()

    fun showError(@StringRes res: Int) { _state.value = BackupUiState(messageRes = res, isError = true) }

    /** Encrypts everything with [password] and writes the opaque file to [uri] (e.g. a Google Drive folder). */
    fun backup(uri: Uri, password: String) = run(password) { chars ->
        when (val r = createBackup(chars)) {
            is AppResult.Success -> { io.write(uri, r.data); BackupUiState(messageRes = R.string.backup_ok) }
            is AppResult.Failure -> BackupUiState(messageRes = r.error.toMessageRes(), isError = true)
        }
    }

    /** Reads [uri] and restores it only if [password] decrypts it. */
    fun restore(uri: Uri, password: String) = run(password) { chars ->
        when (val r = restoreBackup(io.read(uri), chars)) {
            is AppResult.Success -> BackupUiState(messageRes = R.string.restore_ok)
            is AppResult.Failure -> BackupUiState(messageRes = r.error.toMessageRes(), isError = true)
        }
    }

    private fun run(password: String, block: suspend (CharArray) -> BackupUiState) {
        if (_state.value.busy) return
        _state.value = BackupUiState(busy = true)
        viewModelScope.launch {
            val chars = password.toCharArray()
            _state.value = try {
                block(chars)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                BackupUiState(messageRes = R.string.err_unknown, isError = true)
            } finally {
                chars.fill('\u0000')
            }
        }
    }
}
