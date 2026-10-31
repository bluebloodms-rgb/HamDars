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
import com.hamdars.app.ai.proxy.ProxyConfig
import com.hamdars.app.ai.proxy.ProxyProblem
import com.hamdars.app.ai.proxy.ProxySettings
import com.hamdars.app.ai.proxy.ProxyType
import com.hamdars.app.ui.kit.ChipSelectRow
import com.hamdars.app.ui.kit.SectionLabel

/**
 * Proxy configuration. Optional, off by default, and never a required field: an
 * unset proxy must behave exactly as before this existed, which is why
 * [ProxyConfig.toProxy] returns null for `NONE` rather than a "direct" proxy.
 */
internal data class ProxyUiState(
    val type: ProxyType = ProxyType.NONE,
    val host: String = "",
    val port: String = "",
    val user: String = "",
    val passSet: Boolean = false,
    val baseUrl: String = "",
    /** The saved model, needed by «آزمون اتصال» to build a real request. */
    val model: String = "",
)

/**
 * Plain state and a save lambda rather than the whole ViewModel: this section
 * owns one setting, and taking a ViewModel made it impossible to render without
 * a Hilt graph — which is exactly what the debug preview host needs.
 */
@Composable
internal fun ProxySection(state: ProxyUiState, onSave: (ProxySettings) -> Unit) {
    var type by remember(state.type) { mutableStateOf(state.type) }
    var host by remember(state.host) { mutableStateOf(state.host) }
    var port by remember(state.port) { mutableStateOf(state.port) }
    var user by remember(state.user) { mutableStateOf(state.user) }
    var pass by remember { mutableStateOf("") }

    val draft = ProxySettings(
        type = type,
        host = host,
        port = port.toIntOrNull() ?: 0,
        user = user,
        password = pass,
    )
    val problem = ProxyConfig.validate(draft)

    Spacer(Modifier.height(Spacing.S2))
    SectionLabel("پروکسی (اختیاری)")
    Text(
        "اگر سرویس هوش مصنوعی از طریق فیلتر در دسترس نیست، نشانی پروکسی را بنویس.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(Spacing.S2))
    ChipSelectRow(
        options = listOf(
            ProxyType.NONE to "بدون پروکسی",
            ProxyType.HTTP to "HTTP",
            ProxyType.SOCKS to "SOCKS5",
        ),
        selected = type,
        onSelect = { type = it },
    )
    if (type != ProxyType.NONE) {
        Spacer(Modifier.height(Spacing.S2))
        OutlinedTextField(
            value = host,
            onValueChange = { host = it },
            label = { Text("نشانی پروکسی") },
            singleLine = true,
            isError = problem != null,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Spacing.S2))
        OutlinedTextField(
            value = port,
            onValueChange = { port = it.filter { c -> c.isDigit() }.take(5) },
            label = { Text("درگاه") },
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
            ),
            isError = problem == ProxyProblem.BAD_PORT,
            modifier = Modifier.fillMaxWidth(),
        )
        if (ProxyConfig.credentialsSupported(type)) {
            Spacer(Modifier.height(Spacing.S2))
            OutlinedTextField(
                value = user,
                onValueChange = { user = it },
                label = { Text("نام کاربری پروکسی (اختیاری)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Spacing.S2))
            OutlinedTextField(
                value = pass,
                onValueChange = { pass = it },
                label = { Text(if (state.passSet) "گذرواژه ذخیره شده — برای جایگزینی بنویس" else "گذرواژه پروکسی (اختیاری)") },
                singleLine = true,
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
                    autoCorrect = false,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Spacer(Modifier.height(Spacing.S2))
            Text(
                "برای SOCKS5 نام کاربری و گذرواژه پشتیبانی نمی‌شود. اگر پروکسی‌ات رمز دارد، از نوع HTTP استفاده کن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        // A proxy sees the traffic, so an http:// endpoint through one is
        // doubly unencrypted. Saying so beats a lock icon nobody reads.
        if (com.hamdars.app.ai.provider.RemoteAiProvider.isInsecureHttp(state.baseUrl)) {
            Spacer(Modifier.height(Spacing.S2))
            Text(
                "نشانی سرویس رمز ندارد؛ پروکسی هم متن را می‌بیند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        problem?.let {
            Spacer(Modifier.height(Spacing.S1))
            com.hamdars.app.ui.kit.InlineError(ProxyConfig.problemFa(it))
        }
        Spacer(Modifier.height(Spacing.S2))
        Button(
            onClick = { onSave(draft) },
            enabled = problem == null,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("ذخیره پروکسی") }
    }
}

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
    Spacer(Modifier.height(Spacing.S1))
    // The clear action, next to the field it clears. It is a small text button
    // rather than a full-width one because it is a correction, not the main
    // action on this screen — «ذخیره اتصال» stays the primary.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        TextButton(
            onClick = {
                baseUrl = ""
                model = ""
                vm.clearEndpoint()
            },
        ) { Text("پاک‌کردن آدرس") }
        Spacer(Modifier.height(Spacing.S2))
        if (vm.clearedEndpoint) {
            Text(
                "آدرس و مدل پاک شد",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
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
    OutlinedButton(
        onClick = { vm.openModelPicker() },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("انتخاب از فهرست مدل‌های سرویس") }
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
            onClick = {
                // The TYPED endpoint and model, not the saved ones: the question
                // under the user's finger is "is what I just typed any good".
                vm.testConnection(
                    ui.baseUrl,
                    ui.model,
                    { vm.testResult = it },
                    { vm.testing = it },
                )
            },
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
            "MISSING" -> "مدل یافت نشد — فایل مدل روی گوشی حذف یا خراب شده؛ دوباره بارگذاریش کن"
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
