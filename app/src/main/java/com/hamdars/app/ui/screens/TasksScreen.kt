package com.hamdars.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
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
import com.hamdars.app.ui.screens.tasks.TaskDetailDialog
import com.hamdars.app.ui.screens.tasks.priorityLabel
import com.hamdars.app.ui.screens.tasks.taskTypeLabel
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
    private val onboarding: com.hamdars.app.data.onboarding.OnboardingStore,
) : ViewModel() {

    val appClock: AppClock get() = clock

    /** One-shot AI coach (§7): shown once inside Tasks after the first AI enablement. */
    fun aiCoachSeen(): Boolean =
        onboarding.coachSeen(com.hamdars.app.data.onboarding.CoachScreens.AI_QUICKADD)
    fun markAiCoachSeen() =
        onboarding.markCoachSeen(com.hamdars.app.data.onboarding.CoachScreens.AI_QUICKADD)

    data class RowUi(val task: Task, val course: Course?, val countdown: Countdown.Info)

    /** Filter chips (§4.3): empty set = no filter. */
    var courseFilter: Long? by mutableStateOf(null)
        private set
    var typeFilter: String? by mutableStateOf(null)
        private set
    var statusFilter: String? by mutableStateOf(null)
        private set

    fun filterByCourse(id: Long?) { courseFilter = id }
    fun filterByType(t: String?) { typeFilter = t }
    fun filterByStatus(s: String?) { statusFilter = s }
    fun clearFilters() { courseFilter = null; typeFilter = null; statusFilter = null }

    data class UiState(
        val rows: List<RowUi> = emptyList(),
        val courses: List<Course> = emptyList(),
        val persian: Boolean = true,
    )

    val state = combine(taskDao.observeAll(), courseDao.observeAll(), settingsRepo.observe()) { tasks, courses, s ->
        val now = clock.now()
        val nowIso = now.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        val filtered = tasks.filter { t ->
            (courseFilter?.let { t.courseId == it } ?: true) &&
                (typeFilter?.let { t.type == it } ?: true) &&
                (statusFilter?.let { t.status == it } ?: true)
        }
        // Spec §4.3: overdue first, then dueAt ascending; DONE sinks to bottom.
        val sorted = filtered.sortedWith(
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

    fun save(task: Task, onCreated: (Long) -> Unit = {}) = viewModelScope.launch {
        if (task.id == 0L) {
            val id = taskService.createTask(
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
            onCreated(id)
        } else {
            taskService.updateTask(task)
        }
    }

    fun delete(task: Task) = viewModelScope.launch { taskService.deleteTask(task) }

    fun setDone(task: Task, done: Boolean) = viewModelScope.launch { taskService.setStatus(task, done) }
}
/** TASKS screen (§4.3): list + filters + detail + add/edit + done toggle. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasksScreen(
    viewModel: TasksViewModel = hiltViewModel(),
    onOpenPomodoro: (Long) -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    var editTask by remember { mutableStateOf<Task?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var detailTask by remember { mutableStateOf<Task?>(null) }
    // Smart quick-add draft → prefill the manual form (AI doc §7: nothing auto-saved).
    var quickPrefill by remember { mutableStateOf<com.hamdars.app.ai.parse.TaskDraftResult.Parsed?>(null) }
    // PENDING ai_suggestion backing the prefilled form (null for manual/FAB forms).
    var pendingSuggId by remember { mutableStateOf<Long?>(null) }
    val quickVm: com.hamdars.app.ui.screens.ai.QuickAddViewModel = hiltViewModel()
    val quickUi by quickVm.ui.collectAsState()
    // One-shot AI coach: first Tasks visit with a provider enabled (§7 coach mark).
    var showAiCoach by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(quickUi.aiOn) {
        showAiCoach = quickUi.aiOn && !viewModel.aiCoachSeen()
    }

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
            // Smart quick-add bar: Persian sentence → editable draft (§7, PRD §8).
            com.hamdars.app.ui.screens.ai.QuickAddBar(
                courses = state.courses,
                vm = quickVm,
                onConfirm = { parsed ->
                    quickPrefill = parsed
                    pendingSuggId = quickVm.suggestionId.value
                    showForm = true
                },
            )
            Spacer(Modifier.height(8.dp))
            // Filter chips: status | type | course (§4.3).
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val cf = viewModel.courseFilter
                val tf = viewModel.typeFilter
                val sf = viewModel.statusFilter
                FilterChip(selected = sf == "TODO", onClick = { viewModel.filterByStatus(if (sf == "TODO") null else "TODO") }, label = { Text("باز") })
                FilterChip(selected = sf == "IN_PROGRESS", onClick = { viewModel.filterByStatus(if (sf == "IN_PROGRESS") null else "IN_PROGRESS") }, label = { Text("در حال انجام") })
                FilterChip(selected = sf == "DONE", onClick = { viewModel.filterByStatus(if (sf == "DONE") null else "DONE") }, label = { Text("تمام‌شده") })
                listOf("ASSIGNMENT" to "تکلیف", "LAB_REPORT" to "گزارش کار", "EXAM_PREP" to "آمادگی آزمون", "EXAM" to "آزمون", "PROJECT" to "پروژه", "OTHER" to "سایر").forEach { (v, label) ->
                    FilterChip(selected = tf == v, onClick = { viewModel.filterByType(if (tf == v) null else v) }, label = { Text(label) })
                }
                state.courses.forEach { c ->
                    FilterChip(selected = cf == c.id, onClick = { viewModel.filterByCourse(if (cf == c.id) null else c.id) }, label = { Text(c.name) })
                }
                if (cf != null || tf != null || sf != null) {
                    FilterChip(selected = false, onClick = { viewModel.clearFilters() }, label = { Text("پاک کردن فیلتر") })
                }
            }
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
                            onOpen = { detailTask = row.task },
                        )
                        androidx.compose.material3.HorizontalDivider()
                    }
                }
            }
        }
    }

    detailTask?.let { t ->
        val row = state.rows.firstOrNull { it.task.id == t.id }
        TaskDetailDialog(
            task = t,
            course = row?.course,
            countdownText = row?.countdown?.text ?: "",
            onDismiss = { detailTask = null },
            onEdit = { editTask = t; detailTask = null },
            onDelete = { viewModel.delete(t); detailTask = null },
            onToggleDone = { viewModel.setDone(t, it); detailTask = null },
            onOpenPomodoro = onOpenPomodoro,
        )
    }

    if (showForm || editTask != null) {
        // Quick-add prefill: title/type/date/time/priority/course/estimate/notes.
        // The normal save path (TaskService via viewModel.save) is unchanged.
        val prefill = if (editTask == null) quickPrefill else null
        TaskFormDialog(
            existing = editTask,
            courses = state.courses,
            prefillTitle = prefill?.title,
            prefillType = prefill?.type?.name,
            prefillDueAt = prefill?.dueAt?.toString(),
            prefillPriority = prefill?.priority?.name,
            prefillCourseName = prefill?.courseName,
            prefillEstimate = prefill?.estimateMinutes,
            prefillNotes = prefill?.notes,
            clock = viewModel.appClock,
            onDismiss = {
                quickVm.formDismissed(pendingSuggId)
                showForm = false; editTask = null; quickPrefill = null; pendingSuggId = null
            },
            onSave = {
                val sid = pendingSuggId
                viewModel.save(it) { taskId -> quickVm.formSaved(sid, taskId) }
                showForm = false; editTask = null; quickPrefill = null; pendingSuggId = null
            },
        )
    }

    // AI coach renders above everything (§16.2 pattern).
    if (showAiCoach) {
        com.hamdars.app.ui.onboarding.CoachMarksOverlay(
            com.hamdars.app.data.onboarding.CoachScreens.AI_QUICKADD,
        ) { viewModel.markAiCoachSeen(); showAiCoach = false }
    }
}

@Composable
private fun TaskRow(
    row: TasksViewModel.RowUi,
    onToggleDone: (Boolean) -> Unit,
    onOpen: () -> Unit,
) {
    val done = row.task.status == "DONE"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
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


