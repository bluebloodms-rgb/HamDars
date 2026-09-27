package com.hamdars.app.ui.screens.ai

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.hamdars.app.ai.provider.AiMode
import com.hamdars.app.ai.proxy.ProxySettings
import com.hamdars.app.ui.kit.ham.HamCard
import com.hamdars.app.ui.kit.SectionLabel
import com.hamdars.app.ui.theme.Spacing

/**
 * AI Settings, laid out as a **settings list** against mockup
 * `19-ai-settings.html`: labelled groups of value-rows, not stacked cards.
 *
 * This is the user-facing half of D1/D2. Before it, the model fetch and the proxy
 * existed but were two `OutlinedTextField`s and a `FilterChip` row in a long
 * scroll — technically reachable, invisible in practice.
 *
 * Nothing was removed to get here. The mode selector became the «حالت پیش‌فرض»
 * row the mockup shows, but it still offers خاموش / روی دستگاه / از راه دور; the
 * endpoint, the API key, consent and the on-device model import all still live,
 * each in the group where it belongs.
 *
 * ## RTL elements checked
 *
 * 1. **Chevrons point LEFT, deliberately not `AutoMirrored`.** The mockup's
 *    `chevron_left` is a *forward* affordance: in an RTL list the row's end is the
 *    physical left and that is where a sub-screen opens. An AutoMirrored
 *    `KeyboardArrowLeft` mirrors into a right-pointing chevron under forced RTL —
 *    pointing backwards. This was the one real RTL bug the first render had, and
 *    a screenshot alone would not have caught it: a chevron facing the wrong way
 *    still looks exactly like a chevron. See the note on `SettingRow`.
 * 2. **Value alignment** — each row's value is in the `trailing` slot, so in forced
 *    RTL it sits on the *left*, away from the label on the right, which is what
 *    the mockup draws.
 * 3. **No `Alignment.CenterEnd`** anywhere (the trap that put Today's margin rule
 *    on the wrong side and still looked plausible in a screenshot).
 * 4. **start/end padding only** — every pad comes from `Spacing`.
 * 5. **The «هشدار» line under the proxy group** is a full-width row with a leading
 *    warning icon, so it reads icon-then-text from the right, as in the mockup.
 * 6. **Reading order of the groups** is top-to-bottom: اتصال، مدل، پروکسی، رفتار.
 * 7. **The switch is `trailing`** (physical left in RTL), matching the mockup's
 *    right-aligned label / left-aligned switch rows.
 */
@Composable
fun AiSettingsScreen(
    onBack: () -> Unit = {},
    vm: AiSettingsViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsState()
    var showConsent by remember { mutableStateOf(false) }
    var proxyOpen by remember { mutableStateOf(false) }
    var modeOpen by remember { mutableStateOf(false) }

    Column(
        Modifier
            .padding(Spacing.S4)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("تنظیمات هوش مصنوعی", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(Spacing.S1))
        Text(
            "کنترل اتصال و مدل همیار",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // ---- the master switch, the one card the mockup gives its own header ----
        Spacer(Modifier.height(Spacing.S3))
        HamCard(modifier = Modifier.fillMaxWidth()) {
            SettingRow(
                title = "اتصال به همیار",
                subtitle = "پردازش درخواست‌های گفتگو و پیشنهادها",
                trailing = {
                    Switch(
                        checked = ui.mode != AiMode.NONE,
                        onCheckedChange = { on ->
                            if (!on) {
                                vm.setMode(AiMode.NONE)
                            } else if (ui.mode == AiMode.NONE) {
                                modeOpen = true
                            }
                        },
                    )
                },
            )
        }

        // ---- مدل ----
        SectionLabel("مدل")
        HamCard(modifier = Modifier.fillMaxWidth(), contentPadding = SettingGroupPadding) {
            SettingRow(
                title = "انتخاب مدل",
                subtitle = modelSubtitle(ui),
                onClick = { vm.openModelPicker() },
                trailing = {
                    TextButtonish("دریافت فهرست مدل‌ها") { vm.openModelPicker() }
                },
            )
        }
        if (vm.modelPicker) {
            ModelPickerSheet(
                state = vm.modelState,
                currentModel = ui.model,
                onSelect = vm::applyModel,
                onFetch = vm::fetchModels,
                onDismiss = vm::closeModelPicker,
            )
        }

        // ---- پروکسی ----
        SectionLabel("پروکسی")
        HamCard(modifier = Modifier.fillMaxWidth(), contentPadding = SettingGroupPadding) {
            SettingRow(
                title = "استفاده از پروکسی",
                subtitle = "برای اتصال به سرویس هوش مصنوعی",
                trailing = {
                    Switch(
                        checked = ui.proxyType != com.hamdars.app.ai.proxy.ProxyType.NONE,
                        onCheckedChange = { on ->
                            if (on) {
                                proxyOpen = true
                            } else {
                                vm.saveProxy(
                                    ProxySettings(type = com.hamdars.app.ai.proxy.ProxyType.NONE),
                                )
                            }
                        },
                    )
                },
            )
            if (ui.proxyType != com.hamdars.app.ai.proxy.ProxyType.NONE) {
                SettingRow(
                    title = "نوع",
                    value = proxyTypeFa(ui.proxyType),
                    onClick = { proxyOpen = true },
                )
                SettingRow(
                    title = "آدرس میزبان",
                    value = ui.proxyHost.ifBlank { "—" },
                    onClick = { proxyOpen = true },
                )
                SettingRow(
                    title = "درگاه",
                    value = ui.proxyPort.ifBlank { "—" },
                    onClick = { proxyOpen = true },
                )
                Spacer(Modifier.height(Spacing.S2))
                OutlinedButton(
                    onClick = { proxyOpen = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.S2)
                        .padding(bottom = Spacing.S2),
                ) { Text("آزمون اتصال") }
            }
        }
        if (ui.proxyType == com.hamdars.app.ai.proxy.ProxyType.HTTP) {
            Spacer(Modifier.height(Spacing.S1))
            WarningLine(
                "هشدار: اتصال HTTP رمزنگاری نشده است. برای شبکهٔ نامطمئن از پروکسی امن استفاده کن.",
            )
        }

        // ---- رفتار ----
        SectionLabel("رفتار")
        HamCard(modifier = Modifier.fillMaxWidth(), contentPadding = SettingGroupPadding) {
            SettingRow(
                title = "یادگیری از داده‌های برنامه",
                subtitle = "فقط داده‌های لازم برای پاسخ و پیشنهاد",
                trailing = {
                    Switch(
                        checked = ui.sendCourseNames,
                        onCheckedChange = { vm.setSendCourseNames(it) },
                    )
                },
            )
            SettingRow(
                title = "حالت پیش‌فرض",
                value = modeFa(ui.mode),
                onClick = { modeOpen = true },
            )
        }

        // ---- endpoint, key, on-device model ----
        RemoteSection(ui = ui, vm = vm)
        if (ui.mode == AiMode.LOCAL) {
            LocalPlaceholder(ui = ui, vm = vm)
        }

        Spacer(Modifier.height(Spacing.S3))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("بازگشت")
        }
        Spacer(Modifier.height(Spacing.S4))
    }

    if (showConsent) {
        ConsentDialog(
            onDismiss = { showConsent = false },
            onAccept = {
                vm.acceptConsent()
                showConsent = false
            },
        )
    }
    if (proxyOpen) {
        ProxySubScreen(
            state = ProxyUiState(
                type = ui.proxyType,
                host = ui.proxyHost,
                port = ui.proxyPort,
                user = ui.proxyUser,
                passSet = ui.proxyPassSet,
                baseUrl = ui.baseUrl,
                model = ui.model,
            ),
            onDismiss = { proxyOpen = false },
            onSave = { draft ->
                vm.saveProxy(draft)
                proxyOpen = false
            },
            probe = vm::probeConnection,
        )
    }
    if (modeOpen) {
        ModeSheet(
            current = ui.mode,
            onPick = { m ->
                if (m == AiMode.REMOTE && !ui.consentOk) {
                    showConsent = true
                } else {
                    vm.setMode(m)
                }
                modeOpen = false
            },
            onDismiss = { modeOpen = false },
        )
    }
}

/** «مدل فعلی: X», or a prompt when none is chosen yet. */
private fun modelSubtitle(ui: AiSettingsViewModel.Ui): String =
    if (ui.model.isBlank()) "هنوز مدلی انتخاب نشده" else "مدل فعلی: ${ui.model}"

internal fun proxyTypeFa(t: com.hamdars.app.ai.proxy.ProxyType): String = when (t) {
    com.hamdars.app.ai.proxy.ProxyType.NONE -> "بدون پروکسی"
    com.hamdars.app.ai.proxy.ProxyType.HTTP -> "HTTP"
    com.hamdars.app.ai.proxy.ProxyType.SOCKS -> "SOCKS5"
}

internal fun modeFa(m: AiMode): String = when (m) {
    AiMode.NONE -> "خاموش"
    AiMode.LOCAL -> "روی دستگاه"
    AiMode.REMOTE -> "روی سرور"
}
