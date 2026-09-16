package com.hamdars.app.ui.screens.courses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.model.SessionType
import com.hamdars.app.core.plan.CourseRules
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.Session
import com.hamdars.app.ui.kit.ChipSelectRow
import com.hamdars.app.ui.kit.FormSheet
import com.hamdars.app.ui.kit.InlineError
import com.hamdars.app.ui.kit.MoreOptionsToggle
import com.hamdars.app.ui.kit.SectionLabel
import com.hamdars.app.ui.screens.LabeledField
import com.hamdars.app.ui.screens.TimeField

/** Add/Edit weekly session form (§10.9, §14: bottom sheet container). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionFormDialog(
    existing: Session?,
    courseId: Long,
    /** Null = unknown (pair toggle hidden). 3 ⇒ paired auto-session is offered. */
    courseCredits: Int? = null,
    onDismiss: () -> Unit,
    onSave: (Session, Boolean) -> Unit,
) {
    var day by remember { mutableStateOf(existing?.dayOfWeek ?: 0) }
    var type by remember { mutableStateOf(existing?.type ?: SessionType.LECTURE.name) }
    var startMinute by remember { mutableStateOf(existing?.startMinute ?: 8 * 60) }
    var endMinute by remember { mutableStateOf(existing?.endMinute ?: 10 * 60) }
    var location by remember { mutableStateOf(existing?.location ?: "") }
    // 3-credit courses meet twice a week: second class is exactly +2 days at the
    // same time. Offer the paired checkbox (default ON) so the user enters one day.
    var pairExtra by remember { mutableStateOf(courseCredits == 3) }
    var more by remember { mutableStateOf(existing?.location?.isNotEmpty() == true) }
    var error by remember { mutableStateOf<String?>(null) }

    FormSheet(
        title = if (existing == null) "کلاس جدید" else "ویرایش کلاس",
        onDismiss = onDismiss,
        onSave = {
            when {
                endMinute <= startMinute ->
                    error = "ساعت پایان باید بعد از ساعت شروع باشه"
                endMinute - startMinute < 15 ->
                    error = "مدت کلاس خیلی کوتاهه (حداقل ۱۵ دقیقه)"
                else -> onSave(
                    (existing ?: Session(
                        courseId = courseId,
                        dayOfWeek = day,
                        startMinute = 0,
                        endMinute = 0,
                        type = type,
                    )).copy(
                        courseId = courseId,
                        dayOfWeek = day,
                        startMinute = startMinute,
                        endMinute = endMinute,
                        location = location.trim().ifEmpty { null },
                        type = type,
                    ),
                    // Pairing only for NEW sessions of 3-credit courses.
                    existing == null && courseCredits == 3 && pairExtra,
                )
            }
        },
    ) {
        SectionLabel("روز هفته")
        // §14.2: 7 options, short labels → FlowRow chips (2 rows max).
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            JalaliDate.WEEKDAYS.take(4).forEachIndexed { i, label ->
                FilterChip(selected = day == i, onClick = { day = i }, label = { Text(label) })
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            JalaliDate.WEEKDAYS.drop(4).forEachIndexed { idx, label ->
                val i = idx + 4
                FilterChip(selected = day == i, onClick = { day = i }, label = { Text(label) })
            }
        }
        SectionLabel("نوع کلاس")
        // §14.2: 3 short options → chips.
        ChipSelectRow(
            options = SessionType.entries.map { it.name to typeLabel(it.name) },
            selected = type,
            onSelect = { type = it },
        )
        SectionLabel("زمان")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeField("شروع", startMinute) { startMinute = it; error = null }
            TimeField("پایان", endMinute) { endMinute = it; error = null }
        }
        // University rule: 3-credit courses meet twice a week — the second class
        // is exactly +2 days later at the same time. Offer auto-creation so the
        // user only enters the first day's class.
        if (existing == null && courseCredits == 3) {
            val pairName = JalaliDate.WEEKDAYS[CourseRules.pairDay(day)]
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = pairExtra, onCheckedChange = { pairExtra = it })
                Text(
                    "کلاس دوم هم بساز (" + pairName + "، همین ساعت)",
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                )
            }
        }
        // §14.3: location is optional/rare → behind «گزینه‌های بیشتر».
        MoreOptionsToggle(expanded = more, onToggle = { more = !more })
        if (more) {
            LabeledField("محل کلاس (اختیاری)", location, { location = it })
        }
        error?.let { InlineError(it) }
    }
}
