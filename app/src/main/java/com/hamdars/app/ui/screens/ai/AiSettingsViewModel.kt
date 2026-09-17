package com.hamdars.app.ui.screens.ai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.ai.data.toEntity
import com.hamdars.app.ai.data.toUi
import com.hamdars.app.ai.provider.AiError
import com.hamdars.app.ai.provider.AiMode
import com.hamdars.app.ai.provider.AiProvider
import com.hamdars.app.ai.settings.AiSettingsRepository
import com.hamdars.app.ai.settings.ApiKeyStore
import com.hamdars.app.core.time.AppClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneOffset
import javax.inject.Inject

/**
 * AI Settings screen ViewModel (AI execution doc §6 + §10).
 * Master switch, endpoint save, masked API key state, consent version,
 * and the cancellable test-connection probe (§6.3).
 */
@HiltViewModel
class AiSettingsViewModel @Inject constructor(
    private val settings: AiSettingsRepository,
    private val clock: AppClock,
    private val aiProvider: AiProvider,
    private val keyStore: ApiKeyStore,
) : ViewModel() {

    data class Ui(
        val mode: AiMode = AiMode.NONE,
        val consentOk: Boolean = false,
        val baseUrl: String = "",
        val model: String = "",
        val keySet: Boolean = false,
        val sendCourseNames: Boolean = true,
    )

    val ui = combine(
        settings.observeSettings(), settings.observeRemoteConfig(),
    ) { s, c ->
        val su = s.toUi()
        val cu = c.toUi()
        Ui(
            mode = su.mode,
            consentOk = su.consentOk,
            baseUrl = cu.baseUrl,
            model = cu.model,
            keySet = keyStore.get() != null,
            sendCourseNames = cu.sendCourseNames,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Ui())

    var testResult: String? by mutableStateOf(null)
    var testing: Boolean by mutableStateOf(false)

    fun setMode(m: AiMode) {
        viewModelScope.launch { settings.setMode(m) }
    }

    fun acceptConsent() {
        viewModelScope.launch {
            settings.acceptConsent(clock.now().toEpochSecond(ZoneOffset.UTC) * 1000)
            settings.setMode(AiMode.REMOTE)
        }
    }

    fun saveEndpoint(baseUrl: String, model: String, sendCourseNames: Boolean) {
        val problem = com.hamdars.app.ai.provider.RemoteAiProvider.validateEndpoint(baseUrl)
        if (problem != null) {
            endpointError = endpointFa(problem)
            return
        }
        if (model.isBlank()) {
            endpointError = "نام مدل خالی است"
            return
        }
        endpointError = null
        viewModelScope.launch {
            val uiState = settings.remoteConfig().toUi()
            settings.saveRemoteConfig(
                uiState
                    .copy(
                        baseUrl = baseUrl.trim(),
                        model = model.trim(),
                        sendCourseNames = sendCourseNames,
                    ).toEntity(),
            )
        }
    }

    var endpointError: String? by mutableStateOf(null)
        private set

    var keyMessage: String? by mutableStateOf(null)
        private set

    fun saveKey(key: String, clear: Boolean) {
        viewModelScope.launch {
            keyMessage = try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    require(clear || key.isNotBlank())
                    keyStore.set(if (clear) null else key)
                }
                if (clear) "کلید حذف شد" else "کلید رمزگذاری و ذخیره شد"
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                "ذخیره کلید ناموفق بود؛ دوباره تلاش کن"
            }
        }
    }

    /** Test-connection (§6.3): tiny probe with the saved key, cancellable. */
    fun testConnection(result: (String) -> Unit, busy: (Boolean) -> Unit) {
        testJob?.cancel()
        busy(true)
        testJob = viewModelScope.launch {
            result(
                try {
                    val probe = com.hamdars.app.ai.provider.AiRequest(
                        capability = com.hamdars.app.ai.provider.AiCapability.NL_TASK_PARSE,
                        systemPrompt = "Reply with exactly: ok",
                        userPrompt = "ok",
                        maxTokens = 8,
                        timeoutMs = 20_000,
                    )
                    when (val out = aiProvider.complete(probe)) {
                        is com.hamdars.app.ai.provider.AiOutcome.Success -> "اتصال موفق بود ✅"
                        is com.hamdars.app.ai.provider.AiOutcome.Failure ->
                            "ناموفق: ${errorFa(out.error)}"
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    "لغو شد"
                } catch (e: Exception) {
                    "ناموفق: خطای شبکه"
                },
            )
            busy(false)
        }
    }

    fun cancelTest() {
        testJob?.cancel()
    }

    private var testJob: Job? = null
}

/** Persian text for endpoint validation failures (§5.4) — no raw English in the UI. */
internal fun endpointFa(p: com.hamdars.app.ai.provider.EndpointProblem): String = when (p) {
    com.hamdars.app.ai.provider.EndpointProblem.EMPTY -> "نشانی پایه خالی است"
    com.hamdars.app.ai.provider.EndpointProblem.BAD_SCHEME -> "نشانی باید با http:// یا https:// شروع شود"
    com.hamdars.app.ai.provider.EndpointProblem.BAD_HOST -> "نشانی معتبر نیست"
    com.hamdars.app.ai.provider.EndpointProblem.EXTRA_PARTS -> "نشانی نباید نام کاربری، عبارت جست‌وجو یا لنگر داشته باشد"
}

/** Persian mapping for every AiError (§5.3) — no raw English in the UI. */
internal fun errorFa(e: AiError): String = when (e) {
    AiError.NotConfigured -> "تنظیم نشده"
    AiError.ModelNotLoaded -> "مدل بارگذاری نشده"
    AiError.Oom -> "حافظه کافی نیست"
    AiError.Timeout -> "مهلت تمام شد"
    AiError.Network -> "خطای شبکه"
    AiError.Auth -> "کلید نامعتبر است (۴۰۱/۴۰۳)"
    AiError.RateLimited -> "محدودیت نرخ (۴۲۹) — کمی بعد تلاش کن"
    AiError.Server -> "خطای سرور (۵xx)"
    AiError.MalformedResponse -> "پاسخ نامعتبر بود"
    AiError.BlockedByPolicy -> "توسط سیاست امنیتی رد شد"
    AiError.Cancelled -> "لغو شد"
}
