package com.hamdars.app.ui.lazhvard.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.hamdars.app.ai.parse.TaskDraftResult
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.model.TaskType
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.onboarding.CoachScreens
import com.hamdars.app.ui.lazhvard.kit.LzCheck
import com.hamdars.app.ui.lazhvard.kit.LzChoiceRow
import com.hamdars.app.ui.lazhvard.kit.LzEmpty
import com.hamdars.app.ui.lazhvard.kit.LzFieldLabel
import com.hamdars.app.ui.lazhvard.kit.LzRow
import com.hamdars.app.ui.lazhvard.kit.LzSheet
import com.hamdars.app.ui.lazhvard.kit.LzTextButton
import com.hamdars.app.ui.lazhvard.kit.LzTonalButton
import com.hamdars.app.ui.lazhvard.theme.Space
import com.hamdars.app.ui.onboarding.CoachMarksOverlay
import com.hamdars.app.ui.screens.TasksViewModel
import com.hamdars.app.ui.screens.ai.QuickAddBar
import com.hamdars.app.ui.screens.ai.QuickAddViewModel
import com.hamdars.app.ui.screens.taskTypeLabel
import kotlinx.coroutines.launch

/**
 * «تسک‌ها» — grouped list (overdue / today / week / later / done). All logic
 * stays in the unchanged [TasksViewModel].
 *
 * Changes from the previous screen (deliberate):
 *  - Done is a check on the row's start edge instead of a swipe gesture
 *    (removes a direction-sensitive gesture); undo is still offered.
 *  - The domain chip «همه» now clears the domain filter. Before, it set the
 *    filter to the literal "all", which matches no task.
 *  - The four filter groups live in one sheet to keep the list in view.
 *
 * RTL checks: check + text on the start (right) edge ✔; countdown on the end
 * (left) ✔; FAB at the end (left) ✔; no physical left/right ✔.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LzTasksScreen(
    viewModel: TasksViewModel = hiltViewModel(),
    onOpenPomodoro: (Long) -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    var editTask by remember { mutableStateOf<Task?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var detailTask by remember { mutableStateOf<Task?>(null) }
    var showFilters by remember { mutableStateOf(false) }
    var quickPrefill by remember { mutableStateOf<TaskDraftResult.Parsed?>(null) }
    var pendingSuggId by remember { mutableStateOf<Long?>(null) }
    val quickVm: QuickAddViewModel = hiltViewModel()
    val quickUi by quickVm.ui.collectAsState()
    var showAiCoach by remember { mutableStateOf(false) }
    LaunchedEffect(quickUi.aiOn) { showAiCoach = quickUi.aiOn && !viewModel.aiCoachSeen() }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val activeFilters = listOf(
        viewModel.courseFilter, viewModel.typeFilter, viewModel.statusFilter, viewModel.domainFilter,
    ).count { it != null }
    val openCount = state.rows.count { it.task.status != "DONE" }

    fun closeForm() {
        quickVm.formDismissed(pendingSuggId)
        showForm = false; editTask = null; quickPrefill = null; pendingSuggId = null
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showForm = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("تسک جدید") },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Column(Modifier.padding(horizontal = Space.S4).padding(top = Space.S5)) {
                Text(
                    "تسک\u200cها",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    if (openCount == 0) "همه‌چیز انجام شده" else "${PersianDigits.num(openCount)} تسک باز",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(Modifier.padding(horizontal = Space.S4, vertical = Space.S3)) {
                QuickAddBar(
                    courses = state.courses,
                    vm = quickVm,
                    onConfirm = { parsed ->
                        quickPrefill = parsed
                        pendingSuggId = quickVm.suggestionId.value
                        showForm = true
                    },
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Space.S4),
                horizontalArrangement = Arrangement.spacedBy(Space.S2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LzTonalButton(
                    text = if (activeFilters == 0) "فیلتر" else "فیلتر (${PersianDigits.num(activeFilters)})",
                    onClick = { showFilters = true },
                    icon = Icons.Default.FilterList,
                )
                if (activeFilters > 0) LzTextButton("پاک کردن", { viewModel.clearFilters() })
            }

            if (state.rows.isEmpty()) {
                LzEmpty(
                    title = "هنوز تسکی نداری",
                    body = if (activeFilters > 0) "با این فیلترها تسکی پیدا نشد." else "اولین تسکت را اضافه کن.",
                    actionText = if (activeFilters > 0) null else "تسک جدید",
                    onAction = { showForm = true },
                )
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 112.dp)) {
                    TasksViewModel.TaskGroup.entries.forEach { group ->
                        val grouped = state.rows.filter { it.group == group }
                        if (grouped.isNotEmpty()) {
                            stickyHeader(key = "grp_${group.name}") {
                                Text(
                                    "${group.label} · ${PersianDigits.num(grouped.size)}",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.background)
                                        .padding(horizontal = Space.S4, vertical = Space.S2),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (group == TasksViewModel.TaskGroup.OVERDUE) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            items(grouped, key = { "${it.task.id}_${it.task.status}" }) { row ->
                                val done = row.task.status == "DONE"
                                LzRow(
                                    title = row.task.title,
                                    strike = done,
                                    supporting = buildList {
                                        row.course?.let { add(it.name) }
                                        add(taskTypeLabel(row.task.type))
                                        if (row.task.priority == "HIGH") add("اولویت بالا")
                                    }.joinToString(" · "),
                                    leading = {
                                        LzCheck(
                                            checked = done,
                                            onCheckedChange = { nowDone ->
                                                viewModel.setDone(row.task, nowDone)
                                                if (nowDone) scope.launch {
                                                    val r = snackbar.showSnackbar("انجام شد", actionLabel = "برگردان")
                                                    if (r == SnackbarResult.ActionPerformed) viewModel.setDone(row.task, false)
                                                }
                                            },
                                            description = "انجام شد: ${row.task.title}",
                                        )
                                    },
                                    trailing = if (done) null else {
                                        {
                                            Text(
                                                row.countdown.text,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (row.countdown.overdue) MaterialTheme.colorScheme.error
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    },
                                    onClick = { detailTask = row.task },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilters) {
        LzSheet(title = "فیلتر تسک\u200cها", onDismiss = { showFilters = false }, dismissText = "بستن") {
            LzFieldLabel("حوزه")
            LzChoiceRow(
                listOf<Pair<String?, String>>(null to "همه", "study" to "تحصیل", "work" to "کار", "personal" to "شخصی"),
                viewModel.domainFilter,
            ) { viewModel.filterByDomain(it) }
            LzFieldLabel("وضعیت")
            LzChoiceRow(
                listOf<Pair<String?, String>>(null to "همه", "TODO" to "باز", "IN_PROGRESS" to "در حال انجام", "DONE" to "تمام\u200cشده"),
                viewModel.statusFilter,
            ) { viewModel.filterByStatus(it) }
            LzFieldLabel("نوع")
            LzChoiceRow(
                listOf<Pair<String?, String>>(null to "همه") + TaskType.entries.map { it.name to taskTypeLabel(it.name) },
                viewModel.typeFilter,
            ) { viewModel.filterByType(it) }
            if (state.courses.isNotEmpty()) {
                LzFieldLabel("درس")
                LzChoiceRow(
                    listOf<Pair<Long?, String>>(null to "همه") + state.courses.map { it.id to it.name },
                    viewModel.courseFilter,
                ) { viewModel.filterByCourse(it) }
            }
            LzTextButton("پاک کردن فیلترها", { viewModel.clearFilters() })
        }
    }

    detailTask?.let { t ->
        val row = state.rows.firstOrNull { it.task.id == t.id }
        LzTaskDetailSheet(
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
        LzTaskSheet(
            existing = editTask,
            courses = state.courses,
            clock = viewModel.appClock,
            prefill = if (editTask == null) quickPrefill else null,
            onSave = { task ->
                val sid = pendingSuggId
                viewModel.save(task) { taskId -> quickVm.formSaved(sid, taskId) }
                showForm = false; editTask = null; quickPrefill = null; pendingSuggId = null
            },
            onDismiss = { closeForm() },
        )
    }

    // One-shot AI coach renders above everything (§16.2 pattern).
    if (showAiCoach) {
        CoachMarksOverlay(CoachScreens.AI_QUICKADD) { viewModel.markAiCoachSeen(); showAiCoach = false }
    }
}
