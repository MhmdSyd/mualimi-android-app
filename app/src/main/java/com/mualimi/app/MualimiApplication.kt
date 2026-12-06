package com.mualimi.app

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp
import com.mualimi.app.data.backup.BackupScheduler
import com.mualimi.app.domain.repository.AuthenticationRepository
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@HiltAndroidApp
class MualimiApplication : Application() {
    @Inject lateinit var auth: Provider<AuthenticationRepository>
    @Inject lateinit var backupScheduler: BackupScheduler

    override fun onCreate() {
        super.onCreate()
        if (FirebaseApp.getApps(this).isEmpty()) {
            Log.w("Mualimi", "Firebase is not configured: add app/google-services.json (see docs/FIREBASE_SETUP.md)")
            return
        }
        // Backup on application start (the worker does nothing until Drive is connected).
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            val user = auth.get().currentUser.filterNotNull().first()
            backupScheduler.request(user.uid)
        }
    }
}
