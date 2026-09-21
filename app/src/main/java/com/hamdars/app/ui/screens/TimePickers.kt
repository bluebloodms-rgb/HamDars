package com.hamdars.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.unit.dp
import com.hamdars.app.core.format.PersianDigits

/**
 * Shared 24h time picker (hour chips 6..22 wrapped in FlowRow so every hour
 * stays reachable, minute chips in 15-minute steps). Persian digits.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SimpleTimePickerDialog(
    label: String,
    initial: Int,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    var hour by remember { mutableStateOf(initial / 60) }
    var minute by remember { mutableStateOf(initial % 60 / 15 * 15) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(label) },
        text = {
            Column {
                Text("ساعت", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.S1),
                    modifier = Modifier.padding(vertical = Spacing.S1),
                ) {
                    (0..23).forEach { h ->
                        FilterChip(selected = hour == h, onClick = { hour = h },
                            label = { Text(PersianDigits.num(h)) })
                    }
                }
                Text("دقیقه", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.S1),
                    modifier = Modifier.padding(vertical = Spacing.S1),
                ) {
                    listOf(0, 15, 30, 45).forEach { m ->
                        FilterChip(selected = minute == m, onClick = { minute = m },
                            label = { Text(PersianDigits.num(m)) })
                    }
                }
                Text(
                    "انتخاب: " + PersianDigits.time(hour * 60 + minute),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
        confirmButton = { Button(onClick = { onPick(hour * 60 + minute) }) { Text("تایید") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )
}

/** Labeled button showing a 24h time; opens [SimpleTimePickerDialog]. */
@Composable
fun TimeField(label: String, minuteOfDay: Int, onChange: (Int) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(0.48f)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(Spacing.S1))
        OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
            Text(PersianDigits.time(minuteOfDay))
        }
    }
    if (showPicker) {
        SimpleTimePickerDialog(label, minuteOfDay, onDismiss = { showPicker = false }) {
            onChange(it); showPicker = false
        }
    }
}
