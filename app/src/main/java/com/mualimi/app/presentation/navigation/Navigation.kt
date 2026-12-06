package com.mualimi.app.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mualimi.app.core.ui.LoadingContent
import com.mualimi.app.domain.model.SessionState
import com.mualimi.app.domain.model.Teacher
import com.mualimi.app.presentation.login.LoginScreen
import com.mualimi.app.presentation.main.MainShell
import com.mualimi.app.presentation.profile.ProfileSetupScreen

/** Top-level routes (auth flow). Bottom-tab routes live in [com.mualimi.app.presentation.main.MainDestination]. */
object Routes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val PROFILE_SETUP = "profile_setup"
    const val MAIN = "main"
}

/** Pure mapping from session to destination: returning teachers go straight to the dashboard. */
fun SessionState.toRoute(): String = when (this) {
    SessionState.Loading -> Routes.SPLASH
    SessionState.SignedOut -> Routes.LOGIN
    is SessionState.NeedsProfile -> Routes.PROFILE_SETUP
    is SessionState.SignedIn -> Routes.MAIN
}

@Composable
fun AppNavHost(
    sessionState: SessionState,
    onSignOut: () -> Unit,
    navController: NavHostController = rememberNavController(),
) {
    // Keep the last teacher so the dashboard doesn't blank out during the sign-out transition.
    var lastTeacher by remember { mutableStateOf<Teacher?>(null) }
    val teacher = (sessionState as? SessionState.SignedIn)?.teacher ?: lastTeacher
    SideEffect { lastTeacher = teacher }

    NavHost(navController = navController, startDestination = Routes.SPLASH) {
        composable(Routes.SPLASH) { LoadingContent() }
        composable(Routes.LOGIN) { LoginScreen() }
        composable(Routes.PROFILE_SETUP) { ProfileSetupScreen() }
        composable(Routes.MAIN) {
            if (teacher != null) MainShell(teacher = teacher, onSignOut = onSignOut) else LoadingContent()
        }
    }

    val target = sessionState.toRoute()
    LaunchedEffect(target) {
        if (navController.currentDestination?.route != target) {
            navController.navigate(target) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }
}
