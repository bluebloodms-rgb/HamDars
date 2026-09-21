package com.hamdars.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.hamdars.app.ui.theme.Neutral
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.StrokeWidth
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Standard Persian confirm dialog used for destructive actions. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "حذف",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        },
    )
}

/** Fixed course color palette (§2: user-picked or auto-assigned). */
object CoursePalette {
    val COLORS = listOf(
        "#2D6A4F", "#B5179E", "#3A6EA5", "#D1495B",
        "#EE9B00", "#5F0F40", "#0077B6", "#7B2CBF",
    )

    fun auto(index: Int): String = COLORS[index % COLORS.size]

    fun parse(hex: String): Color = try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (e: Exception) {
        // Never crash on a corrupt color string — fall back to gray.
        Neutral.Gray
    }
}

/** Color picker row used in the course form. */
@Composable
fun ColorPickerRow(selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S3)) {
        CoursePalette.COLORS.forEachIndexed { i, hex ->
            val color = CoursePalette.parse(hex)
            Box(
                Modifier
                    .size(36.dp)
                    .background(color, CircleShape)
                    .border(
                        width = if (i == selected) StrokeWidth.Thick else StrokeWidth.Hairline,
                        color = if (i == selected) MaterialTheme.colorScheme.onSurface
                        else Color.Transparent,
                        shape = CircleShape,
                    )
                    .clickable { onSelect(i) },
            )
        }
    }
}

/** Simple labeled text field with consistent styling for forms. */
@Composable
fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    supportingText: String? = null,
    singleLine: Boolean = true,
    /** §14.4: request focus when validation fails (first invalid field). */
    focusRequester: androidx.compose.ui.focus.FocusRequester? = null,
) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(Spacing.S1))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            isError = isError,
            singleLine = singleLine,
            supportingText = supportingText?.let { { Text(it) } },
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (focusRequester != null) {
                        Modifier.focusRequester(focusRequester)
                    } else Modifier
                ),
        )
    }
}
