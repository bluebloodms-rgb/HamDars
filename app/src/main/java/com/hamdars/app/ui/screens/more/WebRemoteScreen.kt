package com.hamdars.app.ui.screens.more

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.webremote.WebRemoteController
import com.hamdars.app.webremote.WebServer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class WebRemoteVm @Inject constructor(
    val controller: WebRemoteController,
) : ViewModel() {
    val status = controller.status
    fun start() = controller.start()
    fun stop() = controller.stop()
    fun setAutoStop(enabled: Boolean) = controller.setAutoStop(enabled)
}

/**
 * «کار با مرورگر رایانه»: toggle for the local web server (port 51216).
 * Shows both doors (USB via adb reverse + Wi-Fi) and the per-start access
 * token. All strings are plain Persian — no transliterated tech jargon.
 */
@Composable
fun WebRemoteScreen(onBack: () -> Unit = {}, vm: WebRemoteVm = hiltViewModel()) {
    val st by vm.status.collectAsState()
    val ctx = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onBack) { Text("برگشت") }
            Text("کار با مرورگر رایانه", style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "وقتی روشن است، می‌توانی از مرورگر رایانه برنامه را ببینی و با آن کار کنی: " +
                "کارهای امروز، درس‌ها، عادت‌ها، چله، تمرکز، کارنامه و پشتیبان.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(12.dp))
        SwitchRow(label = if (st.running) "روشن است" else "خاموش است", checked = st.running, onChange = {
            if (it) vm.start() else vm.stop()
        })
        if (st.running) {
            Spacer(Modifier.height(8.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    SectionTitle("هشدار امنیتی")
                    Text(
                        "ترافیک مرورگر روی شبکه محلی رمزنگاری نمی‌شود. " +
                            "فقط در شبکه خانگی مطمئن روشن نگه دار؛ " +
                            "در خوابگاه یا وای‌فای دانشگاه ممکن است نشانی و کلید شنود شود.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    SectionTitle("نشانی مرورگر")
                    SelectionContainer {
                        Text(
                            "با کابل:\nhttp://localhost:${WebServer.DEFAULT_PORT}\n\n" +
                                (st.lanIp?.let { "با وای‌فای:\nhttp://$it:${WebServer.DEFAULT_PORT}" }
                                    ?: "وای‌فای پیدا نشد؛ فقط با کابل وصل شو"),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "برای اتصال با کابل، اول روی رایانه این را بزن:\n" +
                            "adb forward tcp:${WebServer.DEFAULT_PORT} tcp:${WebServer.DEFAULT_PORT}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    SectionTitle("کلید دسترسی")
                    SelectionContainer {
                        Text(
                            st.token ?: "—",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Row {
                        OutlinedButton(onClick = {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("hamdars", st.token ?: ""))
                            copied = true
                        }) { Text(if (copied) "کپی شد" else "کپی") }
                        Spacer(Modifier.weight(1f))
                        Button(onClick = { vm.stop() }) { Text("خاموش") }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "این کلید را در مرورگر وارد کن. با خاموش کردن، کلید می‌سوزد و دفعه‌ی بعد یکی تازه ساخته می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    SectionTitle("نگه‌داری خودکار")
                    SwitchRow(
                        label = "خاموشی خودکار پس از ۳۰ دقیقه بدون فعالیت",
                        checked = st.autoStopEnabled,
                        onChange = { vm.setAutoStop(it) },
                    )
                    Text(
                        if (st.autoStopEnabled) {
                            val minutes = ((st.remainingMs ?: 30L * 60 * 1000) / 60_000L).toInt()
                            "خاموشی خودکار تا ${PersianDigits.num(minutes)} دقیقه دیگر"
                        } else {
                            "خاموشی خودکار خاموش است"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "تلاش ناموفق: ${PersianDigits.num(st.failed401)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "تا وقتی روشن است، هر کس این نشانی و کلید را داشته باشد می‌تواند برنامه‌ات را ببیند و تغییر بدهد. " +
                    "کارت که تمام شد، خاموشش کن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        } else {
            Spacer(Modifier.height(8.dp))
            Text(
                "خاموش است و هیچ درگاهی باز نیست. برای شروع، کلید بالا را روشن کن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
