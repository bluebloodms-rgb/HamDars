package com.hamdars.app.debug

import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.screens.ai.ModelPickerSheet
import com.hamdars.app.ui.screens.ai.ModelPickerState
import com.hamdars.app.ui.screens.ai.ProxySection
import com.hamdars.app.ui.screens.ai.ProxyUiState
import com.hamdars.app.ui.theme.HamdarsTheme
import com.hamdars.app.ui.theme.Spacing

/**
 * DEBUG-BUILDS-ONLY host for the AI settings sections that are otherwise only
 * reachable in REMOTE mode.
 *
 *   adb shell am start -n com.hamdars.app/.debug.AiProxyPreviewActivity \
 *     --es type socks|http|none
 *
 * The proxy section is correctly nested inside the remote block, because
 * `RemoteAiProvider` is its only consumer and LOCAL mode never touches the
 * network. That means verifying it on a device would mean switching the owner
 * into REMOTE mode — which requires accepting «رضایت استفاده از راه دور» on their
 * behalf, and that consent is a privacy decision the owner has to make
 * themselves (STATUS_FOR_REVIEW.md §4). So the section is rendered here instead,
 * under the real theme, with no state written.
 *
 * Release builds never merge this file.
 */
class AiProxyPreviewActivity : ComponentActivity() {

    private val typeState = androidx.compose.runtime.mutableStateOf("socks")

    /**
     * Read in onCreate, not in a field initializer: an Activity's fields run
     * during construction, which is before `attach()` has put the launching
     * intent in place, so `getIntent()` there returns null and the flag was
     * silently always false.
     */
    private var showPicker by mutableStateOf(false)
    private var pickerState by mutableStateOf<ModelPickerState>(ModelPickerState.Idle)

    private fun readState(i: Intent?): Pair<Boolean, ModelPickerState> {
        if (i?.getStringExtra("show") != "picker") return false to ModelPickerState.Idle
        val state = when (i.getStringExtra("state")) {
        "loading" -> ModelPickerState.Loading("در حال دریافت فهرست مدل‌ها…")
        "failed" -> ModelPickerState.Failed("پروکسی در دسترس نیست")
        "empty" -> ModelPickerState.Loaded(emptyList())
        else -> ModelPickerState.Loaded(
            listOf(
                com.hamdars.app.ai.model.ModelInfo(
                    id = "qwen2.5-coder:32b-instruct-q4_k_m",
                    ownedBy = "local",
                ),
                com.hamdars.app.ai.model.ModelInfo(
                    id = "gpt-4o",
                    name = "GPT-4o",
                    description = "مدل عمومی",
                    ownedBy = "openai",
                ),
                com.hamdars.app.ai.model.ModelInfo(
                    id = "llama-3.1-8b-instruct",
                    name = "Llama 3.1 8B",
                    description = "اجرای محلی",
                ),
            ),
        )
        }
        return true to state
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        typeState.value = intent?.getStringExtra("type") ?: "socks"
        val (picker, state) = readState(intent)
        showPicker = picker
        pickerState = state
        setContent {
            HamdarsTheme {
                Column(
                    Modifier
                        .fillMaxSize()
                        // The real page sits inside a padded Scaffold. Without
                        // this the preview clips its own text at both edges and
                        // the screenshot is worse evidence than the product.
                        .padding(horizontal = Spacing.S4)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (showPicker) {
                        ModelPickerSheet(
                            state = pickerState,
                            currentModel = "qwen2.5-coder:32b-instruct-q4_k_m",
                            onSelect = { },
                            onFetch = { },
                            onDismiss = { },
                        )
                    }
                    ProxySection(
                        state = ProxyUiState(
                            type = when (typeState.value) {
                                "http" -> com.hamdars.app.ai.proxy.ProxyType.HTTP
                                "none" -> com.hamdars.app.ai.proxy.ProxyType.NONE
                                else -> com.hamdars.app.ai.proxy.ProxyType.SOCKS
                            },
                            host = if (typeState.value == "none") "" else "127.0.0.1",
                            port = if (typeState.value == "none") "" else
                                if (typeState.value == "http") "8080" else "1080",
                            user = if (typeState.value == "http") "name" else "",
                            passSet = typeState.value == "http",
                            baseUrl = "http://192.168.1.10:1234/v1",
                        ),
                        onSave = { },
                    )
                }
            }
        }
    }
}
