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
import com.hamdars.app.core.time.JalaliDate
import java.time.LocalDate

/** Persian labels for task types. */
fun taskTypeLabel(type: String): String = when (type) {
    "ASSIGNMENT" -> "تکلیف"
    "LAB_REPORT" -> "گزارش کار"
    "EXAM_PREP" -> "آماده‌سازی آزمون"
    "EXAM" -> "آزمون"
    "PROJECT" -> "پروژه"
    else -> "سایر"
}

/** Persian labels for priorities. */
fun priorityLabel(p: String): String = when (p) {
    "HIGH" -> "بالا"
    "MEDIUM" -> "متوسط"
    "LOW" -> "کم"
    else -> p
}

/**
 * Jalali (Shamsi) date picker: year stepper, month stepper, day chips.
 * Invalid day-of-month (e.g. 31 اسفند in a non-leap year) is caught by a
 * round-trip conversion and shown as an inline Persian error — no crash.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JalaliDatePickerDialog(
    initial: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    val j = JalaliDate.fromGregorian(initial)
    var jy by remember { mutableStateOf(j.jy) }
    var jm by remember { mutableStateOf(j.jm) }
    var jd by remember { mutableStateOf(j.jd) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("انتخاب تاریخ") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S2)) {
                    TextButton(onClick = { jy -= 1; error = null }) { Text("−") }
                    Text(
                        PersianDigits.num(jy),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { jy += 1; error = null }) { Text("+") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S2)) {
                    TextButton(onClick = { if (jm > 1) jm -= 1; error = null }) { Text("›") }
                    Text(
                        JalaliDate.MONTHS[jm - 1],
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { if (jm < 12) jm += 1; error = null }) { Text("‹") }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.S1),
                    modifier = Modifier.padding(vertical = Spacing.S1),
                ) {
                    (1..31).forEach { d ->
                        FilterChip(selected = jd == d, onClick = { jd = d; error = null },
                            label = { Text(PersianDigits.num(d)) })
                    }
                }
                Text(
                    "انتخاب: " + PersianDigits.num(jd) + " " + JalaliDate.MONTHS[jm - 1] + " " + PersianDigits.num(jy),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                // Was a round-trip: convert, convert back, and infer "this day
                // does not exist in this month" from a mismatch. That was only
                // needed because `toGregorian` used to NORMALISE 31 Shahrivar
                // into 1 Mehr — and with the corrected contract the same call
                // would have THROWN straight through this click handler and
                // crashed the app on a perfectly ordinary tap.
                //
                // Now the direct check: the converter refuses an impossible day
                // and that refusal IS the error. No inference, no round trip.
                val g = try {
                    JalaliDate.toGregorian(jy, jm, jd)
                } catch (e: IllegalArgumentException) {
                    error = "این روز در این ماه وجود نداره"
                    return@Button
                }
                error = null
                onPick(g)
            }) { Text("تایید") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )
}
