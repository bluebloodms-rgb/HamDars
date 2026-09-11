package com.hamdars.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** MORE hub (§4.4) — Milestone 2: courses & sessions navigation wired. */
@Composable
fun MoreScreen(navController: androidx.navigation.NavController? = null) {
    Column(Modifier.padding(16.dp)) {
        Text("بیشتر", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.size(8.dp))
        MoreItem("درس‌ها و کلاس‌ها") { navController?.navigate("courses") }
        MoreItem("کارهای ثابت (خواب، غذا و …)") { navController?.navigate("fixed") }
        MoreItem("عادت‌ها") { navController?.navigate("habits") }
        MoreItem("گزارش هفتگی") { navController?.navigate("report") }
        MoreItem("پومودورو") { navController?.navigate("pomodoro") }
        MoreItem("تنظیمات") { navController?.navigate("settings") }
        MoreItem("پشتیبان‌گیری و بازیابی") { navController?.navigate("backup") }
        MoreItem("درباره برنامه") { navController?.navigate("about") }
    }
}

@Composable
private fun MoreItem(label: String, onClick: () -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text("‹", style = MaterialTheme.typography.titleLarge)
    }
    HorizontalDivider()
}

