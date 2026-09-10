package com.hamdars.app.ui.screens.courses

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamdars.app.data.db.Course
import com.hamdars.app.ui.screens.ColorPickerRow
import com.hamdars.app.ui.screens.CoursePalette
import com.hamdars.app.ui.screens.LabeledField

/** Add/Edit course dialog with inline Persian validation (§10.9). */
@Composable
fun CourseFormDialog(
    existing: Course?,
    nextAutoColor: String,
    onDismiss: () -> Unit,
    onSave: (Course) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var professor by remember { mutableStateOf(existing?.professor ?: "") }
    var credits by remember { mutableStateOf(existing?.credits?.toString() ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var nameError by remember { mutableStateOf(false) }
    var colorIndex by remember {
        mutableStateOf(
            existing?.color?.let { CoursePalette.COLORS.indexOf(it).takeIf { i -> i >= 0 } }
                ?: CoursePalette.COLORS.indexOf(nextAutoColor),
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "درس جدید" else "ویرایش درس") },
        text = {
            Column {
                LabeledField(
                    label = "نام درس *",
                    value = name,
                    onValueChange = { name = it; nameError = false },
                    isError = nameError,
                    supportingText = if (nameError) "نام درس نمی‌تونه خالی باشه" else null,
                )
                Spacer(Modifier.height(8.dp))
                LabeledField("استاد (اختیاری)", professor, { professor = it })
                Spacer(Modifier.height(8.dp))
                LabeledField("واحد (اختیاری)", credits, { credits = it })
                Spacer(Modifier.height(8.dp))
                Text("رنگ درس", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                ColorPickerRow(colorIndex) { colorIndex = it }
                Spacer(Modifier.height(8.dp))
                LabeledField("یادداشت (اختیاری)", notes, { notes = it }, singleLine = false)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) { nameError = true; return@Button }
                    onSave(
                        (existing ?: Course(name = "", color = "")).copy(
                            name = name.trim(),
                            professor = professor.trim().ifEmpty { null },
                            credits = credits.trim().toIntOrNull(),
                            notes = notes.trim().ifEmpty { null },
                            color = CoursePalette.COLORS[colorIndex],
                        ),
                    )
                },
            ) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )
}
