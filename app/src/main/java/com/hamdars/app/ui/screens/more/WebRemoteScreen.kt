package com.hamdars.app.ui.screens.more

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.hamdars.app.webremote.StoreUnreadable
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
    fun refresh() = controller.refresh()
    fun setAutoStop(on: Boolean) {
        controller.autoStopOn = on
        controller.refresh()
    }

    /** Returns a Persian error message, or null on success. */
    fun setPassphrase(raw: String): String? = try {
        controller.setPassphrase(raw)
        null
    } catch (e: IllegalArgumentException) {
        e.message ?: "گذرواژه نامعتبر است"
    } catch (e: StoreUnreadable) {
        "ذخیره گذرواژه ممکن نشد"
    } catch (e: Exception) {
        "خطای ناشناخته"
    }

    fun clearPassphrase() = controller.clearPassphrase()
}

/**
 * «کار با مرورگر رایانه»: passphrase-gated local web server (port 51216).
 * The passphrase is user-chosen and never displayed back; sessions are
 * memory-only and die with stop. All strings are plain Persian.
 */
@Composable
fun WebRemoteScreen(onBack: () -> Unit = {}, vm: WebRemoteVm = hiltViewModel()) {
    val st by vm.status.collectAsState()
    var pass by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { vm.refresh() }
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
        if (st.storeBroken) {
            Spacer(Modifier.height(8.dp))
            Text(
                "خطای امنیتی؛ خواندن گذرواژه ممکن نشد. دسترسی با مرورگر خاموش ماند.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        st.error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(12.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                SectionTitle(if (st.hasPassphrase) "تغییر گذرواژه" else "تنظیم گذرواژه")
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it; formError = null },
                    label = { Text("گذرواژه (۴ تا ۳۲ نویسه)") },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                formError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(8.dp))
                Row {
                    Button(onClick = {
                        formError = vm.setPassphrase(pass)
                        if (formError == null) pass = ""
                    }) { Text(if (st.hasPassphrase) "تغییر" else "ذخیره") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { showPass = !showPass }) {
                        Text(if (showPass) "پنهان" else "نمایش")
                    }
                    if (st.hasPassphrase) {
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(onClick = { vm.clearPassphrase(); pass = "" }) { Text("حذف") }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "با تغییر گذرواژه، همه نشست‌های باز می‌سوزند و شمارش تلاش ناموفق صفر می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        SwitchRow(
            label = if (st.running) "روشن است" else "خاموش است",
            checked = st.running,
            enabled = st.hasPassphrase && !st.storeBroken,
            onChange = { if (it) vm.start() else vm.stop() },
        )
        SwitchRow(
            label = "خاموشی خودکار پس از ۳۰ دقیقه بی‌کار بودن",
            checked = st.autoStopOn,
            onChange = { vm.setAutoStop(it) },
        )
        if (st.running) {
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
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "در مرورگر، گذرواژه را وارد کن تا وارد شوی. " +
                            (st.autoStopRemainingMs?.let { "خاموشی خودکار تا ${it / 60000} دقیقه." } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "تلاش ناموفق: ${st.failedLogins + st.unauth401}" +
                            (if (st.limited429 > 0) " (محدودشده: ${st.limited429})" else "") +
                            (if (st.locked) " — قفل موقت" else ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "ترافیک رمزنگاری نمی‌شود؛ فقط در شبکه خانگی مورداعتماد روشن کن. " +
                    "در شبکه‌های اشتراکی ممکن است گذرواژه شنود شود. " +
                    "هر کس نشانی و گذرواژه را داشته باشد می‌تواند برنامه‌ات را ببیند و تغییر بدهد. " +
                    "کارت که تمام شد، خاموشش کن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        } else {
            Spacer(Modifier.height(8.dp))
            Text(
                "خاموش است و هیچ درگاهی باز نیست.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
