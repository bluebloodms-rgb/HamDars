package com.hamdars.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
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
import com.hamdars.app.data.db.PlanChunk
import com.hamdars.app.data.db.PlanDao
import com.hamdars.app.data.db.Session
import com.hamdars.app.data.db.SessionDao
import com.hamdars.app.data.db.Settings
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.data.repo.SettingsRepository
import com.hamdars.app.service.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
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
    private val courseDao: CourseDao,
    private val settingsRepo: SettingsRepository,
    private val taskService: com.hamdars.app.service.TaskService,
) : ViewModel() {

    private val todayIso = clock.today().toString()

    /** One row of the merged daily timeline (§4.1). */
    data class Item(
        val startMinute: Int,
        val endMinute: Int,
        val title: String,
        val subtitle: String,
        val colorHex: String,
        val isLab: Boolean = false,
    )

    data class DeadlineUi(val task: Task, val countdown: Countdown.Info)

    data class UiState(
        val dateText: String = "",
        val items: List<Item> = emptyList(),
        val deadlines: List<DeadlineUi> = emptyList(),
        val habits: List<Pair<Habit, Boolean>> = emptyList(),
        val persian: Boolean = true,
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

    private val withCourses = combine(core, courseDao.observeAll()) { c, courses -> c to courses }

    private val withChecks = combine(withCourses, checksFlow) { (c, courses), checks -> Triple(c, courses, checks) }

    val state = combine(withChecks, habitDao.observeAll()) { (c, courses, checks), habits ->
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
                    PersianDigits.time(chunk.startMinute + chunk.durationMinutes, persian),
                colorHex = chunkCourse?.color ?: "#3A6EA5",
            )
        }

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

        UiState(
            dateText = headerText(now.toLocalDate(), persian),
            items = (sessionItems + blockItems + chunkItems).sortedBy { it.startMinute },
            deadlines = deadlines,
            habits = habits.map { h -> h to (h.id in checkedIds) },
            persian = persian,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    /** Tap to check/uncheck a habit for today (§4.1). */
    fun toggleHabit(habit: Habit, checked: Boolean) = viewModelScope.launch {
        if (checked) habitDao.insertCheck(HabitCheck(habitId = habit.id, date = todayIso))
        else habitDao.deleteCheck(habit.id, todayIso)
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
}

@Composable
private fun TimelineItemRow(item: TodayViewModel.Item, persian: Boolean) {
    val color = CoursePalette.parse(item.colorHex)
    androidx.compose.material3.Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp),
        ) {
            Box(
                Modifier
                    .size(12.dp)
                    .background(color, RoundedCornerShape(4.dp)),
            )
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.isLab) {
                        Icon(
                            Icons.Default.Science, "آزمایشگاه",
                            tint = color, modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.size(4.dp))
                    }
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                }
                Text(item.subtitle, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun DeadlineRow(d: TodayViewModel.DeadlineUi) {
    val bg = when {
        d.countdown.overdue -> Color(0xFFB3261E)
        d.countdown.text == "امروز!" -> Color(0xFFEE9B00)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        d.countdown.overdue -> Color.White
        d.countdown.text == "امروز!" -> Color(0xFF3A2B00)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    ) {
        Text(d.task.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .background(bg, RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(d.countdown.text, style = MaterialTheme.typography.labelSmall, color = fg)
        }
    }
}

/** TODAY home screen (§4.1): merged timeline + deadlines card + habits. */
@Composable
fun TodayScreen(viewModel: TodayViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    var showTaskForm by remember { mutableStateOf(false) }
    val courses by viewModel.courses.collectAsState()

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showTaskForm = true },
                text = { Text("تسک جدید") },
                icon = { Icon(Icons.Default.Add, null) },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
        ) {
            Text(state.dateText.ifEmpty { "…" }, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))

            // Timeline (merged, §4.1)
            if (state.items.isEmpty()) {
                Text(
                    "امروز هنوز برنامه‌ای نداری",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                state.items.forEach { item ->
                    TimelineItemRow(item, persian = state.persian)
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("ددلاین‌ها", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            if (state.deadlines.isEmpty()) {
                Text(
                    "تسکی با مهلت نداری",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                state.deadlines.forEach { d ->
                    DeadlineRow(d)
                    androidx.compose.material3.HorizontalDivider()
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("عادت‌های امروز", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            if (state.habits.isEmpty()) {
                Text(
                    "عادتی ثبت نکردی — از بخش «بیشتر» اضافه کن",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                state.habits.forEach { (habit, checked) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { viewModel.toggleHabit(habit, it) },
                        )
                        Text(habit.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }

    if (showTaskForm) {
        TaskFormDialog(
            existing = null,
            courses = courses,
            onDismiss = { showTaskForm = false },
            onSave = { viewModel.saveTask(it); showTaskForm = false },
        )
    }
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



