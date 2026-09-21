package com.hamdars.app.ui.screens.tasks

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.unit.dp
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.Task
import java.time.LocalDateTime

/** Task detail dialog (§4.5 entry point): shows full info + opens Pomodoro for this task. */
@Composable
fun TaskDetailDialog(
    task: Task,
    course: Course?,
    countdownText: String,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleDone: (Boolean) -> Unit,
    onOpenPomodoro: (Long) -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmPomoSwitch by remember { mutableStateOf(false) }
    val done = task.status == "DONE"
    val pomoSnap by com.hamdars.app.service.PomodoroState.observe()
        .collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(task.title) },
        text = {
            Column {
                course?.let { Text("درس: ${it.name}") }
                Text("نوع: ${taskTypeLabel(task.type)}")
                Text("مهلت: ${formatDueFa(task.dueAt)} ($countdownText)")
                Text("اولویت: ${priorityLabel(task.priority)} · تخمین: ${PersianDigits.num(task.estimateMinutes)} دقیقه")
                if (!task.notes.isNullOrBlank()) {
                    Spacer(Modifier.size(Spacing.S1))
                    Text("یادداشت: ${task.notes}")
                }
            }
        },
        confirmButton = {
            Row {
                if (!done) {
                    TextButton(onClick = {
                        // Pomodoro entry (§4.5): a running cycle belongs to its
                        // own task link — ask before discarding it so the user
                        // never loses progress (or its task link) by accident.
                        if (pomoSnap.phase != null) confirmPomoSwitch = true
                        else { onOpenPomodoro(task.id); onDismiss() }
                    }) {
                        Text("پومودورو")
                    }
                }
                TextButton(onClick = onDismiss) { Text("بستن") }
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onToggleDone(!done) }) {
                    Text(if (done) "بازگشایی" else "انجام شد")
                }
                TextButton(onClick = onEdit) { Text("ویرایش") }
                TextButton(onClick = { confirmDelete = true }) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            }
        },
    )

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف تسک؟") },
            text = { Text("«${task.title}» برای همیشه حذف می‌شود.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("انصراف") } },
        )
    }

    if (confirmPomoSwitch) {
        AlertDialog(
            onDismissRequest = { confirmPomoSwitch = false },
            title = { Text("تایمر در حال اجراست") },
            text = { Text("یک پومودورو در حال اجراست. شروع تایمر جدید برای این تسک، تایمر فعلی را متوقف می‌کند. ادامه می‌دهی؟") },
            confirmButton = {
                TextButton(onClick = { confirmPomoSwitch = false; onOpenPomodoro(task.id); onDismiss() }) {
                    Text("شروع جدید")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmPomoSwitch = false; onOpenPomodoro(-1L); onDismiss() }) {
                        Text("نمایش تایمر فعلی")
                    }
                    TextButton(onClick = { confirmPomoSwitch = false }) { Text("انصراف") }
                }
            },
        )
    }
}

fun taskTypeLabel(t: String): String = when (t) {
    "ASSIGNMENT" -> "تکلیف"
    "LAB_REPORT" -> "گزارش کار"
    "EXAM_PREP" -> "آماده‌سازی آزمون"
    "EXAM" -> "آزمون"
    "PROJECT" -> "پروژه"
    else -> "سایر"
}

fun priorityLabel(p: String): String = when (p) {
    "HIGH" -> "بالا"
    "MEDIUM" -> "متوسط"
    else -> "کم"
}

fun formatDueFa(dueAt: String): String = try {
    val d = LocalDateTime.parse(dueAt)
    val j = com.hamdars.app.core.time.JalaliDate.fromGregorian(d.toLocalDate())
    "${PersianDigits.num(j.jd)} ${j.monthName} ${PersianDigits.num(j.jy)} ساعت ${PersianDigits.toPersian("%02d:%02d".format(d.hour, d.minute))}"
} catch (e: Exception) {
    dueAt
}
