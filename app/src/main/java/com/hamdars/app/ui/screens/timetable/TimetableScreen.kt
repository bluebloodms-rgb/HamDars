package com.hamdars.app.ui.screens.timetable

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.Session
import com.hamdars.app.data.db.SessionDao
import com.hamdars.app.data.repo.SettingsRepository
import com.hamdars.app.ui.screens.ConfirmDialog
import com.hamdars.app.ui.screens.CoursePalette
import com.hamdars.app.ui.theme.Radius
import com.hamdars.app.ui.theme.Spacing
import com.hamdars.app.ui.theme.StrokeWidth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val HOUR_DP = 56

@HiltViewModel
class TimetableViewModel @Inject constructor(
    private val sessionDao: SessionDao,
    courseDao: CourseDao,
    settingsRepo: SettingsRepository,
    private val clock: AppClock,
) : ViewModel() {

    data class UiState(
        val sessions: List<Session> = emptyList(),
        val courses: Map<Long, Course> = emptyMap(),
        val persian: Boolean = true,
        /** Minutes since midnight (for the now-line); Iranian day of week. */
        val nowMinute: Int = 0,
        val todayDow: Int = 0,
    )

    val state = combine(sessionDao.observeAll(), courseDao.observeAll(), settingsRepo.observe()) { s, c, st ->
        val now = clock.now()
        UiState(s, c.associateBy { it.id }, st.persianDigits, now.hour * 60 + now.minute, JalaliDate.iranDayOfWeek(now.toLocalDate()))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    fun deleteSession(id: Long) = viewModelScope.launch { sessionDao.delete(id) }
}

/**
 * Weekly grid (§4.2): columns = Saturday..Thursday (+ Friday only when it has
 * sessions), rows = time, scrollable. Sessions colored by course; labs show a
 * science icon. Tap = edit (course detail), long-press = delete with confirm.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TimetableScreen(
    onOpenCourse: (Long) -> Unit,
    viewModel: TimetableViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    var deleteTarget by remember { mutableStateOf<Session?>(null) }

    val sessions = state.sessions
    val courses = state.courses
    val persian = state.persian

    Column(Modifier.padding(Spacing.S4)) {
        Text("برنامه هفتگی", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(Spacing.S2))

        if (sessions.isEmpty()) {
            com.hamdars.app.ui.kit.ham.HamEmptyState(
                art = com.hamdars.app.ui.kit.ham.HamEmptyArt.Courses,
                message = "هنوز درسی اضافه نکردی",
                actionHint = "اولین درست رو از بخش «بیشتر» اضافه کن تا اینجا ببینیش",
            )
        } else {
        // Overlap detection (D4): non-blocking banner on the tertiary role
        // + overlapped blocks get a thick tertiary outline below.
        val overlaps = detectOverlaps(sessions)
        val overlappedIds = overlaps.flatMap { listOf(it.first.id, it.second.id) }.toSet()
        if (overlaps.isNotEmpty()) {
            Text(
                "توجه: تداخل زمانی بین " + PersianDigits.num(overlaps.size, persian) + " جفت کلاس وجود داره",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(Radius.Card))
                    .padding(Spacing.S2),
            )
            Spacer(Modifier.height(Spacing.S2))
        }
        // Visible time range: default 6..22, expands if sessions fall outside.
        val firstHour = minOf(6, sessions.minOf { it.startMinute } / 60)
        val lastHour = maxOf(22, (sessions.maxOf { it.endMinute } + 59) / 60)
        val hours = firstHour until lastHour
        val gridHeightDp = hours.toList().size * HOUR_DP

        val days = buildList {
            for (d in 0..6) {
                if (d == 6 && sessions.none { it.dayOfWeek == 6 }) continue // Friday hidden
                add(d)
            }
        }

        // Grid scroll: ONE shared vertical state for the time gutter + the
        // day columns, inside a viewport that fills the remaining screen
        // height. Previously the gutter sat outside the days' verticalScroll
        // (so it never moved) and the viewport equalled the content height
        // (so the grid was clipped, not scrollable).
        val vScroll = rememberScrollState()
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .weight(1f, fill = false),
        ) {
            Row(Modifier.verticalScroll(vScroll)) {
                // Time gutter (rightmost in RTL flows first visually)
                Column {
                    Spacer(Modifier.height(Spacing.S6))
                    hours.forEach { h ->
                        Box(Modifier.height(HOUR_DP.dp).width(Spacing.S7)) {
                            Text(
                                PersianDigits.time(h * 60, persian),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.TopStart),
                            )
                        }
                    }
                }

                days.forEach { day ->
                    Column(Modifier.width(120.dp)) {
                        // Colored day header (D4): today pill highlighted.
                        val isToday = day == state.todayDow
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(Spacing.S6)
                                .background(
                                    if (isToday) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent,
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                JalaliDate.WEEKDAYS[day],
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                color = if (isToday) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        Box(Modifier.fillMaxWidth().height(gridHeightDp.dp)) {
                            hours.forEach { h ->
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(StrokeWidth.Hairline)
                                        .align(Alignment.TopStart)
                                        .offset(y = ((h - firstHour) * HOUR_DP).dp)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                )
                            }
                            // Animated "now" line (D4) on today's column only.
                            if (day == state.todayDow &&
                                state.nowMinute in firstHour * 60 until lastHour * 60
                            ) {
                                NowLine(
                                    yDp = ((state.nowMinute - firstHour * 60) * HOUR_DP / 60f),
                                )
                            }
                            sessions.filter { it.dayOfWeek == day }.forEach { s ->
                                SessionBlock(
                                    session = s,
                                    course = courses[s.courseId],
                                    persian = persian,
                                    overlapped = s.id in overlappedIds,
                                    topOffsetDp = (s.startMinute - firstHour * 60) * HOUR_DP / 60f,
                                    heightDp = (s.endMinute - s.startMinute) * HOUR_DP / 60f,
                                    onClick = { onOpenCourse(s.courseId) },
                                    onLongClick = { deleteTarget = s },
                                )
                            }
                        }
                    }
                }
            }
        }
        } // end else (non-empty sessions)
    }

    deleteTarget?.let { s ->
        ConfirmDialog(
            title = "حذف کلاس",
            message = "کلاس ${JalaliDate.WEEKDAYS[s.dayOfWeek]} ساعت ${PersianDigits.time(s.startMinute)} حذف بشه؟",
            onConfirm = { viewModel.deleteSession(s.id); deleteTarget = null },
            onDismiss = { deleteTarget = null },
        )
    }
}

/** Returns pairs of sessions that overlap in time on the same day. */
fun detectOverlaps(sessions: List<Session>): List<Pair<Session, Session>> {
    val result = mutableListOf<Pair<Session, Session>>()
    sessions.groupBy { it.dayOfWeek }.forEach { (_, daySessions) ->
        val sorted = daySessions.sortedBy { it.startMinute }
        for (i in sorted.indices) {
            for (j in i + 1 until sorted.size) {
                if (sorted[j].startMinute < sorted[i].endMinute) {
                    result.add(sorted[i] to sorted[j])
                }
            }
        }
    }
    return result
}

/** One colored session block on the grid; labs show a science icon. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SessionBlock(
    session: Session,
    course: Course?,
    persian: Boolean,
    overlapped: Boolean,
    topOffsetDp: Float,
    heightDp: Float,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val color = course?.let { CoursePalette.parse(it.color) }
        ?: MaterialTheme.colorScheme.primary
    // Overlapped blocks (D4): thick tertiary outline; normal blocks keep a hairline.
    val borderColor = if (overlapped) MaterialTheme.colorScheme.tertiary else color
    val borderWidth = if (overlapped) StrokeWidth.Thick else StrokeWidth.Hairline
    val isLab = session.type == "LAB"
    Box(
        Modifier
            .offset(y = topOffsetDp.dp)
            .padding(horizontal = Spacing.S1)
            .height(heightDp.dp)
            .fillMaxWidth()
            .background(color.copy(alpha = 0.25f), RoundedCornerShape(Radius.Card))
            .border(borderWidth, borderColor, RoundedCornerShape(Radius.Card))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Column(Modifier.padding(Spacing.S1)) {
            if (isLab) {
                Icon(Icons.Default.Science, "آزمایشگاه", tint = color)
            }
            Text(course?.name ?: "؟", style = MaterialTheme.typography.labelSmall, color = color)
            if (heightDp > 40f) {
                Text(
                    PersianDigits.time(session.startMinute, persian) + "-" +
                        PersianDigits.time(session.endMinute, persian),
                    style = MaterialTheme.typography.labelSmall,
                    color = color,
                )
            }
        }
    }
}

/**
 * Animated "now" line (D4): tertiary rule with a dot, gently pulsing.
 * Static when the system remove-animations setting is on.
 */
@Composable
private fun NowLine(yDp: Float) {
    val scale = com.hamdars.app.core.format.Motion.systemAnimatorScale(
        androidx.compose.ui.platform.LocalContext.current,
    )
    val alpha = if (scale <= 0f) {
        1f
    } else {
        val pulse by androidx.compose.animation.core.rememberInfiniteTransition(label = "now").animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(
                    com.hamdars.app.core.format.Motion.STANDARD_MS,
                    easing = androidx.compose.animation.core.FastOutSlowInEasing,
                ),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "alpha",
        )
        pulse
    }
    Box(
        Modifier
            .offset(y = yDp.dp)
            .fillMaxWidth()
            .height(StrokeWidth.Thick)
            .background(
                MaterialTheme.colorScheme.tertiary.copy(alpha = alpha),
                CircleShape,
            ),
    )
}

