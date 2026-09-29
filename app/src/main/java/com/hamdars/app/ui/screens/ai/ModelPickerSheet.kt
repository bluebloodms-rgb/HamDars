package com.hamdars.app.ui.screens.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.hamdars.app.ai.model.ModelFetcher
import com.hamdars.app.ai.model.ModelInfo
import com.hamdars.app.core.format.PersianDigits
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
 * Built against mockup `19-ai-settings.html`.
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
 * **Radio, not apply-on-tap.** The mockup shows a radio per row *and* a
 * «تازه‌سازی فهرست» button, which means the sheet has a second global action and
 * therefore something a selection can be pending against. So selection is now
 * staged: tapping a radio moves the selection, and «انتخاب» applies it. Applying
 * on tap made a refresh — which discards the fetched list — silently drop the
 * user's choice with no way back.
 *
 * ## RTL elements checked
 *
 * 1. **Reading order** — [HamListRow] puts the title at the row's start, which in
 *    forced RTL is the right, and the list is ordered top-to-bottom in that same
 *    right-to-left reading frame.
 * 2. **Selection marks are `leading`** (start = right in RTL) per the mockup, whose
 *    rows read `check | name | check_circle`. A leading radio on the right is also
 *    the conventional position for a radio group in an RTL list.
 * 3. **AutoMirrored icons** — none of the four icons here is directional
 *    (`Search`, `Refresh`, `CheckCircle`, `RadioButtonUnchecked`), so there is
 *    nothing to mirror. A chevron would need `Icons.AutoMirrored`.
 * 4. **start/end padding only** — every pad comes from [Spacing]; no absolute
 *    `left`/`right` and no `Alignment.CenterEnd` (the trap that mirrored Today's
 *    margin rule in design phase 3).
 * 5. **Search text is read right-to-left** — the field is not forced to LTR even
 *    though model ids are ASCII, because a Persian query («فلش») typed into an
 *    LTR-forced field puts the caret and the text in the wrong order.
 * 6. **Latin digits rule does not apply to model ids** — they are ASCII by
 *    definition and are shown verbatim, which is data rather than UI text. The
 *    result *count* is rendered with [PersianDigits].
 */
@Composable
fun ModelPickerSheet(
    state: ModelPickerState,
    currentModel: String,
    onSelect: (ModelInfo) -> Unit,
    onFetch: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Staged selection: `pending` is what the user has chosen in this sheet, and
    // it is seeded from the saved model so reopening shows the truth.
    var pending by remember(currentModel, state) {
        mutableStateOf(state.selectedIdOr(currentModel))
    }
    var query by remember { mutableStateOf("") }

    HamSheet(
        title = "انتخاب مدل",
        onDismiss = onDismiss,
        onSave = {
            val chosen = state.selectedByIdOrNull(pending) ?: return@HamSheet
            onSelect(chosen)
        },
        saveLabel = "انتخاب",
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
                RefreshButton(onFetch)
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
                RefreshButton(onFetch, label = "تلاش دوباره")
            }

            is ModelPickerState.Loaded -> {
                // The render cap applies only to the unfiltered list. Searching must
                // reach every model the gateway advertised — see ModelFetcher.
                val all = ModelSearch.filter(state.models, query)
                val truncated = query.isBlank() && all.size > ModelFetcher.MAX_MODELS
                val visible = if (query.isBlank()) all.take(ModelFetcher.MAX_MODELS) else all

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("جست‌وجوی مدل…") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Spacing.S1))

                when {
                    state.models.isEmpty() -> Text(ModelSearch.noMatchFa(""))
                    visible.isEmpty() -> Text(ModelSearch.noMatchFa(query))
                    else -> {
                        // Honest about the cap: say how many are shown out of how
                        // many exist, so a partial list never reads as a complete one.
                        Text(
                            PersianDigits.num(visible.size) + " مدل" +
                                if (truncated) {
                                    " از " + PersianDigits.num(state.models.size) +
                                        " — برای دیدن بقیه جست‌وجو کن"
                                } else {
                                    ""
                                },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(Spacing.S1))
                        visible.forEach { model ->
                            val selected = model.id == pending
                            HamListRow(
                                title = model.display,
                                subtitle = model.subtitleFor(pending),
                                onClick = { pending = model.id },
                                // Two marks on the selected row, because the
                                // mockup has two: a `check` in the LEADING slot
                                // (the radio position — start = the right in RTL)
                                // and a `check_circle` in the TRAILING slot (the
                                // confirmation, at the row's end). Shipped with a
                                // single leading `CheckCircle`, which collapsed the
                                // two ideas into one glyph and lost the row-end
                                // confirmation the reference draws.
                                leading = {
                                    Icon(
                                        if (selected) {
                                            Icons.Default.Check
                                        } else {
                                            Icons.Default.RadioButtonUnchecked
                                        },
                                        contentDescription = if (selected) "انتخاب‌شده" else "انتخاب‌نشده",
                                        tint = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                },
                                trailing = if (selected) {
                                    {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = "انتخاب این مدل",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                } else {
                                    null
                                },
                                showDivider = true,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(Spacing.S2))
                RefreshButton(onFetch, label = "تازه‌سازی فهرست")
                Spacer(Modifier.height(Spacing.S1))
                Text(
                    "همین نام را عیناً در کادر «نام مدل» بنویس.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** «تازه‌سازی فهرست» — the mockup's full-width tonal action under the list. */
@Composable
private fun RefreshButton(onFetch: () -> Unit, label: String = "تازه‌سازی فهرست") {
    OutlinedButton(onClick = onFetch, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.Refresh, contentDescription = null)
        Spacer(Modifier.height(Spacing.S1))
        Text(label)
    }
}

/** The id the sheet should open with selected: the saved model, if it is in the list. */
private fun ModelPickerState.selectedIdOr(fallback: String): String =
    (this as? ModelPickerState.Loaded)?.models?.firstOrNull { it.id == fallback }?.id ?: fallback

private fun ModelPickerState.selectedByIdOrNull(id: String): ModelInfo? =
    (this as? ModelPickerState.Loaded)?.models?.firstOrNull { it.id == id }

/** Marks the current selection, explains an id that differs from the display name. */
private fun ModelInfo.subtitleFor(current: String): String? {
    val parts = mutableListOf<String>()
    ModelHints.recommendationFa(id)?.let { parts += it }
    if (id == current) parts += "همین حالا انتخاب شده"
    else if (id == display) parts += "شناسه: $id"
    if (!description.isNullOrBlank()) parts += description
    if (!ownedBy.isNullOrBlank()) parts += "مالک: $ownedBy"
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}
