package com.hamdars.app.ui.kit

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.unit.dp
import com.hamdars.app.core.format.PersianDigits

/**
 * Shared form patterns (§14): bottom sheets for 3-6 field forms, grouped
 * sections with labels, read-only value fields opening pickers, chips for
 * short options, steppers for numeric+unit, and sticky bottom save/cancel
 * with identical placement app-wide. Every field is visible inline —
 * no progressive disclosure.
 */

/** §14.1: 3-6 field form container. Primary action at the bottom (§14.5). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormSheet(
    title: String,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    saveLabel: String = "ذخیره",
    saveEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
        // Sticky bottom actions (§14.5): primary = ذخیره, secondary = انصراف.
        Button(
            onClick = onSave,
            enabled = saveEnabled,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.S4),
        ) { Text(saveLabel) }
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.S4, vertical = Spacing.S2),
        ) { Text("انصراف") }
        Spacer(Modifier.height(Spacing.S3))
    }
}

/** Grouped-section label (§14.1). */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        modifier = modifier.padding(top = Spacing.S3, bottom = Spacing.S1),
    )
}

/** Shared inline Persian validation error (§14.4 — never modal). */
@Composable
fun InlineError(msg: String, modifier: Modifier = Modifier) {
    Text(
        msg,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
        modifier = modifier.padding(top = Spacing.S2),
    )
}

/**
 * §14.2: 3-5 short options → chips. Single-select over value/label pairs.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChipSelectRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.S2),
        modifier = modifier,
    ) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = selected == value,
                onClick = { onSelect(value) },
                label = { Text(label) },
            )
        }
    }
}

/**
 * §14.2: read-only value field that opens a picker on tap (date/time flows).
 */
@Composable
fun ValueField(
    label: String,
    valueText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    supportingText: String? = null,
) {
    // NOTE: must be a Button, NOT a readOnly TextField. A readOnly OutlinedTextField
    // consumes touch events itself, so an outer Modifier.clickable never fires and
    // the picker never opens (regression: Chelleh wizard start date).
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(Spacing.S1))
        OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
            Text(
                valueText,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isError) MaterialTheme.colorScheme.error else LocalContentColor.current,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = "انتخاب",
                tint = LocalContentColor.current,
            )
        }
        if (supportingText != null) {
            Text(
                supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * §14.2: numeric + unit field with a ± stepper (small ranges).
 * Value is coerced into [range].
 */
@Composable
fun StepperField(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    step: Int = 1,
    unit: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(Spacing.S1))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.S2),
        ) {
            // Code order is RTL reading order: + first (right side).
            OutlinedButton(onClick = { onValueChange((value + step).coerceIn(range)) }) {
                Text("+")
            }
            Text(
                PersianDigits.num(value) + " " + unit,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = { onValueChange((value - step).coerceIn(range)) }) {
                Text("−")
            }
        }
    }
}
