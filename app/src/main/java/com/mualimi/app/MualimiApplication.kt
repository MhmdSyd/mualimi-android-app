package com.mualimi.app

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MualimiApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (FirebaseApp.getApps(this).isEmpty()) {
            Log.w("Mualimi", "Firebase is not configured: add app/google-services.json (see docs/FIREBASE_SETUP.md)")
        }
    }
}
