package com.hamdars.app.ui.lazhvard.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.ui.lazhvard.theme.Corner
import com.hamdars.app.ui.lazhvard.theme.MinTarget
import com.hamdars.app.ui.lazhvard.theme.Space
import java.time.LocalDate

/** Small caption above a group of fields. Sentence case, no tracking. */
@Composable
fun LzFieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Single-choice chips that wrap onto as many lines as needed. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> LzChoiceRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Space.S2),
    ) {
        options.forEach { (value, label) ->
            LzChip(label, selected = value == selected, onClick = { onSelect(value) })
        }
    }
}

/** A value that opens a picker: caption above, 48dp outlined button below. */
@Composable
fun LzPickButton(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.S1)) {
        LzFieldLabel(label)
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().heightIn(min = MinTarget),
            shape = RoundedCornerShape(Corner.Input),
        ) { Text(value) }
    }
}

/** − value + with a unit; clamps to [range] in [step] increments. */
@Composable
fun LzStepper(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    step: Int,
    unit: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.S1)) {
        LzFieldLabel(label)
        Row(verticalAlignment = Alignment.CenterVertically) {
            LzIconButton(Icons.Default.Remove, "کمتر", { onValueChange((value - step).coerceAtLeast(range.first)) })
            Text(
                "${PersianDigits.num(value)} $unit",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            LzIconButton(Icons.Default.Add, "بیشتر", { onValueChange((value + step).coerceAtMost(range.last)) })
        }
    }
}

/**
 * Jalali date picker sheet. Only days that exist in the chosen month are
 * offered, and changing month/year clamps the day, so an impossible date
 * (31 اسفند in a non-leap year) can't be built — no error path needed.
 *
 * RTL check: the month arrows use AutoMirrored icons, so "previous" points
 * right (the reading-start side) ✔.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LzDateSheet(
    initial: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
    title: String = "انتخاب تاریخ",
) {
    val j = remember(initial) { JalaliDate.fromGregorian(initial) }
    var jy by remember { mutableIntStateOf(j.jy) }
    var jm by remember { mutableIntStateOf(j.jm) }
    var jd by remember { mutableIntStateOf(j.jd) }
    val days = JalaliDate.daysInMonth(jy, jm)
    if (jd > days) jd = days

    LzSheet(
        title = title,
        onDismiss = onDismiss,
        confirmText = "تایید",
        onConfirm = { onPick(JalaliDate.toGregorian(jy, jm, jd.coerceAtMost(JalaliDate.daysInMonth(jy, jm)))) },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LzIconButton(Icons.Default.Remove, "سال قبل", { jy -= 1 })
            Text(
                PersianDigits.num(jy),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            LzIconButton(Icons.Default.Add, "سال بعد", { jy += 1 })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            LzIconButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "ماه قبل", { if (jm > 1) jm -= 1 })
            Text(
                JalaliDate.MONTHS[jm - 1],
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            LzIconButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "ماه بعد", { if (jm < 12) jm += 1 })
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.S1)) {
            (1..days).forEach { d -> LzChip(PersianDigits.num(d), selected = jd == d, onClick = { jd = d }) }
        }
    }
}

/** 24h time picker sheet: hour chips 0–23, minutes in 5-minute steps. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LzTimeSheet(
    label: String,
    initial: Int,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    var hour by remember { mutableIntStateOf(initial / 60) }
    var minute by remember { mutableIntStateOf(initial % 60 / 5 * 5) }
    LzSheet(
        title = label,
        onDismiss = onDismiss,
        confirmText = "تایید",
        onConfirm = { onPick(hour * 60 + minute) },
    ) {
        Text(
            PersianDigits.time(hour * 60 + minute),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary,
        )
        LzFieldLabel("ساعت")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.S1)) {
            (0..23).forEach { h -> LzChip(PersianDigits.num(h), selected = hour == h, onClick = { hour = h }) }
        }
        LzFieldLabel("دقیقه")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.S1)) {
            (0..55 step 5).forEach { m -> LzChip(PersianDigits.num(m), selected = minute == m, onClick = { minute = m }) }
        }
    }
}

/** Caption + button showing a time of day; opens [LzTimeSheet]. */
@Composable
fun LzTimeField(
    label: String,
    minuteOfDay: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    LzPickButton(label, PersianDigits.time(minuteOfDay), { open = true }, modifier)
    if (open) {
        LzTimeSheet(label, minuteOfDay, onDismiss = { open = false }) { onChange(it); open = false }
    }
}

/** Caption + button showing a Jalali date; opens [LzDateSheet]. */
@Composable
fun LzDateField(
    label: String,
    date: LocalDate,
    onChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    val j = JalaliDate.fromGregorian(date)
    LzPickButton(
        label,
        PersianDigits.num(j.jd) + " " + JalaliDate.MONTHS[j.jm - 1] + " " + PersianDigits.num(j.jy),
        { open = true },
        modifier,
    )
    if (open) {
        LzDateSheet(date, onDismiss = { open = false }) { onChange(it); open = false }
    }
}
