package com.hamdars.app.ui.screens.more

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

/** Backup & restore screen (§6): export to Downloads + share sheet; import with confirm. */
@Composable
fun BackupScreen(onBack: () -> Unit = {}, vm: BackupVm = hiltViewModel()) {
    val context = LocalContext.current
    val ui by vm.state.collectAsState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            }.getOrNull()
            vm.previewImport(text ?: "")
        }
    }

    Column(Modifier.padding(Spacing.S4)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "برگرد") }
            Text("پشتیبان‌گیری و بازیابی", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.size(Spacing.S3))
        Text("خروجی: کل پایگاه داده در یک فایل JSON", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.size(Spacing.S2))
        Row(Modifier.fillMaxWidth()) {
            Button(onClick = { vm.exportToDownloads() }, enabled = !ui.busy, modifier = Modifier.weight(1f)) {
                Text("ذخیره در دانلودها")
            }
            Spacer(Modifier.size(Spacing.S2))
            OutlinedButton(onClick = { vm.shareBackup(context) }, enabled = !ui.busy, modifier = Modifier.weight(1f)) {
                Text("اشتراک‌گذاری")
            }
        }
        Spacer(Modifier.size(Spacing.S4))
        Text("بازیابی: فایل را انتخاب کن، خلاصه را ببین، بعد تایید کن", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.size(Spacing.S2))
        OutlinedButton(onClick = { picker.launch("application/json") }, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) {
            Text("انتخاب فایل پشتیبان")
        }
        Spacer(Modifier.size(Spacing.S3))
        if (ui.busy) CircularProgressIndicator(Modifier.size(28.dp))
        ui.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }

    ui.preview?.let { (summary, _) ->
        AlertDialog(
            onDismissRequest = { vm.cancelPreview() },
            title = { Text("تایید بازیابی") },
            text = {
                Text("این موارد جایگزین داده‌های فعلی می‌شوند:\n${summary.describeFa()}\n\nاول از داده فعلی نسخه امن گرفته می‌شود.")
            },
            confirmButton = { Button(onClick = { vm.confirmImport() }) { Text("بازیابی کن") } },
            dismissButton = { OutlinedButton(onClick = { vm.cancelPreview() }) { Text("انصراف") } },
        )
    }
}
