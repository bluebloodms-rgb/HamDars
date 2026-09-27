package com.hamdars.app.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.unit.dp

/** TIMETABLE weekly grid (§4.2) — Milestone 1: empty state only. */
@Composable
fun TimetableScreen() {
    Text(
        "برنامه هفتگی",
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(Spacing.S4),
    )
    EmptyState(
        message = "هنوز درسی اضافه نکردی",
        actionHint = "اولین درست رو از بخش «بیشتر» اضافه کن تا اینجا ببینیش",
    
                art = com.hamdars.app.ui.kit.ham.HamEmptyArt.Courses,)
}
