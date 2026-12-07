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
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mualimi.app.R
import com.mualimi.app.domain.model.Teacher
import com.mualimi.app.presentation.features.home.HomeScreen
import com.mualimi.app.presentation.features.schedule.BusyEditScreen
import com.mualimi.app.presentation.features.schedule.LessonEditScreen
import com.mualimi.app.presentation.features.settings.BackupScreen
import com.mualimi.app.presentation.features.settings.LocationsScreen
import com.mualimi.app.presentation.features.students.StudentDetailScreen
import com.mualimi.app.presentation.features.students.StudentFormScreen
import androidx.navigation.NavType
import androidx.navigation.navArgument
import java.time.LocalDate
import com.mualimi.app.presentation.features.payments.PaymentsScreen
import com.mualimi.app.presentation.features.schedule.ScheduleScreen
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

/** Sub-screen routes (inside the tabs) and helpers deciding the bottom bar / selected tab. */
object FeatureRoutes {
    const val LESSON = "lesson/{id}/{date}"
    const val BUSY = "busy/{id}/{date}"
    const val LOCATIONS = "locations"
    const val STUDENT = "student/{id}"
    const val STUDENT_FORM = "student_form/{id}"
    const val BACKUP = "backup"

    fun lesson(id: String = "new", date: LocalDate = LocalDate.now()) = "lesson/$id/$date"
    fun busy(id: String = "new", date: LocalDate = LocalDate.now()) = "busy/$id/$date"
    fun student(id: String) = "student/$id"
    fun studentForm(id: String = "new") = "student_form/$id"

    fun tabFor(route: String?): MainDestination? = when {
        route == null -> null
        route == MainDestination.Home.route -> MainDestination.Home
        route == MainDestination.Schedule.route || route.startsWith("lesson") || route.startsWith("busy") -> MainDestination.Schedule
        route.startsWith("student") -> MainDestination.Students
        route == MainDestination.Payments.route -> MainDestination.Payments
        route == MainDestination.Settings.route || route == LOCATIONS || route == BACKUP -> MainDestination.Settings
        else -> null
    }

    /** Bottom bar on the five tabs and on student details; hidden on forms (as in the design). */
    fun showBottomBar(route: String?): Boolean =
        MainDestination.entries.any { it.route == route } || route == STUDENT
}

/**
 * Authenticated shell: bottom navigation + nested NavHost.
 * [graph] defaults to the real [MainNavGraph]; tests can supply a lightweight one.
 */
@Composable
fun MainShell(
    teacher: Teacher,
    onSignOut: () -> Unit,
    navController: NavHostController = rememberNavController(),
    graph: @Composable (NavHostController, Modifier) -> Unit = { nc, m -> MainNavGraph(nc, teacher, onSignOut, m) },
) {
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    Scaffold(
        containerColor = AppColors.Background,
        contentWindowInsets = WindowInsets(0),
        bottomBar = { if (FeatureRoutes.showBottomBar(route) || route == null) MainBottomBar(navController, route) },
    ) { padding -> graph(navController, Modifier.padding(padding)) }
}

@Composable
fun MainNavGraph(
    navController: NavHostController,
    teacher: Teacher,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nav = navController
    fun date(arg: String?) = arg?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
    NavHost(nav, startDestination = MainDestination.Home.route, modifier = modifier) {
        composable(MainDestination.Home.route) {
            HomeScreen(teacher, onAddLesson = { nav.navigate(FeatureRoutes.lesson()) }, onAddBusy = { nav.navigate(FeatureRoutes.busy()) })
        }
        composable(MainDestination.Schedule.route) {
            ScheduleScreen(
                onAddLesson = { nav.navigate(FeatureRoutes.lesson(date = it)) },
                onAddBusy = { nav.navigate(FeatureRoutes.busy(date = it)) },
                onOpenLesson = { nav.navigate(FeatureRoutes.lesson(it)) },
                onOpenBusy = { nav.navigate(FeatureRoutes.busy(it)) },
            )
        }
        composable(MainDestination.Students.route) {
            StudentsScreen(onOpen = { nav.navigate(FeatureRoutes.student(it)) }, onAdd = { nav.navigate(FeatureRoutes.studentForm()) })
        }
        composable(MainDestination.Payments.route) { PaymentsScreen(onOpenStudent = { nav.navigate(FeatureRoutes.student(it)) }) }
        composable(MainDestination.Settings.route) {
            SettingsScreen(teacher, onSignOut, onOpenLocations = { nav.navigate(FeatureRoutes.LOCATIONS) }, onOpenBackup = { nav.navigate(FeatureRoutes.BACKUP) })
        }
        composable(FeatureRoutes.LESSON, listOf(navArgument("id") { type = NavType.StringType }, navArgument("date") { type = NavType.StringType })) {
            LessonEditScreen(teacher.defaultMeetingLink, onBack = { nav.popBackStack() }, onManageLocations = { nav.navigate(FeatureRoutes.LOCATIONS) })
        }
        composable(FeatureRoutes.BUSY, listOf(navArgument("id") { type = NavType.StringType }, navArgument("date") { type = NavType.StringType })) { e ->
            BusyEditScreen(e.arguments?.getString("id")?.takeIf { it != "new" }, date(e.arguments?.getString("date")), onBack = { nav.popBackStack() })
        }
        composable(FeatureRoutes.LOCATIONS) { LocationsScreen(onBack = { nav.popBackStack() }) }
        composable(FeatureRoutes.STUDENT, listOf(navArgument("id") { type = NavType.StringType })) { e ->
            val id = e.arguments?.getString("id").orEmpty()
            StudentDetailScreen(id, onBack = { nav.popBackStack() }, onEdit = { nav.navigate(FeatureRoutes.studentForm(id)) })
        }
        composable(FeatureRoutes.STUDENT_FORM, listOf(navArgument("id") { type = NavType.StringType })) { e ->
            StudentFormScreen(e.arguments?.getString("id")?.takeIf { it != "new" }, onBack = { nav.popBackStack() })
        }
        composable(FeatureRoutes.BACKUP) { BackupScreen(onBack = { nav.popBackStack() }) }
    }
}

@Composable
private fun MainBottomBar(navController: NavHostController, route: String?) {
    val selectedTab = FeatureRoutes.tabFor(route)
    Column {
        HorizontalDivider(color = AppColors.Border)
        NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
            MainDestination.entries.forEach { dest ->
                NavigationBarItem(
                    selected = selectedTab == dest,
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
