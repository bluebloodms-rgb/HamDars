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
import androidx.compose.material3.AssistChip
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
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.chelleh.ChellehEngine
import com.hamdars.app.core.chelleh.ChellehFormat
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.ChellehDao
import com.hamdars.app.data.db.GrowthHabit
import com.hamdars.app.data.db.Habit
import com.hamdars.app.data.db.HabitDao
import com.hamdars.app.ui.screens.ConfirmDialog
import com.hamdars.app.ui.screens.EmptyState
import com.hamdars.app.ui.screens.LabeledField
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val dao: HabitDao,
    private val chellehDao: ChellehDao,
    val clock: AppClock,
) : ViewModel() {

    val state = dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** All non-archived growth habits with their current chelleh progress (§17.2 derived). */
    val growth: kotlinx.coroutines.flow.StateFlow<List<GrowthRow>> =
        chellehDao.observeGrowthWithProgress()
            .map { rows ->
                val today = clock.today()
                rows.map { row ->
                    val active = row.active
                    GrowthRow(
                        habit = row.habit,
                        number = active?.number ?: 1,
                        day = active?.let {
                            ChellehEngine.dayNumber(
                                ChellehEngine.ChellehState(
                                    id = it.id, attempt = it.attempt, number = it.number,
                                    smallValue = it.smallValue, specialValue = it.specialValue,
                                    emergencyValue = it.emergencyValue,
                                    startDate = java.time.LocalDate.parse(it.startDate),
                                    status = it.status,
                                ),
                                today,
                            ).coerceIn(1, ChellehEngine.CHELLEH_DAYS)
                        } ?: 1,
                        small = active?.smallValue ?: 0.0,
                    )
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** One growth habit + its ACTIVE chelleh progress row. */
    data class GrowthRow(
        val habit: GrowthHabit,
        val number: Int,   // current chelleh number
        val day: Int,      // current day number (1..40)
        val small: Double, // current small-bite value
    )

    fun save(h: Habit) = viewModelScope.launch {
        if (h.id == 0L) dao.insert(h) else dao.update(h)
    }

    fun delete(id: Long) = viewModelScope.launch { dao.delete(id) }

    /** Delete a GROWTH (chelleh) habit; FK cascade removes its chellehs + daily bites. */
    fun deleteGrowth(id: Long) = viewModelScope.launch { chellehDao.deleteHabit(id) }
}

/** Persian suffix shown next to a growth habit that has graduated (§17.7 graduation). */
private fun growthStatusSuffix(status: String): String =
    if (status == com.hamdars.app.core.model.GrowthStatus.GRADUATED.name) " • فارغ‌التحصیل" else ""

/** Manage habits (§3.5/§4.4): SIMPLE habits + GROWTH (chelleh) habits (§17.1). */
@Composable
fun HabitsScreen(
    onBack: () -> Unit,
    onAddGrowth: () -> Unit,
    onOpenGrowth: (Long) -> Unit,
    viewModel: HabitsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val growth by viewModel.growth.collectAsState()
    val clock = viewModel.clock
    var edit by remember { mutableStateOf<Habit?>(null) }
    var showSimpleForm by remember { mutableStateOf(false) }
    var showKindPicker by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Habit?>(null) }
    var deleteGrowthTarget by remember { mutableStateOf<HabitsViewModel.GrowthRow?>(null) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                // "+ عادت جدید" first asks SIMPLE vs GROWTH (§17.1).
                onClick = { showKindPicker = true },
                text = { Text("عادت جدید") },
                icon = { Icon(Icons.Default.Add, null) },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).padding(Spacing.S4).verticalScroll(rememberScrollState())) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
            Text("عادت‌ها", style = MaterialTheme.typography.headlineSmall)
            Text("عادت‌ها", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(Spacing.S2))
            if (state.isEmpty()) {
                EmptyState(
                    message = "هنوز عادتی نداری",
                    actionHint = "عادت‌های روزانه‌ت رو اینجا اضافه کن",
                
                art = com.hamdars.app.ui.kit.ham.HamEmptyArt.Tasks,)
            } else {
                state.forEach { h ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { edit = h }.padding(vertical = Spacing.S3),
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

            // GROWTH habits (chelleh engine, §17.1): one merged list, rows are
            // visually distinct (emoji + progress subtitle + چله chip).
            Spacer(Modifier.height(Spacing.S4))
            Text("عادت‌های چله‌ای (رشد ۴۰ روزه)", style = MaterialTheme.typography.titleMedium)
            if (growth.isEmpty()) {
                Text(
                    "هنوز عادت چله‌ای نساختی؛ با دکمه «عادت جدید» بساز.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = Spacing.S1),
                )
            } else {
                growth.forEach { g ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable {
                            onOpenGrowth(g.habit.id)
                        }.padding(vertical = Spacing.S3),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${g.habit.emoji} ${g.habit.name}".trim(),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "چله ${PersianDigits.num(g.number)} — روز ${
                                    PersianDigits.num(
                                        g.day,
                                    )
                                } از ۴۰ • ${
                                    ChellehFormat.biteValue(
                                        g.habit, g.small,
                                    )
                                }" + growthStatusSuffix(g.habit.status),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        AssistChip(
                            onClick = { onOpenGrowth(g.habit.id) },
                            label = { Text("چله") },
                        )
                        IconButton(onClick = { deleteGrowthTarget = g }) {
                            Icon(Icons.Default.Delete, "حذف", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    if (showSimpleForm || edit != null) {
        HabitFormDialog(existing = edit, onDismiss = { showSimpleForm = false; edit = null },
            onSave = { viewModel.save(it); showSimpleForm = false; edit = null })
    }

    // Kind picker dialog (§17.1): SIMPLE habit vs GROWTH (chelleh) habit.
    if (showKindPicker) {
        AlertDialog(
            onDismissRequest = { showKindPicker = false },
            title = { Text("عادت جدید") },
            text = {
                Column {
                    Text(
                        "کدوم نوع عادت می‌سازی؟",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(Spacing.S4))
                    Button(
                        onClick = { showKindPicker = false; showSimpleForm = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("عادت ساده — تیک روزانه") }
                    Spacer(Modifier.height(Spacing.S2))
                    Text(
                        "فقط یک تیک در روز؛ برای کارهای روتین.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(Spacing.S4))
                    Button(
                        onClick = { showKindPicker = false; onAddGrowth() },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("عادت چله‌ای — ۴۰ روزه") }
                    Spacer(Modifier.height(Spacing.S2))
                    Text(
                        "روش چله: هر روز یک لقمه (کوچک، ویژه یا اضطراری).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showKindPicker = false }) { Text("انصراف") } },
        )
    }

    deleteTarget?.let { h ->
        ConfirmDialog(
            title = "حذف عادت",
            message = "«" + h.name + "» و تاریخچه‌اش حذف بشه؟",
            onConfirm = { viewModel.delete(h.id); deleteTarget = null },
            onDismiss = { deleteTarget = null },
        )
    }

    deleteGrowthTarget?.let { g ->
        ConfirmDialog(
            title = "حذف عادت چله‌ای",
            message = "«" + g.habit.name + "» با همهٔ چله‌ها و لقمه‌هاش برای همیشه حذف بشه؟",
            onConfirm = { viewModel.deleteGrowth(g.habit.id); deleteGrowthTarget = null },
            onDismiss = { deleteGrowthTarget = null },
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
                Spacer(Modifier.height(Spacing.S2))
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