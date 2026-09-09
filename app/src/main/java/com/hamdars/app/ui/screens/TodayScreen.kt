package com.hamdars.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.Settings
import com.hamdars.app.data.db.SettingsDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Provides the current Jalali date text + digit preference for the header. */
@HiltViewModel
class TodayViewModel @Inject constructor(
    clock: AppClock,
    settingsDao: SettingsDao,
) : ViewModel() {

    private val now = clock.today()

    /** "شنبه ۱۵ شهریور ۱۴۰۴" (digits honor the user's preference). */
    val dateText = settingsDao.observe()
        .map { s -> (s ?: Settings()).persianDigits }
        .map { persian ->
            val j = JalaliDate.fromGregorian(now)
            val dow = JalaliDate.iranDayOfWeek(now)
            val raw = "${JalaliDate.WEEKDAYS[dow]} ${j.jd} ${j.monthName} ${j.jy}"
            if (persian) PersianDigits.toPersian(raw) else raw
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")
}

/** TODAY home screen (§4.1) — Milestone 1: date header + empty states. */
@Composable
fun TodayScreen(viewModel: TodayViewModel = hiltViewModel()) {
    val dateText by viewModel.dateText.collectAsState()

    Column(Modifier.padding(16.dp)) {
        Text(
            text = dateText.ifEmpty { "…" },
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
        Spacer(Modifier.height(8.dp))
        EmptyState(
            message = "امروز هنوز برنامه‌ای نداری",
            actionHint = "وقتی درس‌ها و تسک‌هات رو اضافه کنی، اینجا خط زمانی روزت رو می‌بینی",
        )
    }
}
