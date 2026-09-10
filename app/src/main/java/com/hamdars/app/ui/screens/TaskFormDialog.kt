package com.hamdars.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.model.TaskType
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.Task
import java.time.LocalDate
import java.time.LocalDateTime

/** Add/Edit task dialog (§4.3) with inline Persian validation (§10.9). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskFormDialog(
    existing: Task?,
    courses: List<Course>,
    onDismiss: () -> Unit,
    onSave: (Task) -> Unit,
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: TaskType.ASSIGNMENT.name) }
    var courseId by remember { mutableStateOf(existing?.courseId) }
    var priority by remember { mutableStateOf(existing?.priority ?: TaskPriority.MEDIUM.name) }
    var estimate by remember { mutableStateOf(existing?.estimateMinutes?.toString() ?: "60") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var titleError by remember { mutableStateOf(false) }
    var dateError by remember { mutableStateOf<String?>(null) }
    // Default due: tomorrow 18:00.
    val defaultDue = remember { LocalDate.now().plusDays(1) }
    var dueDate by remember {
        mutableStateOf(
            existing?.dueAt?.let {
                try { LocalDateTime.parse(it).toLocalDate() } catch (e: Exception) { null }
            } ?: defaultDue,
        )
    }
    var dueMinute by remember {
        mutableStateOf(
            existing?.dueAt?.let {
                try { val t = LocalDateTime.parse(it); t.hour * 60 + t.minute } catch (e: Exception) { 18 * 60 }
            } ?: 18 * 60,
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "تسک جدید" else "ویرایش تسک") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                LabeledField(
                    label = "عنوان *",
                    value = title,
                    onValueChange = { title = it; titleError = false },
                    isError = titleError,
                    supportingText = if (titleError) "عنوان نمی‌تونه خالی باشه" else null,
                )
                Spacer(Modifier.height(8.dp))
                Text("نوع", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TaskType.entries.forEach { t ->
                        FilterChip(selected = type == t.name, onClick = { type = t.name },
                            label = { Text(taskTypeLabel(t.name)) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("درس", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(selected = courseId == null, onClick = { courseId = null },
                        label = { Text("بدون درس") })
                    courses.forEach { c ->
                        FilterChip(selected = courseId == c.id, onClick = { courseId = c.id },
                            label = { Text(c.name) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.weight(1f)) {
                        val j = JalaliDate.fromGregorian(dueDate ?: defaultDue)
                        Text(
                            PersianDigits.num(j.jd) + " " + JalaliDate.MONTHS[j.jm - 1] + " " + PersianDigits.num(j.jy),
                        )
                    }
                    TimeField("ساعت", dueMinute, { dueMinute = it })
                }
                if (dateError != null) {
                    Text(dateError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(8.dp))
                Text("اولویت", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(selected = priority == p.name, onClick = { priority = p.name },
                            label = { Text(priorityLabel(p.name)) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                LabeledField("زمان تخمینی (دقیقه)", estimate, { estimate = it })
                Spacer(Modifier.height(8.dp))
                LabeledField("یادداشت (اختیاری)", notes, { notes = it }, singleLine = false)
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    title.isBlank() -> titleError = true
                    dueDate == null -> dateError = "تاریخ معتبر انتخاب کن"
                    else -> {
                        val due = dueDate!!.atTime(dueMinute / 60, dueMinute % 60)
                        onSave(
                            (existing ?: Task(
                                title = "",
                                type = type,
                                dueAt = "",
                                priority = priority,
                                status = "TODO",
                                createdAt = "",
                            )).copy(
                                title = title.trim(),
                                type = type,
                                courseId = courseId,
                                dueAt = due.toString(),
                                priority = priority,
                                estimateMinutes = estimate.trim().toIntOrNull() ?: 60,
                                notes = notes.trim().ifEmpty { null },
                            ),
                        )
                    }
                }
            }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initial = dueDate ?: defaultDue,
            onDismiss = { showDatePicker = false },
            onPick = { dueDate = it; showDatePicker = false },
        )
    }
}
