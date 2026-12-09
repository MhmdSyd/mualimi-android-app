package com.teacherapp.muallimi.data

import android.content.Context
import androidx.work.*
import com.teacherapp.muallimi.google.DriveClient
import com.teacherapp.muallimi.google.GoogleBridge
import com.teacherapp.muallimi.google.GoogleException
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

/** Nightly automatic backup: uploads the latest ENCRYPTED snapshot written by the app to the teacher's own Google Drive. */
class BackupWorker(ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
    companion object {
        const val PREFS = "muallimi"
        const val SNAPSHOT = "backup-snapshot.json"
        private const val UNIQUE = "muallimi-auto-backup"

        fun schedule(c: Context, hour: Int) {
            val cal = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 10); set(Calendar.SECOND, 0) }
            if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1)
            val req = PeriodicWorkRequestBuilder<BackupWorker>(24, TimeUnit.HOURS).setInitialDelay(cal.timeInMillis - System.currentTimeMillis(), TimeUnit.MILLISECONDS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(c).enqueueUniquePeriodicWork(UNIQUE, ExistingPeriodicWorkPolicy.UPDATE, req)
        }

        fun cancel(c: Context) { WorkManager.getInstance(c).cancelUniqueWork(UNIQUE) }
    }

    override fun doWork(): Result {
        val ctx = applicationContext
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!p.getBoolean("auto", false)) return Result.success()
        val f = File(ctx.filesDir, SNAPSHOT)
        if (!f.exists()) return Result.success()
        return try {
            val json = f.readText(Charsets.UTF_8)
            if (!json.contains("\"enc\":\"AES-256-GCM\"")) return Result.success()      // safety net: only encrypted snapshots may ever leave the phone
            val token = GoogleBridge.silentToken(ctx, p.getString("email", "") ?: "")
            DriveClient.upload(token, json)
            p.edit().putString("last", SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).format(Date())).remove("error").apply()
            Result.success()
        } catch (e: GoogleException) {
            if (e.code == "NEEDS_CONSENT") { p.edit().putString("error", "انتهى تصريح Google. افتح التطبيق وسجّل الخروج ثم ادخل بحساب Google مرة أخرى.").apply(); Result.success() }
            else { p.edit().putString("error", (e.message ?: "").take(200)).apply(); Result.success() }
        } catch (e: IOException) {                                                       // no network etc.
            if (runAttemptCount < 3) Result.retry() else { p.edit().putString("error", "تعذر الاتصال بـ Google Drive").apply(); Result.success() }
        } catch (e: Exception) { p.edit().putString("error", (e.message ?: "").take(200)).apply(); Result.success() }
    }
}
