package com.mualimi.app.data.backup

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.mualimi.app.data.backup.core.sha256Hex
import com.mualimi.app.data.repository.ChangeTracker
import com.mualimi.app.domain.backup.SyncError
import com.mualimi.app.domain.backup.SyncPhase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Queues backups in WorkManager: survives process death, waits for network, retries with backoff. */
@Singleton
class BackupScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    /**
     * The automatic backup: once a day (needs network). KEEP leaves an already scheduled daily job untouched,
     * so calling this on every app start does not postpone or duplicate it. Manual backups use [request].
     */
    fun scheduleDaily(teacherId: String) {
        val work = PeriodicWorkRequestBuilder<BackupWorker>(24, TimeUnit.HOURS)
            .setInputData(workDataOf(BackupWorker.TEACHER to teacherId))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "backup_daily_${sha256Hex(teacherId).take(32)}", ExistingPeriodicWorkPolicy.KEEP, work,
        )
    }

    fun request(teacherId: String, delaySeconds: Long = 0) {
        val work = OneTimeWorkRequestBuilder<BackupWorker>()
            .setInputData(workDataOf(BackupWorker.TEACHER to teacherId))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        // Appending never cancels a running upload; a redundant run finds nothing to do.
        WorkManager.getInstance(context).enqueueUniqueWork(
            "backup_${sha256Hex(teacherId).take(32)}", ExistingWorkPolicy.APPEND_OR_REPLACE, work,
        )
    }
}

@Singleton
class BackupChangeTracker @Inject constructor(
    private val backups: DefaultBackupRepository,
    private val scheduler: BackupScheduler,
) : ChangeTracker {
    override fun onDataChanged(teacherId: String) {
        // Only remember that something changed; the daily job (or the "Backup now" button) uploads it.
        backups.markChanged(teacherId)
    }
}

class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun backups(): DefaultBackupRepository
    }

    override suspend fun doWork(): Result {
        val teacherId = inputData.getString(TEACHER) ?: return Result.failure()
        val status = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java)
            .backups().backupNow(teacherId)
        val transient = status.phase == SyncPhase.FAILED &&
            (status.error == SyncError.NETWORK || status.error == SyncError.UNKNOWN)
        // success() for permanent problems so that appended requests are not poisoned; status shows them.
        return if (transient && runAttemptCount < 8) Result.retry() else Result.success()
    }

    companion object { const val TEACHER = "teacherId" }
}
