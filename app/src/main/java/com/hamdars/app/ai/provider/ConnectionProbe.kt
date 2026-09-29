package com.hamdars.app.ai.provider

import com.google.gson.Gson
import com.hamdars.app.ai.http.CappedHttp
import com.hamdars.app.ai.proxy.ProxyConfig
import com.hamdars.app.ai.proxy.ProxySettings
import com.hamdars.app.ai.settings.ApiKeyStore
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The result of «آزمون اتصال», distinguishing **which step** failed.
 *
 * ## Why this is not just an `AiError`
 *
 * Found on the owner's live configuration on 2026-09-29: they typed an endpoint and
 * tapped «آزمون اتصال», got an instant «خطای شبکه», and could not tell that nothing
 * had been dialled. `ai_history` recorded the attempt as `errorKind='Network'` in
 * **`elapsedMs=9`** — nine milliseconds is not a network failure, it is the app
 * refusing before it opened a socket, and the refusal was wearing the network's
 * clothes.
 *
 * Two separate causes, both fixed here:
 *
 *  1. **The test read the SAVED endpoint, not the typed one.** Both affordances passed
 *     `ui.baseUrl` — the stored value, which was blank — so the probe validated an empty
 *     string. Typing an address changed nothing about what was tested.
 *  2. **A blank endpoint was reported as `AiError.Network`.** In an RTL-first app that
 *     sends the user to debug their Wi-Fi for a settings problem.
 *
 * So the outcome is a sealed type: an address problem, a key problem and a proxy problem
 * are all *nameable*, and only a genuine transport failure is reported as one. The
 * Persian text for each lives in [probeMessageFa] so it is worded in exactly one place.
 */
sealed interface ProbeOutcome {
    /** Everything worked: the proxy, the key and the endpoint all answered. */
    data object Ok : ProbeOutcome

    /** No address was given. Names the field rather than blaming the network. */
    data object EndpointBlank : ProbeOutcome

    /** An address was given but it is not usable. [problem] says why, in Persian. */
    data class EndpointInvalid(val problem: EndpointProblem) : ProbeOutcome

    /** No model name, so there is nothing to ask. */
    data object ModelBlank : ProbeOutcome

    /** No API key stored. */
    data object KeyMissing : ProbeOutcome

    /** A proxy was configured but cannot be built (e.g. SOCKS5 with credentials). */
    data class ProxyUnusable(val problem: com.hamdars.app.ai.proxy.ProxyProblem) : ProbeOutcome

    /** The request was dialled and failed. [error] is the transport-level reason. */
    data class Failed(val error: AiError) : ProbeOutcome
}

/**
 * The canonical Persian text for an [AiError].
 *
 * Moved here from the settings ViewModel so the probe's wording and the chat's
 * wording are the SAME string. A second copy of this table is a second set of
 * messages that can drift, and the drift only shows up as "the settings screen and
 * the chat screen disagree about what went wrong".
 */
/** The [AiError] inside a failure, or null when this outcome was a success. */
fun AiOutcome.failureOrNull(): AiError? = when (this) {
    is AiOutcome.Failure -> error
    is AiOutcome.Success -> null
}

fun aiErrorFa(e: AiError): String = when (e) {
    AiError.NotConfigured -> "تنظیم نشده"
    AiError.ModelNotLoaded -> "مدل بارگذاری نشده"
    AiError.Oom -> "حافظه کافی نیست"
    AiError.Timeout -> "مهلت تمام شد"
    AiError.Network -> "خطای شبکه"
    AiError.Tls -> "ارتباط امن برقرار نشد؛ گواهی امنیتی سایت معتبر نیست"
    AiError.Proxy -> "پروکسی در دسترس نیست"
    AiError.BadEndpoint -> "آدرس یا نام مدل درست نیست (۴۰۴)"
    AiError.Redirected -> "این آدرس منتقل می‌شود؛ آدرس نهایی را وارد کن"
    AiError.Auth -> "کلید نامعتبر است (۴۰۱/۴۰۳)"
    AiError.RateLimited -> "محدودیت نرخ (۴۲۹) — کمی بعد تلاش کن"
    AiError.Server -> "خطای سرور (۵xx)"
    AiError.MalformedResponse -> "پاسخ نامعتبر بود"
    AiError.BlockedByPolicy -> "توسط سیاست امنیتی رد شد"
    AiError.Cancelled -> "لغو شد"
}

/** Persian text for every [ProbeOutcome]. One place, so the wording cannot drift. */
fun probeMessageFa(o: ProbeOutcome): String = when (o) {
    ProbeOutcome.Ok -> "اتصال موفق بود"
    ProbeOutcome.EndpointBlank ->
        "نشانی سرویس وارد نشده. آدرس را در کادر «نشانی پایه» بنویس و «ذخیره اتصال» را بزن."
    ProbeOutcome.ModelBlank ->
        "نام مدل وارد نشده. نام مدل را در کادر «نام مدل» بنویس."
    is ProbeOutcome.EndpointInvalid -> when (o.problem) {
        EndpointProblem.EMPTY -> "نشانی پایه خالی است"
        EndpointProblem.BAD_SCHEME -> "نشانی باید با http:// یا https:// شروع شود"
        EndpointProblem.BAD_HOST -> "نشانی معتبر نیست"
        EndpointProblem.EXTRA_PARTS -> "نشانی نباید نام کاربری، عبارت جست‌وجو یا لنگر داشته باشد"
        EndpointProblem.MODEL_BLANK -> "نام مدل وارد نشده"
    }
    ProbeOutcome.KeyMissing -> "کلید ذخیره نشده. کلید را بنویس و «ذخیره کلید» را بزن."
    is ProbeOutcome.ProxyUnusable -> ProxyConfig.problemFa(o.problem)
    is ProbeOutcome.Failed -> aiErrorFa(o.error)
}

/**
 * The «آزمون اتصال» probe behind the settings screen — **the full real path**.
 *
 * The probe takes the **draft** proxy, the **draft** endpoint and model, and the
 * **stored** API key, and sends `max_tokens = 5` so the call costs a rounding error and
 * cannot be mistaken for real usage. A proxy that cannot authenticate is not proven by
 * an unauthenticated request, hence the stored key.
 *
 * Two deliberate refinements, both learned from the live incident:
 *
 *  - the **endpoint is validated before a socket is opened**, and a failure names the
 *    field instead of returning a transport error;
 *  - a draft proxy that is itself invalid is refused, but `type == NONE` is **not**
 *    treated as invalid — choosing «بدون پروکسی» means test direct.
 */
@Singleton
class ConnectionProbe @Inject constructor(
    private val proxyStore: com.hamdars.app.ai.proxy.ProxyStore,
    private val keyStore: ApiKeyStore,
) {
    private val http = CappedHttp(proxyStore)
    private val gson = Gson()

    /** The pre-flight checks, split out so they are testable without a socket. */
    fun preflight(
        baseUrl: String,
        model: String,
        draftProxy: ProxySettings?,
    ): ProbeOutcome {
        if (baseUrl.isBlank()) return ProbeOutcome.EndpointBlank
        if (model.isBlank()) return ProbeOutcome.ModelBlank
        RemoteAiProvider.validateEndpoint(baseUrl).let { p ->
            if (p != null) return ProbeOutcome.EndpointInvalid(p)
        }
        if (keyStore.get().isNullOrBlank()) return ProbeOutcome.KeyMissing
        if (draftProxy != null &&
            draftProxy.type != com.hamdars.app.ai.proxy.ProxyType.NONE
        ) {
            ProxyConfig.validate(draftProxy)?.let { return ProbeOutcome.ProxyUnusable(it) }
        }
        return ProbeOutcome.Ok
    }

    suspend fun probe(
        baseUrl: String,
        model: String,
        draftProxy: ProxySettings?,
    ): ProbeOutcome = withContext(Dispatchers.IO) {
        when (val pre = preflight(baseUrl, model, draftProxy)) {
            // The incident's whole shape: a blank address reported as a network
            // failure, in 9ms, with nothing dialled.
            is ProbeOutcome.Ok -> Unit
            else -> return@withContext pre
        }

        val key = keyStore.get().orEmpty()
        val body = gson.toJson(
            ChatRequest(
                model = model.trim(),
                messages = listOf(ChatMessage("user", PROMPT)),
                maxTokens = MAX_TOKENS,
                temperature = 0.0,
            ),
        ).toByteArray(Charsets.UTF_8)

        var conn: HttpURLConnection? = null
        try {
            conn = http.open(
                url = RemoteAiProvider.normalizeUrl(baseUrl),
                key = key,
                readTimeoutMs = READ_TIMEOUT_MS,
                body = body,
                proxyOverride = draftProxy,
            )
            conn.outputStream.use { it.write(body) }
            when (val code = conn.responseCode) {
                200 -> if (!http.readCapped(conn).isNullOrBlank()) {
                    ProbeOutcome.Ok
                } else {
                    ProbeOutcome.Failed(AiError.MalformedResponse)
                }
                else -> ProbeOutcome.Failed(RemoteAiProvider.mapStatus(code).failureOrNull()!!)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: java.net.ConnectException) {
            val viaProxy = draftProxy?.let { ProxyConfig.toProxy(it) != null }
                ?: (ProxyConfig.toProxy(proxyStore.get()) != null)
            ProbeOutcome.Failed(if (viaProxy) AiError.Proxy else AiError.Network)
        } catch (e: SocketTimeoutException) {
            ProbeOutcome.Failed(AiError.Timeout)
        } catch (e: javax.net.ssl.SSLException) {
            // A TLS failure is its own advice ("the certificate did not check out"),
            // not "your network is down". Split out so the user is not sent to
            // reboot their router.
            ProbeOutcome.Failed(AiError.Tls)
        } catch (e: java.net.UnknownHostException) {
            ProbeOutcome.Failed(AiError.BadEndpoint)
        } catch (e: Exception) {
            ProbeOutcome.Failed(AiError.Network)
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    companion object {
        /**
         * Five tokens, per the owner's instruction. Small enough to be free and
         * bounded, large enough that a gateway which rejects `max_tokens` outright is
         * caught here rather than at the first real conversation.
         */
        const val MAX_TOKENS = 5
        const val READ_TIMEOUT_MS = 20_000
        const val PROMPT = "ok"
    }
}
