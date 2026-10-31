package com.hamdars.app.ui.screens.notes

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.Note
import com.hamdars.app.data.repo.DecryptedNote
import com.hamdars.app.data.repo.NoteDomain
import com.hamdars.app.data.repo.NoteRepository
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
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * «یادداشت‌های خصوصی» (Slice 5, PD-010): AES-256-GCM encrypted notes.
 *
 * RTL notes: margin rule start-side, lock icon leading on the row, chips
 * start-first; no left/right literals anywhere.
 */
@HiltViewModel
class NotesViewModel @Inject constructor(
    private val noteRepository: NoteRepository,
    val clock: AppClock,
) : ViewModel() {

    /** Null = «همه». Values are NoteDomain names (STUDY/WORK/PERSONAL). */
    val domainFilter = MutableStateFlow<String?>(null)

    val error = MutableStateFlow<String?>(null)

    /** Note currently open in the editor, with its decrypted payload. */
    val openNote = MutableStateFlow<DecryptedNote?>(null)

    data class UiState(
        val notes: List<Note> = emptyList(),
    )

    val state = combine(domainFilter, noteRepository.observeNotes(null)) { filter, notes ->
        UiState(
            notes = if (filter == null) notes else notes.filter { it.domain == filter },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    /** Opens a note for editing; a tampered payload surfaces the Persian error. */
    fun open(note: Note) = viewModelScope.launch {
        try {
            openNote.value = noteRepository.decryptNote(note)
        } catch (e: IllegalArgumentException) {
            error.value = e.message
        } catch (e: Exception) {
            error.value = "باز کردن این یادداشت ممکن نشد"
        }
    }

    fun close() {
        openNote.value = null
    }

    fun create(domain: String, title: String, payload: String, isPrivate: Boolean) =
        viewModelScope.launch {
            try {
                noteRepository.createNote(domain, title, payload, isPrivate)
            } catch (e: IllegalArgumentException) {
                error.value = e.message
            }
        }

    fun update(id: Long, title: String, payload: String?, isPrivate: Boolean) =
        viewModelScope.launch {
            try {
                noteRepository.updateNote(id, title, payload, isPrivate)
            } catch (e: IllegalArgumentException) {
                error.value = e.message
            }
        }

    fun delete(id: Long) = viewModelScope.launch { noteRepository.deleteNote(id) }

    fun clearError() {
        error.value = null
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotesScreen(
    onBack: () -> Unit = {},
    vm: NotesViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsState()
    val domainFilter by vm.domainFilter.collectAsState()
    val error by vm.error.collectAsState()
    val openNote by vm.openNote.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(error) {
        error?.let {
            scope.launch { snackbar.showSnackbar(it) }
            vm.clearError()
        }
    }

    var showCreate by remember { mutableStateOf(false) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreate = true },
                text = { Text("یادداشت جدید") },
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
                    greeting = "یادداشت‌های خصوصی",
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
                        NoteDomain.STUDY to "تحصیل",
                        NoteDomain.WORK to "کار",
                        NoteDomain.PERSONAL to "شخصی",
                    ).forEach { (value, label) ->
                        FilterChip(
                            selected = domainFilter == value,
                            onClick = {
                                vm.domainFilter.value = if (domainFilter == value) null else value
                            },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(Spacing.S2))
                if (state.notes.isEmpty()) {
                    EmptyState(
                        message = "هنوز یادداشتی نداری",
                        actionHint = "با دکمه «یادداشت جدید» اولین یادداشت رمزنگاری‌شده‌ت رو بنویس",
                    )
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(state.notes, key = { it.id }) { note ->
                            NoteRow(
                                note = note,
                                onOpen = { vm.open(note) },
                                onDelete = { vm.delete(note.id) },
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

    if (showCreate) {
        var triggerSave by remember { mutableStateOf(false) }
        HamSheet(
            title = "یادداشت جدید",
            onDismiss = { showCreate = false },
            onSave = { triggerSave = true },
        ) {
            NoteFormContent(triggerSave = triggerSave) { domain, title, payload, isPrivate ->
                vm.create(domain, title, payload, isPrivate)
                showCreate = false
                triggerSave = false
            }
        }
    }

    openNote?.let { decrypted ->
        var triggerSave by remember { mutableStateOf(false) }
        val originalPayload = decrypted.payload
        HamSheet(
            title = "ویرایش یادداشت",
            onDismiss = { vm.close() },
            onSave = { triggerSave = true },
        ) {
            NoteFormContent(
                existingTitle = decrypted.note.title,
                existingPayload = decrypted.payload,
                existingDomain = decrypted.note.domain,
                existingPrivate = decrypted.note.isPrivate,
                triggerSave = triggerSave,
            ) { _, title, payload, isPrivate ->
                // payload unchanged → pass null so the sealed ciphertext is kept.
                val newPayload = payload.takeIf { it != originalPayload }
                vm.update(decrypted.note.id, title, newPayload, isPrivate)
                vm.close()
                triggerSave = false
            }
        }
    }
}

@Composable
private fun NoteRow(note: Note, onOpen: () -> Unit, onDelete: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(vertical = Spacing.S3),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (note.isPrivate) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = "شخصی",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = Spacing.S2),
                )
            }
            Text(
                note.title,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                jalaliDay(note.updatedAt.substringBefore("T")),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            noteDomainLabel(note.domain),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onDelete) {
            Text("حذف", color = MaterialTheme.colorScheme.error)
        }
    }
}

private fun noteDomainLabel(domain: String): String = when (domain) {
    NoteDomain.STUDY -> "تحصیل"
    NoteDomain.WORK -> "کار"
    NoteDomain.PERSONAL -> "شخصی"
    else -> domain
}

private fun jalaliDay(isoDate: String): String = try {
    val j = JalaliDate.fromGregorian(LocalDate.parse(isoDate))
    PersianDigits.num(j.jd) + " " + JalaliDate.MONTHS[j.jm - 1]
} catch (e: Exception) {
    isoDate
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteFormContent(
    triggerSave: Boolean,
    existingTitle: String? = null,
    existingPayload: String? = null,
    existingDomain: String = NoteDomain.PERSONAL,
    existingPrivate: Boolean = true,
    onSave: (domain: String, title: String, payload: String, isPrivate: Boolean) -> Unit,
) {
    var title by remember { mutableStateOf(existingTitle ?: "") }
    var payload by remember { mutableStateOf(existingPayload ?: "") }
    var domain by remember { mutableStateOf(existingDomain) }
    var isPrivate by remember { mutableStateOf(existingPrivate) }
    var titleError by remember { mutableStateOf(false) }
    var payloadError by remember { mutableStateOf(false) }

    LaunchedEffect(triggerSave) {
        if (triggerSave) {
            titleError = title.isBlank()
            payloadError = payload.isBlank()
            if (!titleError && !payloadError) {
                onSave(domain, title, payload, isPrivate)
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
        SectionLabel("دامنه")
        ChipSelectRow(
            options = listOf(
                NoteDomain.PERSONAL to "شخصی",
                NoteDomain.STUDY to "تحصیل",
                NoteDomain.WORK to "کار",
            ),
            selected = domain,
            onSelect = { domain = it },
        )
        SectionLabel("متن یادداشت")
        LabeledField(
            label = "متن *",
            value = payload,
            onValueChange = { payload = it; payloadError = false },
            isError = payloadError,
            supportingText = if (payloadError) "متن یادداشت نمی‌تونه خالی باشه" else null,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
            Text(
                "شخصی (فقط برای من)",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = Spacing.S2),
            )
        }
        SectionLabel("رمزنگاری")
        Text(
            "متن این یادداشت روی گوشی رمزنگاری می‌شود و در پشتیبان‌گیری هم به همان شکل می‌ماند.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.S2))
        if (titleError) InlineError("عنوان یادداشت نمی‌تونه خالی باشه")
        if (payloadError) InlineError("متن یادداشت نمی‌تونه خالی باشه")
        Spacer(Modifier.height(Spacing.S2))
    }
}
