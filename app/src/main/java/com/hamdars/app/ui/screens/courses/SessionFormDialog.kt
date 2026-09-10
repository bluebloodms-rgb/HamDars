package com.hamdars.app.ui.screens.courses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.hamdars.app.core.model.SessionType
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.Session
import com.hamdars.app.ui.screens.LabeledField
import com.hamdars.app.ui.screens.TimeField

/** Add/Edit weekly session dialog with inline Persian validation (§10.9). */
@Composable
fun SessionFormDialog(
    existing: Session?,
    courseId: Long,
    onDismiss: () -> Unit,
    onSave: (Session) -> Unit,
) {
    var day by remember { mutableStateOf(existing?.dayOfWeek ?: 0) }
    var type by remember { mutableStateOf(existing?.type ?: SessionType.LECTURE.name) }
    var startMinute by remember { mutableStateOf(existing?.startMinute ?: 8 * 60) }
    var endMinute by remember { mutableStateOf(existing?.endMinute ?: 10 * 60) }
    var location by remember { mutableStateOf(existing?.location ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "کلاس جدید" else "ویرایش کلاس") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("روز هفته", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    JalaliDate.WEEKDAYS.take(4).forEachIndexed { i, label ->
                        FilterChip(selected = day == i, onClick = { day = i }, label = { Text(label) })
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    JalaliDate.WEEKDAYS.drop(4).forEachIndexed { idx, label ->
                        val i = idx + 4
                        FilterChip(selected = day == i, onClick = { day = i }, label = { Text(label) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("نوع کلاس", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SessionType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t.name,
                            onClick = { type = t.name },
                            label = { Text(typeLabel(t.name)) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeField("شروع", startMinute) { startMinute = it; error = null }
                    TimeField("پایان", endMinute) { endMinute = it; error = null }
                }
                Spacer(Modifier.height(10.dp))
                LabeledField("محل کلاس (اختیاری)", location, { location = it })
                if (error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        error!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    endMinute <= startMinute ->
                        error = "ساعت پایان باید بعد از ساعت شروع باشه"
                    endMinute - startMinute < 15 ->
                        error = "مدت کلاس خیلی کوتاهه (حداقل ۱۵ دقیقه)"
                    else -> onSave(
                        (existing ?: Session(
                            courseId = courseId,
                            dayOfWeek = day,
                            startMinute = 0,
                            endMinute = 0,
                            type = type,
                        )).copy(
                            courseId = courseId,
                            dayOfWeek = day,
                            startMinute = startMinute,
                            endMinute = endMinute,
                            location = location.trim().ifEmpty { null },
                            type = type,
                        ),
                    )
                }
            }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )
}
