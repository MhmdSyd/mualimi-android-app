package com.mualimi.app

import android.app.Application
import com.mualimi.app.data.backup.BackupScheduler
import com.mualimi.app.domain.repository.AuthenticationRepository
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@HiltAndroidApp
class MualimiApplication : Application() {
    @Inject lateinit var auth: Provider<AuthenticationRepository>
    @Inject lateinit var backupScheduler: BackupScheduler

    override fun onCreate() {
        super.onCreate()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            auth.get().currentUser.filterNotNull().collectLatest { user ->
                // The only automatic backup: once a day. (The worker does nothing until Drive is connected.)
                backupScheduler.scheduleDaily(user.uid)
            }
        }
    }
}
