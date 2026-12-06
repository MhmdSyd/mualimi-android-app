package com.mualimi.app.presentation.features.settings

import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mualimi.app.data.backup.DriveAuthorizer
import com.mualimi.app.domain.backup.BackupRepository
import com.mualimi.app.domain.backup.SyncStatus
import com.mualimi.app.domain.repository.AuthenticationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BackupUiState(
    val status: SyncStatus = SyncStatus(),
    val recoveryCode: String? = null,
    val consent: PendingIntent? = null,
    val connectFailed: Boolean = false,
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val backups: BackupRepository,
    private val authorizer: DriveAuthorizer,
    private val auth: AuthenticationRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(BackupUiState())
    val state = _state.asStateFlow()
    private var teacherId: String? = null
    private var observing: Job? = null

    fun bind(id: String) {
        if (teacherId == id) return
        teacherId = id
        observing?.cancel()
        _state.value = BackupUiState()
        observing = viewModelScope.launch {
            backups.observeStatus(id).collect { status -> _state.update { it.copy(status = status) } }
        }
    }

    private fun withTeacher(block: suspend (String) -> Unit) {
        val id = teacherId ?: return
        viewModelScope.launch { block(id) }
    }

    fun connect() = withTeacher { id ->
        try {
            val email = auth.currentUser.first()?.email ?: return@withTeacher
            _state.update { it.copy(connectFailed = false) }
            when (val result = authorizer.authorize(email)) {
                is DriveAuthorizer.Result.NeedsConsent -> _state.update { it.copy(consent = result.intent) }
                is DriveAuthorizer.Result.Granted -> connected(id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(connectFailed = true) }
        }
    }

    fun consentLaunched() = _state.update { it.copy(consent = null) }

    fun onConsent(ok: Boolean, data: Intent?) = withTeacher { id ->
        try {
            check(ok)
            authorizer.confirmConsent(data)
            connected(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(connectFailed = true) }
        }
    }

    private suspend fun connected(id: String) {
        backups.enable(id)
        backups.backupNow(id)
    }

    fun backupNow() = withTeacher { backups.backupNow(it) }
    fun overwriteCloud() = withTeacher { backups.overwriteCloud(it) }
    fun restore(code: String) = withTeacher { backups.restore(it, code) }
    fun showRecoveryCode() = withTeacher { id ->
        val code = backups.recoveryCode(id)
        _state.update { it.copy(recoveryCode = code) }
    }
}
