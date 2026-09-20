package com.hamdars.app.service

import com.hamdars.app.core.time.AppClock
import java.nio.file.Files
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupSafetyTest {

    private val clock = object : AppClock {
        override fun now(): LocalDateTime = LocalDateTime.of(2026, 9, 20, 10, 0)
        override fun today(): LocalDate = LocalDate.of(2026, 9, 20)
    }

    @Test fun `store writes dated file with exact content`() {
        val dir = Files.createTempDirectory("safety-test").toFile()
        try {
            val store = CacheSafetyBackupStore(dir, clock)
            val path = store.save("""{"version":5}""")
            val f = java.io.File(path)
            assertTrue(f.exists())
            assertEquals("""{"version":5}""", f.readText())
            assertTrue(f.name.contains("2026-09-20"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun `import writes safety before replacing, with no caller-side export`() = runTest {
        val events = mutableListOf<String>()
        val path = BackupImportRunner.run(
            json = """{"version":5}""",
            parse = { events.add("parse"); ParsedBackup() },
            exportCurrent = { events.add("export"); "current-db" },
            saveSafety = { json -> events.add("save:$json"); "/safety/hamdars-safety.json" },
            replace = { events.add("replace") },
        )
        // The test itself performs no export beforehand — mirroring a caller
        // that forgot the old contract. Safety still precedes the replace.
        assertEquals(listOf("parse", "export", "save:current-db", "replace"), events)
        assertEquals("/safety/hamdars-safety.json", path)
    }

    @Test fun `validation failure writes nothing and replaces nothing`() = runTest {
        val events = mutableListOf<String>()
        try {
            BackupImportRunner.run(
                json = "corrupt",
                parse = { events.add("parse"); throw IllegalArgumentException("bad file") },
                exportCurrent = { events.add("export"); "current-db" },
                saveSafety = { events.add("save"); "/safety" },
                replace = { events.add("replace") },
            )
            fail("expected the parse error to propagate")
        } catch (e: IllegalArgumentException) {
            assertEquals("bad file", e.message)
        }
        assertEquals(listOf("parse"), events)
    }

    @Test fun `replace failure still leaves the safety copy behind`() = runTest {
        val events = mutableListOf<String>()
        try {
            BackupImportRunner.run(
                json = """{"version":5}""",
                parse = { ParsedBackup() },
                exportCurrent = { "current-db" },
                saveSafety = { events.add("save"); "/safety" },
                replace = { events.add("replace"); throw IllegalStateException("disk full") },
            )
            fail("expected the replace error to propagate")
        } catch (e: IllegalStateException) {
            assertEquals("disk full", e.message)
        }
        assertEquals(listOf("save", "replace"), events)
    }
}
