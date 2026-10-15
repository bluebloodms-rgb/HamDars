package com.hamdars.app.ui.kit.ham

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamdars.app.ui.theme.Radius
import com.hamdars.app.ui.theme.Spacing
import com.hamdars.app.ui.theme.HamShapes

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
    val colors = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = HamShapes.Sheet, topEnd = HamShapes.Sheet),
        containerColor = colors.surfaceContainer,
        modifier = modifier,
    ) {
        // Custom drag handle at the top of the sheet content
        HamSheetDragHandle(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            color = colors.outlineVariant.copy(alpha = 0.6f),
        )

        // Title
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = Spacing.S4, vertical = Spacing.S1),
        )
        Spacer(Modifier.height(Spacing.S2))

        // Scrollable content
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.S4)
                .padding(bottom = 48.dp), // Reserve space for potential IME
        ) {
            content()
            Spacer(Modifier.height(Spacing.S2))
        }

        // Sticky bottom actions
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

/**
 * Custom drag handle for HamSheet - a centered horizontal bar with rounded caps.
 * Matches DESIGN_SPEC §14.5: 28dp high translucent bar with rounded top corners.
 */
@Composable
private fun HamSheetDragHandle(
    modifier: Modifier = Modifier,
    color: Color,
) {
    Canvas(
        modifier
            .fillMaxWidth()
            .height(28.dp)
            .padding(horizontal = 12.dp),
    ) {
        val handleWidth = size.width * 0.3f
        val handleHeight = 4.dp.toPx()
        val handleLeft = (size.width - handleWidth) / 2
        val handleTop = (size.height - handleHeight) / 2
        drawRoundRect(
            color = color,
            topLeft = androidx.compose.ui.geometry.Offset(handleLeft, handleTop),
            size = androidx.compose.ui.geometry.Size(handleWidth, handleHeight),
            cornerRadius = CornerRadius(handleHeight / 2),
        )
    }
}