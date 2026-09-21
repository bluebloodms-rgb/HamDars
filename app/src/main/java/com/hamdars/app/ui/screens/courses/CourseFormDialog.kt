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
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import com.hamdars.app.data.db.Course
import com.hamdars.app.ui.kit.FormSheet
import com.hamdars.app.ui.kit.SectionLabel
import com.hamdars.app.ui.kit.StepperField
import com.hamdars.app.ui.screens.ColorPickerRow
import com.hamdars.app.ui.screens.CoursePalette
import com.hamdars.app.ui.screens.LabeledField

/** Add/Edit course form (§10.9, §14: bottom sheet). All fields visible inline. */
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
    var importance by remember { mutableStateOf((existing?.importance ?: 3).coerceIn(1, 5)) }
    var difficulty by remember { mutableStateOf((existing?.difficulty ?: 3).coerceIn(1, 5)) }
    var volumePages by remember { mutableStateOf((existing?.volumePages ?: 0).coerceAtLeast(0)) }
    var nameError by remember { mutableStateOf(false) }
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
                        importance = importance,
                        difficulty = difficulty,
                        volumePages = volumePages,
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
        Spacer(Modifier.height(Spacing.S2))
        ColorPickerRow(colorIndex) { colorIndex = it }
        // Credits stay visible: they drive the paired-session rule (3-credit
        // ⇒ 2 classes) and the planner weight.
        StepperField(
            label = "تعداد واحد",
            value = credits.toLatinDigits().toIntOrNull() ?: 0,
            onValueChange = { credits = it.toString() },
            range = 0..24,
            unit = "واحد",
        )
        Spacer(Modifier.height(Spacing.S2))
        // Study-plan attributes: drive the auto-planner weight/order (§5)
        // and the progress + AI advisor context.
        StepperField(
            label = "اهمیت",
            value = importance,
            onValueChange = { importance = it },
            range = 1..5,
            unit = "از ۵",
        )
        Spacer(Modifier.height(Spacing.S2))
        StepperField(
            label = "سختی",
            value = difficulty,
            onValueChange = { difficulty = it },
            range = 1..5,
            unit = "از ۵",
        )
        Spacer(Modifier.height(Spacing.S2))
        StepperField(
            label = "حجم",
            value = volumePages,
            onValueChange = { volumePages = it },
            range = 0..3000,
            step = 10,
            unit = "صفحه",
        )
        Spacer(Modifier.height(Spacing.S2))
        LabeledField("استاد (اختیاری)", professor, { professor = it })
        Spacer(Modifier.height(Spacing.S2))
        LabeledField("یادداشت (اختیاری)", notes, { notes = it }, singleLine = false)
    }
}
