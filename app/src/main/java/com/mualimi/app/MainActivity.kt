package com.mualimi.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mualimi.app.presentation.SessionViewModel
import com.mualimi.app.presentation.navigation.AppNavHost
import com.mualimi.app.presentation.theme.AppColors
import com.mualimi.app.presentation.theme.MualimiTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.parseColor("#0F766E")),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.WHITE, AndroidColor.WHITE),
        )
        setContent { MualimiTheme { MualimiRoot() } }
    }
}

@Composable
private fun MualimiRoot(viewModel: SessionViewModel = hiltViewModel()) {
    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(AppColors.Background)) {
        // Paint the status-bar area teal on every screen (screens themselves never pad the top).
        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(AppColors.Primary))
        Box(Modifier.weight(1f)) { AppNavHost(sessionState = session, onSignOut = viewModel::signOut) }
    }
}
