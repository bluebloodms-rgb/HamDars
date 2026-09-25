package com.hamdars.app.ui.screens.vocab

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextDirection
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.format.Motion
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.model.BiteKind
import com.hamdars.app.core.srs.Bidi
import com.hamdars.app.core.srs.Rating
import com.hamdars.app.core.srs.Sm2Scheduler
import com.hamdars.app.core.srs.SrsState
import com.hamdars.app.data.db.VocabCard
import com.hamdars.app.service.ChellehService
import com.hamdars.app.service.VocabService
import com.hamdars.app.ui.kit.ham.HamButton
import com.hamdars.app.ui.kit.ham.HamButtonVariant
import com.hamdars.app.ui.kit.ham.HamCard
import com.hamdars.app.ui.theme.Spacing
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class VocabReviewViewModel @Inject constructor(
    private val vocab: VocabService,
    private val chelleh: ChellehService,
) : ViewModel() {
    data class SessionState(
        val deckId: Long = 0,
        val deckName: String = "",
        val queue: List<VocabCard> = emptyList(),
        val index: Int = 0,
        val answers: Int = 0,
        val againCount: Int = 0,
        val leeches: List<String> = emptyList(),
        val finished: Boolean = false,
        val end: VocabService.SessionEnd? = null,
        val startedAt: Long = SystemClock.elapsedRealtime(),
    )

    private val _state = kotlinx.coroutines.flow.MutableStateFlow(SessionState())
    val state: kotlinx.coroutines.flow.StateFlow<SessionState> = _state

    private val _msg = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val msg: kotlinx.coroutines.flow.StateFlow<String?> = _msg

    private val _loading = kotlinx.coroutines.flow.MutableStateFlow(true)
    val loading: kotlinx.coroutines.flow.StateFlow<Boolean> = _loading

    fun load(deckId: Long) = viewModelScope.launch {
        _loading.value = true
        val deck = vocab.deckById(deckId)
        val queue = vocab.queueFor(deckId)
        _state.value = SessionState(
            deckId = deckId,
            deckName = deck?.name ?: "واژگان",
            queue = queue,
            finished = queue.isEmpty(),
            startedAt = SystemClock.elapsedRealtime(),
        )
        _loading.value = false
    }

    fun todayEpoch(): Long = vocab.today().toEpochDay()

    /** Grade the current card; Again moves it to the session end. */
    fun grade(rating: Rating) = viewModelScope.launch {
        val s = _state.value
        val card = s.queue.getOrNull(s.index) ?: return@launch
        when (val r = vocab.grade(card.id, rating)) {
            is VocabService.GradeOutcome.Capped -> {
                finish()
            }
            is VocabService.GradeOutcome.Graded -> {
                val rest = s.queue.toMutableList().also { it.removeAt(s.index) }
                val again = rating == Rating.AGAIN
                if (again) rest.add(r.card)
                val leeches = if (r.leech && r.card.front !in s.leeches) {
                    s.leeches + r.card.front
                } else {
                    s.leeches
                }
                val next = s.copy(
                    queue = rest,
                    answers = s.answers + 1,
                    againCount = s.againCount + if (again) 1 else 0,
                    leeches = leeches,
                )
                _state.value = next
                if (next.index >= rest.size) finish()
            }
        }
    }

    private fun finish() = viewModelScope.launch {
        val s = _state.value
        if (s.finished) return@launch
        val mins = ((SystemClock.elapsedRealtime() - s.startedAt) / 60_000L).coerceAtLeast(1L)
        val end = vocab.finishSession(s.deckId, mins, s.answers)
        _state.value = s.copy(finished = true, end = end)
    }

    fun logHabit(habitId: Long) = viewModelScope.launch {
        _msg.value = vocab.logHabitToday(habitId) ?: "ثبت شد ✔"
    }

    fun logCardsHabit(growthHabitId: Long) = viewModelScope.launch {
        _msg.value = chelleh.checkIn(growthHabitId, vocab.today(), BiteKind.SMALL) ?: "ثبت شد ✔"
    }
}

/** Interval preview text for a rating button (D4): «خوب — ۶ روز», Again → «دوباره». */
private fun previewText(card: VocabCard, rating: Rating, today: Long): String {
    val label = when (rating) {
        Rating.AGAIN -> return "دوباره"
        Rating.HARD -> "سخت"
        Rating.GOOD -> "خوب"
        Rating.EASY -> "آسان"
    }
    val next = Sm2Scheduler.grade(
        SrsState(ease = card.ease, intervalDays = card.intervalDays, reps = card.reps, lapses = card.lapses),
        rating, today,
    )
    val iv = if (next.intervalDays <= 0) "امروز" else "${PersianDigits.num(next.intervalDays)} روز"
    return "$label — $iv"
}

/** Per-string direction for a flashcard face (D4). Shared with the deck page. */
internal fun directionOf(text: String) =
    if (Bidi.isRtl(text)) TextDirection.Rtl else TextDirection.ContentOrLtr

/**
 * Review session (D4, Blossom-native): large centered flashcard with
 * rotateY flip, four rating buttons with interval previews, progress bar,
 * session-end summary with one-tap habit chips (never automatic).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VocabReviewScreen(
    deckId: Long,
    onBack: () -> Unit = {},
    viewModel: VocabReviewViewModel = hiltViewModel(),
) {
    val s by viewModel.state.collectAsState()
    val msg by viewModel.msg.collectAsState()
    val loading by viewModel.loading.collectAsState()
    var flipped by remember { mutableStateOf(false) }

    LaunchedEffect(deckId) { viewModel.load(deckId) }

    // Queue-loading skeleton (D6): replaced by content on first load.
    if (loading) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(Spacing.S4),
        ) {
            com.hamdars.app.ui.kit.ham.HamSkeleton(
                width = Spacing.S7 * 4,
                height = Spacing.S6,
            )
            Spacer(Modifier.height(Spacing.S4))
            com.hamdars.app.ui.kit.ham.HamSkeleton(
                width = Spacing.S7 * 7,
                height = Spacing.S7 * 5,
            )
        }
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.S4),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onBack) { Text("برگشت") }
            Text(s.deckName, style = MaterialTheme.typography.headlineSmall)
        }
        if (s.finished) {
            SessionEndBody(s = s, msg = msg, viewModel = viewModel)
        } else {
            val card = s.queue.getOrNull(s.index)
            if (card == null) {
                Text(
                    "کارتی برای مرور نیست",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Spacer(Modifier.height(Spacing.S2))
                Text(
                    "${PersianDigits.num(s.index + 1)} از ${PersianDigits.num(s.queue.size)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.S1))
                LinearProgressIndicator(
                    progress = { (s.index + 1).toFloat() / s.queue.size.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Spacing.S4))
                FlashCard(
                    front = card.front,
                    back = card.back,
                    example = card.example,
                    flipped = flipped,
                    onFlip = { flipped = !flipped },
                )
                // Rating buttons appear after the flip (Anki flow).
                if (flipped) {
                    Spacer(Modifier.height(Spacing.S4))
                    val today = viewModel.todayEpoch()
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.S2),
                        verticalArrangement = Arrangement.spacedBy(Spacing.S2),
                    ) {
                        val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
                        Rating.entries.forEach { rating ->
                            HamButton(
                                label = previewText(card, rating, today),
                                onClick = {
                                    haptics.performHapticFeedback(
                                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
                                    )
                                    flipped = false
                                    viewModel.grade(rating)
                                },
                                variant = if (rating == Rating.GOOD) HamButtonVariant.Filled
                                else HamButtonVariant.Tonal,
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.height(Spacing.S4))
                    HamButton(
                        label = "نمایش پاسخ",
                        onClick = { flipped = true },
                        variant = HamButtonVariant.Tonal,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** Large centered flashcard with rotateY flip (400ms emphasized token). */
@Composable
private fun FlashCard(
    front: String,
    back: String,
    example: String?,
    flipped: Boolean,
    onFlip: () -> Unit,
) {
    val context = LocalContext.current
    val scale = Motion.systemAnimatorScale(context)
    val duration = Motion.scaled(Motion.EMPHASIZED_MS, scale)
    val density = LocalDensity.current.density
    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = tween(durationMillis = duration),
        label = "flip",
    )
    HamCard(
        onClick = onFlip,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12f * density
            },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.S6)
                .graphicsLayer { if (rotation > 90f) rotationY = 180f },
        ) {
            if (rotation <= 90f) {
                Text(
                    front,
                    style = MaterialTheme.typography.displayMedium.copy(
                        textDirection = directionOf(front),
                    ),
                )
            } else {
                Text(
                    back,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        textDirection = directionOf(back),
                    ),
                )
                if (!example.isNullOrBlank()) {
                    Spacer(Modifier.height(Spacing.S2))
                    Text(
                        example,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDirection = directionOf(example),
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionEndBody(
    s: VocabReviewViewModel.SessionState,
    msg: String?,
    viewModel: VocabReviewViewModel,
) {
    val end = s.end
    Spacer(Modifier.height(Spacing.S4))
    Text("تمام شد!", style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(Spacing.S2))
    Text(
        "${PersianDigits.num(s.answers)} کارت • " +
            "${PersianDigits.num(end?.minutes ?: 1)} دقیقه • " +
            "${PersianDigits.num(s.againCount)} دوباره",
        style = MaterialTheme.typography.bodyLarge,
    )
    if (s.leeches.isNotEmpty()) {
        Spacer(Modifier.height(Spacing.S4))
        Text("نیاز به بازنویسی", style = MaterialTheme.typography.titleMedium)
        s.leeches.forEach { front ->
            Text(
                "• $front",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
    }
    end?.habitChip?.let { chip ->
        Spacer(Modifier.height(Spacing.S4))
        HamButton(
            label = if (chip.alreadyChecked) "امروز ثبت شده ✔" else "ثبت امروز در «${chip.habitName}»",
            onClick = { viewModel.logHabit(chip.habitId) },
            enabled = !chip.alreadyChecked,
            variant = HamButtonVariant.Tonal,
        )
    }
    end?.cardsChips?.forEach { chip ->
        Spacer(Modifier.height(Spacing.S2))
        HamButton(
            label = "ثبت ${PersianDigits.num(chip.reviewedCount)} کارت در «${chip.growthHabit.name}»",
            onClick = { viewModel.logCardsHabit(chip.growthHabit.id) },
            variant = HamButtonVariant.Tonal,
        )
    }
    msg?.let {
        Spacer(Modifier.height(Spacing.S2))
        Text(it, style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(Spacing.S7))
}
