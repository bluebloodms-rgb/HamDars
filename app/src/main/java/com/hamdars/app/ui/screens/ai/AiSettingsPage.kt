package com.hamdars.app.ui.screens.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.hamdars.app.ai.provider.AiMode
import com.hamdars.app.ui.kit.SectionLabel

/**
 * AI Settings page (AI execution doc §6 + §10).
 * Master switch (§6.1), remote endpoint + masked key + consent (§6.1/§10),
 * test-connection probe (§6.3), local placeholder (§4.3/§4.4),
 * privacy toggle (§8.1). Persian RTL, design-token spacing.
 */
@Composable
fun AiSettingsScreen(
    onBack: () -> Unit = {},
    vm: AiSettingsViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsState()
    var showConsent by remember { mutableStateOf(false) }

    Column(
        Modifier
            .padding(Spacing.S4)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("هوش مصنوعی", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(Spacing.S1))
        Text(
            "پیش‌فرض خاموش است. حالت روی دستگاه حریم خصوصی را حفظ می‌کند؛ " +
                "حالت از راه دور یک انتخاب آگاهانه‌ی شماست.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.S3))

        SectionLabel("حالت")
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S2)) {
            FilterChip(
                selected = ui.mode == AiMode.NONE,
                onClick = { vm.setMode(AiMode.NONE) },
                label = { Text("خاموش") },
            )
            FilterChip(
                selected = ui.mode == AiMode.LOCAL,
                onClick = { vm.setMode(AiMode.LOCAL) },
                label = { Text("روی دستگاه") },
            )
            FilterChip(
                selected = ui.mode == AiMode.REMOTE,
                onClick = {
                    if (!ui.consentOk) showConsent = true
                    else vm.setMode(AiMode.REMOTE)
                },
                label = { Text("از راه دور") },
            )
        }

        if (ui.mode == AiMode.REMOTE) {
            RemoteSection(ui = ui, vm = vm)
            if (vm.modelPicker) {
                ModelPickerSheet(
                    state = vm.modelState,
                    currentModel = ui.model,
                    onSelect = vm::applyModel,
                    onFetch = vm::fetchModels,
                    onDismiss = vm::closeModelPicker,
                )
            }
            ProxySection(
                state = ProxyUiState(
                    type = ui.proxyType,
                    host = ui.proxyHost,
                    port = ui.proxyPort,
                    user = ui.proxyUser,
                    passSet = ui.proxyPassSet,
                    baseUrl = ui.baseUrl,
                ),
                onSave = vm::saveProxy,
            )
        }
        if (ui.mode == AiMode.LOCAL) {
            LocalPlaceholder(ui = ui, vm = vm)
        }

        Spacer(Modifier.height(Spacing.S3))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("بازگشت")
        }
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
}
