package com.hamdars.app.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        typeState.value = intent?.getStringExtra("type") ?: "socks"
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
