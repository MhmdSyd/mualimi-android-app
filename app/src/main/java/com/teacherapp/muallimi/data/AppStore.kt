package com.teacherapp.muallimi.data

import android.content.Context
import com.teacherapp.muallimi.domain.Db
import com.teacherapp.muallimi.domain.DbJson
import com.teacherapp.muallimi.domain.Repo
import kotlinx.coroutines.*
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

/**
 * Owns the database file (app-private storage) and the single thread every data operation runs on.
 * The JSON document has the same shape as the old (Capacitor) app's localStorage document.
 */
class AppStore(context: Context, private val token: () -> Int = { 0 }) {
    private val file = File(context.filesDir, "muallimi_db.json")
    private val dispatcher: CoroutineDispatcher = Executors.newSingleThreadExecutor { r -> Thread(r, "muallimi-db") }.asCoroutineDispatcher()
    private lateinit var repo: Repo
    private var started = false
    private val scope = CoroutineScope(dispatcher + SupervisorJob())
    private var snapJob: Job? = null
    private var dirty = false
    private val snapFile = File(context.filesDir, BackupWorker.SNAPSHOT)

    private fun write(db: Db) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(DbJson.toJson(db), Charsets.UTF_8)
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }   // atomic replace: a crash never leaves half a file
        dirty = true
    }

    private fun load(): Db = try {
        if (file.exists()) DbJson.fromJson(file.readText(Charsets.UTF_8)) else Db()
    } catch (e: Exception) { Db() }

    /** Runs [block] on the data thread (first call opens the database and creates the built-in test account). */
    /** called (on the data thread) after an operation that changed the data - used to re-plan the meeting reminders */
    var onChanged: (() -> Unit)? = null

    suspend fun <T> run(notify: Boolean = true, block: Repo.() -> T): T = withContext(dispatcher) {
        if (!started) { repo = Repo(load(), ::write); repo.ensureStartup(); started = true }
        val t = token()
        if (t != 0 && repo.db.teachers.any { it.id == t }) repo.processLessons(t)   // counts finished lectures of "number of lessons" students, like every call in the web version
        val out = repo.block()
        if (dirty) { dirty = false; scheduleSnapshot(); if (notify) onChanged?.invoke() }
        out
    }

    /** encrypted snapshot for the nightly background backup, rewritten 2 s after the last change (nothing is written without a backup password) */
    private fun scheduleSnapshot() {
        snapJob?.cancel()
        snapJob = scope.launch {
            delay(2000)
            try {
                val text = repo.snapshotText()
                if (text == null) snapFile.delete()
                else { val tmp = File(snapFile.parentFile, snapFile.name + ".tmp"); tmp.writeText(text, Charsets.UTF_8); if (!tmp.renameTo(snapFile)) { snapFile.delete(); tmp.renameTo(snapFile) } }
            } catch (e: Exception) { /* ignore */ }
        }
    }
}
