package com.hamdars.app.ai.provider.local

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** AI doc §4.3 — model file hashing and guarded install, JVM-testable. */
class ModelFileStoreTest {

    private fun store(): Pair<ModelFileStore, java.io.File> {
        val dir = Files.createTempDirectory("models").toFile()
        return ModelFileStore(dir, Unit) to dir
    }

    @Test fun `sha256 of known bytes`() {
        val f = Files.createTempFile("m", ".bin").toFile()
        f.writeBytes("abc".toByteArray())
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            ModelFileStore.sha256Of(f),
        )
    }

    @Test fun `verifyAndInstall moves file on matching sha`() {
        val (store, dir) = store()
        val tmp = File(dir.parentFile, "up.part")
        tmp.writeBytes("model-bytes".toByteArray())
        val sha = ModelFileStore.sha256Of(tmp)
        assertTrue(store.verifyAndInstall(tmp, "model.task", sha))
        assertTrue(store.modelFile("model.task").exists())
    }

    @Test fun `verifyAndInstall rejects mismatched sha`() {
        val (store, dir) = store()
        val tmp = File(dir.parentFile, "up.part")
        tmp.writeBytes("model-bytes".toByteArray())
        assertFalse(store.verifyAndInstall(tmp, "model.task", "deadbeef"))
        assertFalse(store.modelFile("model.task").exists())
    }

    @Test fun `blank expected sha skips verification (user-owned file)`() {
        val (store, dir) = store()
        val tmp = File(dir.parentFile, "up.part")
        tmp.writeBytes("anything".toByteArray())
        assertTrue(store.verifyAndInstall(tmp, "model.task", ""))
    }

    @Test fun `deleteModel removes the file`() {
        val (store, dir) = store()
        store.modelFile("model.task").writeBytes("x".toByteArray())
        assertTrue(store.deleteModel("model.task"))
        assertFalse(store.modelFile("model.task").exists())
    }

    @Test fun `required reserves the 200MB buffer`() {
        val (store, _) = store()
        assertEquals(100L + 200L * 1024 * 1024, store.requiredBytes(100L))
    }
}
