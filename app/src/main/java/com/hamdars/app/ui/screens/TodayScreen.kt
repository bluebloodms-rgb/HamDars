package com.hamdars.app.ui.screens

import com.hamdars.app.core.format.toLatinDigits
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.hamdars.app.ui.kit.ham.DeadlineBucket
import com.hamdars.app.ui.kit.ham.HamDeadlineChip
import com.hamdars.app.ui.kit.ham.HamChip
import com.hamdars.app.ui.kit.ham.HamChipVariant
import com.hamdars.app.ui.kit.ham.HamButton
import com.hamdars.app.ui.kit.ham.HamButtonVariant
import com.hamdars.app.ui.kit.ham.HamCard
import com.hamdars.app.ui.kit.ham.HamCardVariant
import com.hamdars.app.ui.kit.ham.HamSkeleton
import com.hamdars.app.ui.kit.ham.HamSkeletonCard
import com.hamdars.app.ui.kit.ham.HamSkeletonLine
import com.hamdars.app.ui.screens.today.Eyebrow
import com.hamdars.app.ui.screens.today.IconTile
import com.hamdars.app.ui.screens.today.MarginRuleHost
import com.hamdars.app.ui.screens.today.PaperChip
import com.hamdars.app.ui.screens.today.PaperHeroCard
import com.hamdars.app.ui.screens.today.PaperRow
import com.hamdars.app.ui.screens.today.SectionHead
import com.hamdars.app.ui.screens.today.TodayTopBar
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Divider
import com.hamdars.app.ui.theme.ElevationDp
import com.hamdars.app.ui.theme.HamDomain
import com.hamdars.app.ui.theme.HamShapes
import com.hamdars.app.ui.theme.Radius
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import com.hamdars.app.service.PlanService
import com.hamdars.app.R
// __CHUNK2__
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.format.Countdown
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.FixedBlock
import com.hamdars.app.data.db.FixedBlockDao
import com.hamdars.app.data.db.Habit
import com.hamdars.app.data.db.HabitCheck
import com.hamdars.app.data.db.HabitDao
import com.hamdars.app.data.db.ChellehDao
import com.hamdars.app.data.db.GrowthHabit
import com.hamdars.app.data.db.PlanChunk
import com.hamdars.app.data.db.PlanDao
import com.hamdars.app.data.db.Session
import com.hamdars.app.data.db.SessionDao
import com.hamdars.app.data.db.Settings
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.data.repo.SettingsRepository
import com.hamdars.app.service.ChellehService
import com.hamdars.app.service.ReminderScheduler
import com.hamdars.app.service.VocabService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val clock: AppClock,
    private val sessionDao: SessionDao,
    private val fixedBlockDao: FixedBlockDao,
    private val planDao: PlanDao,
    private val taskDao: TaskDao,
    private val habitDao: HabitDao,
    private val chellehDao: ChellehDao,
    private val chellehService: ChellehService,
    private val courseDao: CourseDao,
    private val settingsRepo: SettingsRepository,
    private val taskService: com.hamdars.app.service.TaskService,
    private val briefingService: com.hamdars.app.service.BriefingService,
    private val planService: PlanService,
    private val vocabService: VocabService,
) : ViewModel() {

    val appClock: AppClock get() = clock

    private val todayIso = clock.today().toString()

    private val planMessageFlow =
        kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    /** One row of the merged daily timeline (§4.1). */
    data class Item(
        val startMinute: Int,
        val endMinute: Int,
        val title: String,
        val subtitle: String,
        val colorHex: String,
        val isLab: Boolean = false,
        /** Non-null for plan-chunk rows: enables pin/move/resize/done/skip. */
        val chunkId: Long? = null,
        val chunkPinned: Boolean = false,
        val chunkAtRisk: Boolean = false,
        val chunkDone: Boolean = false,
    )

    data class DeadlineUi(val task: Task, val countdown: Countdown.Info)

    /** Hero "Next" card (D4): next class today, else nearest deadline, else null. */
    data class HeroUi(
        val title: String,
        val subtitle: String,
        val timeText: String,
        val colorHex: String,
        val chipText: String,
        val overdue: Boolean,
        val toTimetable: Boolean, // true = class (timetable), false = deadline (tasks)
    )

    /** One week-strip cell (Saturday-first Jalali week containing today). */
    data class WeekDayUi(
        val label: String, // single-letter weekday (ش ی د س چ پ ج)
        val dayText: String, // Jalali day number, Persian digits
        val isToday: Boolean,
    )

    data class UiState(
        val dateText: String = "",
        val greeting: String = "",
        val hero: HeroUi? = null,
        val week: List<WeekDayUi> = emptyList(),
        val items: List<Item> = emptyList(),
        val deadlines: List<DeadlineUi> = emptyList(),
        val habits: List<Pair<Habit, Boolean>> = emptyList(),
        val persian: Boolean = true,
        val atRiskCount: Int = 0,
        /** Last planner run message ("برنامه چیده شد…", "هیچ تسکی…", …). */
        val planMessage: String? = null,
    )

    data class TodayCore(
        val sessions: List<Session>,
        val blocks: List<FixedBlock>,
        val chunks: List<PlanChunk>,
        val tasks: List<Task>,
        val settings: Settings,
    )

    private val core = combine(
        sessionDao.observeAll(),
        fixedBlockDao.observeAll(),
        planDao.observeForDate(todayIso),
        taskDao.observeAll(),
        settingsRepo.observe(),
    ) { sessions, blocks, chunks, tasks, settings ->
        TodayCore(sessions, blocks, chunks, tasks, settings)
    }
// __CORE2__

    private val checksFlow = habitDao.observeChecksForDate(todayIso)

    val courses = courseDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList<Course>())

    /** Feedback text for the growth-habit section (§17.4c). */
    private val _growthMsg = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val growthMsg: kotlinx.coroutines.flow.StateFlow<String?> = _growthMsg

    /** Growth (§17.4c): non-archived chelleh habits with current chelleh/day/small. */
    data class GrowthRow(
        val habit: GrowthHabit,
        val number: Int,
        val day: Int,
        val small: Double,
        /** BUG-005 lazy projection: in-memory rollover truth, never a DB write. */
        val lazyResult: com.hamdars.app.core.chelleh.ChellehEngine.RolloverResult? = null,
    )

    val growth: kotlinx.coroutines.flow.StateFlow<List<GrowthRow>> =
        chellehDao.observeGrowthWithProgress().map { rows ->
            val today = clock.today()
            rows.map { row ->
                val active = row.active
                GrowthRow(
                    habit = row.habit,
                    number = active?.number ?: 1,
                    day = active?.let {
                        com.hamdars.app.core.chelleh.ChellehEngine.dayNumber(
                            com.hamdars.app.core.chelleh.ChellehEngine.ChellehState(
                                id = it.id, attempt = it.attempt, number = it.number,
                                smallValue = it.smallValue, specialValue = it.specialValue,
                                emergencyValue = it.emergencyValue,
                                startDate = java.time.LocalDate.parse(it.startDate), status = it.status,
                            ),
                            today,
                        ).coerceIn(1, com.hamdars.app.core.chelleh.ChellehEngine.CHELLEH_DAYS)
                    } ?: 1,
                    small = active?.smallValue ?: 0.0,
                    // BUG-005: read-only projection so the row can tell the truth
                    // («این چله طبق ارزیابی ناتمام مونه») without persisting anything.
                    lazyResult = runCatching {
                        chellehService.computeEvaluation(row.habit.id)
                    }.getOrNull(),
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Slice 6 daily briefing card. Rebuilt whenever the data it summarizes
     * changes (tasks, habits, checks) — strictly read-only on its own.
     */
    val briefing: kotlinx.coroutines.flow.StateFlow<com.hamdars.app.service.BriefingService.Briefing> =
        kotlinx.coroutines.flow.combine(
            taskDao.observeAll(),
            habitDao.observeAll(),
            habitDao.observeChecksForDate(clock.today().toString()),
        ) { _, _, _ ->
            runCatching { briefingService.build() }.getOrDefault(
                com.hamdars.app.service.BriefingService.Briefing(emptyList()),
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            com.hamdars.app.service.BriefingService.Briefing(emptyList()),
        )

    private val withCourses = combine(core, courseDao.observeAll()) { c, courses -> c to courses }

    private val withChecks = combine(withCourses, checksFlow) { (c, courses), checks -> Triple(c, courses, checks) }

    val state = combine(withChecks, habitDao.observeAll(), planMessageFlow) { (c, courses, checks), habits, planMessage ->
        val now = clock.now()
        val dow = JalaliDate.iranDayOfWeek(now.toLocalDate())
        val persian = c.settings.persianDigits
        val courseById = courses.associateBy { it.id }
        val taskById = c.tasks.associateBy { it.id }

        // Merged timeline (§4.1): sessions + fixed blocks + plan chunks.
        val sessionItems = c.sessions.filter { it.dayOfWeek == dow }.map { s ->
            val c = courseById[s.courseId]
            Item(
                startMinute = s.startMinute,
                endMinute = s.endMinute,
                title = c?.name ?: "؟",
                subtitle = typeLabel(s.type) +
                    " · " + PersianDigits.time(s.startMinute, persian) + " تا " + PersianDigits.time(s.endMinute, persian) +
                    (if (!s.location.isNullOrBlank()) " · " + s.location else ""),
                colorHex = c?.color ?: "#2D6A4F",
                isLab = s.type == "LAB",
            )
        }
        val blockItems = c.blocks.filter { (it.dayMask shr dow) and 1 == 1 }.map { b ->
            Item(
                startMinute = b.startMinute,
                endMinute = b.endMinute,
                title = b.name,
                subtitle = kindLabel(b.kind) +
                    " · " + PersianDigits.time(b.startMinute, persian) + " تا " + PersianDigits.time(b.endMinute, persian),
                colorHex = "#9E9E9E", // gray for fixed blocks (§4.1)
            )
        }
        val chunkItems = c.chunks.map { chunk ->
            val task = chunk.taskId?.let { taskById[it] }
            val chunkCourse = task?.courseId?.let { courseById[it] }
            Item(
                startMinute = chunk.startMinute,
                endMinute = chunk.startMinute + chunk.durationMinutes,
                title = task?.title ?: "کار برنامه‌ریزی‌شده",
                subtitle = PersianDigits.time(chunk.startMinute, persian) + " تا " +
                    PersianDigits.time(chunk.startMinute + chunk.durationMinutes, persian) +
                    (if (chunk.atRisk) " · در خطر" else "") +
                    (if (chunk.pinned) " · سنجاق‌شده" else ""),
                colorHex = chunkCourse?.color ?: "#3A6EA5",
                chunkId = chunk.id,
                chunkPinned = chunk.pinned,
                chunkAtRisk = chunk.atRisk,
                chunkDone = chunk.status == "DONE",
            )
        }

        // Plan warning banner: at-risk chunks (§5 edge case).
        val atRiskCount = c.chunks.count { it.atRisk && it.status == "PLANNED" }

        // Deadlines card (§4.1): next 5 undone tasks by dueAt.
        val nowIso = now.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        val deadlines = c.tasks
            .filter { it.status != "DONE" }
            .sortedBy { it.dueAt }
            .take(5)
            .map { t ->
                val due = try { java.time.LocalDateTime.parse(t.dueAt) } catch (e: Exception) { now }
                DeadlineUi(t, Countdown.text(due, now, persian))
            }

        // Habits checklist for today (§4.1).
        val checkedIds = checks.map { it.habitId }.toSet()

        // D4 hero: next class today (by start time), else nearest deadline.
        val nowMinute = now.hour * 60 + now.minute
        val nextSession = c.sessions
            .filter { it.dayOfWeek == dow && it.startMinute > nowMinute }
            .minByOrNull { it.startMinute }
        val hero = if (nextSession != null) {
            val course = courseById[nextSession.courseId]
            HeroUi(
                title = course?.name ?: "؟",
                subtitle = typeLabel(nextSession.type) +
                    (if (!nextSession.location.isNullOrBlank()) " · " + nextSession.location else ""),
                timeText = PersianDigits.time(nextSession.startMinute, persian),
                colorHex = course?.color ?: "#2D6A4F",
                chipText = Countdown.text(
                    now.toLocalDate().atTime(nextSession.startMinute / 60, nextSession.startMinute % 60),
                    now, persian,
                ).text,
                overdue = false,
                toTimetable = true,
            )
        } else {
            deadlines.firstOrNull()?.let { d ->
                HeroUi(
                    title = d.task.title,
                    subtitle = taskTypeLabel(d.task.type),
                    timeText = PersianDigits.toPersian(d.task.dueAt.substring(11, 16)),
                    colorHex = "#2D6A4F",
                    chipText = d.countdown.text,
                    overdue = d.countdown.overdue,
                    toTimetable = false,
                )
            }
        }

        UiState(
            dateText = headerText(now.toLocalDate(), persian),
            greeting = greetingFor(now.hour),
            hero = hero,
            week = weekStrip(now.toLocalDate(), persian),
            items = (sessionItems + blockItems + chunkItems).sortedBy { it.startMinute },
            deadlines = deadlines,
            habits = habits.map { h -> h to (h.id in checkedIds) },
            persian = persian,
            atRiskCount = atRiskCount,
            planMessage = planMessage,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    /** Tap to check/uncheck a habit for today (§4.1). */
    fun toggleHabit(habit: Habit, checked: Boolean) = viewModelScope.launch {
        if (checked) habitDao.insertCheck(HabitCheck(habitId = habit.id, date = todayIso))
        else habitDao.deleteCheck(habit.id, todayIso)
    }

    /** §17.4c: tap a growth-habit row → check SMALL today (R2; undo in detail). */
    fun checkGrowthSmall(habitId: Long) = viewModelScope.launch {
        val err = chellehService.checkIn(habitId, clock.today(), com.hamdars.app.core.model.BiteKind.SMALL)
        _growthMsg.value = err ?: "ثبت شد ✔"
    }

    /** "برنامه امروز رو بچین" (§5): regenerate today's AUTO plan. */
    fun generateDailyPlan() = viewModelScope.launch {
        planMessageFlow.value = null
        runCatching { planService.generateDaily() }.onSuccess { r ->
            planMessageFlow.value = when {
                r.emptyTasks -> "هیچ تسکی برای چیدن نیست"
                r.placed == 0 -> "امروز فضای خالی نداری"
                r.atRisk > 0 -> "برنامه چیده شد · ${faNum(r.atRisk)} بلاک در خطر"
                else -> "برنامه امروز چیده شد · ${faNum(r.placed)} بلاک"
            }
        }.onFailure {
            planMessageFlow.value = "چیدن برنامه ناموفق بود — دوباره تلاش کن"
        }
    }

    /** "برنامه هفته رو بچین" (§5): regenerate the whole Jalali week's AUTO plan. */
    fun generateWeeklyPlan() = viewModelScope.launch {
        planMessageFlow.value = null
        runCatching { planService.generateWeekly() }.onSuccess { r ->
            planMessageFlow.value = when {
                r.emptyTasks -> "هیچ تسکی برای چیدن نیست"
                r.placed == 0 -> "این هفته فضای خالی نداری"
                r.atRisk > 0 -> "برنامه هفته چیده شد · ${faNum(r.atRisk)} بلاک در خطر"
                else -> "برنامه هفته چیده شد · ${faNum(r.placed)} بلاک"
            }
        }.onFailure {
            planMessageFlow.value = "چیدن برنامه ناموفق بود — دوباره تلاش کن"
        }
    }

    private fun faNum(n: Int): String =
        PersianDigits.toPersian(n.toString())

    /** Chunk actions from the Today timeline (§5: pin/move/resize/done/skip/delete). */
    fun togglePin(chunkId: Long, pinned: Boolean) = viewModelScope.launch {
        chunkById(chunkId)?.let { planService.setPinned(it, pinned) }
    }

    fun chunkDone(chunkId: Long) = viewModelScope.launch {
        chunkById(chunkId)?.let {
            planService.setStatus(it, com.hamdars.app.core.model.PlanStatus.DONE)
        }
    }

    fun chunkSkipped(chunkId: Long) = viewModelScope.launch {
        chunkById(chunkId)?.let {
            planService.setStatus(it, com.hamdars.app.core.model.PlanStatus.SKIPPED)
        }
    }

    fun deleteChunk(chunkId: Long) = viewModelScope.launch {
        chunkById(chunkId)?.let { planService.delete(it) }
    }

    fun moveChunk(chunkId: Long, newStartMinute: Int) = viewModelScope.launch {
        runCatching {
            chunkById(chunkId)?.let { planService.move(it, newStartMinute) }
        }
    }

    fun resizeChunk(chunkId: Long, newDurationMinutes: Int) = viewModelScope.launch {
        runCatching {
            chunkById(chunkId)?.let { planService.resize(it, newDurationMinutes) }
        }
    }

    private val chunkCache = mutableMapOf<Long, PlanChunk>()
    private suspend fun chunkById(id: Long): PlanChunk? {
        val cached = chunkCache[id]
        if (cached != null) return cached
        val fresh = planDao.forDate(todayIso).firstOrNull { it.id == id }
        if (fresh != null) chunkCache[id] = fresh
        return fresh
    }

    /** FAB "+" → new task form (§4.1); creation goes through TaskService. */
    fun saveTask(task: Task) = viewModelScope.launch {
        if (task.id == 0L) {
            taskService.createTask(
                com.hamdars.app.service.TaskDraft(
                    title = task.title,
                    type = com.hamdars.app.core.model.TaskType.valueOf(task.type),
                    courseId = task.courseId,
                    dueAt = java.time.LocalDateTime.parse(task.dueAt),
                    priority = com.hamdars.app.core.model.TaskPriority.valueOf(task.priority),
                    estimateMinutes = task.estimateMinutes,
                    notes = task.notes,
                ),
            )
        } else {
            taskDao.update(task)
        }
    }

    private fun headerText(date: java.time.LocalDate, persian: Boolean): String {
        val j = JalaliDate.fromGregorian(date)
        val dow = JalaliDate.iranDayOfWeek(date)
        val raw = "${JalaliDate.WEEKDAYS[dow]} ${j.jd} ${j.monthName} ${j.jy}"
        return if (persian) PersianDigits.toPersian(raw) else raw
    }

    /** Short day-part greeting (D4 header). */
    private fun greetingFor(hour: Int): String = when (hour) {
        in 5..11 -> "صبح بخیر"
        in 12..16 -> "ظهر بخیر"
        in 17..19 -> "عصر بخیر"
        else -> "شب بخیر"
    }

    /** Saturday-first Jalali week strip containing [today] (D4 header). */
    private fun weekStrip(today: java.time.LocalDate, persian: Boolean): List<WeekDayUi> {
        val dow = JalaliDate.iranDayOfWeek(today)
        val sat = today.minusDays(dow.toLong())
        return (0..6).map { i ->
            val date = sat.plusDays(i.toLong())
            val j = JalaliDate.fromGregorian(date)
            WeekDayUi(
                label = JalaliDate.WEEKDAYS[i].take(1),
                dayText = if (persian) PersianDigits.toPersian(j.jd.toString()) else j.jd.toString(),
                isToday = date == today,
            )
        }
    }

    /** Vocab decks with a non-empty queue, for the Today card (D4; empty forever until V2). */
    val vocabQueues: kotlinx.coroutines.flow.StateFlow<List<VocabService.DeckQueue>> =
        kotlinx.coroutines.flow.flow { emit(vocabService.decksWithQueue()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

/**
 * One timeline event (mockup §.event): a node on the rule, the time in a
 * narrow column, then the block.
 *
 * The rule is drawn per-row rather than once behind the list, because each row
 * knows its own height and a `LazyColumn` cannot give a shared line a
 * continuous extent. Consecutive rows share an edge, so the segments join into
 * one unbroken line; a row that is scrolled out of view takes its segment with
 * it, which is the one behaviour worth knowing about.
 *
 * Chunk rows keep every v3 affordance: tap for the action sheet, the pin/lab
 * markers, and the quick "انجام شد".
 */
@Composable
private fun TimelineItemRow(
    item: TodayViewModel.Item,
    persian: Boolean,
    viewModel: TodayViewModel,
) {
    val color = CoursePalette.parse(item.colorHex)
    val atRisk = item.chunkAtRisk
    val trackLine = MaterialTheme.colorScheme.outlineVariant
    val outlineHairline = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
    // At-risk keeps terracotta, now via the urgency ramp rather than
    // colorScheme.tertiary, so an overdue block cannot be confused with the
    // violet tertiary used for plain study blocks.
    val ramp = if (atRisk) {
        com.hamdars.app.ui.theme.HamPalettes.urgency(
            com.hamdars.app.ui.theme.LocalHamDarkTheme.current, "urgent",
        )
    } else {
        null
    }
    var showActions by remember { mutableStateOf(false) }
    var showMove by remember { mutableStateOf(false) }
    var showResize by remember { mutableStateOf(false) }
    val isAuto = item.chunkId != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .then(if (isAuto) Modifier.clickable { showActions = true } else Modifier),
    ) {
        // Node on the rule. The line is 2dp `--ov`; the node is a 12dp circle
        // with a surface fill and a 3dp ring, so the line appears to pass
        // behind it instead of through it.
        Box(
            Modifier
                .width(20.dp)
                .height(IntrinsicSize.Min)
                .drawBehind {
                    val x = size.width / 2f
                    drawLine(
                        color = trackLine,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 2.dp.toPx(),
                    )
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                Modifier
                    .padding(top = 5.dp)
                    .size(12.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .border(3.dp, ramp?.content ?: color, CircleShape),
            )
        }
        Spacer(Modifier.size(10.dp))
        // Time column: tabular so a column of times does not shimmer as the
        // digits change.
        Text(
            PersianDigits.time(item.startMinute, persian),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(48.dp),
        )
        Spacer(Modifier.size(10.dp))
        val blockShape = RoundedCornerShape(HamShapes.Row)
        val blockBg = when {
            ramp != null -> ramp.container
            isAuto -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surface
        }
        val blockFg = when {
            ramp != null -> ramp.content
            isAuto -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        }
        Surface(
            shape = blockShape,
            color = blockBg,
            border = if (ramp == null && !isAuto) {
                androidx.compose.foundation.BorderStroke(1.dp, outlineHairline)
            } else {
                null
            },
            modifier = Modifier.weight(1f),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.isLab) {
                            Icon(
                                Icons.Default.Science, "آزمایشگاه",
                                tint = if (ramp != null) ramp.content else color,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.size(4.dp))
                        }
                        if (item.chunkPinned) {
                            Icon(
                                Icons.Default.PushPin, "سنجاق‌شده",
                                tint = if (ramp != null) ramp.content else color,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.size(4.dp))
                        }
                        Text(
                            item.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = blockFg,
                        )
                    }
                    Text(
                        item.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ramp != null) ramp.content else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (item.chunkId != null && !item.chunkDone) {
                    androidx.compose.material3.TextButton(
                        onClick = { viewModel.chunkDone(item.chunkId) },
                    ) { Text("انجام شد", style = MaterialTheme.typography.labelSmall) }
                }
            }
        }
    }
    if (showActions && item.chunkId != null) {
        ChunkActionsSheet(
            item = item,
            onDismiss = { showActions = false },
            onPin = { viewModel.togglePin(item.chunkId, !item.chunkPinned); showActions = false },
            onDone = { viewModel.chunkDone(item.chunkId); showActions = false },
            onSkip = { viewModel.chunkSkipped(item.chunkId); showActions = false },
            onDelete = { viewModel.deleteChunk(item.chunkId); showActions = false },
            onMove = { showMove = true },
            onResize = { showResize = true },
        )
    }
    if (showMove && item.chunkId != null) {
        TimeFieldDialog(
            title = "انتقال به ساعت",
            initialMinute = item.startMinute,
            onDismiss = { showMove = false },
            onConfirm = {
                viewModel.moveChunk(item.chunkId, it)
                showMove = false; showActions = false
            },
        )
    }
    if (showResize && item.chunkId != null) {
        DurationFieldDialog(
            title = "تغییر مدت (دقیقه)",
            initialMinutes = item.endMinute - item.startMinute,
            onDismiss = { showResize = false },
            onConfirm = {
                viewModel.resizeChunk(item.chunkId, it)
                showResize = false; showActions = false
            },
        )
    }
}

/**
 * One upcoming deadline (mockup §.list .row): an icon tile, the task, and an
 * urgency chip.
 *
 * The v3 version coloured a pill and nothing else. This one uses
 * `HamDeadlineChip`, which carries the ramp colour **and** a glyph **and** an
 * explicit Persian word — so an overdue task is still identifiable in greyscale
 * or with any form of colour blindness, which is exactly the case where
 * misreading a deadline costs the most.
 */
@Composable
private fun DeadlineRow(d: TodayViewModel.DeadlineUi) {
    val bucket = com.hamdars.app.ui.kit.ham.countdownBucket(
        overdue = d.countdown.overdue,
        text = d.countdown.text,
    )
    PaperRow {
        IconTile(
            icon = if (d.countdown.overdue) Icons.Filled.WarningAmber else Icons.Outlined.TaskAlt,
            contentDescription = null,
            tint = if (d.countdown.overdue) {
                com.hamdars.app.ui.theme.HamPalettes.urgency(
                    com.hamdars.app.ui.theme.LocalHamDarkTheme.current, "urgent",
                ).content
            } else {
                MaterialTheme.colorScheme.primary
            },
        )
        Column(Modifier.weight(1f)) {
            Text(
                d.task.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Text(
                d.countdown.text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HamDeadlineChip(bucket = bucket, text = d.countdown.text)
    }
}

/** Saturday-first week strip (D4): today pill highlighted; tap = week context (timetable). */
@Composable
private fun WeekStrip(
    week: List<TodayViewModel.WeekDayUi>,
    onDayClick: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        week.forEach { day ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = Spacing.S7)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .clickable(onClick = onDayClick)
                    .background(
                        if (day.isToday) MaterialTheme.colorScheme.primaryContainer
                        else Color.Transparent,
                    )
                    .padding(vertical = Spacing.S1),
            ) {
                Text(
                    day.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (day.isToday) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Text(
                    day.dayText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (day.isToday) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
    }
}

/** Domain switcher chips (UXD-001): All, Study, Work, Personal. */
@Composable
private fun DomainSwitcherRow(
    selectedDomain: HamDomain,
    onDomainChange: (HamDomain) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.S4),
        horizontalArrangement = Arrangement.spacedBy(Spacing.S2),
    ) {
        listOf<Pair<HamDomain, String>>(
            HamDomain.Study to stringResource(R.string.today_domain_study),
            HamDomain.Work to stringResource(R.string.today_domain_work),
            HamDomain.Personal to stringResource(R.string.today_domain_personal),
        ).forEach { (domain, label) ->
            HamChip(
                label = label,
                selected = selectedDomain == domain,
                onClick = { onDomainChange(domain) },
                variant = HamChipVariant.Filter,
                domain = domain,
            )
        }
    }
}

/** Friendly empty state with icon and action button. */
@Composable
private fun EmptyState(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Outlined.EventNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(Spacing.S3))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(Spacing.S1))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = Spacing.S6),
        )
        Spacer(Modifier.height(Spacing.S4))
        HamButton(
            label = actionLabel,
            onClick = onAction,
            variant = HamButtonVariant.Primary,
        )
    }
}

/** Deck picker sheet when several decks have queues (D4). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VocabDeckPickerSheet(
    queues: List<VocabService.DeckQueue>,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit,
) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(
            topStart = com.hamdars.app.ui.theme.Radius.Sheet,
            topEnd = com.hamdars.app.ui.theme.Radius.Sheet,
        ),
    ) {
        Text(
            "کدام دسته؟",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = Spacing.S4, vertical = Spacing.S1),
        )
        queues.forEach { q ->
            com.hamdars.app.ui.kit.ham.HamListRow(
                title = q.deck.name,
                subtitle = "${PersianDigits.num(q.dueCount + q.newCount)} کارت",
                onClick = { onPick(q.deck.id) },
            )
        }
        Spacer(Modifier.height(Spacing.S4))
    }
}

/** Loading skeletons for the first frame (D6): hero + timeline rows. */
@Composable
private fun SkeletonBody(modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .padding(Spacing.S4),
    ) {
        HamSkeletonLine(
            width = Spacing.S7 * 3,
            height = Spacing.S6,
        )
        Spacer(Modifier.height(Spacing.S2))
        HamSkeletonCard(
            height = Spacing.S7 * 3,
        )
        Spacer(Modifier.height(Spacing.S2))
        repeat(3) {
            HamSkeletonLine(
                width = Spacing.S7 * 7,
                height = Spacing.S6,
            )
            Spacer(Modifier.height(Spacing.S1))
        }
    }
}

/** TODAY home screen (D4 "Blossom"): greeting + week strip + hero + timeline + deadlines + habits. */
@Composable
fun TodayScreen(
    onOpenGrowth: (Long) -> Unit = {},
    onOpenTimetable: () -> Unit = {},
    onOpenTasks: () -> Unit = {},
    onOpenVocabDeck: (Long) -> Unit = {},
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val growth by viewModel.growth.collectAsState()
    val growthMsg by viewModel.growthMsg.collectAsState()
    var showTaskForm by remember { mutableStateOf(false) }
    // Slice 6 local-NL modal: the FAB opens the sentence bar first; the manual
    // form is one tap away (works with AI mode = NONE — rule-based parser).
    var showQuickAdd by remember { mutableStateOf(false) }
    var quickPrefill by remember {
        mutableStateOf<com.hamdars.app.ai.parse.TaskDraftResult.Parsed?>(null)
    }
    val quickVm: com.hamdars.app.ui.screens.ai.QuickAddViewModel = hiltViewModel()
    var planning by remember { mutableStateOf(false) }
    val courses by viewModel.courses.collectAsState()
    val briefing by viewModel.briefing.collectAsState()
    val vocabQueues by viewModel.vocabQueues.collectAsState()
    var showVocabPicker by remember { mutableStateOf(false) }
    var selectedDomain by remember { mutableStateOf(HamDomain.Study) }

    Scaffold(
        floatingActionButton = {
            HamButton(
                label = stringResource(R.string.today_fast_capture),
                onClick = { showQuickAdd = true },
                variant = HamButtonVariant.Primary,
                icon = { Icon(Icons.Default.Add, null) },
            )
        },
    ) { pad ->
     Box(Modifier.fillMaxSize()) {
        // The «حاشیه‌نویس» signature: a 4dp rule 12dp in from the right edge,
        // fixed to the viewport rather than scrolling with the list — a margin
        // you have to scroll is not a margin (mockup `.margin-rule`).
        MarginRuleHost(
            Modifier
                .align(Alignment.CenterStart)
                .padding(start = 12.dp),
        )
        // Loading skeletons (D6): the initial UiState has an empty dateText;
        // first real emission replaces these with content. No timers involved.
        if (state.dateText.isEmpty()) {
            SkeletonBody(Modifier.padding(pad))
        } else {
        // LazyColumn (§13): only visible rows are composed, cutting first-frame
        // cost on tab switch from ~35ms to ~2 frames of work.
        androidx.compose.foundation.lazy.LazyColumn(
            modifier = Modifier
                .padding(pad)
                .fillMaxSize(),
            // The mockup's own content box: `padding: 24px 24px 112px 26px`.
            // The start side is 26dp because the 4dp margin rule sits 12dp in
            // from the right edge and occupies 12-16dp — at the old 16dp
            // padding the rule ran straight through the hero border and clipped
            // the section titles.
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 26.dp,
                top = 24.dp,
                end = 24.dp,
                bottom = 112.dp,
            ),
        ) {
            item(key = "header") {
                TodayTopBar(
                    greeting = state.greeting,
                    dateText = state.dateText.ifEmpty { "\u2026" },
                )
                Spacer(Modifier.height(Spacing.S3))
                WeekStrip(
                    week = state.week,
                    onDayClick = { onOpenTimetable() },
                )
            }

            // Slice 6: daily briefing card (local template, read-only).
            if (briefing.lines.isNotEmpty()) {
                item(key = "briefing") {
                    com.hamdars.app.ui.kit.ham.HamCard(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(Spacing.S3)) {
                            Text(
                                "خلاصه امروز",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Spacer(Modifier.height(Spacing.S1))
                            briefing.lines.forEach { line ->
                                Text(
                                    "• $line",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(Spacing.S3))
                }
            }

            // Domain Switcher Chips (UXD-001)
            item(key = "domainSwitcher") {
                Spacer(Modifier.height(Spacing.S3))
                DomainSwitcherRow(selectedDomain = selectedDomain, onDomainChange = { selectedDomain = it })
                Spacer(Modifier.height(Spacing.S2))
            }

            // Quick Action Bar: "چیدن برنامه هفته"
            item(key = "quickAction") {
                HamButton(
                    label = stringResource(R.string.today_quick_action_weekly_plan),
                    onClick = { planning = true; viewModel.generateWeeklyPlan() },
                    variant = HamButtonVariant.Primary,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Spacing.S3))
            }

            // Hero "Next" (mockup §.hero): eyebrow, then the one focal surface
            // of the page — 22dp radius, hairline, 4dp primary bar on the start
            // edge. The v3 course colour dot is gone; the bar carries the
            // emphasis and the course colour rides in the meta chip instead,
            // so a course is still identifiable without a 40dp circle.
            state.hero?.let { hero ->
                item(key = "hero") {
                    Spacer(Modifier.height(Spacing.S4))
                    Eyebrow("\u0628\u0639\u062f\u06cc")
                    Spacer(Modifier.height(Spacing.S1))
                    PaperHeroCard(
                        onClick = { if (hero.toTimetable) onOpenTimetable() else onOpenTasks() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            hero.subtitle.ifEmpty { state.dateText },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            hero.timeText,
                            style = com.hamdars.app.ui.theme.HamNumeralHero,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            hero.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            Modifier.padding(top = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            PaperChip(
                                text = hero.chipText,
                                emphasized = !hero.overdue,
                            )
                            if (hero.overdue) {
                                PaperChip(text = "\u062f\u0648\u0631\u06cc", emphasized = false)
                            }
                        }
                    }
                }
            }

            // Auto-planner entries (§5): daily + weekly variants.
            item(key = "planner") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { planning = true; viewModel.generateDailyPlan() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(HamShapes.Control),
                    ) {
                        Text("برنامه امروز", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = { planning = true; viewModel.generateWeeklyPlan() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(HamShapes.Control),
                    ) {
                        Text("برنامه هفتگی", style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (planning) {
                    androidx.compose.runtime.LaunchedEffect(state.planMessage) {
                        if (state.planMessage != null) planning = false
                    }
                    if (state.planMessage == null) {
                        androidx.compose.material3.LinearProgressIndicator(
                            Modifier.fillMaxWidth().padding(top = Spacing.S2),
                        )
                    }
                }
                state.planMessage?.let { msg ->
                    Text(
                        msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = Spacing.S2),
                    )
                }
                // At-risk warning banner (§5 edge case).
                if (state.atRiskCount > 0) {
                    Text(
                        "هشدار: ${PersianDigits.toPersian(state.atRiskCount.toString())} بلاک بعد از مهلت تسک افتاده (قرمز)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(top = Spacing.S2),
                    )
                }
                Spacer(Modifier.height(Spacing.S2))
            }

            // Timeline (merged, §4.1) — mockup §.timeline: a 2dp rule in the
            // start gutter with a node on it per event, the time in a narrow
            // column, then the block.
            item(key = "timelineTitle") {
                SectionHead(
                    title = "امروز",
                    actionLabel = "نمای روز",
                    onAction = onOpenTimetable,
                )
            }
            if (state.items.isEmpty()) {
                item(key = "timelineEmpty") {
                    EmptyState(
                        title = stringResource(R.string.today_empty_title),
                        subtitle = stringResource(R.string.today_empty_subtitle),
                        actionLabel = stringResource(R.string.today_empty_action),
                        onAction = { showTaskForm = true },
                    )
                }
            } else {
                itemsIndexed(
                    state.items,
                    key = { i, item -> "tl_${i}_${item.title}_${item.startMinute}" },
                ) { _, item ->
                    TimelineItemRow(item, persian = state.persian, viewModel = viewModel)
                }
            }

            item(key = "deadlinesTitle") {
                SectionHead(
                    title = "موعدهای نزدیک",
                    actionLabel = if (state.deadlines.isNotEmpty()) "همه" else null,
                    onAction = onOpenTasks,
                )
            }
            if (state.deadlines.isEmpty()) {
                item(key = "deadlinesEmpty") {
                    EmptyState(
                        title = "تسکی با مهلت نداری",
                        subtitle = "برای اضافه کردن تسک جدید از دکمه پایین استفاده کنید",
                        actionLabel = stringResource(R.string.today_empty_action),
                        onAction = { showTaskForm = true },
                    )
                }
            } else {
                itemsIndexed(
                    state.deadlines,
                    key = { _, d -> "dl_${d.task.id}" },
                ) { _, d ->
                    DeadlineRow(d)
                    // The mockup separates rows with 8dp of air, not a rule:
                    // a hairline row already has a border, and a divider on top
                    // of it draws two lines 1dp apart.
                    Spacer(Modifier.height(8.dp))
                }
            }

item(key = "habitsTitle") {
                SectionHead(title = "عادت امروز")
            }
            // Habit/Chelleh Card using HamCard
            item(key = "habitChellehCard") {
                HamCard(
                    variant = HamCardVariant.Elevated,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(Spacing.S3)) {
                        // Habits section
                        if (state.habits.isEmpty()) {
                            // Empty state for habits
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.S3),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        stringResource(R.string.today_habit_card_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        stringResource(R.string.today_habit_card_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                HamButton(
                                    label = stringResource(R.string.today_habit_card_action),
                                    onClick = { onOpenTasks() },
                                    variant = HamButtonVariant.Text,
                                )
                            }
                        } else {
                            Column {
                                state.habits.forEach { (habit, checked) ->
                                    PaperRow {
                                        com.hamdars.app.ui.kit.ham.HamHabitRing(
                                            checked = checked,
                                            onCheckedChange = { viewModel.toggleHabit(habit, it) },
                                            contentDescription = habit.name,
                                        )
                                        Text(
                                            habit.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    if (habit != state.habits.last().first) {
                                        Spacer(Modifier.height(Spacing.S1))
                                        Divider(
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            modifier = Modifier.padding(start = 48.dp),
                                        )
                                        Spacer(Modifier.height(Spacing.S1))
                                    }
                                }
                            }
                        }
                        
                        // Chelleh (Growth) section
                        if (growth.isNotEmpty()) {
                            Spacer(Modifier.height(Spacing.S3))
                            Divider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                            Spacer(Modifier.height(Spacing.S3))
                            
                            Text(
                                stringResource(R.string.today_chellah_card_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(Spacing.S2))
                            
                            Column {
                                growth.forEach { g ->
                                    PaperRow(onClick = { viewModel.checkGrowthSmall(g.habit.id) }) {
                                        Text(g.habit.emoji, style = MaterialTheme.typography.titleLarge)
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                g.habit.name,
                                                style = MaterialTheme.typography.bodyLarge,
                                            )
                                            Text(
                                                "چله ${PersianDigits.num(g.number)} • روز ${PersianDigits.num(g.day)} از ۴۰" +
                                                    " • ${com.hamdars.app.core.chelleh.ChellehFormat.biteValue(g.habit, g.small)} — ضربه: ثبت لقمه کوچک",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            // BUG-005 lazy truth: the DB row still says ACTIVE,
                                            // but the in-memory evaluation disagrees — tell the
                                            // user instead of silently writing the transition.
                                            when (g.lazyResult) {
                                                is com.hamdars.app.core.chelleh.ChellehEngine.RolloverResult.Failed -> Text(
                                                    "این چله طبق ارزیابی ناتمام مونه — برای شروع دور بعدی بازش کن",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.error,
                                                )
                                                is com.hamdars.app.core.chelleh.ChellehEngine.RolloverResult.Completed -> Text(
                                                    "این چله تکمیل شده — برای شروع چله بعدی بازش کن",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                                else -> {}
                                            }
                                        }
                                        TextButton(onClick = { onOpenGrowth(g.habit.id) }) {
                                            Text("جزئیات", style = MaterialTheme.typography.labelMedium)
                                        }
                                        IconButton(onClick = { viewModel.checkGrowthSmall(g.habit.id) }) {
                                            Icon(
                                                Icons.Default.Add,
                                                "ثبت لقمه",
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    if (g != growth.last()) {
                                        Spacer(Modifier.height(Spacing.S1))
                                        Divider(
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            modifier = Modifier.padding(start = 48.dp),
                                        )
                                        Spacer(Modifier.height(Spacing.S1))
                                    }
                                }
                            }
                            growthMsg?.let { msg ->
                                Spacer(Modifier.height(Spacing.S2))
                                Text(
                                    msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (msg == "ثبت شد ✔") {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // §17.4c — growth (chelleh) habits: tap = check SMALL, button = open detail.
            // (Now integrated into the Habit/Chelleh Card above)
            // if (growth.isNotEmpty()) { ... } // REMOVED - merged into Habit/Chelleh Card

            // Vocab card (D4): only when a queue exists. V2 provides the
            // vocab/review/{deckId} route that onOpenVocabDeck navigates to.
            if (vocabQueues.isNotEmpty()) {
                val total = vocabQueues.sumOf { it.dueCount + it.newCount }
                item(key = "vocabCard") {
                    SectionHead(title = "مرور واژه")
                    val open = {
                        if (vocabQueues.size == 1) onOpenVocabDeck(vocabQueues.first().deck.id)
                        else showVocabPicker = true
                    }
                    PaperRow(onClick = open) {
                        IconTile(Icons.Default.MenuBook, contentDescription = null)
                        Column(Modifier.weight(1f)) {
                            Text(
                                "مرور لغت",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                "${PersianDigits.num(total)} کارت",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        PaperChip(text = "مرور", emphasized = true)
                    }
                }
            }
        }
        } // else: content
     }
    }

    // Deck picker when several decks have queues (D4).
    if (showVocabPicker) {
        VocabDeckPickerSheet(
            queues = vocabQueues,
            onDismiss = { showVocabPicker = false },
            onPick = { id -> showVocabPicker = false; onOpenVocabDeck(id) },
        )
    }

    if (showQuickAdd) {
        com.hamdars.app.ui.kit.ham.HamSheet(
            title = "ثبت سریع تسک",
            onDismiss = { showQuickAdd = false },
            onSave = { showQuickAdd = false; showTaskForm = true },
            saveLabel = "فرم دستی",
            dismissLabel = "بستن",
        ) {
            Column(Modifier.padding(horizontal = Spacing.S4)) {
                Text(
                    "جمله‌ات رو بنویس؛ تفکیک فارسی همین‌جا و بدون اینترنت انجام می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.S2))
                com.hamdars.app.ui.screens.ai.QuickAddBar(
                    courses = courses,
                    vm = quickVm,
                    onConfirm = { parsed ->
                        quickPrefill = parsed
                        showQuickAdd = false
                        showTaskForm = true
                    },
                )
                Spacer(Modifier.height(Spacing.S2))
            }
        }
    }

    if (showTaskForm) {
        TaskFormDialog(
            existing = null,
            courses = courses,
            clock = viewModel.appClock,
            prefillTitle = quickPrefill?.title,
            prefillType = quickPrefill?.type?.name,
            prefillDueAt = quickPrefill?.dueAt?.toString(),
            prefillPriority = quickPrefill?.priority?.name,
            prefillCourseName = quickPrefill?.courseName,
            prefillEstimate = quickPrefill?.estimateMinutes,
            prefillNotes = quickPrefill?.notes,
            onDismiss = { showTaskForm = false; quickPrefill = null },
            onSave = { viewModel.saveTask(it); showTaskForm = false; quickPrefill = null },
        )
    }
}

/** Bottom-sheet-ish action dialog for a plan chunk (§5: pin/move/resize/delete/done/skip). */
@Composable
private fun ChunkActionsSheet(
    item: TodayViewModel.Item,
    onDismiss: () -> Unit,
    onPin: () -> Unit,
    onDone: () -> Unit,
    onSkip: () -> Unit,
    onDelete: () -> Unit,
    onMove: () -> Unit,
    onResize: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.title) },
        text = {
            Column {
                val rows = listOf(
                    (if (item.chunkPinned) "برداشتن سنجاق" else "سنجاق کردن") to onPin,
                    "انتقال (تغییر ساعت)" to onMove,
                    "تغییر مدت" to onResize,
                    "انجام شد" to onDone,
                    "رد شدن" to onSkip,
                    "حذف" to onDelete,
                )
                rows.forEach { (label, action) ->
                    androidx.compose.material3.TextButton(
                        onClick = action,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(label) }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("بستن") }
        },
    )
}

/** Simple hour:minute picker dialog reusing the shared TimeField. */
@Composable
private fun TimeFieldDialog(
    title: String,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var hour by remember { mutableStateOf((initialMinute / 60).toString()) }
    var minute by remember { mutableStateOf((initialMinute % 60).toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Row {
                    androidx.compose.material3.OutlinedTextField(
                        value = hour,
                        onValueChange = { hour = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("ساعت") },
                        modifier = Modifier.weight(1f).padding(end = Spacing.S1),
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = minute,
                        onValueChange = { minute = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("دقیقه") },
                        modifier = Modifier.weight(1f).padding(start = Spacing.S1),
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                val h = hour.toLatinDigits().toIntOrNull()
                val m = minute.toLatinDigits().toIntOrNull()
                if (h == null || m == null || h !in 0..23 || m !in 0..59) {
                    error = "ساعت نامعتبر است (۰ تا ۲۳:۵۹)"
                } else {
                    onConfirm(h * 60 + m)
                }
            }) { Text("تایید") }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("لغو") }
        },
    )
}

/** Duration-in-minutes dialog. */
@Composable
private fun DurationFieldDialog(
    title: String,
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var value by remember { mutableStateOf(initialMinutes.toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                androidx.compose.material3.OutlinedTextField(
                    value = value,
                    onValueChange = { value = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("دقیقه") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                val v = value.toLatinDigits().toIntOrNull()
                if (v == null || v <= 0) error = "مدت باید بیشتر از صفر باشد"
                else onConfirm(v)
            }) { Text("تایید") }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("لغو") }
        },
    )
}

fun typeLabel(type: String): String = when (type) {
    "LECTURE" -> "نظری"
    "LAB" -> "آزمایشگاه"
    "TUTORIAL" -> "تمرین"
    else -> type
}

fun kindLabel(kind: String): String = when (kind) {
    "SLEEP" -> "خواب"
    "MEAL" -> "غذا"
    "COMMUTE" -> "رفت‌وآمد"
    else -> "سایر"
}



