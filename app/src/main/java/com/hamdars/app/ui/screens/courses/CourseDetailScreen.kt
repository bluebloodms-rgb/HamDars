package com.hamdars.app.ui.screens.courses

import com.hamdars.app.core.format.toLatinDigits
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.plan.CourseRules
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.Session
import com.hamdars.app.data.db.SessionDao
import com.hamdars.app.data.repo.SettingsRepository
import com.hamdars.app.service.ReminderScheduler
import com.hamdars.app.ui.screens.ConfirmDialog
import com.hamdars.app.ui.screens.CoursePalette
import com.hamdars.app.ui.screens.EmptyState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CourseDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val courseDao: CourseDao,
    private val sessionDao: SessionDao,
    settingsRepo: SettingsRepository,
    private val scheduler: ReminderScheduler,
) : ViewModel() {

    private val courseId: Long = savedStateHandle.get<String>("id")?.toLatinDigits()?.toLongOrNull() ?: 0L

    data class UiState(
        val course: Course? = null,
        val sessions: List<Session> = emptyList(),
        val persian: Boolean = true,
    )

    val state = combine(
        courseDao.observeAll(),
        sessionDao.observeAll(),
        settingsRepo.observe(),
    ) { courses, sessions, settings ->
        UiState(
            course = courses.find { it.id == courseId },
            sessions = sessions.filter { it.courseId == courseId }
                .sortedWith(compareBy({ it.dayOfWeek }, { it.startMinute })),
            persian = settings.persianDigits,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    fun updateCourse(course: Course) = viewModelScope.launch { courseDao.update(course) }

    /**
     * University rule (Iranian week, 0=Sat..6=Fri): entering one class of a
     * 3-credit course auto-creates its pair mate exactly +2 days later at the
     * same clock time, so the user only types the first day's class.
     * Editing the first class moves its pair in lockstep; deleting the first
     * removes the pair too. Editing/deleting the pair mate itself touches
     * only that row (it is the derived copy).
     */
    fun saveSession(session: Session, pairEnabled: Boolean = true) = viewModelScope.launch {
        if (session.id == 0L) {
            val course = courseDao.byId(session.courseId)
            val id = sessionDao.insert(session)
            scheduler.scheduleClassReminder(session.copy(id = id))
            if (pairEnabled && CourseRules.isPairedCourse(course?.credits)) {
                val pair = session.copy(id = 0L, dayOfWeek = CourseRules.pairDay(session.dayOfWeek))
                val pairId = sessionDao.insert(pair)
                scheduler.scheduleClassReminder(pair.copy(id = pairId))
            }
        } else {
            scheduler.cancelClassReminder(session.id)
            sessionDao.update(session)
            scheduler.scheduleClassReminder(session)
        }
    }

    /**
     * Deletes a weekly class. For 3-credit courses the two classes (first day
     * and its +2-day pair mate) represent ONE class, so deleting either half
     * removes both — otherwise the timetable would silently keep the other
     * half and keep firing its reminder.
     */
    fun deleteSession(session: Session, pairEnabled: Boolean = true) = viewModelScope.launch {
        scheduler.cancelClassReminder(session.id)
        sessionDao.delete(session.id)
        if (!pairEnabled) return@launch
        val course = courseDao.byId(session.courseId)
        if (course != null && CourseRules.isPairedCourse(course.credits)) {
            val pairDay = CourseRules.pairDay(session.dayOfWeek)
            sessionDao.all()
                .filter {
                    it.id != session.id && it.courseId == session.courseId &&
                        it.dayOfWeek == pairDay && it.startMinute == session.startMinute &&
                        it.endMinute == session.endMinute
                }
                .forEach { mate ->
                    scheduler.cancelClassReminder(mate.id)
                    sessionDao.delete(mate.id)
                }
        }
    }
}
/** Course detail: edit course + manage its weekly sessions. */
@Composable
fun CourseDetailScreen(
    onBack: () -> Unit,
    viewModel: CourseDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    var editSession by remember { mutableStateOf<Session?>(null) }
    var showSessionForm by remember { mutableStateOf(false) }
    var showCourseForm by remember { mutableStateOf(false) }
    var deleteSession by remember { mutableStateOf<Session?>(null) }
    val course = state.course

    Scaffold(
        floatingActionButton = {
            // Unconditional FAB: conditional content inside Scaffold's
            // subcomposition triggered a Compose SlotTable crash on device.
            ExtendedFloatingActionButton(
                onClick = { if (course != null) showSessionForm = true },
                text = { Text("کلاس جدید") },
                icon = { Icon(Icons.Default.Add, null) },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
            if (course == null) {
                EmptyState(message = "این درس پیدا نشد")
            } else {
                CourseHeader(course, state.persian, onEditCourse = { showCourseForm = true })
                Spacer(Modifier.height(16.dp))
                Text("کلاس‌های هفتگی", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                if (state.sessions.isEmpty()) {
                    Text(
                        "برای این درس هنوز کلاسی ثبت نکردی — با دکمه «کلاس جدید» اضافه کن",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    state.sessions.forEach { s ->
                        SessionRow(
                            session = s,
                            persian = state.persian,
                            onEdit = { editSession = s; showSessionForm = true },
                            onDelete = { deleteSession = s },
                        )
                        androidx.compose.material3.HorizontalDivider()
                    }
                }
            }
        }
    }
    if (showCourseForm) {
        CourseFormDialog(
            existing = course,
            nextAutoColor = course?.color ?: CoursePalette.auto(0),
            onDismiss = { showCourseForm = false },
            onSave = { viewModel.updateCourse(it); showCourseForm = false },
        )
    }

    if (showSessionForm) {
        SessionFormDialog(
            existing = editSession,
            courseId = course?.id ?: 0L,
            courseCredits = course?.credits,
            onDismiss = { showSessionForm = false; editSession = null },
            onSave = { s, pair ->
                viewModel.saveSession(s, pair)
                showSessionForm = false; editSession = null
            },
        )
    }

    deleteSession?.let { s ->
        ConfirmDialog(
            title = "حذف کلاس",
            message = "کلاس " + JalaliDate.WEEKDAYS[s.dayOfWeek] +
                " ساعت " + PersianDigits.time(s.startMinute) + " حذف بشه؟",
            onConfirm = { viewModel.deleteSession(s); deleteSession = null },
            onDismiss = { deleteSession = null },
        )
    }
}

@Composable
private fun CourseHeader(course: Course, persian: Boolean, onEditCourse: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(course.name, style = MaterialTheme.typography.headlineSmall)
            val sub = buildList {
                if (!course.professor.isNullOrBlank()) add("استاد: " + course.professor!!)
                if ((course.credits ?: 0) > 0) {
                    add(PersianDigits.num(course.credits!!, persian) + " واحد")
                }
            }
            if (sub.isNotEmpty()) {
                Text(
                    sub.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        TextButton(onClick = onEditCourse) { Text("ویرایش") }
    }
}

@Composable
private fun SessionRow(session: Session, persian: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    val day = JalaliDate.WEEKDAYS[session.dayOfWeek]
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(vertical = 12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(day + " · " + typeLabel(session.type), style = MaterialTheme.typography.bodyLarge)
            Text(
                PersianDigits.time(session.startMinute, persian) + " تا " +
                    PersianDigits.time(session.endMinute, persian),
                style = MaterialTheme.typography.bodySmall,
            )
            if (!session.location.isNullOrBlank()) {
                Text("محل: " + session.location, style = MaterialTheme.typography.bodySmall)
            }
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, "حذف", tint = MaterialTheme.colorScheme.error)
        }
    }
}

fun typeLabel(type: String): String = when (type) {
    "LECTURE" -> "نظری"
    "LAB" -> "آزمایشگاه"
    "TUTORIAL" -> "تمرین"
    else -> type
}

