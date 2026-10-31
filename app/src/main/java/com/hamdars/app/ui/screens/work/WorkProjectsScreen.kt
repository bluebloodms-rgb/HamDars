package com.hamdars.app.ui.screens.work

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
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.WorkProject
import com.hamdars.app.data.repo.WorkRepository
import com.hamdars.app.service.ProjectStatus
import com.hamdars.app.ui.kit.ChipSelectRow
import com.hamdars.app.ui.kit.InlineError
import com.hamdars.app.ui.kit.SectionLabel
import com.hamdars.app.ui.kit.ham.HamSheet
import com.hamdars.app.ui.screens.EmptyState
import com.hamdars.app.ui.screens.LabeledField
import com.hamdars.app.ui.screens.today.MarginRuleHost
import com.hamdars.app.ui.screens.today.TodayTopBar
import com.hamdars.app.ui.screens.today.hamHeaderText
import com.hamdars.app.ui.theme.Spacing
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * «پروژه‌ها» — Work-domain project list (Slice 4).
 *
 * RTL notes (checked while writing, no `left`/`right` anywhere): the margin
 * rule pins to the START edge via [MarginRuleHost] (physical right under RTL),
 * the FAB is the default M3 placement, color dots are leading, and status
 * chips flow start-first like every other filter row in the app.
 */
@HiltViewModel
class WorkProjectsViewModel @Inject constructor(
    private val workRepository: WorkRepository,
    val clock: AppClock,
) : ViewModel() {

    /** Null = «همه» (no status filter). */
    val statusFilter = MutableStateFlow<String?>(null)

    /** Persian error surfaced from the service layer (validation / transitions). */
    val error = MutableStateFlow<String?>(null)

    data class UiState(
        val projects: List<WorkProject> = emptyList(),
    )

    val state = combine(
        statusFilter,
        workRepository.observeProjects(null), // in-memory filter so «همه» keeps the full list
    ) { filter, projects ->
        UiState(
            projects = if (filter == null) projects else projects.filter { it.status == filter },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    fun create(project: WorkProject, onDone: (Long) -> Unit = {}) = viewModelScope.launch {
        try {
            onDone(workRepository.createProject(project))
        } catch (e: IllegalArgumentException) {
            error.value = e.message
        }
    }

    fun update(project: WorkProject) = viewModelScope.launch {
        try {
            workRepository.updateProject(project)
        } catch (e: IllegalArgumentException) {
            error.value = e.message
        }
    }

    fun clearError() {
        error.value = null
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkProjectsScreen(
    onOpenProject: (Long) -> Unit,
    vm: WorkProjectsViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsState()
    val statusFilter by vm.statusFilter.collectAsState()
    val error by vm.error.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(error) {
        error?.let {
            scope.launch { snackbar.showSnackbar(it) }
            vm.clearError()
        }
    }

    var showForm by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<WorkProject?>(null) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editTarget = null; showForm = true },
                text = { Text("پروژه جدید") },
                icon = { Icon(Icons.Default.Add, null) },
                shape = RoundedCornerShape(com.hamdars.app.ui.theme.HamShapes.Fab),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { pad ->
        Box(Modifier.fillMaxSize()) {
            MarginRuleHost(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp),
            )
            Column(
                Modifier
                    .padding(pad)
                    .padding(start = 26.dp, end = 24.dp, top = 24.dp),
            ) {
                TodayTopBar(
                    greeting = "پروژه‌ها",
                    dateText = hamHeaderText(vm.clock.now().toLocalDate(), persian = true),
                )
                Spacer(Modifier.height(Spacing.S3))
                Spacer(Modifier.height(Spacing.S2))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.S2),
                    verticalArrangement = Arrangement.spacedBy(Spacing.S1),
                ) {
                    listOf(
                        null to "همه",
                        ProjectStatus.ACTIVE to "فعال",
                        ProjectStatus.COMPLETED to "تکمیل‌شده",
                        ProjectStatus.ARCHIVED to "بایگانی‌شده",
                    ).forEach { (value, label) ->
                        FilterChip(
                            selected = statusFilter == value,
                            onClick = {
                                vm.statusFilter.value = if (statusFilter == value) null else value
                            },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(Spacing.S2))
                if (state.projects.isEmpty()) {
                    EmptyState(
                        message = "هنوز پروژه‌ای نداری",
                        actionHint = "با دکمه «پروژه جدید» اولین پروژه‌ت رو بساز",
                    )
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(state.projects, key = { it.id }) { project ->
                            ProjectRow(
                                project = project,
                                onOpen = { onOpenProject(project.id) },
                            )
                            androidx.compose.material3.HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                thickness = 1.dp,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showForm || editTarget != null) {
        var triggerSave by remember { mutableStateOf(false) }
        HamSheet(
            title = if (editTarget == null) "پروژه جدید" else "ویرایش پروژه",
            onDismiss = { showForm = false; editTarget = null },
            onSave = { triggerSave = true },
            saveLabel = "ذخیره",
            dismissLabel = "انصراف",
        ) {
            ProjectFormContent(
                existing = editTarget,
                triggerSave = triggerSave,
                onSave = { project ->
                    if (editTarget == null) vm.create(project) else vm.update(project)
                    showForm = false; editTarget = null
                    triggerSave = false
                },
            )
        }
    }
}

/** Status → Persian label (single source; the detail screen reuses it). */
fun projectStatusLabel(status: String): String = when (status) {
    ProjectStatus.ACTIVE -> "فعال"
    ProjectStatus.COMPLETED -> "تکمیل‌شده"
    ProjectStatus.ARCHIVED -> "بایگانی‌شده"
    else -> status
}

/** Domain value → Persian label («کار» is the Work domain itself). */
fun projectDomainLabel(domain: String): String = when (domain) {
    "study" -> "تحصیل"
    "work" -> "کار"
    "personal" -> "شخصی"
    else -> domain
}

@Composable
private fun ProjectRow(project: WorkProject, onOpen: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .clickable(onClick = onOpen)
            .padding(vertical = Spacing.S3),
    ) {
        // Project color dot (leading; RTL mirrors automatically).
        Box(
            Modifier
                .size(12.dp)
                .background(
                    runCatching { Color(android.graphics.Color.parseColor(project.color)) }
                        .getOrDefault(MaterialTheme.colorScheme.primary),
                    CircleShape,
                ),
        )
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = Spacing.S3),
        ) {
            Text(
                project.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                "${projectDomainLabel(project.domain)} · ${projectStatusLabel(project.status)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            projectStatusLabel(project.status),
            style = MaterialTheme.typography.labelMedium,
            color = if (project.status == ProjectStatus.ACTIVE) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

/** Preset palette — the same family the course colors use, ARGB hex. */
val PROJECT_COLORS = listOf(
    "#FF315A4A", "#FF3D5A80", "#FF7B4B94", "#FFB5651D",
    "#FF8A5A44", "#FF456173", "#FF5C6E58", "#FF8C3A52",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectFormContent(
    existing: WorkProject?,
    triggerSave: Boolean,
    onSave: (WorkProject) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var domain by remember { mutableStateOf(existing?.domain ?: "work") }
    var color by remember { mutableStateOf(existing?.color ?: PROJECT_COLORS.first()) }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var nameError by remember { mutableStateOf(false) }

    LaunchedEffect(triggerSave) {
        if (triggerSave) {
            if (name.isBlank()) {
                nameError = true
            } else {
                onSave(
                    (existing ?: WorkProject(
                        name = "",
                        domain = "work",
                        color = PROJECT_COLORS.first(),
                        createdAt = "",
                    )).copy(
                        name = name.trim(),
                        domain = domain,
                        color = color,
                        description = description.trim().ifEmpty { null },
                    ),
                )
            }
        }
    }

    Column(Modifier.padding(horizontal = Spacing.S4)) {
        LabeledField(
            label = "نام پروژه *",
            value = name,
            onValueChange = { name = it; nameError = false },
            isError = nameError,
            supportingText = if (nameError) "نام پروژه نمی‌تونه خالی باشه" else null,
        )
        SectionLabel("دامنه")
        ChipSelectRow(
            options = listOf(
                "work" to "کار",
                "study" to "تحصیل",
                "personal" to "شخصی",
            ),
            selected = domain,
            onSelect = { domain = it },
        )
        SectionLabel("رنگ")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.S2),
            verticalArrangement = Arrangement.spacedBy(Spacing.S1),
        ) {
            PROJECT_COLORS.forEach { c ->
                FilterChip(
                    selected = color == c,
                    onClick = { color = c },
                    label = {},
                    leadingIcon = {
                        Box(
                            Modifier
                                .size(14.dp)
                                .background(
                                    runCatching { Color(android.graphics.Color.parseColor(c)) }
                                        .getOrDefault(MaterialTheme.colorScheme.primary),
                                    CircleShape,
                                ),
                        )
                    },
                )
            }
        }
        SectionLabel("توضیحات")
        LabeledField(
            label = "توضیحات (اختیاری)",
            value = description,
            onValueChange = { description = it },
        )
        Spacer(Modifier.height(Spacing.S2))
        if (nameError) InlineError("نام پروژه نمی‌تونه خالی باشه")
        Spacer(Modifier.height(Spacing.S2))
    }
}
