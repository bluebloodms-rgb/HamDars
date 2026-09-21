package com.hamdars.app.ui.screens.chelleh

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.chelleh.ChellehEngine
import com.hamdars.app.core.chelleh.ChellehFormat
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.model.BiteKind
import com.hamdars.app.core.model.ChellehMetric
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.service.ChellehService
import com.hamdars.app.ui.kit.ChipSelectRow
import com.hamdars.app.ui.kit.InlineError
import com.hamdars.app.ui.kit.SectionLabel
import com.hamdars.app.ui.kit.StepperField
import com.hamdars.app.ui.kit.ValueField
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Wizard holder: staged inputs survive step navigation; validated on review (R9). */
@HiltViewModel
class ChellehWizardViewModel @Inject constructor(
    private val service: ChellehService,
    val clock: AppClock,
) : ViewModel() {
    private val _savedId = MutableStateFlow<Long?>(null)
    val savedId: StateFlow<Long?> = _savedId.asStateFlow()

    suspend fun save(
        name: String,
        emoji: String,
        metric: ChellehMetric,
        unit: String?,
        finalValue: Double,
        smallValue: Double,
        specialValue: Double,
        emergencyValue: Double,
        startDate: LocalDate,
    ): Long {
        val id = service.createHabit(
            name = name, emoji = emoji, metric = metric,
            unit = unit?.takeIf { it.isNotBlank() },
            finalValue = finalValue, smallValue = smallValue,
            specialValue = specialValue, emergencyValue = emergencyValue,
            startDate = startDate,
        )
        _savedId.value = id
        return id
    }
}

/** Total wizard steps (§17.4a: 6 steps). */
const val WIZARD_STEPS = 6

/**
 * 6-step creation wizard (§17.4a): name+emoji → metric → final bite →
 * chelleh-1 bites → start date → review with plain-Persian rules summary.
 */
@Composable
fun ChellehWizardScreen(
    onBack: () -> Unit,
    viewModel: ChellehWizardViewModel = hiltViewModel(),
) {
    val today = viewModel.clock.today()
    var step by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("") }
    var metric by remember { mutableStateOf(ChellehMetric.TIME) }
    var unit by remember { mutableStateOf("") }
    var finalText by remember { mutableStateOf("") }
    var smallText by remember { mutableStateOf("") }
    var specialText by remember { mutableStateOf("") }
    var emergencyText by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf(today) }
    var showDatePicker by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    fun parsePos(text: String): Double? =
        PersianDigits.toLatin(text.trim()).toDoubleOrNull()?.takeIf { it > 0 }
    val finalValue = parsePos(finalText)
    val smallValue = parsePos(smallText)
    val specialValue = parsePos(specialText) ?: smallValue?.let { ChellehEngine.roundHalf(it / 2) }
    val emergencyValue = parsePos(emergencyText)

    Column(Modifier.fillMaxSize().padding(Spacing.S4)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت")
            }
            Text("عادت چله‌ای جدید", style = MaterialTheme.typography.headlineSmall)
        }
        Text("قدم ${PersianDigits.num(step + 1)} از ${PersianDigits.num(WIZARD_STEPS)}", style = MaterialTheme.typography.bodySmall)
        LinearProgressIndicator(
            progress = { (step + 1) / WIZARD_STEPS.toFloat() },
            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.S2),
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            WizardStepBody(
                step = step, name = name, onName = { name = it; error = "" },
                emoji = emoji, onEmoji = { emoji = it },
                metric = metric, onMetric = { metric = it; error = "" },
                unit = unit, onUnit = { unit = it },
                finalText = finalText, onFinal = { finalText = PersianDigits.toLatin(it); error = "" },
                smallText = smallText, onSmall = { smallText = PersianDigits.toLatin(it); error = "" },
                specialText = specialText, onSpecial = { specialText = PersianDigits.toLatin(it); error = "" },
                emergencyText = emergencyText,
                onEmergency = { emergencyText = PersianDigits.toLatin(it); error = "" },
                smallParsed = smallValue, startDate = startDate,
                onPickDate = { showDatePicker = true },
                finalValue = finalValue, smallValue = smallValue,
                specialValue = specialValue, emergencyValue = emergencyValue,
            )
            if (error.isNotBlank()) InlineError(error)
            Spacer(Modifier.height(Spacing.S4))
        }
        WizardNavRow(
            step = step, saved = saved,
            onPrev = { step--; error = "" },
            onNext = {
                error = validateStep(
                    step, name, metric, unit, finalValue, smallValue,
                    specialValue, emergencyValue, startDate, today,
                )
                if (error.isBlank()) step++
            },
            onSave = {
                val err = ChellehEngine.validateWizard(
                    finalValue!!, smallValue!!, specialValue!!, emergencyValue!!, startDate, today,
                ) ?: if (metric == ChellehMetric.QUANTITY && unit.isBlank()) {
                    "برای معیار تعداد، واحد را وارد کن"
                } else {
                    null
                }
                if (err != null) {
                    error = err
                } else {
                    scope.launch {
                        runCatching {
                            viewModel.save(
                                name.trim(), emoji.trim(), metric,
                                if (metric == ChellehMetric.QUANTITY) unit.trim() else null,
                                finalValue!!, smallValue!!, specialValue!!, emergencyValue!!,
                                startDate,
                            )
                        }.onSuccess { saved = true }.onFailure { error = "ذخیره ناموفق بود" }
                    }
                }
            },
        )
        if (saved) {
            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("بازگشت به عادت‌ها")
            }
        }
    }
    if (showDatePicker) {
        com.hamdars.app.ui.screens.JalaliDatePickerDialog(
            initial = startDate, onDismiss = { showDatePicker = false },
            onPick = { startDate = it; error = ""; showDatePicker = false },
        )
    }
}

/** Prev/next (or save on the last step); primary action LAST for RTL (§14.5). */
@Composable
private fun WizardNavRow(
    step: Int, saved: Boolean,
    onPrev: () -> Unit, onNext: () -> Unit, onSave: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S2), modifier = Modifier.fillMaxWidth()) {
        if (step > 0) {
            OutlinedButton(onClick = onPrev, modifier = Modifier.weight(1f)) { Text("قبلی") }
        }
        if (step < WIZARD_STEPS - 1) {
            Button(onClick = onNext, modifier = Modifier.weight(2f)) { Text("بعدی") }
        } else {
            Button(onClick = onSave, enabled = !saved, modifier = Modifier.weight(2f)) {
                Text(if (saved) "ساخته شد" else "ساخت عادت")
            }
        }
    }
}

/** Per-step validation (Persian, inline; engine R9 re-checked at save). */
private fun validateStep(
    step: Int, name: String, metric: ChellehMetric, unit: String,
    finalValue: Double?, smallValue: Double?, specialValue: Double?, emergencyValue: Double?,
    startDate: LocalDate, today: LocalDate,
): String = when (step) {
    0 -> if (name.isBlank()) "نام نمی‌تونه خالی باشه" else ""
    1 -> if (metric == ChellehMetric.QUANTITY && unit.isBlank()) "واحد را وارد کن" else ""
    2 -> if (finalValue == null) "لقمه نهایی باید عددی بزرگ‌تر از صفر باشه" else ""
    3 -> when {
        smallValue == null -> "لقمه کوچک باید عددی بزرگ‌تر از صفر باشه"
        specialValue == null -> "لقمه ویژه باید عددی بزرگ‌تر از صفر باشه"
        emergencyValue == null -> "لقمه اضطراری باید عددی بزرگ‌تر از صفر باشه"
        smallValue >= (finalValue ?: Double.MAX_VALUE) -> "لقمه کوچک باید از لقمه نهایی کمتر باشه"
        specialValue >= smallValue -> "لقمه ویژه باید از لقمه کوچک کمتر باشه"
        emergencyValue >= specialValue -> "لقمه اضطراری باید از لقمه ویژه کمتر باشه"
        else -> ""
    }
    4 -> if (startDate.isAfter(today)) "تاریخ شروع نمی‌تونه در آینده باشه" else ""
    else -> ""
}

/** Step bodies (one screen per step, progress indicator on top). */
@Composable
private fun WizardStepBody(
    step: Int, name: String, onName: (String) -> Unit,
    emoji: String, onEmoji: (String) -> Unit,
    metric: ChellehMetric, onMetric: (ChellehMetric) -> Unit,
    unit: String, onUnit: (String) -> Unit,
    finalText: String, onFinal: (String) -> Unit,
    smallText: String, onSmall: (String) -> Unit,
    specialText: String, onSpecial: (String) -> Unit,
    emergencyText: String, onEmergency: (String) -> Unit,
    smallParsed: Double?, startDate: LocalDate, onPickDate: () -> Unit,
    finalValue: Double?, smallValue: Double?,
    specialValue: Double?, emergencyValue: Double?,
) {
    val unitLabel = unit.ifBlank { "دقیقه" }
    when (step) {
        0 -> NameBody(name, onName, emoji, onEmoji)
        1 -> MetricBody(metric, onMetric, unit, onUnit)
        2 -> FinalBody(metric, unitLabel, finalText, onFinal)
        3 -> BitesBody(
            unitLabel, smallText, onSmall, specialText, onSpecial,
            emergencyText, onEmergency, smallParsed,
        )
        4 -> StartBody(startDate, onPickDate)
        else -> ReviewBody(
            name, emoji, metric, unitLabel, finalValue, smallValue,
            specialValue, emergencyValue,
        )
    }
}

@Composable
private fun NameBody(name: String, onName: (String) -> Unit, emoji: String, onEmoji: (String) -> Unit) {
    SectionLabel("نام و ایموجی عادت")
    com.hamdars.app.ui.screens.LabeledField("نام *", name, onName)
    Spacer(Modifier.height(Spacing.S2))
    com.hamdars.app.ui.screens.LabeledField("ایموجی (اختیاری)", emoji, onEmoji)
    Spacer(Modifier.height(Spacing.S2))
    Text("یک عادت رشد که ۴۰ روز پشت سر هم انجامش می‌دی.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun MetricBody(metric: ChellehMetric, onMetric: (ChellehMetric) -> Unit, unit: String, onUnit: (String) -> Unit) {
    SectionLabel("نوع معیار")
    ChipSelectRow(
        options = listOf(ChellehMetric.TIME to "زمانی (دقیقه)", ChellehMetric.QUANTITY to "تعدادی"),
        selected = metric, onSelect = onMetric,
    )
    if (metric == ChellehMetric.QUANTITY) {
        Spacer(Modifier.height(Spacing.S2))
        com.hamdars.app.ui.screens.LabeledField("واحد (مثلاً صفحه) *", unit, onUnit)
    }
}

@Composable
private fun FinalBody(metric: ChellehMetric, unitLabel: String, finalText: String, onFinal: (String) -> Unit) {
    SectionLabel("لقمه نهایی — هدف پایان راه")
    val label = if (metric == ChellehMetric.TIME) "لقمه نهایی (دقیقه در روز) *" else "لقمه نهایی ($unitLabel در روز) *"
    com.hamdars.app.ui.screens.LabeledField(label, finalText, onFinal)
    Spacer(Modifier.height(Spacing.S2))
    Text("وقتی لقمه کوچکت به این عدد برسه، عادت فارغ‌التحصیل می‌شه.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun BitesBody(
    unitLabel: String, smallText: String, onSmall: (String) -> Unit,
    specialText: String, onSpecial: (String) -> Unit,
    emergencyText: String, onEmergency: (String) -> Unit, smallParsed: Double?,
) {
    SectionLabel("لقمه‌های چله اول")
    com.hamdars.app.ui.screens.LabeledField("لقمه کوچک (روزانه) * — $unitLabel", smallText, onSmall)
    Text("سختی اصلی هر روز.", style = MaterialTheme.typography.bodySmall)
    Spacer(Modifier.height(Spacing.S2))
    com.hamdars.app.ui.screens.LabeledField("لقمه ویژه (جایگزین آسان‌تر) * — $unitLabel", specialText, onSpecial)
    Text(
        "پیشنهاد: نصف لقمه کوچک" +
            (smallParsed?.let { " یعنی ${ChellehFormat.number(ChellehEngine.roundHalf(it / 2))} $unitLabel" } ?: "") +
            "؛ حداکثر ۷ بار در هر چله.",
        style = MaterialTheme.typography.bodySmall,
    )
    Spacer(Modifier.height(Spacing.S2))
    com.hamdars.app.ui.screens.LabeledField("لقمه اضطراری (خیلی کوچک) * — $unitLabel", emergencyText, onEmergency)
    Text("فقط برای روزای خیلی سخت؛ فقط ۱ بار در هر چله.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun StartBody(startDate: LocalDate, onPickDate: () -> Unit) {
    SectionLabel("تاریخ شروع")
    val txt = try {
        val j = JalaliDate.fromGregorian(startDate)
        "${JalaliDate.WEEKDAYS[JalaliDate.iranDayOfWeek(startDate)]} ${PersianDigits.num(j.jd)} ${j.monthName} ${PersianDigits.num(j.jy)}"
    } catch (e: Exception) {
        "نامعتبر"
    }
    ValueField(label = "تاریخ شروع *", valueText = txt, onClick = onPickDate)
    Spacer(Modifier.height(Spacing.S2))
    Text(
        "تاریخ گذشته هم می‌تونه باشه، ولی روزهای گذشته بدون ثبت، شکست حساب می‌شن.",
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun ReviewBody(
    name: String, emoji: String, metric: ChellehMetric, unitLabel: String,
    finalValue: Double?, smallValue: Double?, specialValue: Double?, emergencyValue: Double?,
) {
    SectionLabel("بازبینی")
    Text(
        "${emoji.ifBlank { "🌱" }} $name — روزانه ${ChellehFormat.number(smallValue ?: 0.0)} $unitLabel",
        style = MaterialTheme.typography.titleMedium,
    )
    Spacer(Modifier.height(Spacing.S1))
    Text(
        "نهایی: ${ChellehFormat.number(finalValue ?: 0.0)}" +
            " • ویژه: ${ChellehFormat.number(specialValue ?: 0.0)}" +
            " • اضطراری: ${ChellehFormat.number(emergencyValue ?: 0.0)}",
        style = MaterialTheme.typography.bodyMedium,
    )
    Spacer(Modifier.height(Spacing.S2))
    Text("قوانین چله:", style = MaterialTheme.typography.titleSmall)
    Text(
        "• هر روز فقط یکی از سه لقمه را ثبت کن.\n" +
            "• لقمه ویژه حداکثر ۷ بار و اضطراری فقط ۱ بار در هر چله.\n" +
            "• هر روزِ از دست رفته = شروع دوباره از چله ۱ (تاریخچه می‌مونه).\n" +
            "• امروز تا ساعت ۱۲ ظهر می‌تونی دیروز را جبران کنی.\n" +
            "• بعد از ۴۰ روز موفق، چله بعدی با لقمه بزرگ‌تر شروع می‌شه.",
        style = MaterialTheme.typography.bodySmall,
    )
}
