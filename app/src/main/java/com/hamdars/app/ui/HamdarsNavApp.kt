package com.hamdars.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hamdars.app.core.format.Motion

import com.hamdars.app.data.db.ChellehDao
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.HabitDao
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.ui.onboarding.CoachMarksOverlay
import com.hamdars.app.ui.onboarding.GuideScreen
import com.hamdars.app.ui.onboarding.LaunchGate
import com.hamdars.app.ui.onboarding.LaunchGateDecider
import com.hamdars.app.ui.onboarding.WelcomeCarousel
import com.hamdars.app.ui.onboarding.WhatsNewSheet
import com.hamdars.app.ui.onboarding.coachKeyForTab
import com.hamdars.app.ui.onboarding.tourIsComplete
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
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Bottom navigation destinations (Iranian-week aware, RTL handled by Compose). */
sealed class Tab(val route: String, val label: String, val icon: @Composable () -> Unit) {
    data object Today : Tab("today", "امروز", { Icon(Icons.Default.Home, null) })
    data object Tasks : Tab("tasks", "تسک‌ها", { Icon(Icons.Default.Checklist, null) })
    data object Calendar : Tab("calendar", "تقویم", { Icon(Icons.Default.DateRange, null) })
    data object More : Tab("more", "بیشتر", { Icon(Icons.Default.MoreHoriz, null) })
}

private val tabs = listOf(Tab.Today, Tab.Tasks, Tab.Calendar, Tab.More)

/** Root scaffold: 4-tab bottom navigation shell + onboarding gates (§16). */
@Composable
fun HamdarsNavApp() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    // Onboarding state: Hilt-provided durable flags (§16.1–§16.3). The DB query
    // runs in the repositories' already-injected DAO via a Hilt ViewModel so
    // the UI never builds a second Room instance.
    val gateVm: GateViewModel = hiltViewModel()
    val store: com.hamdars.app.data.onboarding.OnboardingStore = gateVm.store
    var gate by remember { mutableStateOf<LaunchGate?>(null) }
    var replayTour by remember { mutableStateOf<String?>(null) }
    var tabCoach by remember { mutableStateOf<String?>(null) }

    // First-launch gate (§16.1 vs §16.3): decide once we know if the DB has
    // any user data.
    val gateData by gateVm.dbHasData.collectAsState()
    LaunchedEffect(gateData) {
        if (gate != null) return@LaunchedEffect
        val hasData = gateData ?: return@LaunchedEffect
        gate = LaunchGateDecider.decide(store, hasData)
        if (!tourIsComplete()) android.util.Log.w("HamdarsOnboard", "coach tour incomplete")
    }

    // First-visit coach per tab (§16.2): fire once when the tab becomes current.
    val tabKey = coachKeyForTab(currentRoute)
    LaunchedEffect(tabKey) {
        if (tabKey.isNotEmpty() && !store.coachSeen(tabKey)) tabCoach = tabKey
    }

    // The gate is decided asynchronously (one DB read). Show a plain
    // background-tinted frame for that single frame instead of rendering
    // nothing, so launch never flashes the raw window background (§16).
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

    // D5 shared-axis direction: forward slides from the reading-start side
    // (mirrored for RTL). Captured for the transition lambdas below.
    val fwd =
        if (androidx.compose.ui.platform.LocalLayoutDirection.current ==
            androidx.compose.ui.unit.LayoutDirection.Rtl
        ) {
            -1
        } else {
            1
        }
    fun sharedAxis(): androidx.compose.animation.core.FiniteAnimationSpec<androidx.compose.ui.unit.IntOffset> =
        tween(
            durationMillis = 200,
            easing = CubicBezierEasing(
                Motion.EASING_X1, Motion.EASING_Y1,
                Motion.EASING_X2, Motion.EASING_Y2,
            ),
        )

    Scaffold(
        bottomBar = {
            // «حاشیه‌نویس» nav (mockup `.nav`): a floating 72dp pill, 12dp in
            // from each side, 22dp radius, hairline border, paper surface. It
            // is inset rather than full-bleed so the margin rule has a surface
            // to sit against instead of being cut by a solid bar.
            //
            // Still raw M3 `NavigationBar` rather than the shared `HamNavBar`,
            // because this one carries the D5 icon-bounce that HamNavBar has no
            // slot for; the colours below are kept identical to the kit's so the
            // two cannot drift.
            NavigationBar(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.18f),
                        RoundedCornerShape(22.dp),
                    ),
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                tabs.forEach { tab ->
                    // Check if current route matches tab route or is a child of it
                    val selected = currentRoute?.startsWith(tab.route) == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        // D5: subtle icon bounce on select (interaction spring).
                        icon = {
                            val s by androidx.compose.animation.core.animateFloatAsState(
                                targetValue = if (selected) 1.15f else 1f,
                                animationSpec = androidx.compose.animation.core.spring(
                                    dampingRatio = Motion.SPRING_DAMPING,
                                    stiffness = Motion.SPRING_STIFFNESS,
                                ),
                                label = "tab-bounce",
                            )
                            androidx.compose.foundation.layout.Box(
                                androidx.compose.ui.Modifier.graphicsLayer {
                                    scaleX = s
                                    scaleY = s
                                },
                            ) { tab.icon() }
                        },
                        label = { Text(tab.label) },
                        // M3's default selected indicator is secondaryContainer,
                        // which is terracotta here — the colour the spec reserves
                        // for urgency. A permanently terracotta tab pill made
                        // "where am I" compete with "this is late".
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Tab.Today.route,
            modifier = Modifier.padding(padding),
            // D5 shared-axis horizontal (200ms, M3 standard easing). The sign
            // flips in RTL so forward always slides from the reading-start
            // side. Profile-measured in TEST_REPORT; cut if it drops frames.
            enterTransition = {
                slideInHorizontally(sharedAxis()) { fwd * it / 4 } + fadeIn(tween(200))
            },
            exitTransition = {
                slideOutHorizontally(sharedAxis()) { -fwd * it / 4 } + fadeOut(tween(200))
            },
            popEnterTransition = {
                slideInHorizontally(sharedAxis()) { -fwd * it / 4 } + fadeIn(tween(200))
            },
            popExitTransition = {
                slideOutHorizontally(sharedAxis()) { fwd * it / 4 } + fadeOut(tween(200))
            },
        ) {
            composable(Tab.Today.route) {
                TodayScreen(
                    onOpenGrowth = { id -> navController.navigate("chelleh/$id") },
                    onOpenTimetable = {
                        navController.navigate(Tab.Tasks.route) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenTasks = {
                        navController.navigate(Tab.Tasks.route) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    // V2 provides the vocab/review/{deckId} route.
                    onOpenVocabDeck = { id -> navController.navigate("vocab/review/$id") },
                )
            }
            composable(Tab.Tasks.route) {
                TasksScreen(onOpenPomodoro = { id -> navController.navigate("pomodoro?taskId=$id") })
            }
            composable(Tab.Calendar.route) {
                com.hamdars.app.ui.screens.calendar.CalendarScreen(
                    onOpenCourse = { id -> navController.navigate("course/$id") },
                )
            }
            composable(Tab.More.route) {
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
            // Design gallery (D3): debug builds only, never in release.
            if (com.hamdars.app.BuildConfig.DEBUG) {
                composable("design-gallery") {
                    com.hamdars.app.ui.kit.ham.HamGalleryScreen(
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }

        // Upgrade changelog (§16.3) renders above the shell, once per update.
        if (gate == LaunchGate.WHATS_NEW) {
            WhatsNewSheet(onDismiss = {
                store.markChangelogSeen(com.hamdars.app.data.onboarding.WhatsNew.CURRENT)
                gate = LaunchGate.NONE
            })
        }
        // Tab coach + replayed tours render above everything (§16.2).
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

/** Any user-authored row counts as "existing install" for the §16.3 gate. */
private suspend fun dbHasData(
    courseDao: CourseDao,
    taskDao: TaskDao,
    habitDao: HabitDao,
    chellehDao: ChellehDao,
): Boolean =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        courseDao.allOrdered().isNotEmpty() ||
            taskDao.all().isNotEmpty() ||
            habitDao.all().isNotEmpty() ||
            chellehDao.allHabits().isNotEmpty()
    }

/**
 * One-shot launch gate ViewModel (§16.1 vs §16.3). Reads user data through the
 * repositories' Hilt-injected DAOs, so composition never touches the database
 * or builds a second Room instance.
 */
@HiltViewModel
class GateViewModel @Inject constructor(
    val store: com.hamdars.app.data.onboarding.OnboardingStore,
    private val courseDao: CourseDao,
    private val taskDao: TaskDao,
    private val habitDao: HabitDao,
    private val chellehDao: ChellehDao,
) : ViewModel() {
    private val _dbHasData = MutableStateFlow<Boolean?>(null)
    val dbHasData: StateFlow<Boolean?> = _dbHasData.asStateFlow()

    init {
        viewModelScope.launch {
            _dbHasData.value = dbHasData(courseDao, taskDao, habitDao, chellehDao)
        }
    }
}

