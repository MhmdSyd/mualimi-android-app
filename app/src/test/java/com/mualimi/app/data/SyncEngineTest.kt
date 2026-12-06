package com.mualimi.app.data

import com.mualimi.app.data.backup.core.AppTooOldException
import com.mualimi.app.data.backup.core.DriveAuthException
import com.mualimi.app.data.backup.core.DriveCloudStore
import com.mualimi.app.data.backup.core.HttpResponse
import com.mualimi.app.data.backup.core.LocalData
import com.mualimi.app.data.backup.core.RecoveryCode
import com.mualimi.app.data.backup.core.Snapshot
import com.mualimi.app.data.backup.core.SyncEngine
import com.mualimi.app.data.backup.core.SyncOutcome
import com.mualimi.app.data.backup.core.SyncState
import com.mualimi.app.data.backup.core.SyncStateStore
import com.mualimi.app.data.backup.core.WrongKeyException
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SyncEngineTest {
    private val drive = FakeDrive()
    private val key = RecoveryCode.newKey()

    private inner class Device(var content: String = "", override val schemaVersion: Int = 1) : LocalData, SyncStateStore {
        var state = SyncState()
        val engine = SyncEngine(
            "t1", DriveCloudStore(drive) { "token" }, this, this, { key }, { UUID.randomUUID().toString() }, { 1000L },
        )

        fun edit(value: String) {
            content = value
            state = state.copy(localChange = state.localChange + 1)
        }

        override suspend fun hasUserData() = content.isNotEmpty()
        override suspend fun snapshot() = Snapshot(content.toByteArray(), state.localChange)
        override suspend fun replace(database: ByteArray) { content = String(database) }
        override fun read() = state
        override fun update(transform: (SyncState) -> SyncState) { state = transform(state) }

        fun backup(force: Boolean = false) = runBlocking { engine.backup(force) }
        fun restore(recovery: ByteArray? = null) = runBlocking { engine.restore(recovery) }
    }

    @Test fun uploadsOnceThenReportsUpToDate() {
        val a = Device().apply { edit("v1") }
        assertEquals(SyncOutcome.Uploaded, a.backup())
        assertEquals(SyncOutcome.UpToDate, a.backup())
        assertEquals(1, drive.published().size)
    }

    @Test fun keepsOnlyTwoVersions() {
        val a = Device()
        repeat(4) { a.edit("v$it"); a.backup() }
        assertEquals(listOf("3", "4"), drive.published().map { it.props.get("version").asString })
    }

    @Test fun newDeviceIsOfferedRestoreAndGetsData() {
        Device().apply { edit("students") }.backup()
        val b = Device()
        assertEquals(SyncOutcome.RestoreAvailable, b.backup())
        assertEquals(SyncOutcome.Restored, b.restore(key))
        assertEquals("students", b.content)
        assertEquals(SyncOutcome.UpToDate, b.backup())
    }

    @Test fun staleDeviceNeverOverwritesNewerCloudData() {
        val a = Device().apply { edit("a1") }
        a.backup()
        val b = Device()
        b.restore()
        b.edit("b2")
        assertEquals(SyncOutcome.Uploaded, b.backup())
        a.edit("a-stale")
        assertEquals(SyncOutcome.Conflict, a.backup())
        a.restore()
        assertEquals("b2", a.content)
    }

    @Test fun conflictCanBeResolvedByKeepingThisDevice() {
        Device().apply { edit("cloud") }.backup()
        val b = Device().apply { edit("mine") }
        assertEquals(SyncOutcome.Conflict, b.backup())
        assertEquals(SyncOutcome.Uploaded, b.backup(force = true))
        assertEquals("mine", Device().also { it.restore() }.content)
    }

    @Test fun offlineChangeStaysPendingAndUploadsLater() {
        val a = Device().apply { edit("v1") }
        drive.failBefore = { true }
        assertThrows(IOException::class.java) { a.backup() }
        assertEquals(0L, a.state.uploadedChange)
        drive.failBefore = { false }
        assertEquals(SyncOutcome.Uploaded, a.backup())
    }

    @Test fun interruptedUploadLeavesOldBackupIntact() {
        val a = Device().apply { edit("good") }
        a.backup()
        a.edit("next")
        drive.failBefore = { it.method == "PATCH" }
        assertThrows(IOException::class.java) { a.backup() }
        drive.failBefore = { false }
        assertEquals("good", Device().also { it.restore() }.content)
        assertEquals(SyncOutcome.Uploaded, a.backup())
        assertEquals(0, drive.files.values.count { it.name.endsWith(".tmp") })
    }

    @Test fun incompleteUploadIsNeverPublished() {
        drive.corruptUploads = true
        val a = Device().apply { edit("v1") }
        assertThrows(IOException::class.java) { a.backup() }
        assertEquals(0, drive.published().size)
    }

    @Test fun lostResponseDoesNotCauseDuplicateOrFalseConflict() {
        val a = Device().apply { edit("v1") }
        drive.failAfter = { it.method == "PATCH" }
        assertThrows(IOException::class.java) { a.backup() }
        drive.failAfter = { false }
        assertEquals(SyncOutcome.UpToDate, a.backup())
        assertEquals(1, drive.published().size)
    }

    @Test fun wrongRecoveryCodeLeavesLocalData() {
        Device().apply { edit("cloud") }.backup()
        val b = Device(content = "local")
        assertThrows(WrongKeyException::class.java) { b.restore(RecoveryCode.newKey()) }
        assertEquals("local", b.content)
    }

    @Test fun newerSchemaIsRejected() {
        Device(schemaVersion = 2).apply { edit("v") }.backup()
        assertThrows(AppTooOldException::class.java) { Device(schemaVersion = 1).restore() }
    }

    @Test fun expiredTokenIsAnAuthError() {
        val store = DriveCloudStore({ HttpResponse(401) }) { "old" }
        assertThrows(DriveAuthException::class.java) { runBlocking { store.latest("k") } }
    }
}
