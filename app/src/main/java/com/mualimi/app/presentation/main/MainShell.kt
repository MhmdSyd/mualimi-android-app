package com.mualimi.app.presentation.main

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.mualimi.app.presentation.features.students.StudentDetailScreen
import com.mualimi.app.presentation.features.students.StudentFormScreen
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mualimi.app.R
import com.mualimi.app.domain.model.Teacher
import com.mualimi.app.presentation.features.home.HomeScreen
import com.mualimi.app.presentation.features.payments.PaymentsScreen
import com.mualimi.app.presentation.features.schedule.ScheduleScreen
import com.mualimi.app.presentation.features.settings.BackupSection
import com.mualimi.app.presentation.features.settings.SettingsScreen
import com.mualimi.app.presentation.features.students.StudentsScreen
import com.mualimi.app.presentation.theme.AppColors

/** The five approved bottom-navigation sections (order = visual order). */
enum class MainDestination(val route: String, @StringRes val label: Int, val icon: ImageVector) {
    Home("home", R.string.nav_home, Icons.Outlined.Home),
    Schedule("schedule", R.string.nav_schedule, Icons.Outlined.CalendarMonth),
    Students("students", R.string.nav_students, Icons.Outlined.Groups),
    Payments("payments", R.string.nav_payments, Icons.Outlined.Payments),
    Settings("settings", R.string.nav_settings, Icons.Outlined.Settings),
}

/**
 * Authenticated shell: bottom navigation + nested NavHost.
 * Feature agents: replace the placeholder screen of your destination in [MainNavGraph] —
 * each destination lives in its own package under presentation/features/.
 */
/** Sub-screens opened from the tabs, and which tab owns them / whether the bottom bar stays visible. */
object FeatureRoutes {
    const val STUDENT = "student/{id}"
    const val STUDENT_FORM = "student_form/{id}"
    fun student(id: String) = "student/$id"
    fun studentForm(id: String = "new") = "student_form/$id"

    fun tabFor(route: String?): MainDestination? = when {
        route == null -> null
        route.startsWith("student") -> MainDestination.Students
        else -> MainDestination.entries.firstOrNull { it.route == route }
    }

    /** Tabs and student details keep the bottom bar; forms are full screen (as in the design). */
    fun showBottomBar(route: String?): Boolean = route == null || MainDestination.entries.any { it.route == route } || route == STUDENT
}

@Composable
fun MainShell(
    teacher: Teacher,
    onSignOut: () -> Unit,
    navController: NavHostController = rememberNavController(),
) {
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    Scaffold(
        containerColor = AppColors.Background,
        contentWindowInsets = WindowInsets(0),
        bottomBar = { if (FeatureRoutes.showBottomBar(route)) MainBottomBar(navController, route) },
    ) { padding ->
        MainNavGraph(navController, teacher, onSignOut, Modifier.padding(padding)) { BackupSection(teacher.uid) }
    }
}

@Composable
fun MainNavGraph(
    navController: NavHostController,
    teacher: Teacher,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    settingsSections: @Composable () -> Unit = {},
) {
    NavHost(navController, startDestination = MainDestination.Home.route, modifier = modifier) {
        composable(MainDestination.Home.route) { HomeScreen(teacher) }
        composable(MainDestination.Schedule.route) { ScheduleScreen() }
        composable(MainDestination.Students.route) {
            StudentsScreen(
                teacher,
                onOpen = { navController.navigate(FeatureRoutes.student(it)) },
                onAdd = { navController.navigate(FeatureRoutes.studentForm()) },
            )
        }
        composable(MainDestination.Payments.route) { PaymentsScreen(teacher) }
        composable(FeatureRoutes.STUDENT, listOf(navArgument("id") { type = NavType.StringType })) { e ->
            val id = e.arguments?.getString("id").orEmpty()
            StudentDetailScreen(
                teacher, id,
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate(FeatureRoutes.studentForm(id)) },
            )
        }
        composable(FeatureRoutes.STUDENT_FORM, listOf(navArgument("id") { type = NavType.StringType })) { e ->
            StudentFormScreen(teacher, e.arguments?.getString("id")?.takeIf { it != "new" }, onBack = { navController.popBackStack() })
        }
        composable(MainDestination.Settings.route) { SettingsScreen(teacher, onSignOut, settingsSections) }
    }
}

@Composable
private fun MainBottomBar(navController: NavHostController, route: String?) {
    val selectedTab = FeatureRoutes.tabFor(route)
    Column {
        HorizontalDivider(color = AppColors.Border)
        NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
            MainDestination.entries.forEach { dest ->
                val selected = selectedTab == dest
                NavigationBarItem(
                    selected = selected,
                    onClick = {
                        navController.navigate(dest.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = { Icon(dest.icon, contentDescription = null) },
                    label = { Text(stringResource(dest.label), style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.testTag("nav_${dest.route}"),
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AppColors.Primary, selectedTextColor = AppColors.Primary,
                        unselectedIconColor = AppColors.TextMuted, unselectedTextColor = AppColors.TextMuted,
                        indicatorColor = Color.Transparent,
                    ),
                )
            }
        }
    }
}
