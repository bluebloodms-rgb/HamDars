package com.hamdars.app.ui.screens.more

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
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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
    fun refresh() = controller.refresh()

    /** Null = saved; otherwise a Persian inline error to show. */
    fun setPassphrase(raw: String): String? = controller.setPassphrase(raw)
}

/**
 * «کار با مرورگر رایانه»: passphrase + toggle for the local web server
 * (port 51216). Sessions are memory-only: every (re)start needs a fresh
 * browser login. All strings are plain Persian — no transliterated jargon.
 */
@Composable
fun WebRemoteScreen(onBack: () -> Unit = {}, vm: WebRemoteVm = hiltViewModel()) {
    val st by vm.status.collectAsState()
    // P0: the status flow starts with its construction defaults, so without an
    // explicit refresh on entry a stored passphrase reads as "not set" (the
    // "passphrase lost" symptom) and the switch refuses to turn on.
    LaunchedEffect(Unit) { vm.refresh() }
    var pass by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var passError by remember { mutableStateOf<String?>(null) }
    var passSaved by remember { mutableStateOf(false) }
    var enableHint by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.S4),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onBack) { Text("برگشت") }
            Text("کار با مرورگر رایانه", style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(Modifier.height(Spacing.S2))
        Text(
            "وقتی روشن است، می‌توانی از مرورگر رایانه برنامه را ببینی و با آن کار کنی: " +
                "کارهای امروز، درس‌ها، عادت‌ها، چله، تمرکز، کارنامه و پشتیبان.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(Spacing.S3))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(Spacing.S3)) {
                SectionTitle("گذرواژه")
                OutlinedTextField(
                    value = pass,
                    onValueChange = {
                        pass = it
                        passError = null
                        passSaved = false
                    },
                    label = { Text("گذرواژه (۴ تا ۳۲ نویسه)") },
                    placeholder = { Text("یک جمله کوتاه که فقط خودت می‌دانی") },
                    singleLine = true,
                    isError = passError != null,
                    supportingText = {
                        Text(passError ?: "نویسه‌های فارسی و لاتین هر دو درست‌اند")
                    },
                    visualTransformation = if (showPass) VisualTransformation.None
                    else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showPass = !showPass }) {
                            Text(if (showPass) "پنهان" else "نمایش")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Spacing.S2))
                Row {
                    Button(onClick = {
                        val err = vm.setPassphrase(pass)
                        passError = err
                        passSaved = err == null
                        if (err == null) pass = ""
                    }) { Text("ذخیره گذرواژه") }
                }
                if (passSaved) {
                    Spacer(Modifier.height(Spacing.S1))
                    Text(
                        "گذرواژه ذخیره شد. نشست‌های قبلی باطل شدند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(Spacing.S2))
        if (st.storeError != null && !st.running) {
            Text(
                "گذرواژه ذخیره‌شده خوانده نشد؛ به همین دلیل روشن نمی‌شود. برنامه را ببند و دوباره باز کن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(Spacing.S1))
        }
        SwitchRow(label = if (st.running) "روشن است" else "خاموش است", checked = st.running, onChange = {
            if (it) {
                if (st.storeError != null) {
                    enableHint = true
                } else if (!st.hasPassphrase) {
                    enableHint = true
                } else {
                    enableHint = false
                    vm.start()
                }
            } else vm.stop()
        })
        if (enableHint && !st.running && st.storeError == null) {
            Spacer(Modifier.height(Spacing.S1))
            Text(
                "اول گذرواژه را ذخیره کن، بعد روشن کن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (st.running) {
            Spacer(Modifier.height(Spacing.S2))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Spacing.S3)) {
                    SectionTitle("هشدار امنیتی")
                    Text(
                        "ترافیک مرورگر روی شبکه محلی رمزنگاری نمی‌شود. " +
                            "فقط در شبکه خانگی مطمئن روشن نگه دار؛ " +
                            "در خوابگاه یا وای‌فای دانشگاه ممکن است نشانی و گذرواژه شنود شود. " +
                            "گذرواژه کوتاه + شبکه محلی یعنی فقط شبکه خانگی.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Spacer(Modifier.height(Spacing.S2))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Spacing.S3)) {
                    SectionTitle("نشانی مرورگر")
                    SelectionContainer {
                        Text(
                            "با کابل:\nhttp://localhost:${WebServer.DEFAULT_PORT}\n\n" +
                                (st.lanIp?.let { "با وای‌فای:\nhttp://$it:${WebServer.DEFAULT_PORT}" }
                                    ?: "وای‌فای پیدا نشد؛ فقط با کابل وصل شو"),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Spacer(Modifier.height(Spacing.S2))
                    Text(
                        "برای اتصال با کابل، اول روی رایانه این را بزن:\n" +
                            "adb forward tcp:${WebServer.DEFAULT_PORT} tcp:${WebServer.DEFAULT_PORT}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Spacing.S1))
                    Text(
                        "ورود مرورگر با همین گذرواژه است. " +
                            "پس از هر خاموش و روشن باید دوباره وارد شوی.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row {
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(onClick = { vm.stop() }) { Text("خاموش") }
                    }
                }
            }
            Spacer(Modifier.height(Spacing.S2))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Spacing.S3)) {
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
                    Spacer(Modifier.height(Spacing.S1))
                    Text(
                        "تلاش ناموفق: ${PersianDigits.num(st.failed401)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "پاسخ قفل موقت: ${PersianDigits.num(st.failed429)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (st.lockoutRemainingSec > 0) {
                        Text(
                            "قفل موقت: ${PersianDigits.num(st.lockoutRemainingSec.toInt())} ثانیه دیگر",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            Spacer(Modifier.height(Spacing.S2))
            Text(
                "تا وقتی روشن است، هر کس این نشانی و گذرواژه را داشته باشد می‌تواند برنامه‌ات را ببیند و تغییر بدهد. " +
                    "کارت که تمام شد، خاموشش کن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        } else {
            Spacer(Modifier.height(Spacing.S2))
            Text(
                "خاموش است و هیچ درگاهی باز نیست. برای شروع، اول گذرواژه بگذار بعد کلید بالا را روشن کن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
