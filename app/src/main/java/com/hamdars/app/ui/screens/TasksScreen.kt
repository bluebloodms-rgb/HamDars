package com.hamdars.app.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** TASKS screen (§4.3) — Milestone 1: empty state only. */
@Composable
fun TasksScreen() {
    Text(
        "تسک‌ها",
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(16.dp),
    )
    EmptyState(
        message = "هنوز تسکی نداری",
        actionHint = "با دکمه + اولین تسکت رو اضافه کن",
    )
}
