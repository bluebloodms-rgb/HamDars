package com.hamdars.app.ui.screens.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.hamdars.app.ai.agent.AiAction
import com.hamdars.app.ai.agent.AiActionConfirmModel
import com.hamdars.app.ai.agent.AiActionConfirmPresenter
import com.hamdars.app.ai.agent.ConfirmRow
import com.hamdars.app.ui.theme.Radius
import com.hamdars.app.ui.theme.Spacing

/**
 * «AI suggests, the user decides» — the one place an agent's proposal becomes a
 * real change (REBUILD §5.1: "nothing is saved until the user confirms").
 *
 * Thin on purpose: all wording and all decisions live in
 * [AiActionConfirmPresenter], which is pure and unit-tested. This file only
 * arranges what it is given, so the *meaning* of the dialog is pinned by tests
 * and only its *shape* needs looking at on a device.
 *
 * It does not use the shared `ConfirmDialog`, which is destructive-only (an
 * always-red confirm labelled «حذف»). Most agent actions are not deletions, and
 * painting a "create a task" confirmation in the error colour would cry wolf on
 * every single action.
 *
 * ## RTL elements checked (round 1, A3)
 *
 * The app forces RTL app-wide, so these are the five things that can silently
 * come out mirrored. Each is asserted in `AiActionConfirmationTest` by checking
 * the source order, and each was walked against the component gallery on device.
 *
 * 1. **Action order — primary FIRST, on the right.** Re-walked 2026-09-27
 *    against mockup `18-chat.html` → `.action-actions`, a 3-column grid whose
 *    first cell is «انجام بده». In a forced-RTL grid the first cell is the
 *    rightmost, so the primary action leads. This **supersedes** REBUILD §4.6's
 *    "primary action LAST in RTL rows" for confirmation surfaces: §4.6's rule is
 *    about a row you *scan* (nav, lists), while a confirmation is a small control
 *    group the user reaches for, and the owner drew it this way. §4.6 was amended
 *    and `docs/design/DECISIONS.md` §9 records it. The buttons are our own rather
 *    than Material3's dialog slots, because the framework does not guarantee the
 *    order.
 * 2. **Field rows.** The Persian label comes first in each [FieldRow], so it sits
 *    on the RIGHT and the value on the left — the direction a Persian reader
 *    starts from.
 * 3. **No Latin digits.** [ConfirmRow.value] is already Persian-formatted by the
 *    presenter; this file never formats a number, so there is no place for one
 *    to slip through. A test asserts the whole model is digit-free.
 * 4. **No `AutoMirrored` icons here.** The dialog carries no directional icon, so
 *    there is nothing to mirror. A chevron would need `Icons.AutoMirrored`;
 *    plain `Icons.Default.ChevronLeft` would be wrong.
 * 5. **start/end padding only.** Every `padding` here is `horizontal` or comes
 *    from `Spacing`; no absolute `left`/`right` and no `Alignment.CenterEnd`
 *    (the trap that mirrored Today's margin rule in design phase 3).
 * 6. **Emphasis, found on the device.** M3's `TextButton` defaults its label to
 *    `colorScheme.primary`, so the dismiss button came out green too and a
 *    non-destructive dialog had two equally-weighted green actions. The dismiss
 *    label is now explicitly `onSurfaceVariant`; only the confirm carries a
 *    semantic colour (primary, or error when destructive).
 */
@Composable
fun AiActionConfirmation(
    model: AiActionConfirmModel,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    /** True while the action is being committed; buttons disable, no double-tap. */
    busy: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                model.title,
                color = if (model.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(model.summary, style = MaterialTheme.typography.bodyLarge)
                Spacer8()
                if (model.warning != null) {
                    Text(
                        model.warning,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer8()
                }
                if (model.rows.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    model.rows.forEach { row ->
                        FieldRow(row)
                    }
                }
                if (model.provenance != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer8()
                    Text(
                        "از جملهٔ شما: ${model.provenance}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        // Re-walked 2026-09-27 against mockup 18-chat's `.action-actions`
        // (a 3-column grid, so the primary lands RIGHTMOST in forced RTL). See
        // RTL element 1. Confirm is therefore FIRST here too: two confirmation
        // surfaces in one feature must not disagree about which side the
        // primary button is on.
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Same shape as the action card's `.btn` (48dp, Radius.Input,
                // filled) so the two read as one family rather than a filled
                // button next to a bare label.
                androidx.compose.material3.Button(
                    onClick = onConfirm,
                    enabled = !busy,
                    shape = RoundedCornerShape(Radius.Input),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = if (model.destructive) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = if (model.destructive) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        },
                    ),
                    contentPadding = PaddingValues(horizontal = Spacing.S4, vertical = 0.dp),
                    modifier = Modifier.height(48.dp),
// 48dp, not 44dp: DESIGN_SPEC §9 sets "Default: 48dp min height" and §11 requires
// every interactive target to be >= 48dp, and the component gallery's `.btn` is
// `height:48px`. 44dp was below all three by 4dp — small enough that nobody
// notices by eye and large enough that the target is genuinely undersized for a
// confirmation, which is the one button a user must not miss. Found in the
// design-package audit's gallery comparison (B-brief-3).

                ) {
                    Text(model.confirmLabel, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
                // The safe option stays the quiet one: M3's TextButton defaults to
                // colorScheme.primary, which once made both actions equally green
                // and left the dialog with no emphasis hierarchy at all.
                TextButton(onClick = onDismiss, enabled = !busy) {
                    Text(
                        model.dismissLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        },
        // M3 requires this slot; the real actions live in confirmButton so their
        // order is explicit.
        dismissButton = {},
    )
}

/** Convenience wrapper: present the model from the action, then render it. */
@Composable
fun AiActionConfirmation(
    action: AiAction,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    provenance: String? = null,
    busy: Boolean = false,
) {
    AiActionConfirmation(
        model = AiActionConfirmPresenter.present(action, provenance),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        busy = busy,
    )
}

/** Label on the RIGHT, value on the LEFT — RTL element 2. */
@Composable
private fun FieldRow(row: ConfirmRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.S1),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            row.label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = Spacing.S3),
        )
        Text(
            row.value,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun Spacer8() {
    Spacer(Modifier.height(Spacing.S2))
}
