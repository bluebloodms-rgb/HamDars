package com.hamdars.app.ui.screens.work

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.MeetingNote
import com.hamdars.app.data.db.Milestone
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.WorkProject
import com.hamdars.app.data.repo.ActionItemCodec
import com.hamdars.app.data.repo.WorkRepository
import com.hamdars.app.service.MilestoneStatus
import com.hamdars.app.service.ProjectStatus
import com.hamdars.app.ui.kit.InlineError
import com.hamdars.app.ui.kit.SectionLabel
import com.hamdars.app.ui.kit.ValueField
import com.hamdars.app.ui.kit.ham.HamSheet
import com.hamdars.app.ui.screens.EmptyState
import com.hamdars.app.ui.screens.JalaliDatePickerDialog
import com.hamdars.app.ui.screens.LabeledField
import com.hamdars.app.ui.theme.Spacing
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Project detail (Slice 4): نمای کلی / میلستون‌ها / یادداشت‌ها / تسک‌ها.
 *
 * RTL notes: back arrow uses AutoMirrored (flips under RTL), tabs flow
 * start-first, milestone rows lead with the check, and there is not a single
 * left/right alignment in the file.
 */
@HiltViewModel
class WorkProjectDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val workRepository: WorkRepository,
    private val clock: AppClock,
) : ViewModel() {

    private val projectId: Long =
        savedStateHandle.get<String>("id")?.toLongOrNull() ?: 0L

    val error = MutableStateFlow<String?>(null)

    /** Decrypted action items per note id; loadActionItems() fills it. */
    val actionItems = MutableStateFlow<Map<Long, List<String>>>(emptyMap())

    data class UiState(
        val project: WorkProject? = null,
        val milestones: List<Milestone> = emptyList(),
        val notes: List<MeetingNote> = emptyList(),
        val tasks: List<Task> = emptyList(),
    )

    val state: StateFlow<UiState> = combine(
        workRepository.observeProjects(null),
        workRepository.observeMilestones(projectId),
        workRepository.observeMeetingNotes(projectId),
        workRepository.observeTasksForProject(projectId),
    ) { projects, milestones, notes, tasks ->
        UiState(
            project = projects.find { it.id == projectId },
            milestones = milestones,
            notes = notes,
            tasks = tasks,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    fun loadActionItems(notes: List<MeetingNote>) = viewModelScope.launch {
        val out = mutableMapOf<Long, List<String>>()
        for (n in notes) {
            try {
                out[n.id] = workRepository.actionItems(n)
            } catch (e: Exception) {
                error.value = e.message ?: "باز کردن اقدام‌های جلسه ممکن نشد"
            }
        }
        actionItems.value = out
    }

    fun updateProject(project: WorkProject) = launchMutation { workRepository.updateProject(project) }

    /** Milestone form default: one week out, from the app clock (never system time). */
    fun defaultMilestoneDate(): LocalDate = clock.today().plusDays(7)

    fun setStatus(status: String) = launchMutation {
        workRepository.setProjectStatus(state.value.project?.id ?: return@launchMutation, status)
    }

    fun deleteProject(onDeleted: () -> Unit) = launchMutation {
        workRepository.deleteProject(state.value.project?.id ?: return@launchMutation)
        onDeleted()
    }

    fun createMilestone(m: Milestone) = launchMutation { workRepository.createMilestone(m) }

    fun toggleMilestone(id: Long, completed: Boolean) = launchMutation {
        workRepository.setMilestoneCompleted(id, completed)
    }

    fun deleteMilestone(id: Long) = launchMutation { workRepository.deleteMilestone(id) }

    fun saveNote(note: MeetingNote, actionItems: List<String>?) = launchMutation {
        if (note.id == 0L) {
            workRepository.createMeetingNote(note, actionItems ?: emptyList())
        } else {
            workRepository.updateMeetingNote(note, actionItems)
        }
    }

    fun deleteNote(id: Long) = launchMutation { workRepository.deleteMeetingNote(id) }

    fun clearError() {
        error.value = null
    }

    /** All mutations go through one door: service Persian errors → snackbar. */
    private fun launchMutation(block: suspend () -> Unit) = viewModelScope.launch {
        try {
            block()
        } catch (e: IllegalArgumentException) {
            error.value = e.message
        }
    }
}

private val DETAIL_TABS = listOf("نمای کلی", "میلستون‌ها", "یادداشت‌ها", "تسک‌ها")

@Composable
fun WorkProjectDetailScreen(
    onBack: () -> Unit,
    vm: WorkProjectDetailViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsState()
    val error by vm.error.collectAsState()
    val actionItemsState by vm.actionItems.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(error) {
        error?.let {
            scope.launch { snackbar.showSnackbar(it) }
            vm.clearError()
        }
    }
    // (Re)load decrypted action items whenever the note list changes.
    LaunchedEffect(state.notes) { vm.loadActionItems(state.notes) }

    var tab by remember { mutableIntStateOf(0) }
    var showMilestoneForm by remember { mutableStateOf(false) }
    var showNoteForm by remember { mutableStateOf(false) }
    var editNote by remember { mutableStateOf<MeetingNote?>(null) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = Spacing.S2, vertical = Spacing.S1),
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                }
                Text(
                    state.project?.name ?: "پروژه",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                state.project?.let { p ->
                    Text(
                        projectStatusLabel(p.status),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (p.status == ProjectStatus.ACTIVE) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        },
        floatingActionButton = {
            when (tab) {
                1 -> ExtendedFloatingActionButton(
                    onClick = { showMilestoneForm = true },
                    text = { Text("میلستون جدید") },
                    icon = { Icon(Icons.Default.Add, null) },
                )
                2 -> ExtendedFloatingActionButton(
                    onClick = { editNote = null; showNoteForm = true },
                    text = { Text("یادداشت جلسه") },
                    icon = { Icon(Icons.Default.Add, null) },
                )
                else -> {}
            }
        },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize(),
        ) {
            TabRow(selectedTabIndex = tab) {
                DETAIL_TABS.forEachIndexed { i, label ->
                    Tab(
                        selected = tab == i,
                        onClick = { tab = i },
                        text = { Text(label) },
                    )
                }
            }
            when (tab) {
                0 -> OverviewTab(state, onSetStatus = { vm.setStatus(it) }, onDelete = { vm.deleteProject(onBack) })
                1 -> MilestonesTab(
                    state,
                    actionItemsState,
                    onToggle = { id, done -> vm.toggleMilestone(id, done) },
                    onDelete = { vm.deleteMilestone(it) },
                )
                2 -> NotesTab(
                    state,
                    actionItemsState,
                    onOpen = { editNote = it; showNoteForm = true },
                    onDelete = { vm.deleteNote(it) },
                )
                else -> TasksTab(state)
            }
        }
    }

    if (showMilestoneForm) {
        var triggerSave by remember { mutableStateOf(false) }
        HamSheet(
            title = "میلستون جدید",
            onDismiss = { showMilestoneForm = false },
            onSave = { triggerSave = true },
        ) {
            MilestoneFormContent(
                projectId = state.project?.id ?: 0L,
                defaultDate = vm.defaultMilestoneDate(),
                triggerSave = triggerSave,
            ) { m ->
                vm.createMilestone(m)
                showMilestoneForm = false
                triggerSave = false
            }
        }
    }

    if (showNoteForm) {
        val existing = editNote
        val existingItems = existing?.let { actionItemsState[it.id] }
        var triggerSave by remember { mutableStateOf(false) }
        HamSheet(
            title = if (existing == null) "یادداشت جلسه جدید" else "ویرایش یادداشت",
            onDismiss = { showNoteForm = false; editNote = null },
            onSave = { triggerSave = true },
        ) {
            MeetingNoteFormContent(
                projectId = state.project?.id ?: 0L,
                domain = state.project?.domain ?: "work",
                existing = existing,
                existingActionItems = existingItems,
                triggerSave = triggerSave,
            ) { note, items ->
                vm.saveNote(note, items)
                showNoteForm = false; editNote = null
                triggerSave = false
            }
        }
    }
}

// ---------------------------------------------------------------------- //
// Tabs
// ---------------------------------------------------------------------- //

@Composable
private fun OverviewTab(
    state: WorkProjectDetailViewModel.UiState,
    onSetStatus: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val p = state.project ?: return
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Spacing.S4)) {
        item {
            SectionLabel("وضعیت")
            Text(
                projectStatusLabel(p.status),
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(Spacing.S2))
            p.description?.let {
                SectionLabel("توضیحات")
                Text(it, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(Spacing.S2))
            }
            SectionLabel("چرخه عمر")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S2)) {
                if (p.status == ProjectStatus.ACTIVE) {
                    OutlinedButton(onClick = { onSetStatus(ProjectStatus.COMPLETED) }) { Text("تکمیل شد") }
                    OutlinedButton(onClick = { onSetStatus(ProjectStatus.ARCHIVED) }) { Text("بایگانی") }
                } else if (p.status == ProjectStatus.COMPLETED) {
                    OutlinedButton(onClick = { onSetStatus(ProjectStatus.ARCHIVED) }) { Text("بایگانی") }
                }
                TextButton(onClick = onDelete) { Text("حذف پروژه", color = MaterialTheme.colorScheme.error) }
            }
            Spacer(Modifier.height(Spacing.S2))
            SectionLabel("آمار")
            Text(
                "میلستون‌ها: ${PersianDigits.num(state.milestones.size)} · " +
                    "یادداشت‌ها: ${PersianDigits.num(state.notes.size)} · " +
                    "تسک‌های باز: ${PersianDigits.num(state.tasks.count { it.status != "DONE" })}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(Spacing.S4))
        }
    }
}

@Composable
private fun MilestonesTab(
    state: WorkProjectDetailViewModel.UiState,
    actionItems: Map<Long, List<String>>,
    onToggle: (Long, Boolean) -> Unit,
    onDelete: (Long) -> Unit,
) {
    if (state.milestones.isEmpty()) {
        EmptyState(
            message = "هنوز میلستونی نداری",
            actionHint = "با دکمه «میلستون جدید» اولین هدف پروژه رو تعیین کن",
        )
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Spacing.S4)) {
        items(state.milestones, key = { it.id }) { m ->
            val done = m.status == MilestoneStatus.COMPLETED
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(m.id, !done) }
                    .padding(vertical = Spacing.S3),
            ) {
                com.hamdars.app.ui.kit.ham.HamTaskCheck(
                    checked = done,
                    onCheckedChange = { onToggle(m.id, it) },
                )
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = Spacing.S3),
                ) {
                    Text(
                        m.name,
                        style = MaterialTheme.typography.titleSmall,
                        textDecoration = if (done) TextDecoration.LineThrough else null,
                    )
                    Text(
                        jalaliDayLabel(m.targetDate),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { onDelete(m.id) }) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            }
            androidx.compose.material3.HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                thickness = 1.dp,
            )
        }
    }
}

@Composable
private fun NotesTab(
    state: WorkProjectDetailViewModel.UiState,
    actionItems: Map<Long, List<String>>,
    onOpen: (MeetingNote) -> Unit,
    onDelete: (Long) -> Unit,
) {
    if (state.notes.isEmpty()) {
        EmptyState(
            message = "هنوز یادداشتی نداری",
            actionHint = "با دکمه «یادداشت جلسه» خلاصه جلسه بعدی رو ثبت کن",
        )
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Spacing.S4)) {
        items(state.notes, key = { it.id }) { n ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(n) }
                    .padding(vertical = Spacing.S3),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (n.isPrivate) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = "شخصی",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = Spacing.S2),
                        )
                    }
                    Text(
                        n.title,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        jalaliDayLabel(n.createdAt.substringBefore("T")),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    n.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
                val items = actionItems[n.id]
                if (!items.isNullOrEmpty()) {
                    Text(
                        "اقدام‌ها: ${PersianDigits.num(items.size)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                TextButton(onClick = { onDelete(n.id) }) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            }
            androidx.compose.material3.HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                thickness = 1.dp,
            )
        }
    }
}

@Composable
private fun TasksTab(state: WorkProjectDetailViewModel.UiState) {
    if (state.tasks.isEmpty()) {
        EmptyState(
            message = "این پروژه هنوز تسکی ندارد",
            actionHint = "از صفحه «کارها» تسک بساز و دامنه‌اش را «کار» بگذار",
        )
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Spacing.S4)) {
        items(state.tasks, key = { it.id }) { t ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.S3),
            ) {
                val done = t.status == "DONE"
                com.hamdars.app.ui.kit.ham.HamTaskCheck(checked = done, onCheckedChange = {})
                Column(Modifier.weight(1f).padding(horizontal = Spacing.S3)) {
                    Text(
                        t.title,
                        style = MaterialTheme.typography.titleSmall,
                        textDecoration = if (done) TextDecoration.LineThrough else null,
                    )
                    Text(
                        jalaliDayLabel(t.dueAt.substringBefore("T")),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            androidx.compose.material3.HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                thickness = 1.dp,
            )
        }
    }
}

// ---------------------------------------------------------------------- //
// Sheets
// ---------------------------------------------------------------------- //

/** "۲۲ آبان ۱۴۰۵" style day label from an ISO date, Persian digits. */
private fun jalaliDayLabel(isoDate: String): String = try {
    val j = JalaliDate.fromGregorian(LocalDate.parse(isoDate))
    PersianDigits.num(j.jd) + " " + JalaliDate.MONTHS[j.jm - 1] + " " + PersianDigits.num(j.jy)
} catch (e: Exception) {
    isoDate
}

@Composable
private fun MilestoneFormContent(
    projectId: Long,
    defaultDate: LocalDate,
    triggerSave: Boolean,
    onSave: (Milestone) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var targetDate by remember { mutableStateOf(defaultDate) }
    var nameError by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }

    LaunchedEffect(triggerSave) {
        if (triggerSave) {
            if (name.isBlank()) nameError = true
            else {
                onSave(
                    Milestone(
                        projectId = projectId,
                        name = name.trim(),
                        targetDate = targetDate.toString(),
                        status = MilestoneStatus.ACTIVE,
                        createdAt = "",
                    ),
                )
            }
        }
    }

    Column(Modifier.padding(horizontal = Spacing.S4)) {
        LabeledField(
            label = "نام میلستون *",
            value = name,
            onValueChange = { name = it; nameError = false },
            isError = nameError,
            supportingText = if (nameError) "نام میلستون نمی‌تونه خالی باشه" else null,
        )
        SectionLabel("تاریخ هدف")
        val j = JalaliDate.fromGregorian(targetDate)
        ValueField(
            label = "تاریخ هدف",
            valueText = PersianDigits.num(j.jd) + " " + JalaliDate.MONTHS[j.jm - 1] + " " +
                PersianDigits.num(j.jy),
            onClick = { showPicker = true },
        )
        Spacer(Modifier.height(Spacing.S2))
    }

    if (showPicker) {
        JalaliDatePickerDialog(
            initial = targetDate,
            onDismiss = { showPicker = false },
            onPick = { targetDate = it; showPicker = false },
        )
    }
}

@Composable
private fun MeetingNoteFormContent(
    projectId: Long,
    domain: String,
    existing: MeetingNote?,
    existingActionItems: List<String>?,
    triggerSave: Boolean,
    onSave: (MeetingNote, List<String>?) -> Unit,
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var content by remember { mutableStateOf(existing?.content ?: "") }
    var isPrivate by remember { mutableStateOf(existing?.isPrivate ?: false) }
    var actionItems by remember {
        mutableStateOf(existingActionItems ?: emptyList())
    }
    var titleError by remember { mutableStateOf(false) }

    LaunchedEffect(triggerSave) {
        if (triggerSave) {
            if (title.isBlank()) {
                titleError = true
            } else {
                onSave(
                    (existing ?: MeetingNote(
                        projectId = projectId,
                        title = "",
                        content = "",
                        isPrivate = false,
                        domain = domain,
                        createdAt = "",
                    )).copy(
                        title = title.trim(),
                        content = content.trim(),
                        isPrivate = isPrivate,
                    ),
                    actionItems,
                )
            }
        }
    }

    Column(Modifier.padding(horizontal = Spacing.S4)) {
        LabeledField(
            label = "عنوان *",
            value = title,
            onValueChange = { title = it; titleError = false },
            isError = titleError,
            supportingText = if (titleError) "عنوان یادداشت نمی‌تونه خالی باشه" else null,
        )
        SectionLabel("محتوا")
        LabeledField(
            label = "محتوا *",
            value = content,
            onValueChange = { content = it },
        )
        SectionLabel("اقدام‌های جلسه")
        actionItems.forEachIndexed { i, item ->
            LabeledField(
                label = "اقدام ${PersianDigits.num(i + 1)}",
                value = item,
                onValueChange = { v ->
                    actionItems = actionItems.toMutableList().also { it[i] = v }
                },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S2)) {
            TextButton(onClick = { actionItems = actionItems + "" }) { Text("افزودن اقدام") }
            TextButton(
                onClick = {
                    val extracted = ActionItemCodec.extract(content)
                    if (extracted.isNotEmpty()) actionItems = extracted
                },
            ) { Text("استخراج از متن") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Switch(
                checked = isPrivate,
                onCheckedChange = { isPrivate = it },
            )
            Text(
                "شخصی (فقط برای من)",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = Spacing.S2),
            )
        }
        Spacer(Modifier.height(Spacing.S2))
        if (titleError) InlineError("عنوان یادداشت نمی‌تونه خالی باشه")
        Spacer(Modifier.height(Spacing.S2))
    }
}
