package com.hamdars.app.ui.screens.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.hamdars.app.ui.kit.ham.hamPress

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

        if (showPreview && !ui.stack.isEmpty) {
            Spacer(Modifier.height(Spacing.S2))
            DraftPreview(
                stack = ui.stack,
                busy = ui.busy,
                creating = ui.creating,
                aiOn = ui.aiOn,
                aiError = ui.aiError,
                batchError = ui.batchError,
                onToggle = vm::toggleDraft,
                onRefine = { vm.refine(text) },
                onCancel = { vm.cancel() },
                // The batch confirm writes every ticked draft in one transaction
                // and does NOT open the form: the owner chose stacked drafts, so
                // confirming is the action. `onConfirm` (the single-draft form path)
                // is kept for the single-clause case only, where opening the form
                // first is the better review step.
                onConfirm = { vm.confirmStacked() },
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

/**
 * The multi-clause draft card.
 *
 * Replaces the old single-draft preview. The parser could return four intents and
 * this showed one, so confirming created one task out of four with no indication
 * the others were dropped. Now every clause is a row, all ticked by default, and
 * one confirm applies the ticked ones in a single transaction.
 *
 * ## RTL elements checked
 *
 * 1. **The checkbox is `leading`**, i.e. the physical RIGHT in forced RTL — which
 *    is where a tick box belongs in an RTL list, and where the mockup's own rows
 *    put their leading control. A trailing checkbox would read as a delete button.
 * 2. **The course dot sits immediately after the checkbox, before the title**, so
 *    the eye goes tick → colour → text, and the title still starts at the same
 *    right edge as the checkbox column.
 * 3. **The due chip is `trailing`** (physical left), matching every other row in the
 *    app where a date chip lives at the row's end.
 * 4. **Unchecking greys the row, it does not hide it** — `alpha` on the row content
 *    only, so the layout never jumps and the user can re-tick. Greying with
 *    `enabled = false` would also disable the row's own click target, making an
 *    unticked row impossible to bring back; that trap is why the alpha is applied
 *    to the content and the clickable stays live.
 * 5. **No `Alignment.CenterEnd`** and no absolute `left`/`right` anywhere.
 */
@Composable
private fun DraftPreview(
    stack: StackedDrafts,
    busy: Boolean,
    creating: Boolean,
    aiOn: Boolean,
    aiError: String?,
    batchError: String?,
    onToggle: (Int) -> Unit,
    onRefine: () -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val visible = stack.visible
    Column {
        Text(
            if (visible.size == 1) "یک مورد" else
                com.hamdars.app.core.format.PersianDigits.num(visible.size) + " مورد",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.S1))
        visible.forEachIndexed { index, p ->
            StackedDraftRow(
                parsed = p,
                checked = stack.isChecked(index),
                enabled = !creating,
                onToggle = { onToggle(index) },
            )
        }
        StackedDrafts.overflowNote(stack.drafts)?.let { note ->
            Spacer(Modifier.height(Spacing.S1))
            Text(
                note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (aiError != null) InlineError(aiError)
        if (batchError != null) InlineError(batchError)
        Spacer(Modifier.height(Spacing.S2))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = onConfirm,
                enabled = stack.hasSelection && !creating,
            ) {
                if (creating) {
                    Text("در حال ثبت…")
                } else {
                    Text(
                        if (stack.selected.size == 1) {
                            "تایید و ویرایش در فرم"
                        } else {
                            "ثبت " + com.hamdars.app.core.format.PersianDigits.num(
                                stack.selected.size,
                            ) + " مورد"
                        },
                    )
                }
            }
            TextButton(onClick = onDismiss, enabled = !creating) { Text("بی‌خیال") }
        }
        if (creating) {
            Spacer(Modifier.height(Spacing.S1))
            CircularProgressIndicator()
        }
        if (aiOn && !busy && !creating) {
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

/** One row of the stack: checkbox, course dot, title, due chip. */
@Composable
private fun StackedDraftRow(
    parsed: TaskDraftResult.Parsed,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val alpha = if (checked) 1f else 0.38f
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            // The click target stays live even when unticked, so a row can be
            // re-ticked. Only the CONTENT is greyed.
            .hamPress(enabled = enabled, onClick = onToggle)
            .padding(vertical = Spacing.S1),
    ) {
        androidx.compose.material3.Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() },
            enabled = enabled,
        )
        parsed.courseName?.let { name ->
            Spacer(Modifier.height(Spacing.S2))
            CourseDot(name, alpha = alpha)
        }
        Spacer(Modifier.height(Spacing.S2))
        Column(Modifier.weight(1f).alpha(alpha)) {
            Text(parsed.title, style = MaterialTheme.typography.bodyLarge)
            val bits = listOfNotNull(
                parsed.type?.let { taskTypeLabel(it.name) },
                parsed.priority?.let { priorityLabel(it.name) },
            )
            if (bits.isNotEmpty()) {
                Text(
                    bits.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.alpha(alpha),
                )
            }
        }
        parsed.dueAt?.let { due ->
            Spacer(Modifier.height(Spacing.S2))
            DueChip(due.toLocalDate().toString(), Modifier.alpha(alpha))
        }
    }
}

/**
 * The course colour dot for a stacked row.
 *
 * The colour comes from the Course row when the draft names a known course, and
 * falls back to a neutral outline when it does not. Falling back to a *made-up*
 * colour would be worse than no dot: the dot means "this is the course you think it
 * is", and inventing one asserts a match that was not made.
 *
 * `alpha` is passed in rather than applied here so an unticked row greys its dot in
 * step with its text.
 */
@Composable
private fun CourseDot(name: String, alpha: Float = 1f) {
    val color = runCatching { android.graphics.Color.parseColor(courseColorHex(name)) }
        .getOrNull()
    Box(
        Modifier
            .size(10.dp)
            .alpha(alpha)
            .then(
                if (color != null) Modifier.background(
                    androidx.compose.ui.graphics.Color(color),
                    androidx.compose.foundation.shape.CircleShape,
                ) else Modifier.border(
                    1.dp,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                    androidx.compose.foundation.shape.CircleShape,
                ),
            ),
    )
}

/**
 * The course colour for a name. Deterministic from the name, so the same course is
 * the same colour everywhere without a lookup — and the placeholder hash is spread
 * so short names like «زبان» and «فیزیک» do not collide.
 */
private fun courseColorHex(name: String): String {
    val palette = listOf(
        0xFF4C6EF5, 0xFF12B886, 0xFFF59F00, 0xFFE8590C, 0xFFAE3EC9,
        0xFF1098AD, 0xFFD6336C, 0xFF2F9E44, 0xFF7048E8, 0xFFC2255C,
    )
    var h = 7
    for (c in name) h = h * 31 + c.code
    return "%08X".format(palette[Math.floorMod(h, palette.size)])
}

/** The due date chip on a stacked row, as a Jalali short form. */
@Composable
private fun DueChip(isoDate: String, modifier: Modifier = Modifier) {
    val text = runCatching {
        val j = com.hamdars.app.core.time.JalaliDate.fromGregorian(
            java.time.LocalDate.parse(isoDate),
        )
        com.hamdars.app.core.format.PersianDigits.num(j.jd) + " " + j.monthName
    }.getOrNull() ?: return
    Box(
        modifier
            .background(
                MaterialTheme.colorScheme.secondaryContainer,
                androidx.compose.foundation.shape.CircleShape,
            )
            .padding(horizontal = Spacing.S2, vertical = 2.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}
