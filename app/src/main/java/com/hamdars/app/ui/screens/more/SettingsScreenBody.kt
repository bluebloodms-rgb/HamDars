package com.hamdars.app.ui.screens.more

import com.hamdars.app.core.format.toLatinDigits
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import android.os.Build
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.ui.theme.Spacing
import com.hamdars.app.data.db.Settings
import java.time.LocalDate

/**
 * Editable settings body (§4.4 + §7): day window, pomodoro durations,
 * reminder lead/offsets, Persian-digits toggle, semester dates.
 * All edits are staged locally and saved with ذخیره.
 */
@Composable
fun SettingsBody(
    initial: Settings,
    today: LocalDate,
    msg: String?,
    reviewBlockExists: Boolean,
    onEdit: (Settings) -> Unit,
    onSave: (Settings) -> Unit,
    onAddReviewBlock: () -> Unit,
    onBack: () -> Unit,
) {
    var cur by remember(initial) { mutableStateOf(initial) }
    var pickDateFor by remember { mutableStateOf<PickTarget?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.S4),
    ) {
        BackRow(onBack)
        Text("تنظیمات", style = MaterialTheme.typography.headlineSmall)
        if (!msg.isNullOrBlank()) {
            Spacer(Modifier.size(Spacing.S2))
            Text(msg, color = MaterialTheme.colorScheme.primary)
        }
        SectionTitle("ساعت روز")
        TimeRow("شروع روز", cur.dayStartMinute) {
            cur = cur.copy(dayStartMinute = it); onEdit(cur)
        }
        TimeRow("پایان روز", cur.dayEndMinute) {
            cur = cur.copy(dayEndMinute = it); onEdit(cur)
        }
        SectionTitle("پومودورو (دقیقه)")
        NumberRow("تمرکز", cur.pomodoroWork) { cur = cur.copy(pomodoroWork = it); onEdit(cur) }
        NumberRow("استراحت کوتاه", cur.shortBreak) { cur = cur.copy(shortBreak = it); onEdit(cur) }
        NumberRow("استراحت بلند", cur.longBreak) { cur = cur.copy(longBreak = it); onEdit(cur) }
        SectionTitle("اعلان‌ها")
        NumberRow("یادآوری کلاس (دقیقه قبل)", cur.classReminderLeadMinutes) {
            cur = cur.copy(classReminderLeadMinutes = it); onEdit(cur)
        }
        var offsets by remember(initial) {
            mutableStateOf(initial.deadlineReminderOffsetsHours)
        }
        com.hamdars.app.ui.kit.ham.HamInput(
            value = offsets,
            onValueChange = {
                offsets = it
                cur = cur.copy(deadlineReminderOffsetsHours = it); onEdit(cur)
            },
            label = "یادآوری ددلاین (ساعت‌ها، با کاما)",
        )
        SwitchRow("یادآوری کلاس‌ها", cur.classRemindersEnabled) {
            cur = cur.copy(classRemindersEnabled = it); onEdit(cur)
        }
        SwitchRow("خلاصه روزانه ساعت ۸", cur.dailySummaryEnabled) {
            cur = cur.copy(dailySummaryEnabled = it); onEdit(cur)
        }
        BatteryRow()
        SectionTitle("نمایش")
        SwitchRow("ارقام فارسی", cur.persianDigits) {
            cur = cur.copy(persianDigits = it); onEdit(cur)
        }
        SectionTitle("عادت‌های چله‌ای (§17.4g)")
        SwitchRow("جبران دیروز تا ۱۲ ظهر", cur.chellehGraceEnabled) {
            cur = cur.copy(chellehGraceEnabled = it); onEdit(cur)
        }
        TimeRow("یادآوری عصر (لقمه نزده)", cur.chellehNudgeTime) {
            cur = cur.copy(chellehNudgeTime = it); onEdit(cur)
        }
        SectionTitle("واژگان")
        TimeRow("یادآوری شبانه مرور", cur.vocabReminderTime) {
            cur = cur.copy(vocabReminderTime = it); onEdit(cur)
        }
        Text(
            "اگر کارتی سر موعد باشد و امروز مروری نکرده باشی، این ساعت یادآوری می‌گیری.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.size(Spacing.S2))
        com.hamdars.app.ui.kit.ham.HamButton(
            label = if (reviewBlockExists) {
                "مرور روزانه در برنامه هست"
            } else {
                "افزودن مرور روزانه به برنامه"
            },
            onClick = onAddReviewBlock,
            enabled = !reviewBlockExists,
            variant = com.hamdars.app.ui.kit.ham.HamButtonVariant.Tonal,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "بلوک ۱۵ دقیقه‌ای «مرور لغت» هر روز، هم‌ساعت یادآوری. بعداً می‌توانی در «برنامه هفتگی» ویرایشش کنی.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SectionTitle("ترم تحصیلی")
        SemesterRow("شروع ترم", cur.semesterStartDate, persian = cur.persianDigits, onPick = {
            pickDateFor = PickTarget.START
        }, onClear = {
            cur = cur.copy(semesterStartDate = null); onEdit(cur)
        })
        SemesterRow("پایان ترم", cur.semesterEndDate, persian = cur.persianDigits, onPick = {
            pickDateFor = PickTarget.END
        }, onClear = {
            cur = cur.copy(semesterEndDate = null); onEdit(cur)
        })
        if (pickDateFor != null) {
            val base = try {
                val iso = if (pickDateFor == PickTarget.START) {
                    cur.semesterStartDate
                } else {
                    cur.semesterEndDate
                }
                iso?.let { LocalDate.parse(it) } ?: today
            } catch (e: Exception) { today }
            com.hamdars.app.ui.screens.JalaliDatePickerDialog(
                initial = base,
                onDismiss = { pickDateFor = null },
                onPick = { picked ->
                    if (pickDateFor == PickTarget.START) {
                        cur = cur.copy(semesterStartDate = picked.toString())
                    } else {
                        cur = cur.copy(semesterEndDate = picked.toString())
                    }
                    onEdit(cur); pickDateFor = null
                },
            )
        }
        Spacer(Modifier.size(Spacing.S4))
        Button(onClick = { onSave(cur) }, modifier = Modifier.fillMaxWidth()) {
            Text("ذخیره")
        }
        Spacer(Modifier.size(Spacing.S4))
    }
}

@Composable
private fun NumberRow(label: String, value: Int, onChange: (Int) -> Unit) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.S1),
    ) {
        Text(label, modifier = Modifier.weight(1f))
        TextField(
            value = text,
            onValueChange = { t ->
                text = t.filter { it.isDigit() }.take(3)
                text.toLatinDigits().toIntOrNull()?.let { onChange(it) }
            },
            modifier = Modifier.size(width = 96.dp, height = 56.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(
                com.hamdars.app.ui.theme.Radius.Input,
            ),
        )
    }
}

@Composable
private fun BackRow(onBack: () -> Unit) {
    TextButton(onClick = onBack) { Text("‹ بازگشت") }
    Spacer(Modifier.size(Spacing.S1))
}

/**
 * Battery-optimization guard (BUG_REPORT B4, item 5): Samsung aggressively
 * kills exact alarms and the pomodoro service unless the app is whitelisted.
 * The row shows the live state and opens the system whitelist screen on tap;
 * the mapping itself lives in [BatteryOptimization] so it is unit-testable.
 */
@Composable
private fun BatteryRow() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val pkg = ctx.packageName
    var exempt by remember {
        mutableStateOf(
            runCatching {
                ctx.getSystemService(android.os.PowerManager::class.java)
                    ?.isIgnoringBatteryOptimizations(pkg)
            }.getOrNull(),
        )
    }
    val isSamsung = remember { BatteryOptimization.isSamsung(runCatching { Build.MANUFACTURER }.getOrNull()) }
    val status = BatteryOptimization.status(exempt = exempt, isSamsung = isSamsung)
    // Re-read when the screen comes back from the system settings screen.
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                exempt = runCatching {
                    ctx.getSystemService(android.os.PowerManager::class.java)
                        ?.isIgnoringBatteryOptimizations(pkg)
                }.getOrNull()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.S1)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(status.title, modifier = Modifier.weight(1f))
            TextButton(
                onClick = { openBatterySettings(ctx, pkg, isSamsung) },
            ) { Text(status.actionLabel) }
        }
        if (status.showGuidance) {
            Text(
                BatteryOptimization.guidance(isSamsung),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Open the battery-optimization screen, trying [targets] in order until one
 * actually resolves. The Samsung-first ordering exists because the AOSP
 * per-app dialog is a silent no-op on One UI (see [BatteryOptimization]).
 */
private fun openBatterySettings(
    ctx: android.content.Context,
    pkg: String,
    isSamsung: Boolean,
) {
    for (target in BatteryOptimization.deepLinkTargets(isSamsung)) {
        val intent = when (target) {
            BatteryOptimization.DeepLinkTarget.APP_REQUEST -> android.content.Intent(
                android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                android.net.Uri.parse("package:$pkg"),
            )
            BatteryOptimization.DeepLinkTarget.APP_LIST -> android.content.Intent(
                android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
            )
        }
        val launched = runCatching {
            if (intent.resolveActivity(ctx.packageManager) == null) return@runCatching false
            ctx.startActivity(intent)
            true
        }.getOrDefault(false)
        if (launched) return
    }
}

@Composable
private fun TimeRow(label: String, minuteOfDay: Int, onChange: (Int) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.S1),
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Text(PersianDigits.time(minuteOfDay))
        Spacer(Modifier.size(Spacing.S2))
        TextButton(onClick = { showPicker = true }) { Text("تغییر") }
    }
    if (showPicker) {
        com.hamdars.app.ui.screens.SimpleTimePickerDialog(
            label = label,
            initial = minuteOfDay,
            onDismiss = { showPicker = false },
            onPick = { onChange(it); showPicker = false },
        )
    }
}

private enum class PickTarget { START, END }
