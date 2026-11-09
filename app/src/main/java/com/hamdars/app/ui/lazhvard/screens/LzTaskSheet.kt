package com.hamdars.app.ui.lazhvard.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.hamdars.app.ai.parse.TaskDraftResult
import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.model.TaskType
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.Task
import com.hamdars.app.ui.lazhvard.kit.LzChoiceRow
import com.hamdars.app.ui.lazhvard.kit.LzDateField
import com.hamdars.app.ui.lazhvard.kit.LzFieldLabel
import com.hamdars.app.ui.lazhvard.kit.LzInput
import com.hamdars.app.ui.lazhvard.kit.LzSheet
import com.hamdars.app.ui.lazhvard.kit.LzStepper
import com.hamdars.app.ui.lazhvard.kit.LzTimeField
import com.hamdars.app.ui.lazhvard.theme.Space
import com.hamdars.app.ui.screens.priorityLabel
import com.hamdars.app.ui.screens.taskTypeLabel
import java.time.LocalDateTime

private fun parseDue(iso: String?): LocalDateTime? =
    iso?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }

/**
 * Create / edit a task. Replaces TaskFormDialog + TaskFormContent. The save
 * path is unchanged: the caller hands the resulting [Task] to the ViewModel.
 *
 * Validation: title is required (inline error + focus). The date picker can't
 * produce an invalid date, so there is no date error state.
 */
@Composable
fun LzTaskSheet(
    existing: Task?,
    courses: List<Course>,
    clock: AppClock,
    onSave: (Task) -> Unit,
    onDismiss: () -> Unit,
    prefill: TaskDraftResult.Parsed? = null,
) {
    // Exact name match only — never guess a course.
    val prefillCourseId = remember(prefill) {
        prefill?.courseName?.let { n -> courses.firstOrNull { it.name == n }?.id }
    }
    val prefillDue = remember(prefill) { parseDue(prefill?.dueAt?.toString()) }
    val existingDue = remember(existing) { parseDue(existing?.dueAt) }

    var title by remember(prefill) { mutableStateOf(existing?.title ?: prefill?.title ?: "") }
    var type by remember(prefill) { mutableStateOf(existing?.type ?: prefill?.type?.name ?: TaskType.ASSIGNMENT.name) }
    var courseId by remember(prefill) { mutableStateOf(existing?.courseId ?: prefillCourseId) }
    var priority by remember(prefill) { mutableStateOf(existing?.priority ?: prefill?.priority?.name ?: TaskPriority.MEDIUM.name) }
    var estimate by remember(prefill) { mutableIntStateOf(existing?.estimateMinutes ?: prefill?.estimateMinutes ?: 60) }
    var notes by remember(prefill) { mutableStateOf(existing?.notes ?: prefill?.notes ?: "") }
    // Default deadline: tomorrow 18:00, unless editing or quick-add supplied one.
    val baseDue = existingDue ?: prefillDue
    var dueDate by remember(prefill) { mutableStateOf(baseDue?.toLocalDate() ?: clock.today().plusDays(1)) }
    var dueMinute by remember(prefill) { mutableIntStateOf(baseDue?.let { it.hour * 60 + it.minute } ?: (18 * 60)) }

    var titleError by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(titleError) { if (titleError) focus.requestFocus() }

    LzSheet(
        title = if (existing == null) "تسک جدید" else "ویرایش تسک",
        onDismiss = onDismiss,
        confirmText = "ذخیره",
        onConfirm = {
            if (title.isBlank()) {
                titleError = true
            } else {
                val due = dueDate.atTime(dueMinute / 60, dueMinute % 60)
                val base = existing ?: Task(
                    title = "", type = type, dueAt = "", priority = priority,
                    status = "TODO", createdAt = "",
                )
                onSave(
                    base.copy(
                        title = title.trim(),
                        type = type,
                        courseId = courseId,
                        dueAt = due.toString(),
                        priority = priority,
                        estimateMinutes = estimate,
                        notes = notes.trim().ifEmpty { null },
                    ),
                )
            }
        },
    ) {
        LzInput(
            value = title,
            onValueChange = { title = it; titleError = false },
            label = "عنوان",
            error = if (titleError) "عنوان نمی\u200cتونه خالی باشه" else null,
            modifier = Modifier.focusRequester(focus),
        )
        LzFieldLabel("نوع")
        LzChoiceRow(TaskType.entries.map { it.name to taskTypeLabel(it.name) }, type) { type = it }
        LzFieldLabel("درس")
        LzChoiceRow(
            listOf<Pair<Long?, String>>(null to "بدون درس") + courses.map { it.id to it.name },
            courseId,
        ) { courseId = it }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.S3)) {
            LzDateField("مهلت", dueDate, { dueDate = it }, Modifier.weight(1f))
            LzTimeField("ساعت", dueMinute, { dueMinute = it }, Modifier.weight(1f))
        }
        LzFieldLabel("اولویت")
        LzChoiceRow(TaskPriority.entries.map { it.name to priorityLabel(it.name) }, priority) { priority = it }
        LzStepper("زمان تخمینی", estimate, { estimate = it }, range = 15..240, step = 15, unit = "دقیقه")
        LzInput(notes, { notes = it }, label = "یادداشت (اختیاری)", singleLine = false, minLines = 2)
    }
}
