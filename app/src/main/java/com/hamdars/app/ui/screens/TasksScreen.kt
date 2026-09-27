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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import com.hamdars.app.ui.theme.Spacing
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

    data class RowUi(
        val task: Task,
        val course: Course?,
        val countdown: Countdown.Info,
        val group: TaskGroup = TaskGroup.LATER,
    )

    /** Sticky group headers (D4): overdue / today / this week / later / done. */
    enum class TaskGroup(val label: String) {
        OVERDUE("عقب‌افتاده"),
        TODAY("امروز"),
        WEEK("این هفته"),
        LATER("بعداً"),
        DONE("تمام‌شده"),
    }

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
        // D4 groups that order into sticky headers (same relative order).
        val (_, fri) = com.hamdars.app.core.report.WeeklyReportBuilder.weekRange(now.toLocalDate())
        val todayIso = now.toLocalDate().toString()
        val sorted = filtered.sortedWith(
            compareBy<Task> { it.status == "DONE" }
                .thenBy { it.dueAt >= nowIso }
                .thenBy { it.dueAt }
                .thenByDescending { it.id },
        )
        UiState(
            rows = sorted.map { t ->
                val due = try { LocalDateTime.parse(t.dueAt) } catch (e: Exception) { now }
                val countdown = Countdown.text(due, now, s.persianDigits)
                val dueDate = try { t.dueAt.substring(0, 10) } catch (e: Exception) { todayIso }
                val group = when {
                    t.status == "DONE" -> TaskGroup.DONE
                    countdown.overdue -> TaskGroup.OVERDUE
                    dueDate == todayIso -> TaskGroup.TODAY
                    dueDate <= fri.toString() -> TaskGroup.WEEK
                    else -> TaskGroup.LATER
                }
                RowUi(t, courses.find { it.id == t.courseId }, countdown, group)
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
/** TASKS screen (D4): grouped list + swipe-to-done + detail + add/edit. */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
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
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showForm = true },
                text = { Text("تسک جدید") },
                icon = { Icon(Icons.Default.Add, null) },
                shape = RoundedCornerShape(com.hamdars.app.ui.theme.HamShapes.Fab),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { pad ->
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
                .padding(pad)
                .padding(start = 26.dp, end = 24.dp, top = 24.dp),
        ) {
            com.hamdars.app.ui.screens.today.TodayTopBar(
                greeting = "کارها",
                dateText = com.hamdars.app.ui.screens.today.hamHeaderText(
                    viewModel.appClock.now().toLocalDate(),
                    state.persian,
                ),
            )
            Spacer(Modifier.height(Spacing.S3))
            Spacer(Modifier.height(Spacing.S2))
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
            Spacer(Modifier.height(Spacing.S2))
            // Filter chips: status | type | course (§4.3).
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.S2),
                verticalArrangement = Arrangement.spacedBy(Spacing.S1),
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
            Spacer(Modifier.height(Spacing.S2))
            if (state.rows.isEmpty()) {
                EmptyState(
                    message = "هنوز تسکی نداری",
                    actionHint = "با دکمه «تسک جدید» اولین تسکت رو اضافه کن",
                
                art = com.hamdars.app.ui.kit.ham.HamEmptyArt.Tasks,)
            } else {
                // D4: sticky group headers (overdue / today / this week / later / done).
                LazyColumn(Modifier.fillMaxSize()) {
                    TasksViewModel.TaskGroup.entries.forEach { group ->
                        val grouped = state.rows.filter { it.group == group }
                        if (grouped.isNotEmpty()) {
                            stickyHeader(key = "grp_${group.name}") {
                                // Mockup §.group-title: 12px, 700, muted, and
                                // hugging the start edge by 2dp.
                                Text(
                                    group.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.background)
                                        .padding(top = 16.dp, bottom = 7.dp, start = 2.dp),
                                )
                            }
                            items(grouped, key = { "${it.task.id}_${it.task.status}" }) { row ->
                                SwipeDoneRow(
                                    row = row,
                                    onToggleDone = { viewModel.setDone(row.task, it) },
                                    onOpen = { detailTask = row.task },
                                    onSwipeDone = {
                                        viewModel.setDone(row.task, true)
                                        scope.launch {
                                            val r = snackbar.showSnackbar("انجام شد", actionLabel = "برگردان")
                                            if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                                viewModel.setDone(row.task, false)
                                            }
                                        }
                                    },
                                )
                                // The mockup's own rule between tasks: a 1px
                                // --ov hairline, not a themed divider.
                                androidx.compose.material3.HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    thickness = 1.dp,
                                )
                            }
                        }
                    }
                }
            }
        } // Column
        } // Box(fillMaxSize)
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
            .background(MaterialTheme.colorScheme.background)
            .clickable(onClick = onOpen)
            .padding(vertical = Spacing.S1),
    ) {
        // Task check (v3 catalog): spring check + 250ms strike-through.
        com.hamdars.app.ui.kit.ham.HamTaskCheck(checked = done, onCheckedChange = onToggleDone)
        // Compact row (D4): course color + type + countdown chip in one line.
        Column(Modifier.weight(1f)) {
            StrikeTitle(title = row.task.title, done = done)
            Row(verticalAlignment = Alignment.CenterVertically) {
                row.course?.let { c ->
                    Box(
                        Modifier
                            .size(Spacing.S2)
                            .background(CoursePalette.parse(c.color), CircleShape),
                    )
                    Spacer(Modifier.size(Spacing.S1))
                }
                Text(taskTypeLabel(row.task.type), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.size(Spacing.S2))
                // The urgency ramp, via the shared derivation, so a deadline
                // looks the same here as it does on Today. This used to be
                // tertiary for overdue — which under «حاشیه‌نویس» is VIOLET,
                // a course-type colour — and secondaryContainer for due today,
                // so the same task was amber on one tab and terracotta on
                // another. The bucket also carries a glyph and a word now, not
                // just a colour.
                com.hamdars.app.ui.kit.ham.HamDeadlineChip(
                    bucket = com.hamdars.app.ui.kit.ham.countdownBucket(
                        overdue = row.countdown.overdue,
                        text = row.countdown.text,
                    ),
                    text = row.countdown.text,
                )
            }
        }
        // Priority indicator
        // Priority is an urgency signal, so it draws from the urgency ramp.
        // It was tertiary (violet) for HIGH and secondary (terracotta) for
        // MEDIUM, which spent the warning channel on a static property that
        // never changes.
        val pRamp = com.hamdars.app.ui.theme.HamPalettes.urgency(
            dark = com.hamdars.app.ui.theme.LocalHamDarkTheme.current,
            bucket = when (row.task.priority) {
                "HIGH" -> "urgent"
                "MEDIUM" -> "soon"
                else -> "normal"
            },
        )
        val pColor = when (row.task.priority) {
            "HIGH", "MEDIUM" -> pRamp.content
            else -> MaterialTheme.colorScheme.outline
        }
        Box(
            Modifier
                .padding(start = Spacing.S2)
                .size(Spacing.S2)
                .background(pColor, CircleShape),
        )
    }
}

/**
 * Title with progressive strike-through (v3 catalog, 250ms): the line draws
 * across (from the reading-start side) when done, retracts on undo. Color
 * snaps; the line animates. Static when animations are off.
 */
@Composable
private fun StrikeTitle(title: String, done: Boolean) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val animScale = com.hamdars.app.core.format.Motion.systemAnimatorScale(context)
    val fraction by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (done) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(
            com.hamdars.app.core.format.Motion.scaled(250, animScale),
        ),
        label = "strike",
    )
    val isRtl = androidx.compose.ui.platform.LocalLayoutDirection.current ==
        androidx.compose.ui.unit.LayoutDirection.Rtl
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        color = if (done) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier.drawWithContent {
            drawContent()
            if (fraction > 0f) {
                val y = size.height * 0.52f
                val endX = size.width * fraction
                if (isRtl) {
                    drawLine(
                        lineColor,
                        androidx.compose.ui.geometry.Offset(size.width, y),
                        androidx.compose.ui.geometry.Offset(size.width - endX, y),
                        com.hamdars.app.ui.theme.StrokeWidth.Hairline.toPx(),
                    )
                } else {
                    drawLine(
                        lineColor,
                        androidx.compose.ui.geometry.Offset(0f, y),
                        androidx.compose.ui.geometry.Offset(endX, y),
                        com.hamdars.app.ui.theme.StrokeWidth.Hairline.toPx(),
                    )
                }
            }
        },
    )
}

/**
 * Swipe-to-done row (D4): either direction reveals primaryContainer + check;
 * release marks done and the screen offers undo via snackbar. Already-done
 * rows snap back (no-op). Check icon + container use v3 roles (terracotta is
 * reserved for destructive deletes, not for completing).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeDoneRow(
    row: TasksViewModel.RowUi,
    onToggleDone: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onSwipeDone: () -> Unit,
) {
    val done = row.task.status == "DONE"
    val dismissState = androidx.compose.material3.rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value != androidx.compose.material3.SwipeToDismissBoxValue.Settled && !done) {
                onSwipeDone()
                true
            } else {
                false
            }
        },
    )
    androidx.compose.material3.SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = Spacing.S4),
                contentAlignment = Alignment.CenterStart,
            ) {
                Icon(
                    androidx.compose.material.icons.Icons.Default.Check,
                    contentDescription = "انجام شد",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        },
    ) {
        TaskRow(row = row, onToggleDone = onToggleDone, onOpen = onOpen)
    }
}


