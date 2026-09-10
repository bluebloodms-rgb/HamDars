package com.hamdars.app.ui.screens.more

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.report.WeeklyReportBuilder
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.HabitDao
import com.hamdars.app.data.db.StudyLogDao
import com.hamdars.app.data.db.TaskDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class WeeklyReportViewModel @Inject constructor(
    clock: AppClock,
    studyLogDao: StudyLogDao,
    taskDao: TaskDao,
    habitDao: HabitDao,
    courseDao: CourseDao,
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
}
/** Weekly report (§4.6). */
@Composable
fun WeeklyReportScreen(onBack: () -> Unit, viewModel: WeeklyReportViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()

    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
        Text("گزارش هفتگی", style = MaterialTheme.typography.headlineSmall)
        Text(state.title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text("دقایق مطالعه به تفکیک درس", style = MaterialTheme.typography.titleMedium)
        if (state.bars.isEmpty()) {
            Text(
                "هنوز سابقه مطالعه‌ای برای این هفته نیست",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            val max = state.bars.map { it.minutes }.maxOrNull() ?: 1
            state.bars.forEach { r ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(r.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Box(
                        Modifier
                            .padding(end = 6.dp)
                            .fillMaxWidth(if (max == 0) 0f else r.minutes.toFloat() / max)
                            .height(16.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)),
                    )
                    Text(PersianDigits.num(r.minutes) + " دقیقه", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(4.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "تسک‌ها: " + PersianDigits.num(state.created) + " ساخته، " +
                PersianDigits.num(state.completed) + " تمام، " + PersianDigits.num(state.missed) + " عقب‌افتاده",
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(12.dp))
        Text("عادت‌ها", style = MaterialTheme.typography.titleMedium)
        if (state.habitsText.isBlank()) {
            Text("عادتی ثبت نشده", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(state.habitsText, style = MaterialTheme.typography.bodyMedium)
        }
    }
}