package com.hamdars.app.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** TIMETABLE weekly grid (§4.2) — Milestone 1: empty state only. */
@Composable
fun TimetableScreen() {
    Text(
        "برنامه هفتگی",
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(16.dp),
    )
    EmptyState(
        message = "هنوز درسی اضافه نکردی",
        actionHint = "اولین درست رو از بخش «بیشتر» اضافه کن تا اینجا ببینیش",
    )
}
