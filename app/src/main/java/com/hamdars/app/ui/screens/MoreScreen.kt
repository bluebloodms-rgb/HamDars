package com.hamdars.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.hamdars.app.ui.kit.ham.HamListRow
import com.hamdars.app.ui.screens.more.MoreVm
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
    vm: MoreVm = hiltViewModel(),
) {
    // Live, consent-gated mode — never a literal (see MoreVm for the bug this
    // replaces: the row used to hard-code "(خاموش)" and lie about the mode).
    val aiMode by vm.aiMode.collectAsState()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.S4),
    ) {
        Text("بیشتر", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(Spacing.S3))

        SectionHeader("درس‌ها و برنامه")
        MoreItem("درس‌ها و کلاس‌ها", Icons.Default.School, "درس‌ها و کلاس‌ها") { navController?.navigate("courses") }
        MoreItem("پروژه‌ها", Icons.Default.Work, "پروژه‌ها") { navController?.navigate("work") }
        MoreItem("یادداشت‌های خصوصی", Icons.Default.Lock, "یادداشت‌های خصوصی") { navController?.navigate("notes") }
        MoreItem("کارهای ثابت (خواب، غذا و …)", Icons.Default.Bedtime, "کارهای ثابت") { navController?.navigate("fixed") }
        MoreItem("عادت‌ها", Icons.Default.FitnessCenter, "عادت‌ها") { navController?.navigate("habits") }

        SectionHeader("تسک‌ها و گزارش")
        MoreItem("گزارش هفتگی", Icons.Default.Assessment, "گزارش هفتگی") { navController?.navigate("report") }
        MoreItem("پومودورو", Icons.Default.Timer, "پومودورو") { navController?.navigate("pomodoro") }
        MoreItem("واژگان", Icons.Default.Translate, "واژگان") { navController?.navigate("vocab") }

        SectionHeader("تنظیمات")
        MoreItem("تنظیمات", Icons.Default.Settings, "تنظیمات") { navController?.navigate("settings") }
        MoreItem(MoreVm.chatLabel(aiMode), Icons.Default.Forum, "گفتگو با همیار") { navController?.navigate("chat") }
        MoreItem(MoreVm.aiLabel(aiMode), Icons.Default.Psychology, "هوش مصنوعی") { navController?.navigate("ai-settings") }
        MoreItem("کار با مرورگر رایانه", Icons.Default.Computer, "کار با مرورگر رایانه") { navController?.navigate("webremote") }
        MoreItem("پشتیبان‌گیری و بازیابی", Icons.Default.Backup, "پشتیبان‌گیری و بازیابی") { navController?.navigate("backup") }

        SectionHeader("درباره")
        MoreItem("درباره برنامه", Icons.Default.Info, "درباره برنامه") { navController?.navigate("about") }
        MoreItem("راهنما", Icons.AutoMirrored.Filled.Help, "راهنما") { onOpenGuide() }
        // Design gallery (D3): debug builds only, never in release.
        if (com.hamdars.app.BuildConfig.DEBUG) {
            SectionHeader("توسعه")
            MoreItem("گالری کامپوننت", Icons.Default.Settings, "گالری کامپوننت") { navController?.navigate("design-gallery") }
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

/**
 * Mockup §.list .row: a 34dp quiet tile with the glyph in `primary`, then the
 * label. The v3 version drew a bare `onSurfaceVariant` glyph straight on the
 * row, which under «حاشیه‌نویس» reads as disabled — this list is entirely
 * enabled, and a screen of grey icons looks like a screen of nothing-to-do.
 */
@Composable
private fun MoreItem(label: String, icon: ImageVector, contentDescription: String, onClick: () -> Unit = {}) {
    com.hamdars.app.ui.screens.today.PaperRow(
        onClick = onClick,
        // 48dp minimum, not the 34dp the tile alone would want: DESIGN_SPEC §11
        // and AGENTS.md both require every interactive target to be >= 48dp, and
        // the fontScale 130% sweep measured this row at 41.9dp — under the minimum
        // even before the sweep's own tolerance. The 34dp in the comment above
        // describes the ICON TILE, not the row; the row is the tap target.
        modifier = Modifier
            .padding(bottom = 8.dp)
            .defaultMinSize(minHeight = Spacing.S7),
    ) {
        com.hamdars.app.ui.screens.today.IconTile(
            icon = icon,
            contentDescription = contentDescription,
        )
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

