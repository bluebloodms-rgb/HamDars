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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.format.Countdown
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.data.repo.SettingsRepository
import com.hamdars.app.service.TaskService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@HiltViewModel
class TasksViewModel @Inject constructor(
    private val taskDao: TaskDao,
    private val taskService: TaskService,
    courseDao: CourseDao,
    settingsRepo: SettingsRepository,
    private val clock: AppClock,
) : ViewModel() {

    data class RowUi(val task: Task, val course: Course?, val countdown: Countdown.Info)

    data class UiState(
        val rows: List<RowUi> = emptyList(),
        val courses: List<Course> = emptyList(),
        val persian: Boolean = true,
    )

    val state = combine(taskDao.observeAll(), courseDao.observeAll(), settingsRepo.observe()) { tasks, courses, s ->
        val now = clock.now()
        val nowIso = now.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        // Spec §4.3: overdue first, then dueAt ascending; DONE sinks to bottom.
        val sorted = tasks.sortedWith(
            compareBy<Task> { it.status == "DONE" }
                .thenBy { it.dueAt >= nowIso }
                .thenBy { it.dueAt }
                .thenByDescending { it.id },
        )
        UiState(
            rows = sorted.map { t ->
                val due = try { LocalDateTime.parse(t.dueAt) } catch (e: Exception) { now }
                RowUi(t, courses.find { it.id == t.courseId }, Countdown.text(due, now, s.persianDigits))
            },
            courses = courses,
            persian = s.persianDigits,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    fun save(task: Task) = viewModelScope.launch {
        if (task.id == 0L) {
            taskService.createTask(
                com.hamdars.app.service.TaskDraft(
                    title = task.title,
                    type = com.hamdars.app.core.model.TaskType.valueOf(task.type),
                    courseId = task.courseId,
                    dueAt = LocalDateTime.parse(task.dueAt),
                    priority = com.hamdars.app.core.model.TaskPriority.valueOf(task.priority),
                    estimateMinutes = task.estimateMinutes,
                    notes = task.notes,
                ),
            )
        } else {
            taskDao.update(task)
        }
    }

    fun setDone(task: Task, done: Boolean) = viewModelScope.launch { taskService.setStatus(task, done) }
}
/** TASKS screen (§4.3): list + add/edit + done toggle. Filters land next. */
@Composable
fun TasksScreen(viewModel: TasksViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    var editTask by remember { mutableStateOf<Task?>(null) }
    var showForm by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showForm = true },
                text = { Text("تسک جدید") },
                icon = { Icon(Icons.Default.Add, null) },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).padding(16.dp)) {
            Text("تسک‌ها", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            if (state.rows.isEmpty()) {
                EmptyState(
                    message = "هنوز تسکی نداری",
                    actionHint = "با دکمه «تسک جدید» اولین تسکت رو اضافه کن",
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(state.rows, key = { it.task.id }) { row ->
                        TaskRow(
                            row = row,
                            onToggleDone = { viewModel.setDone(row.task, it) },
                            onEdit = { editTask = row.task },
                        )
                        androidx.compose.material3.HorizontalDivider()
                    }
                }
            }
        }
    }

    if (showForm || editTask != null) {
        TaskFormDialog(
            existing = editTask,
            courses = state.courses,
            onDismiss = { showForm = false; editTask = null },
            onSave = { viewModel.save(it); showForm = false; editTask = null },
        )
    }
}

@Composable
private fun TaskRow(
    row: TasksViewModel.RowUi,
    onToggleDone: (Boolean) -> Unit,
    onEdit: () -> Unit,
) {
    val done = row.task.status == "DONE"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(vertical = 6.dp),
    ) {
        Checkbox(checked = done, onCheckedChange = onToggleDone)
        Column(Modifier.weight(1f)) {
            Text(
                row.task.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                row.course?.let { c ->
                    Box(
                        Modifier
                            .size(10.dp)
                            .background(CoursePalette.parse(c.color), CircleShape),
                    )
                    Spacer(Modifier.size(6.dp))
                }
                Text(taskTypeLabel(row.task.type), style = MaterialTheme.typography.bodySmall)
            }
        }
        // Countdown chip: red = overdue, amber = due today
        val bg = when {
            row.countdown.overdue -> Color(0xFFB3261E)
            row.countdown.text == "امروز!" -> Color(0xFFEE9B00)
            else -> MaterialTheme.colorScheme.surfaceVariant
        }
        val fg = when {
            row.countdown.overdue -> Color.White
            row.countdown.text == "امروز!" -> Color(0xFF3A2B00)
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        Box(
            Modifier
                .background(bg, RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(row.countdown.text, style = MaterialTheme.typography.labelSmall, color = fg)
        }
        // Priority indicator
        val pColor = when (row.task.priority) {
            "HIGH" -> Color(0xFFB3261E)
            "MEDIUM" -> Color(0xFFEE9B00)
            else -> Color(0xFF9E9E9E)
        }
        Box(
            Modifier
                .padding(start = 8.dp)
                .size(10.dp)
                .background(pColor, CircleShape),
        )
    }
}


