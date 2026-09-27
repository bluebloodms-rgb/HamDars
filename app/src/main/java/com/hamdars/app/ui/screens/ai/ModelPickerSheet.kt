package com.hamdars.app.ui.screens.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.hamdars.app.ai.model.ModelInfo
import com.hamdars.app.ui.kit.ham.HamListRow
import com.hamdars.app.ui.kit.ham.HamSheet
import com.hamdars.app.ui.theme.Spacing

/** What the picker is doing right now. */
sealed class ModelPickerState {
    data object Idle : ModelPickerState()

    data class Loading(val message: String) : ModelPickerState()

    data class Loaded(val models: List<ModelInfo>) : ModelPickerState()

    data class Failed(val message: String) : ModelPickerState()
}

/**
 * Choose a model from the endpoint's own `GET {baseUrl}/models`.
 *
 * A **sheet, not a dialog with a list inside it.** The brief proposed
 * `AlertDialog { LazyColumn { … } }`; nesting a scrolling list in a dialog fights
 * the dialog's own scrolling and the scrim's dismiss-on-drag, and it gets worse
 * with the long ids models actually have
 * (`qwen2.5-coder:32b-instruct-q4_k_m`).
 *
 * A plain `Column` of rows, not a `LazyColumn`: [HamSheet] already scrolls its
 * content vertically, and Compose throws when a `LazyColumn` is measured inside a
 * `verticalScroll` because the available height is infinite. The list is capped at
 * `ModelFetcher.MAX_MODELS`, so eager composition is fine.
 *
 * Selecting a row applies immediately and closes — the only global action is
 * «بستن», so there is no "apply" button to leave a stale selection behind.
 *
 * ## RTL elements checked
 *
 * 1. **Reading order** — [HamListRow] puts the title at the row's start, which in
 *    forced RTL is the right, and the list is ordered top-to-bottom in that same
 *    right-to-left reading frame. A model list is read right-to-left, and nothing
 *    here contradicts it.
 * 2. **No `AutoMirrored` icons** — there are none, so there is nothing to mirror.
 *    A chevron here would need `Icons.AutoMirrored`; a plain
 *    `Icons.Default.ChevronLeft` would be wrong.
 * 3. **start/end padding only** — every pad comes from [Spacing]; no absolute
 *    `left`/`right` and no `Alignment.CenterEnd` (the trap that mirrored Today's
 *    margin rule in design phase 3).
 * 4. **Latin digits rule does not apply to model ids** — they are ASCII by
 *    definition and are shown verbatim, which is data rather than UI text. Counts
 *    and error strings are Persian.
 */
@Composable
fun ModelPickerSheet(
    state: ModelPickerState,
    currentModel: String,
    onSelect: (ModelInfo) -> Unit,
    onFetch: () -> Unit,
    onDismiss: () -> Unit,
) {
    HamSheet(
        title = "انتخاب مدل",
        onDismiss = onDismiss,
        // Selecting a row applies immediately, so the sheet's only global action
        // is closing it. One button, not two that do the same thing.
        onSave = onDismiss,
        saveLabel = null,
        dismissLabel = "بستن",
    ) {
        when (state) {
            is ModelPickerState.Idle -> {
                Text(
                    "برای دیدن مدل‌های موجود، نشانی سرویس و کلید باید درست باشند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.S2))
                TextButton(onClick = onFetch, modifier = Modifier.fillMaxWidth()) {
                    Text("دریافت فهرست مدل‌ها")
                }
            }

            is ModelPickerState.Loading -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.S3),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator()
                    Text(state.message, style = MaterialTheme.typography.bodyMedium)
                }
            }

            is ModelPickerState.Failed -> {
                Text(
                    state.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Spacing.S2))
                TextButton(onClick = onFetch, modifier = Modifier.fillMaxWidth()) {
                    Text("تلاش دوباره")
                }
            }

            is ModelPickerState.Loaded -> {
                if (state.models.isEmpty()) {
                    Text("سرویس هیچ مدلی برنگرداند.")
                } else {
                    state.models.forEach { model ->
                        HamListRow(
                            title = model.display,
                            subtitle = model.subtitleFor(currentModel),
                            onClick = { onSelect(model) },
                            showDivider = true,
                        )
                    }
                    Spacer(Modifier.height(Spacing.S2))
                    Text(
                        "همین نام را عیناً در کادر «نام مدل» بنویس.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Marks the current model, and explains an id that differs from the display name. */
private fun ModelInfo.subtitleFor(current: String): String? {
    val parts = mutableListOf<String>()
    if (id == current) parts += "همین حالا انتخاب شده"
    else if (id == display) parts += "شناسه: $id"
    if (!description.isNullOrBlank()) parts += description
    if (!ownedBy.isNullOrBlank()) parts += "مالک: $ownedBy"
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}
