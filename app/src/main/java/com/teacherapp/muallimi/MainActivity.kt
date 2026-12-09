package com.teacherapp.muallimi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.teacherapp.muallimi.ui.MuApp
import com.teacherapp.muallimi.ui.MuTheme

class MainActivity : ComponentActivity() {
    private var permDone: (() -> Unit)? = null
    private val notifLauncher = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { permDone?.invoke(); permDone = null }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        app.requestNotifPermission = { done ->
            if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                permDone = done; notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            } else done()
        }
        val app = application as MuallimiApp
        app.google = com.teacherapp.muallimi.google.GoogleBridge(this)   // registers the consent-screen launcher (must happen before the activity starts)
        setContent { MuTheme { MuApp(app) } }
    }
}
