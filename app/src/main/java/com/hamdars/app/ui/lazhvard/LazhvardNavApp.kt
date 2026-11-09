package com.hamdars.app.ui.lazhvard

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.hamdars.app.ui.GateViewModel
import com.hamdars.app.ui.lazhvard.kit.LzHairline
import com.hamdars.app.ui.lazhvard.screens.LzTodayScreen
import com.hamdars.app.ui.lazhvard.theme.LzMotion
import com.hamdars.app.ui.onboarding.CoachMarksOverlay
import com.hamdars.app.ui.onboarding.GuideScreen
import com.hamdars.app.ui.onboarding.LaunchGate
import com.hamdars.app.ui.onboarding.LaunchGateDecider
import com.hamdars.app.ui.onboarding.WelcomeCarousel
import com.hamdars.app.ui.onboarding.WhatsNewSheet
import com.hamdars.app.ui.onboarding.coachKeyForTab
import com.hamdars.app.ui.onboarding.tourIsComplete
import com.hamdars.app.ui.screens.MoreScreen
import com.hamdars.app.ui.lazhvard.screens.LzTasksScreen
import com.hamdars.app.ui.screens.chelleh.ChellehDetailScreen
import com.hamdars.app.ui.screens.chelleh.ChellehWizardScreen
import com.hamdars.app.ui.screens.courses.CourseDetailScreen
import com.hamdars.app.ui.screens.courses.CoursesScreen
import com.hamdars.app.ui.screens.more.AboutScreen
import com.hamdars.app.ui.screens.more.BackupScreen
import com.hamdars.app.ui.screens.more.FixedBlocksScreen
import com.hamdars.app.ui.screens.more.HabitsScreen
import com.hamdars.app.ui.screens.more.SettingsScreen
import com.hamdars.app.ui.screens.more.WeeklyReportScreen
import com.hamdars.app.ui.screens.pomodoro.PomodoroScreen

/** Bottom navigation destinations. Labels follow README «Persian UI terminology». */
internal sealed class LzTab(val route: String, val label: String, val icon: @Composable () -> Unit) {
    data object Today : LzTab("today", "امروز", { Icon(Icons.Default.Home, null) })
    data object Tasks : LzTab("tasks", "تسک\u200cها", { Icon(Icons.Default.Checklist, null) })
    data object Calendar : LzTab("calendar", "تقویم", { Icon(Icons.Default.DateRange, null) })
    data object More : LzTab("more", "بیشتر", { Icon(Icons.Default.MoreHoriz, null) })
}

private val tabs = listOf(LzTab.Today, LzTab.Tasks, LzTab.Calendar, LzTab.More)

/**
 * Root of the Lazhvard UI: 4-tab shell + onboarding gates. Screens that have
 * not been rebuilt yet (see docs/TODO.md L4–L6) are still the previous
 * composables, wired through the same routes.
 */
@Composable
fun LazhvardNavApp() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val gateVm: GateViewModel = hiltViewModel()
    val store = gateVm.store
    var gate by remember { mutableStateOf<LaunchGate?>(null) }
    var replayTour by remember { mutableStateOf<String?>(null) }
    var tabCoach by remember { mutableStateOf<String?>(null) }

    val gateData by gateVm.dbHasData.collectAsState()
    LaunchedEffect(gateData) {
        if (gate != null) return@LaunchedEffect
        val hasData = gateData ?: return@LaunchedEffect
        gate = LaunchGateDecider.decide(store, hasData)
        if (!tourIsComplete()) android.util.Log.w("HamdarsOnboard", "coach tour incomplete")
    }

    val tabKey = coachKeyForTab(currentRoute)
    LaunchedEffect(tabKey) {
        if (tabKey.isNotEmpty() && !store.coachSeen(tabKey)) tabCoach = tabKey
    }

    // The gate resolves after one DB read; paint the background meanwhile so
    // launch never flashes the raw window colour.
    if (gate == null) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }
    if (gate == LaunchGate.CAROUSEL) {
        WelcomeCarousel(
            onSkip = { store.markCarouselSeen(); gate = LaunchGate.NONE },
            onFinish = {
                store.markCarouselSeen()
                gate = LaunchGate.NONE
                navController.navigate("courses")
            },
        )
        return
    }

    // Forward motion slides in from the reading-start side (right in RTL).
    val fwd = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    fun axis(): FiniteAnimationSpec<IntOffset> = tween(200, easing = LzMotion.standardEasing)

    fun goTab(route: String) = navController.navigate(route) {
        popUpTo(navController.graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            // Flat bar on the background with a hairline above it: the screen
            // continues under the bar instead of ending at a floating pill.
            Column(Modifier.fillMaxWidth()) {
                LzHairline()
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.background,
                    tonalElevation = androidx.compose.ui.unit.Dp.Hairline,
                ) {
                    tabs.forEach { tab ->
                        val selected = currentRoute?.startsWith(tab.route) == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { goTab(tab.route) },
                            icon = {
                                val s by animateFloatAsState(
                                    targetValue = if (selected) 1.12f else 1f,
                                    animationSpec = LzMotion.tactile,
                                    label = "tab-bounce",
                                )
                                Box(Modifier.graphicsLayer { scaleX = s; scaleY = s }) { tab.icon() }
                            },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = LzTab.Today.route,
            modifier = Modifier.padding(padding),
            enterTransition = { slideInHorizontally(axis()) { fwd * it / 4 } + fadeIn(tween(200)) },
            exitTransition = { slideOutHorizontally(axis()) { -fwd * it / 4 } + fadeOut(tween(200)) },
            popEnterTransition = { slideInHorizontally(axis()) { -fwd * it / 4 } + fadeIn(tween(200)) },
            popExitTransition = { slideOutHorizontally(axis()) { fwd * it / 4 } + fadeOut(tween(200)) },
        ) {
            composable(LzTab.Today.route) {
                LzTodayScreen(
                    onOpenGrowth = { id -> navController.navigate("chelleh/$id") },
                    onOpenTimetable = { goTab(LzTab.Tasks.route) },
                    onOpenTasks = { goTab(LzTab.Tasks.route) },
                    onOpenHabits = { navController.navigate("habits") },
                    onOpenVocabDeck = { id -> navController.navigate("vocab/review/$id") },
                )
            }
            composable(LzTab.Tasks.route) {
                LzTasksScreen(onOpenPomodoro = { id -> navController.navigate("pomodoro?taskId=$id") })
            }
            composable(LzTab.Calendar.route) {
                com.hamdars.app.ui.screens.calendar.CalendarScreen(
                    onOpenCourse = { id -> navController.navigate("course/$id") },
                )
            }
            composable(LzTab.More.route) {
                MoreScreen(
                    navController,
                    // §16.2 replay hub: «راهنما» opens the guide page, where every
                    // tour (Today/Timetable/Tasks/Habits/More) can be re-run.
                    onOpenGuide = { navController.navigate("guide") },
                )
            }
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
            // Web remote (کار با مرورگر رایانه): toggle + addresses + access token.
            composable("webremote") {
                com.hamdars.app.ui.screens.more.WebRemoteScreen(
                    onBack = { navController.popBackStack() },
                )
            }
            // AI settings (§6/§10): master switch, endpoint, key, consent, test.
            composable("ai-settings") {
                com.hamdars.app.ui.screens.ai.AiSettingsScreen(
                    onBack = { navController.popBackStack() },
                )
            }
            // Chat with the assistant (mockup 18-chat). Chat is REMOTE-only, so
            // this route opens in the "local" state and says why; it is not
            // hidden, because a screen that appears and disappears as a setting
            // changes is worse than one that explains itself.
            composable("chat") {
                com.hamdars.app.ui.screens.chat.ChatScreen(
                    onBack = { navController.popBackStack() },
                    onOpenAiSettings = {
                        navController.popBackStack()
                        navController.navigate("ai-settings")
                    },
                )
            }
            // Pomodoro (§4.5): opened from More or from a task. Optional task id.
            composable(
                route = "pomodoro?taskId={taskId}",
                arguments = listOf(navArgument("taskId") { defaultValue = -1L }),
            ) { entry ->
                val taskId = entry.arguments?.getLong("taskId")?.takeIf { it > 0 }
                PomodoroScreen(taskId = taskId, onBack = { navController.popBackStack() })
            }
            // Onboarding replay (§16.2): the Habits tour is reachable from More → راهنما.
            composable("guide") {
                GuideScreen(
                    onReplay = { key -> replayTour = key },
                    onBack = { navController.popBackStack() },
                )
            }
            // Work domain (Slice 4): project list + tabbed detail.
            composable("work") {
                com.hamdars.app.ui.screens.work.WorkProjectsScreen(
                    onOpenProject = { id -> navController.navigate("work/$id") },
                )
            }
            // Private notes (Slice 5, PD-010): AES-256-GCM encrypted payloads.
            composable("notes") {
                com.hamdars.app.ui.screens.notes.NotesScreen()
            }
            composable(
                route = "work/{id}",
                arguments = listOf(navArgument("id") { type = androidx.navigation.NavType.LongType }),
            ) {
                // SavedStateHandle reads the same "id" key inside the ViewModel.
                com.hamdars.app.ui.screens.work.WorkProjectDetailScreen(
                    onBack = { navController.popBackStack() },
                )
            }
            // Vocabulary (D4, Blossom-native): deck list + review session.
            composable("vocab") {
                com.hamdars.app.ui.screens.vocab.VocabListScreen(
                    onOpenDeck = { id -> navController.navigate("vocab/deck/$id") },
                    onStartReview = { id -> navController.navigate("vocab/review/$id") },
                    onBack = { navController.popBackStack() },
                )
            }
            // Deck page (G1): counters, search, card management, single + bulk add.
            // Tapping a deck lands here; «شروع مرور» then enters the session.
            composable(
                route = "vocab/deck/{deckId}",
                arguments = listOf(navArgument("deckId") { type = androidx.navigation.NavType.LongType }),
            ) { entry ->
                val deckId = entry.arguments?.getLong("deckId") ?: 0L
                com.hamdars.app.ui.screens.vocab.VocabDeckScreen(
                    deckId = deckId,
                    onBack = { navController.popBackStack() },
                    onStartReview = { id -> navController.navigate("vocab/review/$id") },
                )
            }
            composable(
                route = "vocab/review/{deckId}",
                arguments = listOf(navArgument("deckId") { type = androidx.navigation.NavType.LongType }),
            ) { entry ->
                val deckId = entry.arguments?.getLong("deckId") ?: 0L
                com.hamdars.app.ui.screens.vocab.VocabReviewScreen(
                    deckId = deckId,
                    onBack = { navController.popBackStack() },
                )
            }
        }

        // Upgrade changelog renders above the shell, once per update.
        if (gate == LaunchGate.WHATS_NEW) {
            WhatsNewSheet(onDismiss = {
                store.markChangelogSeen(com.hamdars.app.data.onboarding.WhatsNew.CURRENT)
                gate = LaunchGate.NONE
            })
        }
        // Tab coach + replayed tours render above everything.
        val activeTour = replayTour ?: tabCoach
        if (activeTour != null) {
            CoachMarksOverlay(screen = activeTour) {
                store.markCoachSeen(activeTour)
                replayTour = null
                tabCoach = null
            }
        }
    }
}
