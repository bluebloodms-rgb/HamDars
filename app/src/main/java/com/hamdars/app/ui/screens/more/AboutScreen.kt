package com.hamdars.app.ui.screens.more

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** About screen (§4.4): version + offline note. */
@Composable
fun AboutScreen(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val version = remember {
        runCatching {
            val p = context.packageManager.getPackageInfo(context.packageName, 0)
            p.versionName ?: "—"
        }.getOrDefault("—")
    }
    Column(Modifier.padding(Spacing.S4)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "برگرد") }
            Text("درباره برنامه", style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(Modifier.size(Spacing.S3))
        Text("هم‌درس", style = MaterialTheme.typography.titleLarge)
        Text("نسخه ${com.hamdars.app.core.format.PersianDigits.num(version)}", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.size(Spacing.S2))
        Text(
            "برنامه‌ریز شخصی دانشجویی؛ کاملاً آفلاین، تک‌کاربره، بدون حساب و بدون سرور. " +
                "فونت وزیرمتن (OFL).",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
