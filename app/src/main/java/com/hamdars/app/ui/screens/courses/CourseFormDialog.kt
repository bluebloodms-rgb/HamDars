package com.hamdars.app.ui.screens.courses

import com.hamdars.app.core.format.toLatinDigits
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import com.hamdars.app.data.db.Course
import com.hamdars.app.ui.kit.FormSheet
import com.hamdars.app.ui.kit.MoreOptionsToggle
import com.hamdars.app.ui.kit.SectionLabel
import com.hamdars.app.ui.kit.StepperField
import com.hamdars.app.ui.screens.ColorPickerRow
import com.hamdars.app.ui.screens.CoursePalette
import com.hamdars.app.ui.screens.LabeledField

/** Add/Edit course form (§10.9, §14: bottom sheet + progressive disclosure). */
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
    var more by remember {
        mutableStateOf(
            existing?.professor != null || existing?.notes != null ||
                ((existing?.credits ?: 0) > 0),
        )
    }
    val focusRequester = remember { FocusRequester() }
    // Autofocus the first invalid field on failed save (§14.4).
    LaunchedEffect(nameError) {
        if (nameError) focusRequester.requestFocus()
    }
    var colorIndex by remember {
        mutableStateOf(
            existing?.color?.let { CoursePalette.COLORS.indexOf(it).takeIf { i -> i >= 0 } }
                ?: CoursePalette.COLORS.indexOf(nextAutoColor),
        )
    }

    FormSheet(
        title = if (existing == null) "درس جدید" else "ویرایش درس",
        onDismiss = onDismiss,
        onSave = {
            if (name.isBlank()) { nameError = true } else {
                onSave(
                    (existing ?: Course(name = "", color = "")).copy(
                        name = name.trim(),
                        professor = professor.trim().ifEmpty { null },
                        credits = credits.trim().toLatinDigits().toIntOrNull(),
                        notes = notes.trim().ifEmpty { null },
                        color = CoursePalette.COLORS[colorIndex],
                    ),
                )
            }
        },
    ) {
        LabeledField(
            label = "نام درس *",
            value = name,
            onValueChange = { name = it; nameError = false },
            isError = nameError,
            supportingText = if (nameError) "نام درس نمی‌تونه خالی باشه" else null,
            focusRequester = focusRequester,
        )
        SectionLabel("رنگ درس")
        Spacer(Modifier.height(6.dp))
        ColorPickerRow(colorIndex) { colorIndex = it }
        // §14.3: professor/notes are optional/rare. Credits stay visible: they drive
        // the paired-session rule (3-credit ⇒ 2 classes) and the planner weight.
        MoreOptionsToggle(expanded = more, onToggle = { more = !more })
        if (more) {
            LabeledField("استاد (اختیاری)", professor, { professor = it })
            Spacer(Modifier.height(8.dp))
            StepperField(
                label = "تعداد واحد",
                value = credits.toLatinDigits().toIntOrNull() ?: 0,
                onValueChange = { credits = it.toString() },
                range = 0..24,
                unit = "واحد",
            )
            Spacer(Modifier.height(8.dp))
            LabeledField("یادداشت (اختیاری)", notes, { notes = it }, singleLine = false)
        }
    }
}
