package com.hamdars.app.ai.provider.local

import android.app.ActivityManager
import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import com.hamdars.app.ai.data.AiDao
import com.hamdars.app.ai.data.AiLocalModel
import com.hamdars.app.ai.provider.AiError
import com.hamdars.app.ai.provider.AiMode
import com.hamdars.app.ai.provider.AiOutcome
import com.hamdars.app.ai.provider.AiProvider
import com.hamdars.app.ai.provider.AiRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Local (on-device) provider (AI execution doc §4): MediaPipe LLM Inference.
 * Load is lazy (first user-tapped inference only); the model unloads after
 * [IDLE_UNLOAD_MS] without use and on memory pressure (HamdarsApp forwards
 * onTrimMemory here). A file that fails to load is marked FAILED so the mode
 * degrades gracefully instead of retrying a broken model forever.
 */
@Singleton
class LocalAiProvider @Inject constructor(
    private val modelStore: ModelFileStore,
    private val dao: AiDao,
    private val engine: OnDeviceEngine,
    @ApplicationContext private val context: Context,
) : AiProvider {

    override val mode: AiMode = AiMode.LOCAL

    override suspend fun isReady(): Boolean {
        val m = dao.localModel() ?: return false
        return isUsable(m.status, modelStore.modelFile(m.fileName).exists())
    }

    override suspend fun complete(request: AiRequest): AiOutcome = withContext(Dispatchers.IO) {
        val started = nowMs()
        val m = dao.localModel()
        val file = m?.let { modelStore.modelFile(it.fileName) }
        if (m == null || file == null || !isUsable(m.status, file.exists())) {
            return@withContext AiOutcome.Failure(AiError.ModelNotLoaded)
        }
        engine.unloadIfIdle(nowMs())
        if (!hasEnoughRam()) return@withContext AiOutcome.Failure(AiError.Oom)
        // The native session budget covers input AND output tokens: a 512
        // budget with a ~500-token Persian prompt leaves no room to answer,
        // and this MediaPipe build answers OUT_OF_RANGE with a SIGABRT
        // (process death, uncatchable). Floor the budget and fit the prompt.
        val budget = maxOf(request.maxTokens, LOCAL_MIN_BUDGET)
        val prompt = fitPrompt(request.systemPrompt, request.userPrompt, budget, OUTPUT_RESERVE_TOKENS)
            ?: return@withContext AiOutcome.Failure(AiError.MalformedResponse)
        try {
            if (!engine.isLoadedFor(file, budget)) {
                engine.unload()
                engine.load(file, budget)
            }
            // Single-turn: system + user prompts go in as one chunk (§4 keeps the
            // MVP to NL_TASK_PARSE; multi-turn sessions are a v2 concern).
            val text = engine.generate(prompt)
            if (text.isBlank()) AiOutcome.Failure(AiError.MalformedResponse)
            else AiOutcome.Success(text, nowMs() - started)
        } catch (e: CancellationException) {
            // Abandon-on-cancel: the bounded native call finishes on its IO thread
            // and its result is discarded. Never crash on cancel.
            throw e
        } catch (e: OutOfMemoryError) {
            engine.unload()
            AiOutcome.Failure(AiError.Oom)
        } catch (e: Exception) {
            engine.unload()
            markFailed(m)
            AiOutcome.Failure(AiError.ModelNotLoaded)
        }
    }

    /** Forwards HamdarsApp.onTrimMemory: drop the model under memory pressure. */
    fun unloadOnTrim(level: Int) {
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL) {
            engine.unload()
        }
    }

    private suspend fun markFailed(m: AiLocalModel) {
        runCatching { dao.upsertLocalModel(m.copy(status = "FAILED")) }
    }

    private fun hasEnoughRam(): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return true
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return info.availMem >= MIN_AVAIL_RAM_BYTES
    }

    companion object {
        const val MIN_AVAIL_RAM_BYTES = 1L * 1024 * 1024 * 1024
        const val IDLE_UNLOAD_MS = 5L * 60 * 1000
        /** Session budget covers input+output; never run the engine below this. */
        const val LOCAL_MIN_BUDGET = 1024
        /** Output tokens always left free so generate() never goes OUT_OF_RANGE. */
        const val OUTPUT_RESERVE_TOKENS = 256
        /** Conservative chars-per-token for Persian-heavy prompts (over-estimates). */
        const val CHARS_PER_TOKEN = 2

        /**
         * Fits system+user into [budget] tokens keeping [reserve] free.
         * The user part is truncated to fit; the system contract is never
         * cut. Returns null when even the system prompt alone overflows —
         * the caller must fail WITHOUT touching the native engine.
         */
        fun fitPrompt(system: String, user: String, budget: Int, reserve: Int): String? {
            val room = budget - reserve
            if (system.length / CHARS_PER_TOKEN >= room) return null
            // The "\n\n" separator costs tokens too — budget it explicitly.
            val userRoom = (room - (system.length + 2) / CHARS_PER_TOKEN) * CHARS_PER_TOKEN
            val cut = if (user.length > userRoom) user.take(userRoom.coerceAtLeast(0)) else user
            return "$system\n\n$cut"
        }

        /** Pure usability gate (JVM-tested): READY row + model file on disk. */
        fun isUsable(status: String?, fileExists: Boolean): Boolean =
            status == "READY" && fileExists
    }
}

/**
 * Thin synchronized wrapper over MediaPipe LLM Inference. Exactly one model is
 * ever loaded; every method is safe to call from Dispatchers.IO. generate() is
 * blocking and bounded by the load-time maxTokens, so abandon-on-cancel cannot
 * spin forever.
 */
@Singleton
class OnDeviceEngine @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val lock = Any()
    private var inference: LlmInference? = null
    private var modelPath: String? = null
    private var loadedMaxTokens: Int? = null
    private var lastUseMs: Long = 0L

    fun isLoadedFor(file: File, maxTokens: Int): Boolean = synchronized(lock) {
        inference != null && modelPath == file.absolutePath && loadedMaxTokens == maxTokens
    }

    /** Throws (IllegalStateException and friends) when the file is not a model. */
    fun load(file: File, maxTokens: Int) {
        val options = LlmInference.LlmInferenceOptions.builder()
            .setModelPath(file.absolutePath)
            .setMaxTokens(maxTokens.coerceIn(64, 2048))
            .build()
        val fresh = LlmInference.createFromOptions(context, options)
        synchronized(lock) {
            inference?.close()
            inference = fresh
            modelPath = file.absolutePath
            loadedMaxTokens = maxTokens.coerceIn(64, 2048)
            lastUseMs = nowMs()
        }
    }

    /** Blocking single-turn generate. Throws on inference failure. */
    fun generate(prompt: String): String {
        val inf = synchronized(lock) { inference }
            ?: throw IllegalStateException("model not loaded")
        val session = LlmInferenceSession.createFromOptions(
            inf,
            LlmInferenceSession.LlmInferenceSessionOptions.builder()
                .setTopK(40)
                .setTemperature(0.2f)
                .build(),
        )
        try {
            session.addQueryChunk(prompt)
            return session.generateResponse()
        } finally {
            runCatching { session.close() }
            synchronized(lock) { lastUseMs = nowMs() }
        }
    }

    fun unloadIfIdle(nowMs: Long) = synchronized(lock) {
        if (inference != null && nowMs - lastUseMs > LocalAiProvider.IDLE_UNLOAD_MS) {
            unloadLocked()
        }
    }

    fun unload() = synchronized(lock) { unloadLocked() }

    private fun unloadLocked() {
        runCatching { inference?.close() }
        inference = null
        modelPath = null
        loadedMaxTokens = null
    }
}

/** Model installation/verification on filesDir/models (AI doc §4.3). */
@Singleton
class ModelFileStore private constructor(
    private val dir: File,
) {
    @Inject
    constructor(@ApplicationContext context: android.content.Context) : this(
        File(context.filesDir, "models").apply { mkdirs() },
    )

    /** Test-only: back the store with a temp dir (no Android needed). */
    internal constructor(dir: File, @Suppress("UNUSED_PARAMETER") test: Unit) : this(
        dir.apply { mkdirs() },
    )

    fun modelFile(fileName: String): File = File(dir, fileName)

    fun freeBytes(): Long = android.os.StatFs(dir.path).availableBytes

    fun requiredBytes(sizeBytes: Long): Long = sizeBytes + 200L * 1024 * 1024

    fun hasSpace(sizeBytes: Long): Boolean = freeBytes() >= requiredBytes(sizeBytes)

    fun verifyAndInstall(temp: File, fileName: String, expectedSha256: String): Boolean {
        val actual = sha256Of(temp)
        if (expectedSha256.isNotBlank() && !actual.equals(expectedSha256, true)) return false
        return temp.renameTo(modelFile(fileName))
    }

    fun deleteModel(fileName: String): Boolean = modelFile(fileName).delete()

    companion object {
        /** Pure streaming sha256 — JVM-testable without Android. */
        fun sha256Of(file: File): String =
            file.inputStream().use { input ->
                val digest = java.security.MessageDigest.getInstance("SHA-256")
                val buf = ByteArray(1 shl 16)
                while (true) {
                    val r = input.read(buf)
                    if (r < 0) break
                    digest.update(buf, 0, r)
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            }
    }
}

/** Monotonic elapsed clock (JVM-compatible; satisfies the B1 no-wall-clock policy). */
private fun nowMs(): Long = System.nanoTime() / 1_000_000
