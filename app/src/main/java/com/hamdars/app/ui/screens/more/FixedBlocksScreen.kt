package com.hamdars.app.ui.screens.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import com.hamdars.app.core.model.FixedKind
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.FixedBlock
import com.hamdars.app.data.db.FixedBlockDao
import com.hamdars.app.ui.screens.ConfirmDialog
import com.hamdars.app.ui.screens.EmptyState
import com.hamdars.app.ui.screens.LabeledField
import com.hamdars.app.ui.screens.TimeField
import com.hamdars.app.ui.screens.kindLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FixedBlocksViewModel @Inject constructor(
    private val dao: FixedBlockDao,
) : ViewModel() {

    val state = dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun save(b: FixedBlock) = viewModelScope.launch {
        if (b.id == 0L) dao.insert(b) else dao.update(b)
    }

    fun delete(id: Long) = viewModelScope.launch { dao.delete(id) }
}
/** Manage recurring commitments (sleep, meals...) §3.4/§4.4. */
@Composable
fun FixedBlocksScreen(onBack: () -> Unit, viewModel: FixedBlocksViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    var edit by remember { mutableStateOf<FixedBlock?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<FixedBlock?>(null) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showForm = true },
                text = { Text("کار ثابت جدید") },
                icon = { Icon(Icons.Default.Add, null) },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState())) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
            Text("کارهای ثابت", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            if (state.isEmpty()) {
                EmptyState(
                    message = "هنوز کار ثابتی نداری",
                    actionHint = "خواب، غذا و کارهای تکراری رو اینجا اضافه کن",
                )
            } else {
                state.forEach { b ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { edit = b }.padding(vertical = 10.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(b.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                daysMaskLabel(b.dayMask) + " · " +
                                    PersianDigits.time(b.startMinute) + " تا " + PersianDigits.time(b.endMinute),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        IconButton(onClick = { deleteTarget = b }) {
                            Icon(Icons.Default.Delete, "حذف", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    if (showForm || edit != null) {
        FixedBlockFormDialog(existing = edit, onDismiss = { showForm = false; edit = null },
            onSave = { viewModel.save(it); showForm = false; edit = null })
    }

    deleteTarget?.let { b ->
        ConfirmDialog(
            title = "حذف کار ثابت",
            message = "«" + b.name + "» حذف بشه؟",
            onConfirm = { viewModel.delete(b.id); deleteTarget = null },
            onDismiss = { deleteTarget = null },
        )
    }
}

private fun daysMaskLabel(mask: Int): String {
    val names = JalaliDate.WEEKDAYS
    val days = (0..6).filter { (mask shr it) and 1 == 1 }.map { names[it] }
    return if (days.isEmpty()) "—" else days.joinToString("، ")
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FixedBlockFormDialog(existing: FixedBlock?, onDismiss: () -> Unit, onSave: (FixedBlock) -> Unit) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var mask by remember { mutableStateOf(existing?.dayMask ?: 127) }
    var startMinute by remember { mutableStateOf(existing?.startMinute ?: 22 * 60) }
    var endMinute by remember { mutableStateOf(existing?.endMinute ?: 7 * 60) }
    var kind by remember { mutableStateOf(existing?.kind ?: FixedKind.OTHER.name) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "کار ثابت جدید" else "ویرایش کار ثابت") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                LabeledField("نام *", name, { name = it; error = null })
                Spacer(Modifier.height(8.dp))
                Text("روزها", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    JalaliDate.WEEKDAYS.forEachIndexed { i, label ->
                        FilterChip(
                            selected = (mask shr i) and 1 == 1,
                            onClick = { mask = mask xor (1 shl i); error = null },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("نوع", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FixedKind.entries.forEach { k ->
                        FilterChip(selected = kind == k.name, onClick = { kind = k.name },
                            label = { Text(kindLabel(k.name)) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeField("شروع", startMinute) { startMinute = it; error = null }
                    TimeField("پایان", endMinute) { endMinute = it; error = null }
                }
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
                        (existing ?: FixedBlock(name = "", dayMask = 0, startMinute = 0, endMinute = 0, kind = kind))
                            .copy(name = name.trim(), dayMask = mask,
                                startMinute = startMinute, endMinute = endMinute, kind = kind),
                    )
                }
            }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )
}