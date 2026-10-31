package com.hamdars.app.ui.screens.ai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.ai.data.toEntity
import com.hamdars.app.ai.data.toUi
import com.hamdars.app.ai.provider.AiError
import com.hamdars.app.ai.provider.probeMessageFa
import com.hamdars.app.ai.provider.EndpointSubmit
import com.hamdars.app.ai.provider.resolveEndpointSubmit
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
    private val proxyStore: com.hamdars.app.ai.proxy.ProxyStore,
    private val modelFetcher: com.hamdars.app.ai.model.ModelFetcher,
    private val modelStore: com.hamdars.app.ai.provider.local.ModelFileStore,
    private val connectionProbe: com.hamdars.app.ai.provider.ConnectionProbe,
    @dagger.hilt.android.qualifiers.ApplicationContext private val appCtx: android.content.Context,
) : ViewModel() {

    data class Ui(
        val mode: AiMode = AiMode.NONE,
        val consentOk: Boolean = false,
        val baseUrl: String = "",
        val model: String = "",
        val keySet: Boolean = false,
        val sendCourseNames: Boolean = true,
        val proxyType: com.hamdars.app.ai.proxy.ProxyType =
            com.hamdars.app.ai.proxy.ProxyType.NONE,
        val proxyHost: String = "",
        val proxyPort: String = "",
        val proxyUser: String = "",
        /** True when a proxy password is already stored; the value is never shown. */
        val proxyPassSet: Boolean = false,
        val local: com.hamdars.app.ai.data.AiLocalModel =
            com.hamdars.app.ai.data.AiLocalModel(),
        val freeBytes: Long = 0L,
    )

    val ui = combine(
        settings.observeSettings(), settings.observeRemoteConfig(),
        settings.observeLocalModel(),
    ) { s, c, l ->
        val su = s.toUi()
        val cu = c.toUi()
        Ui(
            mode = su.mode,
            consentOk = su.consentOk,
            baseUrl = cu.baseUrl,
            model = cu.model,
            keySet = keyStore.get() != null,
            sendCourseNames = cu.sendCourseNames,
            // The proxy is read imperatively rather than observed: it lives in an
            // encrypted prefs file, not a Room table, so there is no Flow to
            // combine in. It only changes on this screen.
            proxyType = runCatching { proxyStore.get().type }.getOrDefault(
                com.hamdars.app.ai.proxy.ProxyType.NONE,
            ),
            proxyHost = runCatching { proxyStore.get().host }.getOrDefault(""),
            proxyPort = runCatching { proxyStore.get().port }.getOrDefault(0)
                .let { if (it == 0) "" else it.toString() },
            proxyUser = runCatching { proxyStore.get().user }.getOrDefault(""),
            proxyPassSet = runCatching { proxyStore.get().password.isNotBlank() }
                .getOrDefault(false),
            local = l,
            freeBytes = runCatching { modelStore.freeBytes() }.getOrDefault(0L),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Ui())

    var testResult: String? by mutableStateOf(null)
    var testing: Boolean by mutableStateOf(false)

    fun setMode(m: AiMode) {
        viewModelScope.launch { settings.setMode(m) }
    }

    /**
     * Saves the proxy. An empty password field means "keep the stored one", so
     * the user is not forced to retype it on every edit — the same pattern the
     * API key field uses.
     */
    fun saveProxy(draft: com.hamdars.app.ai.proxy.ProxySettings) {
        val problem = com.hamdars.app.ai.proxy.ProxyConfig.validate(draft)
        if (problem != null) {
            proxyError = com.hamdars.app.ai.proxy.ProxyConfig.problemFa(problem)
            return
        }
        proxyError = null
        val existing = proxyStore.get()
        proxyStore.set(
            draft.copy(
                password = draft.password.ifBlank { existing.password },
            ),
        )
    }

    var proxyError: String? by mutableStateOf(null)

    /**
     * Toggles the course-names privacy switch straight from the settings list.
     *
     * Separate from [saveEndpoint] because the switch has to work on its own: the
     * privacy toggle is the one control in this screen a user may flip without
     * having set up an endpoint at all, and making it require a "ذخیره اتصال"
     * round trip first meant the toggle looked dead.
     */
    fun setSendCourseNames(enabled: Boolean) {
        viewModelScope.launch {
            val current = settings.remoteConfig().toUi()
            settings.saveRemoteConfig(current.copy(sendCourseNames = enabled).toEntity())
        }
    }

    /**
     * «آزمون اتصال» — the full real path, against the **draft** proxy.
     *
     * Deliberately not [testConnection], which routes through `AiRouter` and so
     * reports on the *saved* mode and the *saved* proxy: it could not answer the
     * question a settings screen is asked, which is whether what you just typed
     * works. Returns an [AiError] rather than a Persian string so `errorFa` stays
     * the single place an AI error is worded — the user sees the same wording the
     * chat path would show.
     */
    suspend fun probeConnection(
        baseUrl: String,
        model: String,
        draftProxy: com.hamdars.app.ai.proxy.ProxySettings?,
    ): com.hamdars.app.ai.provider.ProbeOutcome =
        connectionProbe.probe(baseUrl, model, draftProxy)

    // ---- model picker ----

    var modelPicker by mutableStateOf(false)
        private set

    var modelState by mutableStateOf<ModelPickerState>(ModelPickerState.Idle)
        private set

    fun openModelPicker() {
        modelPicker = true
        if (modelState is ModelPickerState.Idle) fetchModels()
    }

    fun closeModelPicker() {
        modelPicker = false
    }

    /**
     * Fetches `{baseUrl}/models` with the stored key and the stored proxy.
     *
     * The chosen id is written straight into `ai_remote_config.model` — the column
     * that already exists for it — so **no schema change and no new persistence**
     * are involved. The list itself is session state only: the acceptance
     * criterion that the *selection* persists is met by that column, and caching
     * a list that goes stale the moment the provider changes would be worse than
     * refetching.
     */
    fun fetchModels() {
        val key = keyStore.get()
        modelState = ModelPickerState.Loading("در حال دریافت فهرست مدل‌ها…")
        viewModelScope.launch {
            val url = settings.remoteConfig().baseUrl
            if (url.isBlank() || key.isNullOrBlank()) {
                modelState = ModelPickerState.Failed(
                    errorFa(
                        if (url.isBlank()) {
                            com.hamdars.app.ai.provider.AiError.BadEndpoint
                        } else {
                            com.hamdars.app.ai.provider.AiError.Auth
                        },
                    ),
                )
                return@launch
            }
            modelState = when (val r = modelFetcher.fetch(url, key)) {
                is com.hamdars.app.ai.model.ModelFetchResult.Ok ->
                    ModelPickerState.Loaded(r.models)
                is com.hamdars.app.ai.model.ModelFetchResult.Failed ->
                    ModelPickerState.Failed(errorFa(r.error))
            }
        }
    }

    /** Applies a picked model to the endpoint row and closes the sheet. */
    fun applyModel(model: com.hamdars.app.ai.model.ModelInfo) {
        viewModelScope.launch {
            val current = settings.remoteConfig()
            settings.saveRemoteConfig(current.copy(model = model.id))
        }
        closeModelPicker()
    }

    fun acceptConsent() {
        viewModelScope.launch {
            settings.acceptConsent(clock.now().toEpochSecond(ZoneOffset.UTC) * 1000)
            settings.setMode(AiMode.REMOTE)
        }
    }

    /**
     * Saves or CLEARS the remote endpoint.
     *
     * The clear path exists because a wrong address used to be overwritable but
     * not removable: [resolveEndpointSubmit] decides which this is, and an empty
     * form is a legitimate "forget it" request whenever the AI is not relying on a
     * remote endpoint (LOCAL or NONE). Crucially, **the mode is never touched
     * here** — clearing the endpoint must not silently switch the app off or on, so
     * the mode lives in a different row (`ai_settings`) and this only ever writes
     * `ai_remote_config`.
     */
    fun saveEndpoint(baseUrl: String, model: String, sendCourseNames: Boolean) {
        endpointError = null
        // The current mode is a suspend read, so the whole decision happens on the
        // ViewModel's scope. Nothing here touches the mode row regardless of the
        // outcome.
        viewModelScope.launch {
            when (val decision = resolveEndpointSubmit(baseUrl, model, settings.mode())) {
                is EndpointSubmit.Rejected -> {
                    endpointError = endpointFa(decision.problem)
                    return@launch
                }

                EndpointSubmit.Clear -> {
                    clearedEndpoint = true
                    settings.saveRemoteConfig(
                        settings.remoteConfig().toUi()
                            .copy(baseUrl = "", model = "")
                            .toEntity(),
                    )
                }

                is EndpointSubmit.Save -> {
                    clearedEndpoint = false
                    val uiState = settings.remoteConfig().toUi()
                    settings.saveRemoteConfig(
                        uiState
                            .copy(
                                baseUrl = decision.baseUrl,
                                model = decision.model,
                                sendCourseNames = sendCourseNames,
                            ).toEntity(),
                    )
                }
            }
        }
    }

    /** True after a successful clear, so the form can show a confirmation. */
    var clearedEndpoint: Boolean by mutableStateOf(false)
        private set

    /**
     * The «پاک‌کردن آدرس» action. Blanks both fields and clears the stored row in
     * one call, so the on-screen state and the persisted state cannot disagree.
     *
     * Refused in REMOTE for the same reason a blank submit is: the app would be in
     * a mode it cannot work in, and silently doing nothing would be worse than
     * saying so.
     */
    fun clearEndpoint() {
        viewModelScope.launch {
            if (settings.mode() == AiMode.REMOTE) {
                endpointError =
                    "برای پاک‌کردن آدرس، اول حالت هوش مصنوعی را خاموش یا روی دستگاه بگذار"
                return@launch
            }
            clearedEndpoint = true
            settings.saveRemoteConfig(
                settings.remoteConfig().toUi()
                    .copy(baseUrl = "", model = "")
                    .toEntity(),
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
    /**
     * «تست اتصال» on the main settings screen.
     *
     * ## Why this no longer routes through `aiProvider`
     *
     * On 2026-09-29 the owner typed an endpoint into the field next to this button
     * and tapped it, and got an instant «خطای شبکه». `ai_history` logged the attempt
     * as `errorKind='Network'` in **`elapsedMs=9`**. The cause was two bugs stacked:
     *
     *  1. this called `aiProvider.complete()`, which reads the **SAVED** config from
     *     the database, so the address in the field the user was looking at was
     *     never tested at all; and
     *  2. a blank saved endpoint came back from that path as `AiError.Network`,
     *     so an unconfigured app blamed the network.
     *
     * So the typed [baseUrl] and [model] are passed in and probed directly. A test
     * button that ignores the box above it is worse than no test button.
     */
    fun testConnection(
        baseUrl: String,
        model: String,
        result: (String) -> Unit,
        busy: (Boolean) -> Unit,
    ) {
        testJob?.cancel()
        busy(true)
        testJob = viewModelScope.launch {
            result(
                try {
                    // The probe owns the failure wording, so the settings screen and
                    // the proxy sub-screen cannot disagree about what went wrong.
                    probeMessageFa(
                        connectionProbe.probe(baseUrl, model, proxyStore.get()),
                    )
                } catch (e: kotlinx.coroutines.CancellationException) {
                    "لغو شد"
                } catch (e: Exception) {
                    "ناموفق: خطای نامشخص"
                },
            )
            busy(false)
        }
    }

    fun cancelTest() {
        testJob?.cancel()
    }

    private var testJob: Job? = null

    var localMessage: String? by mutableStateOf(null)
        private set
    var localBusy: Boolean by mutableStateOf(false)
        private set
    private var importJob: Job? = null

    /** SAF import (§4.3, required path for Iran): copy + sha256 verify + READY. */
    fun importModel(uri: android.net.Uri) {
        importJob?.cancel()
        localBusy = true
        localMessage = null
        importJob = viewModelScope.launch {
            try {
                val (name, size) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    copyToTemp(uri)
                }
                if (size <= 0L) {
                    localMessage = "فایل خالی است"
                } else if (!modelStore.hasSpace(size)) {
                    tempFile(name).delete()
                    localMessage = "فضای کافی نیست"
                } else {
                    // BUG-015: hash the file BEFORE installing, then verify the
                    // rename against that hash — the import defines the expected
                    // digest that verifyLocalModel() re-checks at every startup.
                    val sha = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        com.hamdars.app.ai.provider.local.ModelFileStore.sha256Of(tempFile(name))
                    }
                    settings.saveLocalModel(
                        com.hamdars.app.ai.data.AiLocalModel(
                            displayName = name,
                            fileName = DEFAULT_MODEL_FILE,
                            expectedSha256 = sha,
                            sizeBytes = size,
                            status = "VERIFYING",
                        ),
                    )
                    val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        modelStore.verifyAndInstall(tempFile(name), DEFAULT_MODEL_FILE, sha)
                    }
                    tempFile(name).delete()
                    settings.saveLocalModel(
                        settings.localModel().copy(
                            status = if (ok) "READY" else "FAILED",
                            sizeBytes = if (ok) size else 0L,
                        ),
                    )
                    localMessage = if (ok) "مدل نصب شد ✔" else "فایل مدل خراب است"
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                localMessage = "نصب مدل ناموفق بود"
            } finally {
                localBusy = false
            }
        }
    }

    fun cancelImport() {
        importJob?.cancel()
        localBusy = false
    }

    fun deleteModel() {
        viewModelScope.launch {
            val m = settings.localModel()
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                if (m.fileName.isNotBlank()) modelStore.deleteModel(m.fileName)
            }
            settings.saveLocalModel(com.hamdars.app.ai.data.AiLocalModel())
            localMessage = "مدل حذف شد"
        }
    }

    private fun tempFile(name: String): java.io.File =
        java.io.File(appCtx.cacheDir, "model_$name.part")

    private fun copyToTemp(uri: android.net.Uri): Pair<String, Long> {
        val resolver = appCtx.contentResolver
        var name = "model.task"
        runCatching {
            resolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx)?.takeIf { it.isNotBlank() }?.let { name = it }
            }
        }
        val tmp = tempFile(name)
        resolver.openInputStream(uri)?.use { input ->
            tmp.outputStream().use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("open failed")
        return name to tmp.length()
    }

    companion object {
        const val DEFAULT_MODEL_FILE = "model.task"
    }
}

/** Persian text for endpoint validation failures (§5.4) — no raw English in the UI. */
internal fun endpointFa(p: com.hamdars.app.ai.provider.EndpointProblem): String = when (p) {
    com.hamdars.app.ai.provider.EndpointProblem.EMPTY -> "نشانی پایه خالی است"
    com.hamdars.app.ai.provider.EndpointProblem.BAD_SCHEME -> "نشانی باید با http:// یا https:// شروع شود"
    com.hamdars.app.ai.provider.EndpointProblem.BAD_HOST -> "نشانی معتبر نیست"
    com.hamdars.app.ai.provider.EndpointProblem.EXTRA_PARTS -> "نشانی نباید نام کاربری، عبارت جست‌وجو یا لنگر داشته باشد"
    // Names the field that is actually empty. The URL and the model are two
    // different boxes on the same screen; blaming the wrong one is the bug.
    com.hamdars.app.ai.provider.EndpointProblem.MODEL_BLANK ->
        "نام مدل وارد نشده. نام مدل را بنویس یا از «انتخاب از فهرست مدل‌های سرویس» یکی را برگزین."
}

/** Persian mapping for every AiError (§5.3) — no raw English in the UI. */
/** The canonical Persian text lives with [AiError] so the probe and the UI agree. */
internal fun errorFa(e: AiError): String = com.hamdars.app.ai.provider.aiErrorFa(e)
