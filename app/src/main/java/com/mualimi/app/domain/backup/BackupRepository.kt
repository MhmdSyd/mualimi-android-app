package com.mualimi.app.domain.backup

import kotlinx.coroutines.flow.Flow

enum class SyncPhase {
    /** Drive access not granted yet. */
    NOT_CONNECTED,
    IDLE,
    PENDING,
    SYNCING,
    UP_TO_DATE,
    /** A cloud backup exists and this device has no data yet. */
    RESTORE_AVAILABLE,
    /** Cloud was written by another install and this device has data too. */
    CONFLICT,
    FAILED,
}

enum class SyncError { NETWORK, AUTHORIZATION, WRONG_ACCOUNT, WRONG_RECOVERY_CODE, CORRUPT_BACKUP, APP_TOO_OLD, UNKNOWN }

data class SyncStatus(
    val phase: SyncPhase = SyncPhase.NOT_CONNECTED,
    val lastBackupAt: Long? = null,
    val error: SyncError? = null,
)

interface BackupRepository {
    fun observeStatus(teacherId: String): Flow<SyncStatus>

    /** Marks Drive access as granted by the teacher (call after the consent screen succeeds). */
    suspend fun enable(teacherId: String)

    /** Secret needed to restore on another device. Created on first use. */
    suspend fun recoveryCode(teacherId: String): String

    /** Uploads if there is something to upload. Never overwrites a cloud backup this device has not seen. */
    suspend fun backupNow(teacherId: String): SyncStatus

    /** Conflict resolution "keep this device": replaces the cloud backup with local data. */
    suspend fun overwriteCloud(teacherId: String): SyncStatus

    /** Replaces local data with the cloud backup. [recoveryCode] is needed on a new device. */
    suspend fun restore(teacherId: String, recoveryCode: String?): SyncStatus
}
