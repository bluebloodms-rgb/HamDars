package com.hamdars.app.ui.screens.ai

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.hamdars.app.ai.parse.TaskDraftResult
import com.hamdars.app.ui.kit.InlineError
import com.hamdars.app.ui.screens.tasks.priorityLabel
import com.hamdars.app.ui.screens.tasks.taskTypeLabel

/**
 * Smart quick-add bar (AI execution doc §7, PRD §8 fallback).
 * One Persian input row on top of the Tasks list:
 * type → instant rule-based draft preview → optional «بهبود با AI» →
 * confirm opens the normal Task form prefilled (TaskService.createTask
 * path unchanged — NOTHING is auto-saved).
 */
@Composable
fun QuickAddBar(
    courses: List<com.hamdars.app.data.db.Course>,
    onConfirm: (TaskDraftResult.Parsed) -> Unit,
    vm: QuickAddViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsState()
    var text by remember { mutableStateOf("") }
    var showPreview by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("افزودن سریع: «فردا ساعت ۱۴ آزمون مدار»") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                vm.parseNow(text)
                showPreview = true
            }),
            trailingIcon = {
                TextButton(onClick = {
                    vm.parseNow(text)
                    showPreview = true
                }) { Text("تجزیه") }
            },
        )

        if (showPreview && ui.parsed != null) {
            val p = ui.parsed!!
            Spacer(Modifier.height(Spacing.S2))
            DraftPreview(
                parsed = p,
                busy = ui.busy,
                aiOn = ui.aiOn,
                aiError = ui.aiError,
                onRefine = { vm.refine(text) },
                onCancel = { vm.cancel() },
                onConfirm = {
                    onConfirm(p)
                    vm.clear()
                    showPreview = false
                    text = ""
                },
                onDismiss = { vm.userRejected(); showPreview = false },
            )
        } else if (showPreview) {
            Spacer(Modifier.height(Spacing.S1))
            Text(
                "چیزی فهمیده نشد — فرم دستی باز می‌شود",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** Editable-later draft preview: type/date/time chips + AI refine state. */
@Composable
private fun DraftPreview(
    parsed: TaskDraftResult.Parsed,
    busy: Boolean,
    aiOn: Boolean,
    aiError: String?,
    onRefine: () -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column {
        Text(parsed.title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(Spacing.S1))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val bits = listOfNotNull(
                parsed.type?.let { taskTypeLabel(it.name) },
                parsed.dueAt?.let {
                    val j = com.hamdars.app.core.time.JalaliDate.fromGregorian(it.toLocalDate())
                    com.hamdars.app.core.format.PersianDigits.num(j.jd) + " " +
                        j.monthName + " ساعت " +
                        com.hamdars.app.core.format.PersianDigits.time(
                            it.hour * 60 + it.minute,
                        )
                },
                parsed.priority?.let { priorityLabel(it.name) },
                parsed.courseName,
            )
            Text(
                bits.joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
        if (aiError != null) InlineError(aiError)
        Spacer(Modifier.height(Spacing.S1))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onConfirm) { Text("تایید و ویرایش در فرم") }
            TextButton(onClick = onDismiss) { Text("بی‌خیال") }
        }
        if (aiOn && !busy) {
            TextButton(onClick = onRefine) { Text("بهبود با AI") }
        }
        if (busy) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onCancel) { Text("لغو") }
                CircularProgressIndicator()
            }
        }
    }
}
