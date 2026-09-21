package com.hamdars.app.ui.screens.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.unit.dp
import com.hamdars.app.ui.kit.SectionLabel

/** Remote endpoint + key + test-connection (§5.2/§6.3/§10). */
@Composable
internal fun RemoteSection(ui: AiSettingsViewModel.Ui, vm: AiSettingsViewModel) {
    var baseUrl by remember(ui.baseUrl) { mutableStateOf(ui.baseUrl) }
    var model by remember(ui.model) { mutableStateOf(ui.model) }
    var key by remember { mutableStateOf("") }
    var sendNames by remember(ui.sendCourseNames) { mutableStateOf(ui.sendCourseNames) }

    Spacer(Modifier.height(Spacing.S2))
    SectionLabel("اتصال (سازگار با OpenAI)")
    OutlinedTextField(
        value = baseUrl,
        onValueChange = { baseUrl = it },
        label = { Text("نشانی پایه (مثل https://api.openai.com/v1)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        isError = vm.endpointError != null,
    )
    if (com.hamdars.app.ai.provider.RemoteAiProvider.isInsecureHttp(baseUrl)) {
        Spacer(Modifier.height(Spacing.S1))
        Text(
            "این آدرس امن نیست و داده‌ها بدون رمز منتقل می‌شوند",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    vm.endpointError?.let {
        Spacer(Modifier.height(Spacing.S1))
        com.hamdars.app.ui.kit.InlineError(it)
    }
    Spacer(Modifier.height(Spacing.S2))
    OutlinedTextField(
        value = model,
        onValueChange = { model = it },
        label = { Text("نام مدل") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(Spacing.S2))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("ارسال نام درس‌ها", modifier = Modifier.weight(1f))
        Switch(checked = sendNames, onCheckedChange = { sendNames = it })
    }
    Spacer(Modifier.height(Spacing.S1))
    Button(
        onClick = { vm.saveEndpoint(baseUrl, model, sendNames) },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("ذخیره اتصال") }

    Spacer(Modifier.height(Spacing.S2))
    SectionLabel("کلید API (فقط در حافظه‌ی خصوصی دستگاه)")
    OutlinedTextField(
        value = key,
        onValueChange = { key = it },
        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
            autoCorrect = false,
        ),
        label = {
            Text(
                if (ui.keySet) "کلید ذخیره شده — برای جایگزینی بنویس"
                else "کلید جدید",
            )
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S2)) {
        OutlinedButton(onClick = { vm.saveKey(key, false); key = "" }) {
            Text("ذخیره کلید")
        }
        TextButton(onClick = { vm.saveKey("", true) }) { Text("حذف کلید") }
    }

    vm.keyMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    Spacer(Modifier.height(Spacing.S2))
    SectionLabel("تست اتصال")
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.S2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = { vm.testConnection({ vm.testResult = it }, { vm.testing = it }) },
            enabled = !vm.testing,
        ) { Text("تست اتصال") }
        if (vm.testing) {
            OutlinedButton(onClick = { vm.cancelTest() }) { Text("لغو") }
            CircularProgressIndicator()
        }
    }
    vm.testResult?.let {
        Spacer(Modifier.height(Spacing.S1))
        Text(it, style = MaterialTheme.typography.bodyMedium)
    }
}

/** On-device model: SAF import, verify, status, delete (§4.3/§10). */
@Composable
internal fun LocalPlaceholder(ui: AiSettingsViewModel.Ui, vm: AiSettingsViewModel) {
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent(),
    ) { uri -> if (uri != null) vm.importModel(uri) }
    val m = ui.local
    Spacer(Modifier.height(Spacing.S2))
    SectionLabel("مدل روی دستگاه")
    Text(
        when (m.status) {
            "READY" -> "نصب شده: ${m.displayName.ifBlank { "model.task" }} " +
                "(${formatBytes(m.sizeBytes)})"
            "VERIFYING", "IMPORTING" -> "در حال نصب و راستی‌آزمایی…"
            "FAILED" -> "نصب ناموفق بود — فایل دیگری انتخاب کن"
            "DOWNLOADING" -> "در حال دانلود…"
            else -> "مدلی نصب نیست. فایل مدل سازگار (.task) را از حافظه انتخاب کن؛ " +
                "حجم پیشنهادی حدود ۱٫۵ گیگابایت و فضای آزاد لازم است."
        },
        style = MaterialTheme.typography.bodySmall,
    )
    Text(
        "فضای آزاد: ${formatBytes(ui.freeBytes)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(Spacing.S1))
    vm.localMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S2)) {
        Button(
            onClick = { picker.launch("*/*") },
            enabled = !vm.localBusy,
            modifier = Modifier.weight(1f),
        ) { Text("انتخاب فایل مدل از حافظه") }
        if (m.status != "NOT_INSTALLED") {
            OutlinedButton(onClick = { vm.deleteModel() }) { Text("حذف مدل") }
        }
    }
    if (vm.localBusy) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.S2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(onClick = { vm.cancelImport() }) { Text("لغو") }
            CircularProgressIndicator()
        }
    }
}

private fun formatBytes(b: Long): String {
    if (b <= 0L) return "۰"
    val mb = b / (1024 * 1024)
    return if (mb >= 1024) {
        com.hamdars.app.core.format.PersianDigits.num((mb / 1024).toInt()) + " گیگابایت"
    } else {
        com.hamdars.app.core.format.PersianDigits.num(mb.toInt()) + " مگابایت"
    }
}

/** Versioned remote consent (§6.1/§10). */
@Composable
internal fun ConsentDialog(onDismiss: () -> Unit, onAccept: () -> Unit) {
    var accepted by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("رضایت استفاده از راه دور") },
        text = {
            androidx.compose.foundation.layout.Column {
                Text(
                    "با فعال‌سازی، جمله‌ی شما، تاریخ امروز و نام درس‌ها (در صورت اجازه) به سرور " +
                        "انتخابی شما ارسال می‌شود. کلید روی دستگاه رمزگذاری می‌شود و در بکاپ نیست. " +
                        "هر زمان می‌توانی هوش مصنوعی را خاموش کنی.",
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(
                        checked = accepted,
                        onCheckedChange = { accepted = it },
                    )
                    Text("با فعال‌سازی، موافقم")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (accepted) onAccept() }, enabled = accepted) {
                Text("فعال کن")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )
}
