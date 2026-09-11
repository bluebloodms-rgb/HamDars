package com.hamdars.app.ui.screens.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Habit
import com.hamdars.app.data.db.HabitDao
import com.hamdars.app.ui.screens.ConfirmDialog
import com.hamdars.app.ui.screens.EmptyState
import com.hamdars.app.ui.screens.LabeledField
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val dao: HabitDao,
    private val clock: AppClock,
) : ViewModel() {

    val state = dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun save(h: Habit) = viewModelScope.launch {
        if (h.id == 0L) dao.insert(h) else dao.update(h)
    }

    fun delete(id: Long) = viewModelScope.launch { dao.delete(id) }
}
/** Manage habits (§3.5/§4.4). */
@Composable
fun HabitsScreen(onBack: () -> Unit, viewModel: HabitsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    var edit by remember { mutableStateOf<Habit?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Habit?>(null) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showForm = true },
                text = { Text("عادت جدید") },
                icon = { Icon(Icons.Default.Add, null) },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState())) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
            Text("عادت‌ها", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            if (state.isEmpty()) {
                EmptyState(
                    message = "هنوز عادتی نداری",
                    actionHint = "عادت‌های روزانه‌ت رو اینجا اضافه کن",
                )
            } else {
                state.forEach { h ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { edit = h }.padding(vertical = 12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(h.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                PersianDigits.num(h.targetPerWeek) + " بار در هفته",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        IconButton(onClick = { deleteTarget = h }) {
                            Icon(Icons.Default.Delete, "حذف", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    if (showForm || edit != null) {
        HabitFormDialog(existing = edit, onDismiss = { showForm = false; edit = null },
            onSave = { viewModel.save(it); showForm = false; edit = null })
    }

    deleteTarget?.let { h ->
        ConfirmDialog(
            title = "حذف عادت",
            message = "«" + h.name + "» و تاریخچه‌اش حذف بشه؟",
            onConfirm = { viewModel.delete(h.id); deleteTarget = null },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun HabitFormDialog(existing: Habit?, onDismiss: () -> Unit, onSave: (Habit) -> Unit) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var target by remember { mutableStateOf(existing?.targetPerWeek ?: 7) }
    var error by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    // Autofocus the first invalid field on failed save (§14.4).
    androidx.compose.runtime.LaunchedEffect(error) {
        if (error != null) focusRequester.requestFocus()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "عادت جدید" else "ویرایش عادت") },
        text = {
            Column {
                LabeledField(
                    "نام *", name, { name = it; error = null },
                    focusRequester = focusRequester,
                )
                Spacer(Modifier.height(8.dp))
                // §14.2: small numeric range → ± stepper with unit.
                com.hamdars.app.ui.kit.StepperField(
                    label = "هدف در هفته",
                    value = target,
                    onValueChange = { target = it },
                    range = 1..7,
                    unit = "روز",
                )
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    name.isBlank() -> error = "نام نمی‌تونه خالی باشه"
                    else -> onSave(
                        (existing ?: Habit(name = "", targetPerWeek = 7))
                            .copy(name = name.trim(), targetPerWeek = target),
                    )
                }
            }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )
}