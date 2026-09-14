package com.hamdars.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

import com.hamdars.app.ui.ip.IpStatusBar
import com.hamdars.app.ui.screens.courses.CourseDetailScreen
import com.hamdars.app.ui.screens.courses.CoursesScreen
import com.hamdars.app.ui.screens.chelleh.ChellehDetailScreen
import com.hamdars.app.ui.screens.chelleh.ChellehWizardScreen
import com.hamdars.app.ui.screens.more.AboutScreen
import com.hamdars.app.ui.screens.more.BackupScreen
import com.hamdars.app.ui.screens.more.FixedBlocksScreen
import com.hamdars.app.ui.screens.more.HabitsScreen
import com.hamdars.app.ui.screens.more.SettingsScreen
import com.hamdars.app.ui.screens.more.WeeklyReportScreen
import com.hamdars.app.ui.screens.MoreScreen
import com.hamdars.app.ui.screens.TasksScreen
import com.hamdars.app.ui.screens.TodayScreen
import com.hamdars.app.ui.screens.pomodoro.PomodoroScreen
import com.hamdars.app.ui.screens.timetable.TimetableScreen

/** Bottom navigation destinations (Iranian-week aware, RTL handled by Compose). */
sealed class Tab(val route: String, val label: String, val icon: @Composable () -> Unit) {
    data object Today : Tab("today", "امروز", { Icon(Icons.Default.Home, null) })
    data object Timetable : Tab("timetable", "برنامه هفتگی", { Icon(Icons.Default.EventNote, null) })
    data object Tasks : Tab("tasks", "تسک‌ها", { Icon(Icons.Default.Checklist, null) })
    data object More : Tab("more", "بیشتر", { Icon(Icons.Default.MoreHoriz, null) })
}

private val tabs = listOf(Tab.Today, Tab.Timetable, Tab.Tasks, Tab.More)

/** Root scaffold: 4-tab bottom navigation shell. */
@Composable
fun HamdarsNavApp() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    Scaffold(
        bottomBar = {
            Column {
                IpStatusBar()
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = tab.icon,
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Tab.Today.route,
            modifier = Modifier.padding(padding),
            // Tab fades are decorative and cost a GPU-blended frame per switch
            // on the test device (§13 measured); instant switch = no jank.
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
        ) {
            composable(Tab.Today.route) {
                TodayScreen(onOpenGrowth = { id -> navController.navigate("chelleh/$id") })
            }
            composable(Tab.Timetable.route) {
                TimetableScreen(onOpenCourse = { id -> navController.navigate("course/$id") })
            }
            composable(Tab.Tasks.route) {
                TasksScreen(onOpenPomodoro = { id -> navController.navigate("pomodoro?taskId=$id") })
            }
            composable(Tab.More.route) { MoreScreen(navController) }
            composable("courses") {
                CoursesScreen(onOpenCourse = { id -> navController.navigate("course/$id") })
            }
            composable("course/{id}") { CourseDetailScreen(onBack = { navController.popBackStack() }) }
            composable("fixed") { FixedBlocksScreen(onBack = { navController.popBackStack() }) }
            composable("habits") {
                HabitsScreen(
                    onBack = { navController.popBackStack() },
                    onAddGrowth = { navController.navigate("chelleh/wizard") },
                    onOpenGrowth = { id -> navController.navigate("chelleh/$id") },
                )
            }
            // Chelleh engine (§17.4a): full-screen creation wizard.
            composable("chelleh/wizard") {
                ChellehWizardScreen(onBack = { navController.popBackStack() })
            }
            // Chelleh engine (§17.4b): habit detail with progress + bite buttons.
            composable(
                route = "chelleh/{id}",
                arguments = listOf(navArgument("id") { type = androidx.navigation.NavType.LongType }),
            ) {
                ChellehDetailScreen(onBack = { navController.popBackStack() })
            }
            composable("report") { WeeklyReportScreen(onBack = { navController.popBackStack() }) }
            composable("backup") { BackupScreen(onBack = { navController.popBackStack() }) }
            composable("about") { AboutScreen(onBack = { navController.popBackStack() }) }
            composable("settings") { SettingsScreen(onBack = { navController.popBackStack() }) }
            // Pomodoro (§4.5): opened from More or from a task. Optional task id.
            composable(
                route = "pomodoro?taskId={taskId}",
                arguments = listOf(navArgument("taskId") { defaultValue = -1L }),
            ) { entry ->
                val taskId = entry.arguments?.getLong("taskId")?.takeIf { it > 0 }
                PomodoroScreen(taskId = taskId, onBack = { navController.popBackStack() })
            }
        }
    }
}

