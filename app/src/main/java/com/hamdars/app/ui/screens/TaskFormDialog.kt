package com.hamdars.app.ui.screens

import com.hamdars.app.core.format.toLatinDigits
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.model.TaskType
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.Task
import com.hamdars.app.ui.kit.ChipSelectRow
import com.hamdars.app.ui.kit.FormSheet
import com.hamdars.app.ui.kit.InlineError
import com.hamdars.app.ui.kit.MoreOptionsToggle
import com.hamdars.app.ui.kit.SectionLabel
import com.hamdars.app.ui.kit.StepperField
import java.time.LocalDate
import java.time.LocalDateTime

/** Add/Edit task form (§4.3, §10.9, §14: bottom sheet + autofocus + disclosure). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskFormDialog(
    existing: Task?,
    courses: List<Course>,
    onDismiss: () -> Unit,
    onSave: (Task) -> Unit,
    clock: AppClock,
    prefillTitle: String? = null,
    prefillType: String? = null,
    prefillDueAt: String? = null,
    prefillPriority: String? = null,
    prefillCourseName: String? = null,
    prefillEstimate: Int? = null,
    prefillNotes: String? = null,
) {
    // Resolve the prefilled course name to an id (exact match only — never guess).
    val prefillCourseId = remember(prefillCourseName) {
        prefillCourseName?.let { name -> courses.firstOrNull { it.name == name }?.id }
    }
    var title by remember(prefillTitle) { mutableStateOf(existing?.title ?: prefillTitle ?: "") }
    var type by remember(prefillType) {
        mutableStateOf(existing?.type ?: prefillType ?: TaskType.ASSIGNMENT.name)
    }
    var courseId by remember(prefillCourseId) { mutableStateOf(existing?.courseId ?: prefillCourseId) }
    var priority by remember(prefillPriority) {
        mutableStateOf(existing?.priority ?: prefillPriority ?: TaskPriority.MEDIUM.name)
    }
    var estimate by remember(prefillEstimate) {
        mutableStateOf(existing?.estimateMinutes?.toString() ?: prefillEstimate?.toString() ?: "60")
    }
    var notes by remember(prefillNotes) { mutableStateOf(existing?.notes ?: prefillNotes ?: "") }
    var titleError by remember { mutableStateOf(false) }
    var dateError by remember { mutableStateOf<String?>(null) }
    var more by remember { mutableStateOf(existing?.notes != null) }
    val focusRequester = remember { FocusRequester() }
    // Autofocus the first invalid field on failed save (§14.4).
    LaunchedEffect(titleError) {
        if (titleError) focusRequester.requestFocus()
    }
    // Default due: tomorrow 18:00 (overridden by quick-add prefill when present).
    val defaultDue = remember(clock) { clock.today().plusDays(1) }
    var dueDate by remember(prefillDueAt) {
        mutableStateOf(
            existing?.dueAt?.let {
                try { LocalDateTime.parse(it).toLocalDate() } catch (e: Exception) { null }
            } ?: prefillDueAt?.let {
                try { LocalDateTime.parse(it).toLocalDate() } catch (e: Exception) { null }
            } ?: defaultDue,
        )
    }
    var dueMinute by remember(prefillDueAt) {
        mutableStateOf(
            existing?.dueAt?.let {
                try { val t = LocalDateTime.parse(it); t.hour * 60 + t.minute } catch (e: Exception) { 18 * 60 }
            } ?: prefillDueAt?.let {
                try { val t = LocalDateTime.parse(it); t.hour * 60 + t.minute } catch (e: Exception) { 18 * 60 }
            } ?: 18 * 60,
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }

    FormSheet(
        title = if (existing == null) "تسک جدید" else "ویرایش تسک",
        onDismiss = onDismiss,
        onSave = {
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
                            estimateMinutes = estimate.trim().toLatinDigits().toIntOrNull() ?: 60,
                            notes = notes.trim().ifEmpty { null },
                        ),
                    )
                }
            }
        },
    ) {
        LabeledField(
            label = "عنوان *",
            value = title,
            onValueChange = { title = it; titleError = false },
            isError = titleError,
            supportingText = if (titleError) "عنوان نمی‌تونه خالی باشه" else null,
            focusRequester = focusRequester,
        )
        SectionLabel("نوع")
        // §14.2: 5 short options → chips.
        ChipSelectRow(
            options = TaskType.entries.map { it.name to taskTypeLabel(it.name) },
            selected = type,
            onSelect = { type = it },
        )
        SectionLabel("درس")
        ChipSelectRow(
            options = listOf<Pair<Long?, String>>(null to "بدون درس") + courses.map { it.id to it.name },
            selected = courseId,
            onSelect = { courseId = it },
        )
        SectionLabel("مهلت")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.weight(1f)) {
                val j = JalaliDate.fromGregorian(dueDate ?: defaultDue)
                Text(
                    PersianDigits.num(j.jd) + " " + JalaliDate.MONTHS[j.jm - 1] + " " + PersianDigits.num(j.jy),
                )
            }
            TimeField("ساعت", dueMinute, { dueMinute = it })
        }
        if (dateError != null) InlineError(dateError!!)
        SectionLabel("اولویت")
        ChipSelectRow(
            options = TaskPriority.entries.map { it.name to priorityLabel(it.name) },
            selected = priority,
            onSelect = { priority = it },
        )
        // §14.3: estimate + notes are optional/rare.
        MoreOptionsToggle(expanded = more, onToggle = { more = !more })
        if (more) {
            StepperField(
                label = "زمان تخمینی",
                value = estimate.toLatinDigits().toIntOrNull() ?: 60,
                onValueChange = { estimate = it.toString() },
                range = 15..240,
                step = 15,
                unit = "دقیقه",
            )
            Spacer(Modifier.height(8.dp))
            LabeledField("یادداشت (اختیاری)", notes, { notes = it }, singleLine = false)
        }
    }

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initial = dueDate ?: defaultDue,
            onDismiss = { showDatePicker = false },
            onPick = { dueDate = it; showDatePicker = false },
        )
    }
}
