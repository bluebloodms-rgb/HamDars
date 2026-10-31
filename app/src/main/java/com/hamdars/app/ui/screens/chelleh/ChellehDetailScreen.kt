package com.hamdars.app.ui.screens.chelleh

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.chelleh.ChellehEngine
import com.hamdars.app.core.chelleh.ChellehFormat
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.model.BiteKind
import com.hamdars.app.core.model.ChellehMetric
import com.hamdars.app.core.model.GrowthStatus
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Chelleh
import com.hamdars.app.data.db.ChellehDao
import com.hamdars.app.data.db.DailyBite
import com.hamdars.app.data.db.GrowthHabit
import com.hamdars.app.service.ChellehService
import com.hamdars.app.ui.kit.InlineError
import com.hamdars.app.ui.kit.SectionLabel
import com.hamdars.app.ui.screens.EmptyState
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Detail holder: habit + active chelleh + bites + history, refreshed on demand. */
@HiltViewModel
class ChellehDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val dao: ChellehDao,
    private val service: ChellehService,
    val clock: AppClock,
) : ViewModel() {
    val habitId: Long = savedStateHandle.get<Long>("id") ?: -1L

    data class UiState(
        // False until the first refresh() completes. The screen must not render a
        // "not found" state while loading (it would flash for one frame), and it
        // must never early-return from a @Composable lambda to skip rendering.
        val loaded: Boolean = false,
        val habit: GrowthHabit? = null,
        val active: Chelleh? = null,
        val todayBite: DailyBite? = null,
        val chellehBites: List<DailyBite> = emptyList(),
        val allBites: List<DailyBite> = emptyList(),
        val history: List<Chelleh> = emptyList(),
        val firstSmall: Double? = null,
        val firstEmergency: Double? = null,
        val maxAttempt: Int = 1,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() = viewModelScope.launch {
        runCatching {
            // BUG-005 persist-on-view: opening the detail is an explicit user
            // action, so rollover transitions may be written here (and only
            // here in the UI — launch stays read-only).
            service.evaluateAll()
            val habit = dao.habitById(habitId)
            if (habit == null) {
                // Habit gone (deleted, or a bad deep-link id): stop "loading" so the
                // screen can show its empty state instead of a blank page.
                _state.value = UiState(loaded = true)
                return@launch
            }
            val active = dao.activeChelleh(habitId)
            val todayIso = clock.today().toString()
            val (firstSmall, firstEmergency) = service.firstAttemptValues(habitId)
            val history = dao.chellehsFor(habitId)
            _state.value = UiState(
                loaded = true,
                habit = habit, active = active,
                todayBite = dao.biteForDate(habitId, todayIso),
                chellehBites = active?.let { dao.bitesForChelleh(it.id) } ?: emptyList(),
                allBites = dao.bitesForHabit(habitId),
                history = history,
                firstSmall = firstSmall, firstEmergency = firstEmergency,
                maxAttempt = (history.maxOfOrNull { it.attempt } ?: 1),
            )
        }
    }

    /** Check in a bite; returns the engine message (error or null). */
    fun checkIn(kind: BiteKind, date: LocalDate, done: (String?) -> Unit) = viewModelScope.launch {
        val err = service.checkIn(habitId, date, kind)
        refresh()
        done(err)
    }

    /** Same-day undo (R2: editable until midnight). */
    fun undo(date: LocalDate, done: (String?) -> Unit) = viewModelScope.launch {
        val err = service.uncheck(habitId, date)
        refresh()
        done(err)
    }

    /** Backfill yesterday as SMALL (grace, R5). */
    fun graceBackfill(done: (String?) -> Unit) = viewModelScope.launch {
        val err = service.graceBackfill(habitId)
        refresh()
        done(err)
    }
}
/** Status label for chelleh history rows (§17.4b). */
private fun chellehStatusLabel(status: String): String = when (status) {
    com.hamdars.app.core.model.ChellehStatus.COMPLETED.name -> "تکمیل شد ✔"
    com.hamdars.app.core.model.ChellehStatus.FAILED.name -> "شکست خورد"
    else -> "فعال"
}

/** Chelleh detail (§17.4b): header, big progress ring, today's bite card, params, history, stats. */
@Composable
fun ChellehDetailScreen(
    onBack: () -> Unit,
    viewModel: ChellehDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val clock = viewModel.clock
    var feedback by remember { mutableStateOf<String?>(null) }

    Scaffold() { pad ->
        Column(Modifier.padding(pad).padding(Spacing.S4).verticalScroll(rememberScrollState())) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }

            val habit = state.habit
            val active = state.active
            // CRITICAL (crash fix): never call `return@Column` from a @Composable
            // lambda. Column's content lambda is inline, so an early return skips the
            // compiler-inserted group-closing calls, desynchronising the slot table and
            // crashing on the next recomposition (ArrayIndexOutOfBoundsException in
            // SlotTableKt.key). refresh() fills the state one frame after the first
            // composition, so the old early return fired on every open of this screen.
            // Keep this as one chain: if / else if / else.
            if (!state.loaded) {
                // First frame: still loading — draw nothing below the back button
                // instead of flashing a wrong "not found" empty state.
            } else if (habit == null || active == null) {
                com.hamdars.app.ui.kit.ham.HamEmptyState(
                    art = com.hamdars.app.ui.kit.ham.HamEmptyArt.Tasks,
                    message = "عادت چله‌ای پیدا نشد",
                    actionHint = "از صفحه «عادت‌ها» یک عادت چله‌ای بساز.",
                )
            } else {
                val today = clock.today()
                val activeState = ChellehEngine.ChellehState(
                    id = active.id, attempt = active.attempt, number = active.number,
                    smallValue = active.smallValue, specialValue = active.specialValue,
                    emergencyValue = active.emergencyValue,
                    startDate = java.time.LocalDate.parse(active.startDate), status = active.status,
                )
                val dayNum = ChellehEngine
                    .dayNumber(activeState, today)
                    .coerceIn(1, ChellehEngine.CHELLEH_DAYS)
                val biteStates = state.chellehBites.map {
                    ChellehEngine.BiteState(java.time.LocalDate.parse(it.date), it.bite)
                }
                val graduated = habit.status == GrowthStatus.GRADUATED.name

                fun checkIn(kind: BiteKind) = viewModel.checkIn(kind, today) { err ->
                    feedback = err ?: "ثبت شد ✔"
                }
                fun undo() = viewModel.undo(today) { err ->
                    feedback = err ?: "برداشته شد"
                }
                fun grace() = viewModel.graceBackfill { err ->
                    feedback = err ?: "دیروز ثبت شد ✔"
                }

                // ------------------------------------------------ header + ring --
                Text(
                    "${habit.emoji} ${habit.name}" + if (graduated) " — فارغ‌التحصیل 🎓" else "",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    "چله ${PersianDigits.num(active.number)} • تلاش ${PersianDigits.num(active.attempt)}",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(Spacing.S4))
                // The 40-day Chelleh ring, on the shared kit rather than a raw
                // CircularProgressIndicator.
                //
                // This was the one progress ring in the app that could not be
                // mirrored: `CircularProgressIndicator` always sweeps clockwise,
                // because like `Canvas` it does not read layout direction. In a
                // Persian app a clockwise ring reads as counting down, so "روز
                // ۱۷ از ۴۰" filled anticlockwise while the same idea on the pomodoro
                // dial did the opposite. `HamProgressRing` mirrors explicitly.
                com.hamdars.app.ui.kit.ham.HamProgressRing(
                    progress = dayNum.toFloat() / ChellehEngine.CHELLEH_DAYS,
                    size = 190.dp,
                    strokeWidth = com.hamdars.app.ui.theme.HamMotion.RingHeroStroke,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "${PersianDigits.num(dayNum)}",
                            style = com.hamdars.app.ui.theme.HamNumeralHero,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "از ${PersianDigits.num(ChellehEngine.CHELLEH_DAYS)} روز",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(Spacing.S3))
                // --------------------------------------------- today's bite card --
                Card {
                    Column(Modifier.fillMaxWidth().padding(Spacing.S4)) {
                        Text("ثبت امروز", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(Spacing.S1))
                        val todayBite = state.todayBite
                        if (todayBite == null) {
                            val specLeft =
                                ChellehEngine.quotaRemaining(activeState, biteStates, BiteKind.SPECIAL)
                            val emergLeft =
                                ChellehEngine.quotaRemaining(activeState, biteStates, BiteKind.EMERGENCY)
                            BiteButton(
                                label = "لقمه کوچک",
                                value = ChellehFormat.biteValue(habit, activeState.smallValue),
                                enabled = true,
                                onClick = { checkIn(BiteKind.SMALL) },
                            )
                            Spacer(Modifier.height(Spacing.S2))
                            BiteButton(
                                label = "لقمه ویژه",
                                value = "${ChellehFormat.biteValue(habit, activeState.specialValue)}" +
                                    " • ${PersianDigits.num(specLeft)} از ۷",
                                enabled = specLeft > 0,
                                onClick = { checkIn(BiteKind.SPECIAL) },
                            )
                            Spacer(Modifier.height(Spacing.S2))
                            BiteButton(
                                label = "لقمه اضطراری",
                                value = "${ChellehFormat.biteValue(habit, activeState.emergencyValue)}" +
                                    " • ${PersianDigits.num(emergLeft)} از ۱",
                                enabled = emergLeft > 0,
                                onClick = { checkIn(BiteKind.EMERGENCY) },
                            )
                        } else {
                            val kind = try {
                                BiteKind.valueOf(todayBite.bite)
                            } catch (e: Exception) {
                                BiteKind.SMALL
                            }
                            Text(
                                "امروز ثبت شد: «${ChellehFormat.biteSentence(habit, chellehBiteValue(activeState, kind))}»",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Spacer(Modifier.height(Spacing.S2))
                            OutlinedButton(onClick = { undo() }) { Text("برگشت ثبت (همون‌روز)") }
                        }
                    }
                }
                feedback?.let {
                    Spacer(Modifier.height(Spacing.S2))
                    if (it.startsWith("ثبت") || it.startsWith("برداشته") || it.startsWith("دیروز")) {
                        Text(it, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        InlineError(it)
                    }
                }

                // --------------------------------------------- parameters card --
                Spacer(Modifier.height(Spacing.S4))
                Card {
                    Column(Modifier.fillMaxWidth().padding(Spacing.S4)) {
                        Text("مختصات چله ${PersianDigits.num(active.number)}", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(Spacing.S1))
                        ParamRow("لقمه کوچک", ChellehFormat.biteValue(habit, activeState.smallValue))
                        ParamRow("لقمه ویژه", ChellehFormat.biteValue(habit, activeState.specialValue))
                        ParamRow("لقمه اضطراری", ChellehFormat.biteValue(habit, activeState.emergencyValue))
                        ParamRow("نهایی", ChellehFormat.biteValue(habit, habit.finalValue))
                    }
                }

                // ------------------------------------------------------- stats --
                Spacer(Modifier.height(Spacing.S4))
                Card {
                    Column(Modifier.fillMaxWidth().padding(Spacing.S4)) {
                        Text("آمار", style = MaterialTheme.typography.titleMedium)
                        ParamRow("روزهای ثبت‌شده", PersianDigits.num(state.allBites.size))
                        ParamRow("به‌ترین دنباله", PersianDigits.num(bestStreak(state.allBites)))
                        ParamRow("تعداد تلاش", PersianDigits.num(state.maxAttempt))
                    }
                }

                // ----------------------------------------------------- history --
                if (state.history.isNotEmpty()) {
                    Spacer(Modifier.height(Spacing.S4))
                    Text("تاریخچه چله‌ها", style = MaterialTheme.typography.titleLarge)
                    state.history.sortedByDescending { it.attempt }.forEach { c ->
                        Spacer(Modifier.height(Spacing.S2))
                        Card {
                            Column(Modifier.fillMaxWidth().padding(Spacing.S4)) {
                                Text(
                                    "چله ${PersianDigits.num(c.number)} • تلاش ${PersianDigits.num(c.attempt)} — ${chellehStatusLabel(c.status)}",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    "شروع: ${chellehStartLabel(c.startDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One of the three bite check-in buttons (§17.4b); quota-disabled via [enabled]. */
@Composable
private fun BiteButton(label: String, value: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = { if (enabled) onClick() },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(value, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** A label/value row used on the parameters & stats cards. */
@Composable
private fun ParamRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Chelleh start date shown as a short label from the stored ISO string. */
private fun chellehStartLabel(iso: String): String = try {
    val d = java.time.LocalDate.parse(iso)
    val j = com.hamdars.app.core.time.JalaliDate.fromGregorian(d)
    "${PersianDigits.num(j.jd)} ${j.monthName} ${PersianDigits.num(j.jy)}"
} catch (e: Exception) {
    "—"
}

/** Value for a bite kind from the active chelleh (for the "already checked" line). */
private fun chellehBiteValue(c: ChellehEngine.ChellehState, kind: BiteKind): Double = when (kind) {
    BiteKind.SPECIAL -> c.specialValue
    BiteKind.EMERGENCY -> c.emergencyValue
    else -> c.smallValue
}

/** Longest run of consecutive checked days (best streak, all history). */
private fun bestStreak(all: List<DailyBite>): Int {
    if (all.isEmpty()) return 0
    val dates = all.map { java.time.LocalDate.parse(it.date) }.sorted().distinct()
    var best = 1
    var run = 1
    for (i in 1 until dates.size) {
        if (java.time.temporal.ChronoUnit.DAYS.between(dates[i - 1], dates[i]) == 1L) {
            run++
            if (run > best) best = run
        } else {
            run = 1
        }
    }
    return best
}
