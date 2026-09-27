package com.hamdars.app.ui.screens.pomodoro

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamdars.app.ui.kit.ham.HamButton
import com.hamdars.app.ui.kit.ham.HamButtonVariant
import com.hamdars.app.ui.kit.ham.HamProgressRing
import com.hamdars.app.ui.theme.Spacing
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.data.repo.SettingsRepository
import com.hamdars.app.service.PomodoroState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class PomodoroViewModel @Inject constructor(
    taskDao: TaskDao,
    settingsRepo: SettingsRepository,
) : ViewModel() {
    private val taskIdFlow = kotlinx.coroutines.flow.MutableStateFlow<Long?>(null)

    fun bindTask(id: Long?) {
        taskIdFlow.value = id?.takeIf { it > 0 }
    }

    data class PomodoroUi(
        val snap: PomodoroState.Snapshot,
        val task: Task?,
        val persian: Boolean,
    )

    val state = combine(
        PomodoroState.observe(),
        taskDao.observeAll(),
        settingsRepo.observe(),
        taskIdFlow,
    ) { snap, tasks, settings, taskId ->
        PomodoroUi(snap, tasks.firstOrNull { it.id == taskId }, settings.persianDigits)
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000),
        PomodoroUi(PomodoroState.value, null, true),
    )
}

@Composable
fun PomodoroScreen(taskId: Long? = null, onBack: () -> Unit = {}) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val viewModel: PomodoroViewModel = androidx.hilt.navigation.compose.hiltViewModel()
    LaunchedEffect(taskId) { viewModel.bindTask(taskId) }
    val ui by viewModel.state.collectAsState()
    val snap = ui.snap
    // Re-render every second while running so the ring counts down.
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(snap.running, snap.phase) {
        while (snap.running) {
            kotlinx.coroutines.delay(1000)
            tick++
        }
    }
    @Suppress("UNUSED_EXPRESSION")
    tick

    val phase = snap.phase
    val remainingMs = if (snap.running) {
        (snap.endAtMillis - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
    } else {
        snap.remainingMs
    }
    val total = snap.totalMs.coerceAtLeast(1L)
    // An idle cycle has no total and no remaining, so the ratio below is 0/1 =
    // 0 and progress comes out as 1f — a FULL ring, reading as "finished",
    // directly above the words "آماده‌ای؟" ("ready?"). The clamp keeps it out of
    // NaN territory but not out of being backwards. An unstarted timer has
    // elapsed nothing, so it draws empty and shows the track only.
    val progress = if (phase == null) {
        0f
    } else {
        1f - (remainingMs.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }
    val mmss = com.hamdars.app.core.pomodoro.PomodoroEngine.format(remainingMs / 1000)
    val timeText = if (ui.persian) com.hamdars.app.core.format.PersianDigits.toPersian(mmss) else mmss
    val phaseText = when (phase) {
        com.hamdars.app.core.pomodoro.PomodoroEngine.Phase.WORK -> "تمرکز"
        com.hamdars.app.core.pomodoro.PomodoroEngine.Phase.SHORT_BREAK -> "استراحت کوتاه"
        com.hamdars.app.core.pomodoro.PomodoroEngine.Phase.LONG_BREAK -> "استراحت طولانی"
        null -> "آماده‌ای؟"
    }
    val cycleText = if (ui.persian) {
        com.hamdars.app.core.format.PersianDigits.toPersian("دوره ${snap.completedWork} از ۴")
    } else {
        "Cycle ${snap.completedWork} of 4"
    }

    com.hamdars.app.ui.screens.today.HamPage {
        com.hamdars.app.ui.screens.today.RouteTopBar(title = "پومودورو", onBack = onBack)
        Spacer(Modifier.size(Spacing.S3))
        val task = ui.task
        if (task != null) {
            Text("تسک: ${task.title}", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.size(Spacing.S1))
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.S5),
        ) {
            // Large ring (D4) with the big countdown overlaid.
            Box(contentAlignment = Alignment.Center) {
                HamProgressRing(
                    progress = progress,
                    size = com.hamdars.app.ui.theme.HamMotion.RingHeroSize,
                    strokeWidth = com.hamdars.app.ui.theme.HamMotion.RingHeroStroke,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(timeText, style = MaterialTheme.typography.displayMedium)
                    Text(phaseText, style = MaterialTheme.typography.titleMedium)
                    Text(cycleText, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (phase == null) {
            HamButton(
                label = "شروع تمرکز",
                onClick = { com.hamdars.app.service.PomodoroService.start(context, taskId?.takeIf { it > 0 }) },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Spacing.S2),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (snap.running) {
                    HamButton(
                        label = "توقف",
                        onClick = { com.hamdars.app.service.PomodoroService.pause(context) },
                        variant = HamButtonVariant.Tonal,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    HamButton(
                        label = "ادامه",
                        onClick = { com.hamdars.app.service.PomodoroService.resume(context) },
                        modifier = Modifier.weight(1f),
                    )
                }
                HamButton(
                    label = "رد شدن",
                    onClick = { com.hamdars.app.service.PomodoroService.skip(context) },
                    variant = HamButtonVariant.Tonal,
                    modifier = Modifier.weight(1f),
                )
                HamButton(
                    label = "بازنشانی",
                    onClick = { com.hamdars.app.service.PomodoroService.reset(context) },
                    variant = HamButtonVariant.Tonal,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.size(Spacing.S3))
            Text(
                "با بستن برنامه، تایمر در پس‌زمینه ادامه می‌دهد.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
