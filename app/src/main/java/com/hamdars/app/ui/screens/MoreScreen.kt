package com.hamdars.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Spacing

/**
 * MORE hub (§4.4) — re-grouped into categories with section headers (§15.2):
 * a consistent page scaffold where rows use the design-token spacing scale.
 *
 * Onboarding replay (§16.2): «راهنما» re-opens the coach tours on demand.
 *
 * The hub scrolls: with the bottom navigation consuming height, a fixed Column
 * clipped the last rows («درباره برنامه» / «راهنما»), making «راهنما»
 * unreachable on-device. Found by real-device UI dump.
 */
@Composable
fun MoreScreen(
    navController: androidx.navigation.NavController? = null,
    onOpenGuide: () -> Unit = {},
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.S4),
    ) {
        Text("بیشتر", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(Spacing.S3))

        SectionHeader("درس‌ها و برنامه")
        MoreItem("درس‌ها و کلاس‌ها") { navController?.navigate("courses") }
        MoreItem("کارهای ثابت (خواب، غذا و …)") { navController?.navigate("fixed") }
        MoreItem("عادت‌ها") { navController?.navigate("habits") }

        SectionHeader("تسک‌ها و گزارش")
        MoreItem("گزارش هفتگی") { navController?.navigate("report") }
        MoreItem("پومودورو") { navController?.navigate("pomodoro") }

        SectionHeader("تنظیمات")
        MoreItem("تنظیمات") { navController?.navigate("settings") }
        MoreItem("هوش مصنوعی (خاموش)") { navController?.navigate("ai-settings") }
        MoreItem("کار با مرورگر رایانه") { navController?.navigate("webremote") }
        MoreItem("پشتیبان‌گیری و بازیابی") { navController?.navigate("backup") }

        SectionHeader("درباره")
        MoreItem("درباره برنامه") { navController?.navigate("about") }
        MoreItem("راهنما") { onOpenGuide() }
        // Design gallery (D3): debug builds only, never in release.
        if (com.hamdars.app.BuildConfig.DEBUG) {
            SectionHeader("توسعه")
            MoreItem("گالری کامپوننت") { navController?.navigate("design-gallery") }
        }
    }
}

/** Small-caps-style label for a More group (§15.2 section header). */
@Composable
private fun SectionHeader(label: String) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = Spacing.S2, vertical = Spacing.S2),
    )
}

@Composable
private fun MoreItem(label: String, onClick: () -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.S4),
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text("‹", style = MaterialTheme.typography.titleLarge)
    }
    HorizontalDivider(modifier = Modifier.padding(horizontal = Spacing.S4))
}

