package com.mualimi.app.data.backup

import android.content.Context
import com.mualimi.app.data.backup.core.AppTooOldException
import com.mualimi.app.data.backup.core.CorruptBackupException
import com.mualimi.app.data.backup.core.DriveAuthException
import com.mualimi.app.data.backup.core.DriveCloudStore
import com.mualimi.app.data.backup.core.HttpTransport
import com.mualimi.app.data.backup.core.RecoveryCode
import com.mualimi.app.data.backup.core.SyncEngine
import com.mualimi.app.data.backup.core.SyncOutcome
import com.mualimi.app.data.backup.core.WrongKeyException
import com.mualimi.app.data.local.TeacherDatabases
import com.mualimi.app.domain.backup.BackupRepository
import com.mualimi.app.domain.backup.SyncError
import com.mualimi.app.domain.backup.SyncPhase
import com.mualimi.app.domain.backup.SyncStatus
import com.mualimi.app.domain.repository.AuthenticationRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class WrongAccountException : Exception("Drive was authorized with a different Google account")

@Singleton
class DefaultBackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val databases: TeacherDatabases,
    private val keys: BackupKeyStore,
    private val transport: HttpTransport,
    private val authorizer: DriveAuthorizer,
    private val auth: Provider<AuthenticationRepository>,
) : BackupRepository {

    private val statuses = ConcurrentHashMap<String, MutableStateFlow<SyncStatus>>()
    private val locks = ConcurrentHashMap<String, Mutex>()

    private fun store(teacherId: String) = PrefsSyncStateStore(context, teacherId)

    private fun status(teacherId: String) = statuses.getOrPut(teacherId) {
        val state = store(teacherId)
        val current = state.read()
        val phase = when {
            !state.enabled -> SyncPhase.NOT_CONNECTED
            current.localChange > current.uploadedChange -> SyncPhase.PENDING
            else -> SyncPhase.IDLE
        }
        MutableStateFlow(SyncStatus(phase, current.lastBackupAt))
    }

    override fun observeStatus(teacherId: String): Flow<SyncStatus> = status(teacherId)

    fun isEnabled(teacherId: String) = store(teacherId).enabled

    /** Called by the change tracker after a local write. */
    fun markChanged(teacherId: String) {
        store(teacherId).update { it.copy(localChange = it.localChange + 1) }
        val flow = status(teacherId)
        if (flow.value.phase in setOf(SyncPhase.IDLE, SyncPhase.UP_TO_DATE)) {
            flow.value = flow.value.copy(phase = SyncPhase.PENDING)
        }
    }

    override suspend fun enable(teacherId: String) {
        store(teacherId).enabled = true
        status(teacherId).value = SyncStatus(SyncPhase.PENDING, store(teacherId).read().lastBackupAt)
    }

    override suspend fun recoveryCode(teacherId: String): String = RecoveryCode.format(keys.getOrCreate(teacherId))

    override suspend fun backupNow(teacherId: String) = run(teacherId) { it.backup() }

    override suspend fun overwriteCloud(teacherId: String) = run(teacherId) { it.backup(overwriteCloud = true) }

    override suspend fun restore(teacherId: String, recoveryCode: String?): SyncStatus {
        val entered = recoveryCode?.takeIf { it.isNotBlank() }
        val key = entered?.let {
            RecoveryCode.parse(it) ?: return publish(teacherId, SyncPhase.FAILED, SyncError.WRONG_RECOVERY_CODE)
        }
        return run(teacherId) { engine ->
            engine.restore(key).also { if (it == SyncOutcome.Restored && key != null) keys.put(teacherId, key) }
        }
    }

    private fun publish(teacherId: String, phase: SyncPhase, error: SyncError? = null): SyncStatus {
        val next = SyncStatus(phase, store(teacherId).read().lastBackupAt, error)
        status(teacherId).value = next
        return next
    }

    private suspend fun run(teacherId: String, action: suspend (SyncEngine) -> SyncOutcome): SyncStatus =
        locks.getOrPut(teacherId) { Mutex() }.withLock {
            val state = store(teacherId)
            if (!state.enabled) return@withLock publish(teacherId, SyncPhase.NOT_CONNECTED)
            publish(teacherId, SyncPhase.SYNCING)
            try {
                // Only the signed-in teacher may sync, and only to their own Google Drive.
                val user = auth.get().currentUser.first()
                if (user == null || user.uid != teacherId) throw DriveAuthException()
                val token = authorizer.silentToken(user.email)
                val drive = DriveCloudStore(transport) { token }
                if (!drive.accountEmail().equals(user.email, ignoreCase = true)) throw WrongAccountException()
                val engine = SyncEngine(
                    teacherId = teacherId,
                    cloud = drive,
                    local = databases.localData(teacherId, state),
                    state = state,
                    key = { keys.getOrCreate(teacherId) },
                    newRevision = { UUID.randomUUID().toString() },
                    now = System::currentTimeMillis,
                )
                val phase = when (action(engine)) {
                    SyncOutcome.Uploaded, SyncOutcome.UpToDate, SyncOutcome.Restored -> {
                        val s = state.read()
                        if (s.localChange > s.uploadedChange) SyncPhase.PENDING else SyncPhase.UP_TO_DATE
                    }
                    SyncOutcome.RestoreAvailable -> SyncPhase.RESTORE_AVAILABLE
                    SyncOutcome.Conflict -> SyncPhase.CONFLICT
                    SyncOutcome.NothingToRestore -> SyncPhase.IDLE
                }
                publish(teacherId, phase)
            } catch (e: CancellationException) {
                publish(teacherId, SyncPhase.PENDING)
                throw e
            } catch (e: Exception) {
                val error = when (e) {
                    is DriveAuthException -> SyncError.AUTHORIZATION
                    is WrongAccountException -> SyncError.WRONG_ACCOUNT
                    is WrongKeyException -> SyncError.WRONG_RECOVERY_CODE
                    is CorruptBackupException -> SyncError.CORRUPT_BACKUP
                    is AppTooOldException -> SyncError.APP_TOO_OLD
                    is IOException -> SyncError.NETWORK
                    else -> SyncError.UNKNOWN
                }
                publish(teacherId, SyncPhase.FAILED, error)
            }
        }
}
