package com.teacherapp.muallimi.data

import android.content.Context
import com.teacherapp.muallimi.MuallimiApp
import com.teacherapp.muallimi.domain.ApiError
import com.teacherapp.muallimi.google.DriveClient

/** Google Drive backup operations (encrypted file in the teacher's own Drive) + the nightly worker switch. */
class BackupService(private val app: MuallimiApp) {
    private val prefs get() = app.getSharedPreferences(BackupWorker.PREFS, Context.MODE_PRIVATE)
    private val google get() = app.google ?: throw ApiError(400, "تسجيل الدخول بـ Google متاح في تطبيق الأندرويد فقط")

    class Remote(val exists: Boolean, val modified: String, val error: String = "")

    private suspend fun emailOf(tid: Int) = app.store.run { teacher(tid).email }

    /** merge what the background worker wrote (WorkManager) into the teacher record */
    suspend fun syncWorker() {
        val last = prefs.getString("last", "") ?: ""; val err = prefs.getString("error", "") ?: ""
        app.store.run { mergeWorkerStatus(last, err) }
    }

    suspend fun status(tid: Int): Pair<Boolean, com.teacherapp.muallimi.domain.Repo.BackupInfo> { syncWorker(); return true to app.store.run { backupStatus(tid) } }

    suspend fun remote(tid: Int): Remote = try {
        val email = emailOf(tid)
        val f = google.withDrive(email) { DriveClient.find(it) }
        Remote(f != null, f?.modified ?: "")
    } catch (e: ApiError) { Remote(false, "", e.message ?: "") }

    suspend fun backupNow(tid: Int): String {
        val payload = app.store.run { backupPayload(tid) }
        val email = emailOf(tid)
        google.withDrive(email) { DriveClient.upload(it, payload) }
        return app.store.run { val t = nowStamp(); markBackup(tid, t); t }
    }

    /** downloads the backup and replaces this teacher's data with it */
    suspend fun restore(tid: Int, password: String?) {
        val email = emailOf(tid)
        val text = google.withDrive(email) { DriveClient.download(it) } ?: throw ApiError(404, "لا توجد نسخة احتياطية على Google Drive")
        app.store.run { restoreBackupText(tid, text, password) }
    }

    suspend fun findForOffer(email: String): String? = try { google.withDrive(email) { DriveClient.find(it) }?.modified } catch (e: Exception) { null }

    suspend fun setAuto(tid: Int, on: Boolean) {
        val email = emailOf(tid)
        app.store.run { setAutoBackup(tid, on) }
        val e = prefs.edit().putBoolean("auto", on).putString("email", email)
        if (!on) e.remove("error")
        e.apply()
        if (on) BackupWorker.schedule(app, com.teacherapp.muallimi.domain.Repo.BACKUP_HOUR) else BackupWorker.cancel(app)
    }

    /** in-app catch-up: called at start and every 30 minutes */
    suspend fun autoBackupIfDue() {
        syncWorker()
        val t = app.store.run { autoBackupDue()?.let { it.id to it.email } } ?: return
        try { backupNow(t.first) } catch (e: Exception) { app.store.run { markBackupError(t.first, e.message ?: "") } }
    }
}
