package com.mualimi.app.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.withTransaction
import com.mualimi.app.data.backup.core.CorruptBackupException
import com.mualimi.app.data.backup.core.LocalData
import com.mualimi.app.data.backup.core.Snapshot
import com.mualimi.app.data.backup.core.SyncStateStore
import com.mualimi.app.data.backup.core.sha256Hex
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * One database file per teacher account. All writes, snapshots and restores of a teacher go
 * through the same lock, so a snapshot never sees a half-written database.
 */
@Singleton
class TeacherDatabases @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private class Slot {
        val lock = Mutex()
        /** Bumped after a restore so that observers move to the new database. */
        val generation = MutableStateFlow(0)
        @Volatile var database: AppDatabase? = null
    }

    private val slots = ConcurrentHashMap<String, Slot>()

    private fun slot(teacherId: String): Slot {
        require(teacherId.isNotBlank())
        return slots.getOrPut(teacherId) { Slot() }
    }

    fun fileName(teacherId: String) = "mualimi_${sha256Hex(teacherId).take(32)}.db"

    private fun file(teacherId: String): File = context.getDatabasePath(fileName(teacherId))

    private fun open(teacherId: String): AppDatabase {
        val slot = slot(teacherId)
        slot.database?.let { return it }
        return synchronized(slot) {
            slot.database ?: run {
                recoverInterruptedRestore(file(teacherId))
                Room.databaseBuilder(context, AppDatabase::class.java, fileName(teacherId))
                    .addMigrations(*AppDatabase.MIGRATIONS)
                    .build()
                    .also { slot.database = it }
            }
        }
    }

    private fun recoverInterruptedRestore(target: File) {
        val previous = File(target.path + ".previous")
        if (!target.exists() && previous.exists()) previous.renameTo(target)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun <T> observe(teacherId: String, query: (AppDatabase) -> Flow<T>): Flow<T> =
        slot(teacherId).generation.flatMapLatest { query(open(teacherId)) }

    suspend fun <T> write(teacherId: String, block: suspend (AppDatabase) -> T): T =
        slot(teacherId).lock.withLock {
            val db = open(teacherId)
            db.withTransaction { block(db) }
        }

    suspend fun close(teacherId: String) = slot(teacherId).lock.withLock {
        slot(teacherId).database?.close()
        slot(teacherId).database = null
    }

    fun localData(teacherId: String, state: SyncStateStore): LocalData = object : LocalData {
        override val schemaVersion = AppDatabase.VERSION

        override suspend fun hasUserData(): Boolean = withContext(Dispatchers.IO) {
            open(teacherId).openHelper.writableDatabase.query(
                "SELECT EXISTS(SELECT 1 FROM students) OR EXISTS(SELECT 1 FROM lectures) OR " +
                    "EXISTS(SELECT 1 FROM busy_slots) OR EXISTS(SELECT 1 FROM meeting_links)",
            ).use { it.moveToFirst() && it.getInt(0) == 1 }
        }

        override suspend fun snapshot(): Snapshot = withContext(Dispatchers.IO) {
            slot(teacherId).lock.withLock {
                open(teacherId).openHelper.writableDatabase // ensure the file exists
                val source = file(teacherId)
                val dir = File(context.cacheDir, "snapshot_${fileName(teacherId)}")
                dir.deleteRecursively()
                check(dir.mkdirs())
                try {
                    // Commits may still live in the WAL: copy both while writers are locked out,
                    // then merge them in the private copy.
                    val copy = File(dir, "snapshot.db")
                    source.copyTo(copy)
                    val wal = File(source.path + "-wal")
                    if (wal.exists()) wal.copyTo(File(copy.path + "-wal"))
                    SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                        db.rawQuery("PRAGMA journal_mode=DELETE", null).use { it.moveToFirst() }
                        requireHealthy(db, teacherId)
                    }
                    Snapshot(copy.readBytes(), state.read().localChange)
                } finally {
                    dir.deleteRecursively()
                }
            }
        }

        override suspend fun replace(database: ByteArray): Unit = withContext(Dispatchers.IO) {
            val slot = slot(teacherId)
            slot.lock.withLock {
                val target = file(teacherId)
                target.parentFile?.mkdirs()
                val incoming = File(target.path + ".incoming")
                val previous = File(target.path + ".previous")
                try {
                    incoming.writeBytes(database)
                    try {
                        SQLiteDatabase.openDatabase(incoming.path, null, SQLiteDatabase.OPEN_READWRITE).use {
                            requireHealthy(it, teacherId)
                        }
                    } catch (e: android.database.sqlite.SQLiteException) {
                        throw CorruptBackupException("Backup is not a valid database")
                    }
                    synchronized(slot) {
                        slot.database?.close() // closing also checkpoints the WAL
                        slot.database = null
                        previous.delete()
                        if (target.exists()) check(target.renameTo(previous)) { "Could not set current data aside" }
                        listOf("-wal", "-shm", "-journal").forEach { File(target.path + it).delete() }
                        if (!incoming.renameTo(target)) {
                            previous.renameTo(target)
                            error("Could not install restored data")
                        }
                    }
                    slot.generation.value += 1
                } finally {
                    listOf("", "-wal", "-shm", "-journal").forEach { File(incoming.path + it).delete() }
                }
            }
        }
    }

    private fun requireHealthy(db: SQLiteDatabase, teacherId: String) {
        val ok = db.rawQuery("PRAGMA integrity_check", null).use { it.moveToFirst() && it.getString(0) == "ok" }
        if (!ok) throw CorruptBackupException("Database integrity check failed")
        if (db.version !in 1..AppDatabase.VERSION) throw CorruptBackupException("Unsupported schema version")
        val foreign = db.rawQuery("SELECT COUNT(*) FROM teachers WHERE id != ?", arrayOf(teacherId))
            .use { it.moveToFirst() && it.getInt(0) > 0 }
        if (foreign) throw CorruptBackupException("Backup belongs to another teacher")
    }
}
