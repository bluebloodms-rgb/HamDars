package com.hamdars.app.ui.screens.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Radius
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.model.TaskStatus
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.Session
import com.hamdars.app.data.db.SessionDao
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.data.repo.SettingsRepository
import com.hamdars.app.service.TaskService
import com.hamdars.app.ui.screens.CoursePalette
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One rendered month-grid cell. */
data class DayCell(val date: LocalDate, val inMonth: Boolean)

/**
 * Jalali month grid cells (Saturday-first columns, Google-style dimmed
 * neighbours, always a whole number of weeks). Pure — unit-tested.
 */
fun monthCells(jy: Int, jm: Int): List<DayCell> {
    val first = JalaliDate.toGregorian(jy, jm, 1)
    val lead = JalaliDate.iranDayOfWeek(first)
    val len = JalaliDate.daysInMonth(jy, jm)
    val (py, pm) = if (jm == 1) jy - 1 to 12 else jy to jm - 1
    val (ny, nm) = if (jm == 12) jy + 1 to 1 else jy to jm + 1
    val prevLen = JalaliDate.daysInMonth(py, pm)
    val cells = ArrayList<DayCell>(42)
    for (i in lead downTo 1) {
        cells += DayCell(JalaliDate.toGregorian(py, pm, prevLen - i + 1), false)
    }
    for (d in 1..len) cells += DayCell(JalaliDate.toGregorian(jy, jm, d), true)
    var trailing = 1
    while (cells.size % 7 != 0) {
        cells += DayCell(JalaliDate.toGregorian(ny, nm, trailing++), false)
    }
    return cells
}

@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val sessionDao: SessionDao,
    private val taskDao: TaskDao,
    private val courseDao: CourseDao,
    private val settingsRepo: SettingsRepository,
    private val taskService: TaskService,
    private val clock: AppClock,
) : ViewModel() {

    private val today: LocalDate = clock.today()

    /** The real today (the selected date is user navigation, not today). */
    val todayDate: LocalDate get() = today

    var displayJy by mutableStateOf(JalaliDate.fromGregorian(today).jy)
        private set
    var displayJm by mutableStateOf(JalaliDate.fromGregorian(today).jm)
        private set
    var selected by mutableStateOf(today)
        private set

    data class Ui(
        val sessions: List<Session> = emptyList(),
        val tasks: List<Task> = emptyList(),
        val courses: Map<Long, Course> = emptyMap(),
        val persian: Boolean = true,
    )

    val ui = combine(
        sessionDao.observeAll(),
        taskDao.observeAll(),
        courseDao.observeAll(),
        settingsRepo.observe(),
    ) { sessions, tasks, courses, settings ->
        Ui(sessions, tasks, courses.associateBy { it.id }, settings.persianDigits)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Ui())

    fun prevMonth() {
        if (displayJm == 1) { displayJy -= 1; displayJm = 12 } else displayJm -= 1
    }

    fun nextMonth() {
        if (displayJm == 12) { displayJy += 1; displayJm = 1 } else displayJm += 1
    }

    fun goToday() {
        val j = JalaliDate.fromGregorian(today)
        displayJy = j.jy
        displayJm = j.jm
        selected = today
    }

    fun select(date: LocalDate) {
        selected = date
        val j = JalaliDate.fromGregorian(date)
        // Tapping a dimmed neighbour follows it into its own month.
        if (j.jy != displayJy || j.jm != displayJm) {
            displayJy = j.jy
            displayJm = j.jm
        }
    }

    fun toggleTask(task: Task, done: Boolean) = viewModelScope.launch {
        taskService.setStatus(task, done)
    }
}

/**
 * Calendar (Google-style month grid + day agenda, Jalali). Sessions land
 * on their weekday, tasks on their due date, exams marked «آزمون».
 */
@Composable
fun CalendarScreen(
    onOpenCourse: (Long) -> Unit = {},
    vm: CalendarViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsState()
    val cells = monthCells(vm.displayJy, vm.displayJm)
    val monthName = JalaliDate.MONTHS[vm.displayJm - 1]
    val persian = ui.persian

    fun tasksOn(date: LocalDate): List<Task> {
        val iso = date.toString()
        return ui.tasks.filter { it.dueAt.substring(0, 10) == iso }
            .sortedWith(compareBy({ it.status == TaskStatus.DONE.name }, { it.dueAt }))
    }

    fun sessionsOn(date: LocalDate): List<Session> {
        val dow = JalaliDate.iranDayOfWeek(date)
        return ui.sessions.filter { it.dayOfWeek == dow }.sortedBy { it.startMinute }
    }

    // The grid is tap-only, so the whole screen can scroll vertically
    // without gesture conflicts; the agenda below never clips.
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.S4),
    ) {
        Text("تقویم", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(Spacing.S2))

        // Month pager: [ماه قبل] [title + امروز] [ماه بعد] in code order
        // renders right-to-left, so قبل sits on the right. Unambiguous.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextButton(onClick = { vm.prevMonth() }) { Text("ماه قبل") }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    "$monthName ${PersianDigits.num(vm.displayJy, persian)}",
                    style = MaterialTheme.typography.titleLarge,
                )
                TextButton(onClick = { vm.goToday() }) { Text("امروز") }
            }
            TextButton(onClick = { vm.nextMonth() }) { Text("ماه بعد") }
        }

        // Weekday header, Saturday-first like the rest of the app.
        Row(Modifier.fillMaxWidth()) {
            JalaliDate.WEEKDAYS.forEach { name ->
                Text(
                    name,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(Spacing.S1))

        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { cell ->
                    val j = JalaliDate.fromGregorian(cell.date)
                    val isToday = cell.date == vm.todayDate
                    val isSelected = cell.date == vm.selected
                    val dayTasks = tasksOn(cell.date)
                    val daySessions = sessionsOn(cell.date)
                    val marks = (daySessions.size + dayTasks.size).coerceAtMost(4)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(0.92f)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surface
                                },
                            )
                            .clickable { vm.select(cell.date) }
                            .padding(vertical = Spacing.S1)
                            .alpha(if (cell.inMonth) 1f else 0.38f),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .background(
                                    if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    CircleShape,
                                ),
                        ) {
                            Text(
                                PersianDigits.num(j.jd, persian),
                                fontSize = 13.sp,
                                color = if (isToday) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(Modifier.height(Spacing.S1))
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.height(Spacing.S2),
                        ) {
                            repeat(marks) { i ->
                                val dotColor = when {
                                    i < daySessions.size -> {
                                        val c = ui.courses[daySessions[i].courseId]
                                        if (c != null) CoursePalette.parse(c.color)
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    else -> {
                                        val t = dayTasks.getOrNull(i - daySessions.size)
                                        if (t?.type == "EXAM") MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.tertiary
                                    }
                                }
                                Box(
                                    Modifier
                                        .size(Spacing.S2)
                                        .background(dotColor, CircleShape),
                                )
                                if (i < marks - 1) Spacer(Modifier.width(Spacing.S1))
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(Spacing.S3))
        // ---- agenda for the selected day ----
        val selJ = JalaliDate.fromGregorian(vm.selected)
        val selTasks = tasksOn(vm.selected)
        val selSessions = sessionsOn(vm.selected)
        Text(
            "${JalaliDate.WEEKDAYS[JalaliDate.iranDayOfWeek(vm.selected)]} " +
                "${PersianDigits.num(selJ.jd, persian)} ${selJ.monthName}",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(Spacing.S1))
        if (selSessions.isEmpty() && selTasks.isEmpty()) {
            Text(
                "این روز چیزی نداری.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        selSessions.forEach { s ->
            val course = ui.courses[s.courseId]
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenCourse(s.courseId) }
                    .padding(vertical = Spacing.S2),
            ) {
                Box(
                    Modifier
                        .size(Spacing.S2)
                        .background(
                            if (course != null) CoursePalette.parse(course.color)
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            CircleShape,
                        ),
                )
                Spacer(Modifier.width(Spacing.S2))
                Column(Modifier.weight(1f)) {
                    Text(
                        course?.name ?: "",
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${PersianDigits.time(s.startMinute, persian)}–${PersianDigits.time(s.endMinute, persian)}" +
                            (s.location?.let { " • $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        selTasks.forEach { t ->
            val done = t.status == TaskStatus.DONE.name
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.S1),
            ) {
                Checkbox(
                    checked = done,
                    onCheckedChange = { vm.toggleTask(t, it) },
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        t.title,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (t.dueAt.length >= 16) {
                        Text(
                            "ساعت ${PersianDigits.toPersian(t.dueAt.substring(11, 16))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (t.type == "EXAM") {
                    Text(
                        "آزمون",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .background(
                                MaterialTheme.colorScheme.errorContainer,
                                RoundedCornerShape(Radius.Card),
                            )
                            .padding(horizontal = Spacing.S2, vertical = Spacing.S1),
                    )
                }
            }
        }
    }
}
