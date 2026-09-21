package com.hamdars.app.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.hamdars.app.data.onboarding.CoachScreens
import com.hamdars.app.data.onboarding.CoachTours
import com.hamdars.app.ui.theme.Spacing

/**
 * In-app guide hub (§16.2 replay): lists every coach tour with its tips so
 * the method (Today, Timetable, Tasks, Habits-including-Chelleh, More) can
 * be re-read any time. Reached from More → «راهنما».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideScreen(onReplay: (String) -> Unit = {}, onBack: () -> Unit = {}) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("راهنما") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "برگشت") } },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).padding(Spacing.S4)) {
            GuideEntry("امروز", CoachScreens.TODAY, onReplay)
            GuideEntry("برنامه هفتگی", CoachScreens.TIMETABLE, onReplay)
            GuideEntry("تسک‌ها", CoachScreens.TASKS, onReplay)
            GuideEntry("تقویم", CoachScreens.CALENDAR, onReplay)
            GuideEntry("عادت‌ها و چله", CoachScreens.HABITS, onReplay)
            GuideEntry("بیشتر", CoachScreens.MORE, onReplay)
        }
    }
}

@Composable
private fun GuideEntry(label: String, key: String, onReplay: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.S2)) {
        androidx.compose.material3.TextButton(onClick = { onReplay(key) }) {
            Text("نمایش راهنمای «$label»")
        }
        CoachTours.forScreen(key).forEach { tip ->
            Text(
                "• ${tip.text}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = Spacing.S4, top = Spacing.S1, end = Spacing.S4),
            )
        }
        Spacer(Modifier.height(Spacing.S1))
    }
}
