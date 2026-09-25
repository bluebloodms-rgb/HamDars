package com.hamdars.app.ui.screens.more

import com.hamdars.app.core.format.PersianDigits

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.hamdars.app.core.time.JalaliDate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.data.db.Settings
import com.hamdars.app.data.repo.SettingsRepository
import com.hamdars.app.service.ReminderScheduler
import com.hamdars.app.service.VocabService
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsVm @Inject constructor(
    private val repo: SettingsRepository,
    private val scheduler: ReminderScheduler,
    private val vocab: VocabService,
    private val clock: com.hamdars.app.core.time.AppClock,
) : ViewModel() {
    fun today() = clock.today()

    /** True when the daily «مرور لغت» block is already on the plan. */
    private val _hasReviewBlock = MutableStateFlow(false)
    val hasReviewBlock: StateFlow<Boolean> = _hasReviewBlock

    init {
        viewModelScope.launch {
            _hasReviewBlock.value = runCatching { vocab.hasReviewBlock() }.getOrDefault(false)
        }
    }

    /**
     * Adds the 15-min daily review block (G4). Idempotent, so a double tap is
     * harmless; the button reflects the state via [hasReviewBlock].
     */
    fun addReviewBlock(done: (Boolean) -> Unit) = viewModelScope.launch {
        runCatching { vocab.ensureReviewBlock() }
            .onSuccess {
                _hasReviewBlock.value = true
                done(true)
            }
            .onFailure { done(false) }
    }
    val state = repo.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())

    /** Saves + rebuilds alarms (§7: setting changes re-schedule). */
    fun save(s: Settings, done: (Boolean) -> Unit) = viewModelScope.launch {
        runCatching {
            repo.save(s)
            scheduler.scheduleAll()
        }.onSuccess { done(true) }.onFailure { done(false) }
    }
}

/** Settings screen (§4.4 + §7) — body in part 2. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit = {}, vm: SettingsVm = hiltViewModel()) {
    val s by vm.state.collectAsState()
    val hasReviewBlock by vm.hasReviewBlock.collectAsState()
    var dirty by remember { mutableStateOf<Settings?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    SettingsBody(
        initial = dirty ?: s,
        today = vm.today(),
        msg = msg,
        reviewBlockExists = hasReviewBlock,
        onEdit = { dirty = it; msg = null },
        onAddReviewBlock = {
            vm.addReviewBlock { ok ->
                msg = if (ok) "مرور روزانه به برنامه اضافه شد" else "افزودن به برنامه ناموفق بود"
            }
        },
        onSave = { cur ->
            if (cur.dayEndMinute <= cur.dayStartMinute) {
                msg = "پایان روز باید بعد از شروع روز باشد"
            } else {
                vm.save(cur) { ok ->
                    msg = if (ok) "ذخیره شد" else "ذخیره ناموفق بود"
                    if (ok) dirty = null
                }
            }
        },
        onBack = onBack,
    )
}

@Composable
internal fun SectionTitle(t: String) {
    Text(t, style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = Spacing.S3, bottom = Spacing.S1))
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    androidx.compose.foundation.layout.Row(
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.S1),
    ) {
        Text(label, modifier = Modifier.weight(1f))
        androidx.compose.material3.Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
internal fun SemesterRow(label: String, iso: String?, persian: Boolean = true, onPick: () -> Unit, onClear: () -> Unit) {
    val txt = try {
        iso?.let {
            val d = java.time.LocalDate.parse(it)
            val j = JalaliDate.fromGregorian(d)
            val raw = "${JalaliDate.WEEKDAYS[JalaliDate.iranDayOfWeek(d)]} ${j.jd} ${j.monthName} ${j.jy}"
            if (persian) PersianDigits.toPersian(raw) else raw
        } ?: "انتخاب نشده"
    } catch (e: Exception) { "نامعتبر" }
    androidx.compose.foundation.layout.Row(
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.S1),
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Text(txt, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
        androidx.compose.foundation.layout.Spacer(Modifier.size(Spacing.S2))
        androidx.compose.material3.TextButton(onClick = onPick) { Text("انتخاب") }
        if (iso != null) {
            androidx.compose.material3.TextButton(onClick = onClear) { Text("حذف") }
        }
    }
}
