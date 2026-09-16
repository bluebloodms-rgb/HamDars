package com.hamdars.app.ai.provider.local

import com.hamdars.app.ai.data.AiDao
import com.hamdars.app.ai.data.AiLocalModel
import com.hamdars.app.ai.provider.AiError
import com.hamdars.app.ai.provider.AiMode
import com.hamdars.app.ai.provider.AiOutcome
import com.hamdars.app.ai.provider.AiProvider
import com.hamdars.app.ai.provider.AiRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local (on-device) provider (AI execution doc §4). The MediaPipe GenAI
 * artifact is NOT fetchable in the current offline build environment (see
 * BUG_REPORT B5/B6 for the same constraint), so the ENGINE call site is
 * isolated in [OnDeviceEngine] — a single seam. Everything around it
 * (model file store, sha256 verify, RAM/disk guards, lifecycle) is real.
 */
@Singleton
class LocalAiProvider @Inject constructor(
    private val modelStore: ModelFileStore,
    private val dao: AiDao,
) : AiProvider {

    override val mode: AiMode = AiMode.LOCAL

    override suspend fun isReady(): Boolean {
        val m = dao.localModel() ?: return false
        return m.status == "READY" && modelStore.modelFile(m.fileName).exists()
    }

    override suspend fun complete(request: AiRequest): AiOutcome = withContext(Dispatchers.IO) {
        val m = dao.localModel()
        if (m == null || m.status != "READY" || !modelStore.modelFile(m.fileName).exists()) {
            return@withContext AiOutcome.Failure(AiError.ModelNotLoaded)
        }
        try {
            OnDeviceEngine.generate(modelFile = modelStore.modelFile(m.fileName), request = request)
                ?.let { AiOutcome.Success(it, elapsedMs = 0) }
                ?: AiOutcome.Failure(AiError.ModelNotLoaded)
        } catch (e: OutOfMemoryError) {
            AiOutcome.Failure(AiError.Oom)
        } catch (e: Exception) {
            AiOutcome.Failure(AiError.ModelNotLoaded)
        }
    }
}

/**
 * The single seam to a real on-device LLM runtime. When the MediaPipe GenAI
 * dependency becomes fetchable, implement this against LlmInference and
 * NOTHING else in the layer changes (AI doc §4.1 decision).
 */
object OnDeviceEngine {
    fun generate(modelFile: File, request: AiRequest): String? = null
}

/** Model installation/verification on filesDir/models (AI doc §4.3). */
@Singleton
class ModelFileStore @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
) {
    private val dir: File get() = File(context.filesDir, "models").apply { mkdirs() }

    fun modelFile(fileName: String): File = File(dir, fileName)

    fun freeBytes(): Long = android.os.StatFs(context.filesDir.path).availableBytes

    fun requiredBytes(sizeBytes: Long): Long = sizeBytes + 200L * 1024 * 1024

    fun hasSpace(sizeBytes: Long): Boolean = freeBytes() >= requiredBytes(sizeBytes)

    fun verifyAndInstall(temp: File, fileName: String, expectedSha256: String): Boolean {
        val actual = temp.inputStream().use { input ->
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(1 shl 16)
            while (true) {
                val r = input.read(buf)
                if (r < 0) break
                digest.update(buf, 0, r)
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }
        if (expectedSha256.isNotBlank() && !actual.equals(expectedSha256, true)) return false
        return temp.renameTo(modelFile(fileName))
    }

    fun deleteModel(fileName: String): Boolean = modelFile(fileName).delete()
}
