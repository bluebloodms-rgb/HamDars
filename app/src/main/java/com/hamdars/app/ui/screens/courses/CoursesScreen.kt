package com.hamdars.app.ui.screens.courses

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.repo.SettingsRepository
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
class CoursesViewModel @Inject constructor(
    private val courseDao: CourseDao,
    settingsRepo: SettingsRepository,
) : ViewModel() {

    data class UiState(
        val courses: List<Course> = emptyList(),
        val persian: Boolean = true,
        /** Sum of all course credits (null/blank credits count as 0). */
        val totalCredits: Int = 0,
    )

    val state = combine(courseDao.observeAll(), settingsRepo.observe()) { c, s ->
        UiState(c, s.persianDigits, c.sumOf { it.credits ?: 0 })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    fun save(course: Course) = viewModelScope.launch { courseDao.insert(course) }
    fun update(course: Course) = viewModelScope.launch { courseDao.update(course) }
    fun delete(id: Long) = viewModelScope.launch { courseDao.delete(id) }
}

/** Courses management screen (entry from More). */
@Composable
fun CoursesScreen(
    onOpenCourse: (Long) -> Unit,
    viewModel: CoursesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    var editCourse by remember { mutableStateOf<Course?>(null) }
    var showFormNew by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showFormNew = true },
                text = { Text("درس جدید") },
                icon = { Icon(Icons.Default.Add, null) },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).padding(Spacing.S4)) {
            Text("درس‌ها", style = MaterialTheme.typography.headlineSmall)
            if (state.courses.isNotEmpty()) {
                Spacer(Modifier.height(Spacing.S1))
                // The total credits the student is taking this semester.
                Text(
                    "مجموع واحدها: " + PersianDigits.num(state.totalCredits, state.persian) + " واحد",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(Spacing.S2))
            if (state.courses.isEmpty()) {
                com.hamdars.app.ui.kit.ham.HamEmptyState(
                    art = com.hamdars.app.ui.kit.ham.HamEmptyArt.Courses,
                    message = "هنوز درسی اضافه نکردی",
                    actionHint = "با دکمه «درس جدید» اولین درست رو اضافه کن",
                )
            } else {
                LazyColumn {
                    items(state.courses, key = { it.id }) { course ->
                        CourseRow(course = course, persian = state.persian, onClick = { onOpenCourse(course.id) })
                        androidx.compose.material3.HorizontalDivider()
                    }
                }
            }
        }
    }

    if (showFormNew || editCourse != null) {
        CourseFormDialog(
            existing = editCourse,
            nextAutoColor = CoursePalette.auto(state.courses.size),
            onDismiss = { showFormNew = false; editCourse = null },
            onSave = { course ->
                if (course.id == 0L) viewModel.save(course) else viewModel.update(course)
                showFormNew = false; editCourse = null
            },
        )
    }
}

@Composable
private fun CourseRow(course: Course, persian: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.S3),
    ) {
        Box(
            Modifier
                .size(Spacing.S4)
                .background(CoursePalette.parse(course.color), CircleShape),
        )
        Spacer(Modifier.size(Spacing.S3))
        Column(Modifier.weight(1f)) {
            Text(course.name, style = MaterialTheme.typography.titleMedium)
            val sub = buildList {
                if (!course.professor.isNullOrBlank()) add("استاد: ${course.professor}")
                if ((course.credits ?: 0) > 0) {
                    add(PersianDigits.num(course.credits!!, persian) + " واحد")
                }
            }
            if (sub.isNotEmpty()) {
                Text(sub.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
            }
        }
        Icon(Icons.Default.ChevronLeft, null)
    }
}
