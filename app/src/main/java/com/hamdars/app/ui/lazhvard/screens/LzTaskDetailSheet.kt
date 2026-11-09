package com.hamdars.app.ui.lazhvard.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.Task
import com.hamdars.app.service.PomodoroState
import com.hamdars.app.ui.lazhvard.kit.LzRow
import com.hamdars.app.ui.lazhvard.kit.LzSheet
import com.hamdars.app.ui.lazhvard.kit.LzTextButton
import com.hamdars.app.ui.screens.priorityLabel
import com.hamdars.app.ui.screens.taskTypeLabel
import com.hamdars.app.ui.screens.tasks.formatDueFa

/**
 * Task detail + actions (§4.5). Destructive and timer-switching actions are
 * confirmed in a second sheet so progress is never lost by a stray tap.
 */
@Composable
fun LzTaskDetailSheet(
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
    val pomo by PomodoroState.observe().collectAsStateWithLifecycle()

    LzSheet(title = task.title, onDismiss = onDismiss, dismissText = "بستن") {
        Column {
            course?.let { Fact("درس", it.name) }
            Fact("نوع", taskTypeLabel(task.type))
            Fact("مهلت", "${formatDueFa(task.dueAt)} ($countdownText)")
            Fact("اولویت", priorityLabel(task.priority))
            Fact("زمان تخمینی", "${PersianDigits.num(task.estimateMinutes)} دقیقه")
            if (!task.notes.isNullOrBlank()) Fact("یادداشت", task.notes)
        }
        LzRow(if (done) "بازگشایی" else "انجام شد", onClick = { onToggleDone(!done) })
        if (!done) {
            LzRow("شروع پومودورو", onClick = {
                // A running cycle belongs to its own task link — ask first.
                if (pomo.phase != null) confirmPomoSwitch = true
                else { onOpenPomodoro(task.id); onDismiss() }
            })
        }
        LzRow("ویرایش", onClick = onEdit)
        LzRow("حذف", onClick = { confirmDelete = true }, divider = false)
    }

    if (confirmDelete) {
        LzSheet(
            title = "حذف تسک؟",
            onDismiss = { confirmDelete = false },
            confirmText = "حذف",
            confirmDestructive = true,
            onConfirm = { confirmDelete = false; onDelete() },
        ) {
            Text("«${task.title}» برای همیشه حذف می\u200cشود.", style = MaterialTheme.typography.bodyMedium)
        }
    }

    if (confirmPomoSwitch) {
        LzSheet(
            title = "تایمر در حال اجراست",
            onDismiss = { confirmPomoSwitch = false },
            confirmText = "شروع جدید",
            onConfirm = { confirmPomoSwitch = false; onOpenPomodoro(task.id); onDismiss() },
        ) {
            Text(
                "یک پومودورو در حال اجراست. شروع تایمر جدید برای این تسک، تایمر فعلی را متوقف می\u200cکند. ادامه می\u200cدهی؟",
                style = MaterialTheme.typography.bodyMedium,
            )
            LzTextButton("نمایش تایمر فعلی", { confirmPomoSwitch = false; onOpenPomodoro(-1L); onDismiss() })
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}
