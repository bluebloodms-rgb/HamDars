package com.hamdars.app.ui.screens.more

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Spacing
import com.hamdars.app.ui.theme.Radius
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.ai.AiAssistant
import com.hamdars.app.ai.advisor.StudyAdvisor
import com.hamdars.app.ai.provider.AiMode
import com.hamdars.app.ai.settings.AiSettingsRepository
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.model.TaskStatus
import com.hamdars.app.core.model.TaskType
import com.hamdars.app.core.report.WeeklyReportBuilder
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.HabitDao
import com.hamdars.app.data.db.SessionDao
import com.hamdars.app.data.db.StudyLogDao
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.ui.screens.ai.errorFa
import com.hamdars.app.ui.screens.tasks.formatDueFa
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class WeeklyReportViewModel @Inject constructor(
    clock: AppClock,
    private val studyLogDao: StudyLogDao,
    private val taskDao: TaskDao,
    habitDao: HabitDao,
    private val courseDao: CourseDao,
    private val sessionDao: SessionDao,
    private val assistant: AiAssistant,
    private val aiSettings: AiSettingsRepository,
) : ViewModel() {

    private val today = clock.today()
    private val sat = WeeklyReportBuilder.weekRange(today).first
    private val fri = WeeklyReportBuilder.weekRange(today).second
    private val from = sat.toString()
    private val to = fri.toString()

    data class BarUi(val label: String, val minutes: Int)

    data class UiState(
        val title: String = "",
        val bars: List<BarUi> = emptyList(),
        val completed: Int = 0,
        val created: Int = 0,
        val missed: Int = 0,
        val habitsText: String = "",
    )

    data class AdvisorUi(val busy: Boolean = false, val text: String? = null)

    private val _advisor = kotlinx.coroutines.flow.MutableStateFlow(AdvisorUi())
    val advisor: kotlinx.coroutines.flow.StateFlow<AdvisorUi> = _advisor

    // Reactive combine of the 5 observable sources; builder does the pure math.
    val state = combine(
        studyLogDao.observeBetween(from, to),
        taskDao.observeAll(),
        habitDao.observeAll(),
        courseDao.observeAll(),
        habitDao.observeChecksBetween(from, to),
    ) { logs, tasks, habits, courses, checks ->
        val report = WeeklyReportBuilder.build(today, logs, tasks, habits, checks)
        val courseById = courses.associateBy { it.id }
        val jSat = JalaliDate.fromGregorian(sat)
        val jFri = JalaliDate.fromGregorian(fri)
        val bars = report.minutesByCourse
            .map { (id, mins) -> BarUi(courseById[id]?.name ?: "بدون درس", mins) }
            .sortedByDescending { it.minutes }
        val habitsText = habits.map { h ->
            val pct = report.habitPercent[h.id] ?: 0
            val streak = report.habitStreaks[h.id] ?: 0
            h.name + ": " + PersianDigits.num(pct) + "٪ · رشته " + PersianDigits.num(streak)
        }.joinToString("\n")
        UiState(
            title = PersianDigits.num(jSat.jd) + " " + jSat.monthName + " تا " +
                PersianDigits.num(jFri.jd) + " " + jFri.monthName,
            bars = bars,
            completed = report.tasksCompleted,
            created = report.tasksCreated,
            missed = report.tasksMissed,
            habitsText = habitsText,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    /**
     * Study advisor: builds the full course-schedule snapshot (sessions,
     * open tasks, 7-day minutes, exams, attributes) and asks the AI —
     * or falls back to the rule summary when AI is off or fails.
     */
    fun analyze() {
        if (_advisor.value.busy) return
        _advisor.value = AdvisorUi(busy = true)
        viewModelScope.launch {
            try {
                val courses = courseDao.allOrdered()
                val sessions = sessionDao.all()
                val tasks = taskDao.all()
                val from7 = today.minusDays(6).toString()
                val logs = studyLogDao.between(from7, today.toString())
                val snaps = courses.map { c ->
                    val courseSessions = sessions.filter { it.courseId == c.id }
                        .sortedWith(compareBy({ it.dayOfWeek }, { it.startMinute }))
                        .map {
                            JalaliDate.WEEKDAYS[it.dayOfWeek] + " " +
                                PersianDigits.time(it.startMinute) + "–" +
                                PersianDigits.time(it.endMinute)
                        }
                    val courseTasks = tasks.filter {
                        it.courseId == c.id && it.status != TaskStatus.DONE.name
                    }.sortedBy { it.dueAt }
                    StudyAdvisor.CourseSnapshot(
                        name = c.name,
                        importance = c.importance.coerceIn(1, 5),
                        difficulty = c.difficulty.coerceIn(1, 5),
                        volumePages = c.volumePages.coerceAtLeast(0),
                        sessions = courseSessions,
                        openTasks = courseTasks.map { formatDueFa(it.dueAt) + " " + it.title },
                        minutes7d = logs.filter { it.courseId == c.id }.sumOf { it.minutes },
                        nextExam = courseTasks
                            .filter { it.type == TaskType.EXAM.name }
                            .minByOrNull { it.dueAt }
                            ?.let { formatDueFa(it.dueAt) },
                    )
                }
                val total = logs.sumOf { it.minutes }
                val j = JalaliDate.fromGregorian(today)
                val todayFa = "${j.jd} ${j.monthName} ${j.jy}"
                // The privacy toggle is read here too, not only inside
                // AiAssistant: with course names off there is nothing for the
                // model to reason about, so we skip the call and show the
                // on-device summary instead of an error the user can't act on.
                val sendNames = aiSettings.remoteConfig().sendCourseNames != 0
                val text = if (aiSettings.mode() == AiMode.NONE || !sendNames) {
                    StudyAdvisor.fallbackSummary(snaps, total)
                } else {
                    val (aiText, err) = assistant.adviseStudy(snaps, total, todayFa)
                    aiText ?: (errorFa(err
                        ?: com.hamdars.app.ai.provider.AiError.MalformedResponse) +
                        "\n\n" + StudyAdvisor.fallbackSummary(snaps, total))
                }
                _advisor.value = AdvisorUi(text = text)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _advisor.value = AdvisorUi(text = "نشد؛ دوباره بزن")
            }
        }
    }
}
/** Weekly report (§4.6). */
@Composable
fun WeeklyReportScreen(onBack: () -> Unit, viewModel: WeeklyReportViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()

   // 4dp rule 12dp in from the RTL start (physical right), fixed to the
   // viewport. CenterStart, not CenterEnd: in forced RTL, End is the LEFT.
   Box(Modifier.fillMaxSize()) {
    com.hamdars.app.ui.screens.today.MarginRuleHost(
        Modifier
            .align(Alignment.CenterStart)
            .padding(start = 12.dp),
    )
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 26.dp, end = 24.dp, top = 24.dp, bottom = 24.dp),
    ) {
        // The back affordance stays a real button — this is a pushed route, not
        // a tab, and the mockup has no back control to copy.
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    "بازگشت",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(Spacing.S2))
            Column {
                Text(
                    "گزارش هفتگی",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    state.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        com.hamdars.app.ui.screens.today.SectionHead(
            title = "دقایق مطالعه به تفکیک درس",
            actionLabel = null,
            onAction = null,
        )
        if (state.bars.isEmpty()) {
            Text(
                "هنوز سابقه مطالعه‌ای برای این هفته نیست",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = Spacing.S2),
            )
        } else {
            val max = state.bars.map { it.minutes }.maxOrNull() ?: 1
            state.bars.forEach { r ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(r.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Box(
                        Modifier
                            .padding(end = Spacing.S2)
                            .weight(if (max == 0) 0.001f else r.minutes.toFloat() / max)
                            .height(16.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(Radius.Card)),
                    )
                    Text(PersianDigits.num(r.minutes) + " دقیقه", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(Spacing.S1))
            }
        }
        Spacer(Modifier.height(Spacing.S3))
        Text(
            "تسک‌ها: " + PersianDigits.num(state.created) + " ساخته، " +
                PersianDigits.num(state.completed) + " تمام، " + PersianDigits.num(state.missed) + " عقب‌افتاده",
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(Spacing.S3))
        Text("عادت‌ها", style = MaterialTheme.typography.titleMedium)
        if (state.habitsText.isBlank()) {
            Text("عادتی ثبت نشده", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(state.habitsText, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(Spacing.S3))
        // Study advisor: full schedule context to the AI, rule summary fallback.
        val advisor by viewModel.advisor.collectAsState()
        Text("مشاور هفته", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(Spacing.S1))
        androidx.compose.material3.Button(onClick = { viewModel.analyze() }) {
            Text("تحلیل هوشمند هفته")
        }
        Spacer(Modifier.height(Spacing.S2))
        if (advisor.busy) {
            androidx.compose.material3.CircularProgressIndicator()
        }
        advisor.text?.let { text ->
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    } // Box(fillMaxSize)
}