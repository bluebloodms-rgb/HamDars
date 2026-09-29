package com.hamdars.app.ui.screens.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import kotlinx.coroutines.launch
import com.hamdars.app.ai.provider.AiMode
import com.hamdars.app.ai.provider.ProbeOutcome
import com.hamdars.app.ai.provider.probeMessageFa
import com.hamdars.app.ai.proxy.ProxyConfig
import com.hamdars.app.ai.proxy.ProxyProblem
import com.hamdars.app.ai.proxy.ProxySettings
import com.hamdars.app.ai.proxy.ProxyType
import com.hamdars.app.ui.kit.InlineError
import com.hamdars.app.ui.kit.ham.HamSheet
import com.hamdars.app.ui.kit.ham.hamPress
import com.hamdars.app.ui.theme.Radius
import com.hamdars.app.ui.theme.Spacing

/** The mockup's `padding:4px 12px` on a settings card. */
internal val SettingGroupPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)

/**
 * One value-row of the settings list.
 *
 * The row is a `Row`, not a `HamListRow`, because the mockup's rows are *not*
 * dividers — they are separated by the card's own `4px` vertical padding, and a
 * divider between «نوع» and «آدرس میزبان» reads as a table in a settings list.
 * [HamListRow] is kept for the model picker, which *is* a list.
 */
@Composable
internal fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.hamPress(onClick = onClick) else Modifier)
            .padding(vertical = Spacing.S2),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.height(Spacing.S2))
            trailing()
        } else if (value != null) {
            Spacer(Modifier.height(Spacing.S2))
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // The mockup's forward affordance: a LEFT-pointing chevron sitting at
            // the row's end, because in an RTL list the end is the physical left
            // and that is the direction a sub-screen opens.
            //
            // Deliberately NOT `Icons.AutoMirrored`. Under forced RTL an
            // AutoMirrored `KeyboardArrowLeft` mirrors into a RIGHT-pointing
            // chevron — i.e. it points *backwards*. Caught on device against the
            // mockup on the first render; a screenshot alone would not have, since
            // a chevron in the wrong direction still looks like a chevron.
            // AutoMirrored is the right choice for a control whose meaning is
            // "back"; this one means "there is a screen behind this row".
            Icon(
                Icons.Default.KeyboardArrowLeft,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The mockup's «هشدار» line: a leading warning icon, then the text, RTL. */
@Composable
internal fun WarningLine(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            Icons.Default.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.height(Spacing.S2))
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

/** The mockup's `mini-btn`: a tonal text action on a value-row. */
@Composable
internal fun TextButtonish(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(label) }
}

/**
 * The proxy sub-screen: type, host, port, credentials, «آزمون اتصال» and the
 * HTTP warning. Reached from any proxy row or the «آزمون اتصال» button.
 *
 * It is a **sheet**, not a new route, because it is a short form over a list it
 * sits directly on top of — the same reasoning as the model picker, and the same
 * reason a `LazyColumn` inside it would throw.
 *
 * The probe runs against the **draft** proxy, not the saved one: a test that only
 * works after saving cannot answer the question the user is asking, which is "is
 * what I just typed any good".
 *
 * The **endpoint** here is the saved one, because this screen has no endpoint field
 * to draft from. The 2026-09-29 incident was that the difference was invisible: a
 * blank saved endpoint was reported as «خطای شبکه» in 9ms, so the owner read it as
 * "my network is broken" instead of "you have no address saved". Now
 * [ProbeOutcome.EndpointBlank] names the field. The field on the main screen does
 * pass the typed value — see [testConnection].
 */
@Composable
internal fun ProxySubScreen(
    state: ProxyUiState,
    onDismiss: () -> Unit,
    onSave: (ProxySettings) -> Unit,
    probe: suspend (baseUrl: String, model: String, draft: ProxySettings?) -> ProbeOutcome,
) {
    var type by remember(state.type) { mutableStateOf(state.type) }
    var host by remember(state.host) { mutableStateOf(state.host) }
    var port by remember(state.port) { mutableStateOf(state.port) }
    var user by remember(state.user) { mutableStateOf(state.user) }
    var pass by remember { mutableStateOf("") }
    var probing by remember { mutableStateOf(false) }
    var probeError by remember { mutableStateOf<String?>(null) }
    var probeOk by remember { mutableStateOf(false) }

    val draft = ProxySettings(
        type = type,
        host = host,
        port = port.toIntOrNull() ?: 0,
        user = user,
        password = pass,
    )
    val problem = ProxyConfig.validate(draft)
    val testable = problem == null && state.baseUrl.isNotBlank() && state.model.isNotBlank()

    HamSheet(
        title = "پروکسی",
        onDismiss = onDismiss,
        onSave = { onSave(draft) },
        saveLabel = "ذخیره",
        dismissLabel = "انصراف",
    ) {
        Text(
            "اگر سرویس هوش مصنوعی از طریق فیلتر در دسترس نیست، نشانی پروکسی را بنویس.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.S3))
        Text("نوع", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(Spacing.S1))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S2)) {
            listOf(
                ProxyType.NONE to "بدون پروکسی",
                ProxyType.HTTP to "HTTP",
                ProxyType.SOCKS to "SOCKS5",
            ).forEach { (t, label) ->
                androidx.compose.material3.FilterChip(
                    selected = type == t,
                    onClick = { type = t },
                    label = { Text(label) },
                )
            }
        }
        if (type != ProxyType.NONE) {
            Spacer(Modifier.height(Spacing.S3))
            OutlinedTextField(
                value = host,
                onValueChange = { host = it; probeOk = false; probeError = null },
                label = { Text("آدرس میزبان") },
                singleLine = true,
                isError = problem != null && problem != ProxyProblem.BAD_PORT,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Spacing.S2))
            OutlinedTextField(
                value = port,
                onValueChange = { port = it.filter { c -> c.isDigit() }.take(5) },
                label = { Text("درگاه") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                    label = {
                        Text(
                            if (state.passSet) {
                                "گذرواژه ذخیره شده — برای جایگزینی بنویس"
                            } else {
                                "گذرواژه پروکسی (اختیاری)"
                            },
                        )
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        autoCorrect = false,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Spacer(Modifier.height(Spacing.S2))
                Text(
                    "برای SOCKS5 نام کاربری و گذرواژه پشتیبانی نمی‌شود. " +
                        "اگر پروکسی‌ات رمز دارد، از نوع HTTP استفاده کن.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (type == ProxyType.HTTP || com.hamdars.app.ai.provider.RemoteAiProvider.isInsecureHttp(state.baseUrl)) {
                Spacer(Modifier.height(Spacing.S2))
                WarningLine(
                    "هشدار: اتصال HTTP رمزنگاری نشده است. " +
                        "برای شبکهٔ نامطمئن از پروکسی امن استفاده کن.",
                )
            }
            problem?.let {
                Spacer(Modifier.height(Spacing.S1))
                InlineError(ProxyConfig.problemFa(it))
            }
        }

        Spacer(Modifier.height(Spacing.S3))
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        Button(
            onClick = {
                probing = true
                probeOk = false
                probeError = null
                val snapshot = draft
                scope.launch {
                    // The DRAFT proxy goes in, not the saved one: the whole point is
                    // to answer "is what I just typed any good" before saving.
                    val outcome = probe(state.baseUrl, state.model, snapshot)
                    probing = false
                    when (outcome) {
                        ProbeOutcome.Ok -> { probeOk = true; probeError = null }
                        else -> { probeOk = false; probeError = probeMessageFa(outcome) }
                    }
                }
            },
            enabled = testable && !probing,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("آزمون اتصال") }
        if (probing) {
            Spacer(Modifier.height(Spacing.S2))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.S2),
            ) {
                CircularProgressIndicator()
                Text("در حال آزمون…", style = MaterialTheme.typography.bodySmall)
            }
        }
        probeError?.let {
            Spacer(Modifier.height(Spacing.S2))
            // Already Persian prose from [probeMessageFa] — re-wording it through
            // `errorFa` here is what would strip the specific reason ("آدرس را
            // ذخیره کن") back down to a generic one.
            InlineError(it)
        }
        if (probeOk) {
            Spacer(Modifier.height(Spacing.S2))
            Text(
                "اتصال موفق بود",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (!testable) {
            Spacer(Modifier.height(Spacing.S1))
            Text(
                "برای آزمون، نشانی سرویس و نام مدل باید اول ذخیره شوند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The «حالت پیش‌فرض» chooser, replacing the old `FilterChip` row. */
@Composable
internal fun ModeSheet(
    current: AiMode,
    onPick: (AiMode) -> Unit,
    onDismiss: () -> Unit,
) {
    HamSheet(
        title = "حالت پیش‌فرض",
        onDismiss = onDismiss,
        onSave = onDismiss,
        saveLabel = null,
        dismissLabel = "بستن",
    ) {
        listOf(
            Triple(AiMode.NONE, "خاموش", "همیار خاموش است و چیزی پردازش نمی‌شود."),
            Triple(AiMode.LOCAL, "روی دستگاه", "حریم خصوصی کامل؛ نیاز به کلید و اینترنت ندارد."),
            Triple(AiMode.REMOTE, "روی سرور", "دقت بیشتر؛ جمله‌ها به سرویس انتخابی تو می‌رود."),
        ).forEach { (mode, label, note) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .hamPress(onClick = { onPick(mode) })
                    .padding(vertical = Spacing.S2),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (mode == current) FontWeight.Bold else FontWeight.Normal,
                    )
                    Text(
                        note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (mode == current) {
                    Switch(checked = true, onCheckedChange = { onPick(mode) })
                }
            }
            HorizontalDivider()
        }
    }
}
