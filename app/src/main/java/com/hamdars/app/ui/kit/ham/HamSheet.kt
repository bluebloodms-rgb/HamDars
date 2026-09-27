package com.hamdars.app.ui.kit.ham

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Radius
import com.hamdars.app.ui.theme.Spacing

/**
 * Bottom sheet v3 (FormKit upgrade): radius 28 top, sticky bottom actions —
 * primary ذخیره full-width, secondary انصراف below (same placement
 * app-wide, §14.5). Slide+fade+scrim 280ms motion lands in the D5 pass.
 * D4 migrates FormSheet call sites here screen by screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HamSheet(
    title: String,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    saveLabel: String? = "ذخیره",
    saveEnabled: Boolean = true,
    /** Shown on the secondary button; pair with [saveLabel] = null for one action. */
    dismissLabel: String = "انصراف",
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = Radius.Sheet, topEnd = Radius.Sheet),
        modifier = modifier,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = Spacing.S4, vertical = Spacing.S1),
        )
        Spacer(Modifier.height(Spacing.S2))
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.S4),
        ) {
            content()
            Spacer(Modifier.height(Spacing.S2))
        }
        // A sheet whose only action is "close" must not render two buttons that
        // both close: [saveLabel] = null collapses it to a single action. The
        // parameter is additive, so every existing call site is unchanged.
        if (saveLabel != null) {
            Button(
                onClick = onSave,
                enabled = saveEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.S4),
            ) {
                Text(saveLabel)
            }
        }
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.S4, vertical = Spacing.S2),
        ) {
            Text(dismissLabel)
        }
    }
}
