package com.mualimi.app.data.backup.core

/** A published cloud backup. [revision] is unique per upload; [version] increases by one each time. */
data class RemoteBackup(
    val fileId: String,
    val revision: String,
    val version: Long,
    val createdAt: Long,
    val schemaVersion: Int,
)

interface CloudStore {
    /** Newest completely published backup, or null. */
    suspend fun latest(teacherKey: String): RemoteBackup?

    /**
     * Uploads under a temporary name, verifies, then publishes. Returns null without publishing
     * if the newest revision is no longer [expectedRevision].
     */
    suspend fun upload(
        teacherKey: String,
        data: ByteArray,
        revision: String,
        version: Long,
        schemaVersion: Int,
        expectedRevision: String?,
    ): RemoteBackup?

    suspend fun download(backup: RemoteBackup): ByteArray
}

interface LocalData {
    val schemaVersion: Int
    /** True once there is teaching data (profile and settings alone do not count). */
    suspend fun hasUserData(): Boolean
    /** A consistent copy of the database and the change number it contains. */
    suspend fun snapshot(): Snapshot
    /** Validates and atomically installs [database]; on failure the old data stays. */
    suspend fun replace(database: ByteArray)
}

class Snapshot(val bytes: ByteArray, val change: Long)

data class SyncState(
    val localChange: Long = 0,
    val uploadedChange: Long = 0,
    /** Cloud revision this install last uploaded or restored. */
    val knownRevision: String? = null,
    /** Revision being uploaded; recognises an upload whose response was lost. */
    val pendingRevision: String? = null,
    val pendingChange: Long = 0,
    val lastBackupAt: Long? = null,
)

interface SyncStateStore {
    fun read(): SyncState
    fun update(transform: (SyncState) -> SyncState)
}

sealed interface SyncOutcome {
    data object Uploaded : SyncOutcome
    data object UpToDate : SyncOutcome
    data object RestoreAvailable : SyncOutcome
    data object Conflict : SyncOutcome
    data object Restored : SyncOutcome
    data object NothingToRestore : SyncOutcome
}

class AppTooOldException : Exception("Backup was written by a newer app version")

/** Single-writer strategy. Callers must serialise calls per teacher. */
class SyncEngine(
    private val teacherId: String,
    private val cloud: CloudStore,
    private val local: LocalData,
    private val state: SyncStateStore,
    private val key: () -> ByteArray,
    private val newRevision: () -> String,
    private val now: () -> Long,
) {
    private val teacherKey = sha256Hex(teacherId)

    suspend fun backup(overwriteCloud: Boolean = false): SyncOutcome {
        val remote = cloud.latest(teacherKey)
        var current = state.read()

        if (remote != null && remote.revision == current.pendingRevision) {
            val change = current.pendingChange
            val revision = remote.revision
            state.update { it.copy(knownRevision = revision, uploadedChange = change, pendingRevision = null) }
            current = state.read()
        }

        if (remote != null && remote.revision != current.knownRevision && !overwriteCloud) {
            return if (local.hasUserData()) SyncOutcome.Conflict else SyncOutcome.RestoreAvailable
        }
        val dirty = current.localChange > current.uploadedChange
        if (remote != null && !dirty && !overwriteCloud) return SyncOutcome.UpToDate
        // Nothing worth saving yet (fresh install, no cloud copy).
        if (remote == null && !dirty && !local.hasUserData()) return SyncOutcome.UpToDate

        val snapshot = local.snapshot()
        val revision = newRevision()
        state.update { it.copy(pendingRevision = revision, pendingChange = snapshot.change) }
        cloud.upload(
            teacherKey = teacherKey,
            data = BackupCodec.encrypt(snapshot.bytes, key(), teacherId),
            revision = revision,
            version = (remote?.version ?: 0) + 1,
            schemaVersion = local.schemaVersion,
            expectedRevision = remote?.revision,
        ) ?: return SyncOutcome.Conflict
        state.update {
            it.copy(knownRevision = revision, uploadedChange = snapshot.change, pendingRevision = null, lastBackupAt = now())
        }
        return SyncOutcome.Uploaded
    }

    /** [recoveryKey] overrides the device key (new device). The caller stores it after success. */
    suspend fun restore(recoveryKey: ByteArray? = null): SyncOutcome {
        val remote = cloud.latest(teacherKey) ?: return SyncOutcome.NothingToRestore
        if (remote.schemaVersion > local.schemaVersion) throw AppTooOldException()
        val database = BackupCodec.decrypt(cloud.download(remote), recoveryKey ?: key(), teacherId)
        local.replace(database)
        state.update {
            it.copy(
                knownRevision = remote.revision,
                uploadedChange = it.localChange,
                pendingRevision = null,
                lastBackupAt = remote.createdAt,
            )
        }
        return SyncOutcome.Restored
    }
}
