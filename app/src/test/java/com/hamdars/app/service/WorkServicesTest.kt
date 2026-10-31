package com.hamdars.app.service

import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.MeetingNote
import com.hamdars.app.data.db.MeetingNoteDao
import com.hamdars.app.data.db.Milestone
import com.hamdars.app.data.db.MilestoneDao
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.data.db.WorkProject
import com.hamdars.app.data.db.WorkProjectDao
import com.hamdars.app.data.repo.ActionItemCodec
import com.hamdars.app.data.repo.NoteCrypto
import java.time.LocalDateTime
import javax.crypto.KeyGenerator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Slice 4 unit tests: work-domain services + the AES-256-GCM action-item
 * crypto. Pure JVM — the crypto key is a raw AES key (production resolves the
 * Keystore master key, which no JVM test can reach).
 *
 * CASCADE note: milestone/meeting-note cascade is a *schema* guarantee, pinned
 * by the androidTest `migrate6To7`/`migrate7To8` FK assertions
 * (`PRAGMA foreign_key_list`) and Room's `validateEntities=true`; JVM fakes
 * here assert the service calls the DAO delete at all, not FK mechanics.
 */
class WorkServicesTest {

    private val fixedNow: LocalDateTime = LocalDateTime.of(2026, 10, 31, 12, 0)

    private val clock = object : AppClock {
        override fun now(): LocalDateTime = fixedNow
    }

    private fun crypto(): NoteCrypto {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        return NoteCrypto { key }
    }

    // ------------------------------------------------------------------ //
    // NoteCrypto + ActionItemCodec
    // ------------------------------------------------------------------ //

    @Test
    fun `crypto round-trips plaintext`() {
        val c = crypto()
        val sealed = c.encrypt("سلام دنیا")
        assertEquals("سلام دنیا", c.decrypt(sealed.nonce, sealed.ciphertext))
    }

    @Test
    fun `crypto envelope round-trips and is versioned`() {
        val c = crypto()
        val envelope = c.seal("[\"اقدام یک\",\"اقدام دو\"]")
        assertTrue(envelope.startsWith("v1."))
        assertEquals("[\"اقدام یک\",\"اقدام دو\"]", c.open(envelope))
    }

    @Test
    fun `tampered ciphertext fails closed`() {
        val c = crypto()
        val sealed = c.encrypt("متن محرمانه")
        sealed.ciphertext[sealed.ciphertext.size / 2] =
            (sealed.ciphertext[sealed.ciphertext.size / 2].toInt() xor 0x01).toByte()
        try {
            c.decrypt(sealed.nonce, sealed.ciphertext)
            fail("tampered payload must not decrypt")
        } catch (expected: Exception) {
            // AEADBadTagException — the GCM auth tag did its job.
        }
    }

    @Test
    fun `wrong nonce fails closed`() {
        val c = crypto()
        val a = c.encrypt("متن")
        val b = c.encrypt("متن")
        try {
            c.decrypt(b.nonce, a.ciphertext)
            fail("mismatched nonce must not decrypt")
        } catch (expected: Exception) {
        }
    }

    @Test
    fun `wrong key fails closed`() {
        val k1 = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val k2 = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val sealed = NoteCrypto { k1 }.encrypt("متن")
        try {
            NoteCrypto { k2 }.decrypt(sealed.nonce, sealed.ciphertext)
            fail("wrong key must not decrypt")
        } catch (expected: Exception) {
        }
    }

    @Test
    fun `non-envelope payload is rejected with the Persian error`() {
        val c = crypto()
        try {
            c.open("پیدانه - متن خام")
            fail("plaintext-looking payload must be rejected")
        } catch (e: IllegalArgumentException) {
            assertEquals("قالب رمزنگاری نامعتبر است", e.message)
        }
    }

    @Test
    fun `action item extraction pulls dash and bullet lines`() {
        val content = """
            موضوع جلسه: مرور طرح
            - تماس با تیم سخت‌افزار
            • ارسال گزارش به استاد
            متن عادی بدون نشانه
            -جواب ایمیل مشتری
        """.trimIndent()
        assertEquals(
            listOf("تماس با تیم سخت‌افزار", "ارسال گزارش به استاد", "جواب ایمیل مشتری"),
            ActionItemCodec.extract(content),
        )
    }

    @Test
    fun `empty action items seal to null column`() {
        assertNull(ActionItemCodec.sealItems(crypto(), emptyList()))
        assertNull(ActionItemCodec.sealItems(crypto(), listOf("  ", "")))
    }

    // ------------------------------------------------------------------ //
    // WorkProjectService
    // ------------------------------------------------------------------ //

    @Test
    fun `project create stamps clock time and defaults`() = runBlocking {
        val dao = FakeWorkProjectDao()
        val svc = WorkProjectService(dao, clock)
        val id = svc.create(WorkProject(name = "پروژه پایان‌ترم", domain = "work", color = "#FF315A4A", createdAt = ""))
        val stored = dao.byId(id)!!
        assertEquals("ACTIVE", stored.status)
        assertEquals("2026-10-31T12:00", stored.createdAt)
    }

    @Test
    fun `blank project name is rejected`() = runBlocking {
        val svc = WorkProjectService(FakeWorkProjectDao(), clock)
        try {
            svc.create(WorkProject(name = "  ", domain = "work", color = "#FF315A4A", createdAt = ""))
            fail("blank name must be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("نام پروژه"))
        }
    }

    @Test
    fun `project lifecycle moves forward only`() = runBlocking {
        val dao = FakeWorkProjectDao()
        val svc = WorkProjectService(dao, clock)
        val id = svc.create(WorkProject(name = "پروژه", domain = "work", color = "#FF315A4A", createdAt = ""))

        svc.setStatus(id, ProjectStatus.COMPLETED)
        assertEquals(ProjectStatus.COMPLETED, dao.byId(id)!!.status)

        svc.setStatus(id, ProjectStatus.ARCHIVED)
        assertEquals(ProjectStatus.ARCHIVED, dao.byId(id)!!.status)

        try {
            svc.setStatus(id, ProjectStatus.ACTIVE)
            fail("ARCHIVED → ACTIVE must be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("مجاز نیست"))
        }
    }

    @Test
    fun `project abandon shortcut and reopen are ruled`() = runBlocking {
        val dao = FakeWorkProjectDao()
        val svc = WorkProjectService(dao, clock)
        val id = svc.create(WorkProject(name = "پروژه", domain = "work", color = "#FF315A4A", createdAt = ""))

        // ACTIVE → ARCHIVED is the allowed "abandon" shortcut.
        svc.setStatus(id, ProjectStatus.ARCHIVED)

        // COMPLETED → ACTIVE (reopen) is NOT part of the lifecycle.
        val id2 = svc.create(WorkProject(name = "دومی", domain = "work", color = "#FF315A4A", createdAt = ""))
        svc.setStatus(id2, ProjectStatus.COMPLETED)
        try {
            svc.setStatus(id2, ProjectStatus.ACTIVE)
            fail("COMPLETED → ACTIVE must be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("مجاز نیست"))
        }
    }

    @Test
    fun `project update enforces transitions and date sanity`() = runBlocking {
        val dao = FakeWorkProjectDao()
        val svc = WorkProjectService(dao, clock)
        val id = svc.create(WorkProject(name = "پروژه", domain = "work", color = "#FF315A4A", createdAt = ""))

        // Persist ARCHIVED through the allowed path, then try to reopen via update.
        svc.setStatus(id, ProjectStatus.ARCHIVED)
        try {
            svc.update(dao.byId(id)!!.copy(status = ProjectStatus.ACTIVE))
            fail("update must respect the same transition rules")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("مجاز نیست"))
        }

        try {
            svc.update(dao.byId(id)!!.copy(startDate = "2026-11-05", endDate = "2026-11-01"))
            fail("end before start must be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("تاریخ پایان"))
        }
    }

    @Test
    fun `unknown project id fails with Persian error`() = runBlocking {
        val svc = WorkProjectService(FakeWorkProjectDao(), clock)
        try {
            svc.setStatus(99L, ProjectStatus.COMPLETED)
            fail("unknown id must fail")
        } catch (e: IllegalArgumentException) {
            assertEquals("پروژه پیدا نشد", e.message)
        }
    }

    // ------------------------------------------------------------------ //
    // MilestoneService
    // ------------------------------------------------------------------ //

    @Test
    fun `milestone create requires an existing project`() = runBlocking {
        val projectDao = FakeWorkProjectDao()
        val svc = MilestoneService(FakeMilestoneDao(), projectDao, clock)
        try {
            svc.create(Milestone(projectId = 7L, name = "تحویل نسخه اول", targetDate = "2026-11-15", status = "ACTIVE", createdAt = ""))
            fail("milestone must not attach to a missing project")
        } catch (e: IllegalArgumentException) {
            assertEquals("پروژه پیدا نشد", e.message)
        }
    }

    @Test
    fun `milestone completion toggles and archived is frozen`() = runBlocking {
        val projectDao = FakeWorkProjectDao()
        val projectId = projectDao.insert(
            WorkProject(name = "پروژه", domain = "work", color = "#FF315A4A", createdAt = "")
        )
        val dao = FakeMilestoneDao()
        val svc = MilestoneService(dao, projectDao, clock)
        val id = svc.create(Milestone(projectId = projectId, name = "نسخه اول", targetDate = "2026-11-15", status = "ACTIVE", createdAt = ""))

        svc.setCompleted(id, true)
        assertEquals("COMPLETED", dao.byId(id)!!.status)
        // Un-marking a mistake must be possible.
        svc.setCompleted(id, false)
        assertEquals("ACTIVE", dao.byId(id)!!.status)

        dao.update(dao.byId(id)!!.copy(status = MilestoneStatus.ARCHIVED))
        try {
            svc.setCompleted(id, true)
            fail("archived milestone must be frozen")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("بایگانی"))
        }
    }

    // ------------------------------------------------------------------ //
    // MeetingNoteService
    // ------------------------------------------------------------------ //

    @Test
    fun `action items are sealed on create and never stored as plaintext`() = runBlocking {
        val projectDao = FakeWorkProjectDao()
        val projectId = projectDao.insert(
            WorkProject(name = "پروژه", domain = "work", color = "#FF315A4A", createdAt = "")
        )
        val dao = FakeMeetingNoteDao()
        val svc = MeetingNoteService(dao, projectDao, clock, crypto())

        val id = svc.create(
            MeetingNote(projectId = projectId, title = "جلسه دوشنبه", content = "بحث درباره طرح", domain = "work", createdAt = ""),
            actionItems = listOf("تماس با مشتری", "به‌روزرسانی مستندات"),
        )
        val stored = dao.byId(id)!!
        assertTrue(stored.actionItemsJson!!.startsWith("v1."))
        assertTrue(!stored.actionItemsJson!!.contains("تماس با مشتری"))
        assertEquals("2026-10-31T12:00", stored.createdAt)

        val opened = svc.actionItems(stored)
        assertEquals(listOf("تماس با مشتری", "به‌روزرسانی مستندات"), opened)
    }

    @Test
    fun `note update keeps sealed items when null and reseals when given`() = runBlocking {
        val projectDao = FakeWorkProjectDao()
        val projectId = projectDao.insert(
            WorkProject(name = "پروژه", domain = "work", color = "#FF315A4A", createdAt = "")
        )
        val dao = FakeMeetingNoteDao()
        val svc = MeetingNoteService(dao, projectDao, clock, crypto())

        val id = svc.create(
            MeetingNote(projectId = projectId, title = "جلسه", content = "متن", domain = "work", createdAt = ""),
            actionItems = listOf("اقدام اول"),
        )
        val original = dao.byId(id)!!

        // null = keep the existing payload untouched.
        svc.update(original.copy(title = "جلسه — ادامه"))
        assertEquals(original.actionItemsJson, dao.byId(id)!!.actionItemsJson)

        // list = re-seal with the new items.
        svc.update(dao.byId(id)!!, actionItems = listOf("اقدام جدید"))
        assertNotEquals(original.actionItemsJson, dao.byId(id)!!.actionItemsJson)
        assertEquals(listOf("اقدام جدید"), svc.actionItems(dao.byId(id)!!))
    }

    @Test
    fun `tampered action item payload fails closed`() = runBlocking {
        val projectDao = FakeWorkProjectDao()
        val projectId = projectDao.insert(
            WorkProject(name = "پروژه", domain = "work", color = "#FF315A4A", createdAt = "")
        )
        val dao = FakeMeetingNoteDao()
        val svc = MeetingNoteService(dao, projectDao, clock, crypto())
        val id = svc.create(
            MeetingNote(projectId = projectId, title = "جلسه", content = "متن", domain = "work", createdAt = ""),
            actionItems = listOf("اقدام"),
        )
        // Corrupt the ciphertext body while keeping the v1 envelope shape.
        val envelope = dao.byId(id)!!.actionItemsJson!!
        val corrupted = envelope.dropLast(4) + "AAAA"
        dao.update(dao.byId(id)!!.copy(actionItemsJson = corrupted))
        try {
            svc.actionItems(dao.byId(id)!!)
            fail("tampered payload must fail closed, not degrade to empty")
        } catch (expected: Exception) {
        }
    }

    // ------------------------------------------------------------------ //
    // Fakes
    // ------------------------------------------------------------------ //

    private class FakeWorkProjectDao : WorkProjectDao {
        val rows = mutableListOf<WorkProject>()
        private var nextId = 1L

        override fun observeAll(): Flow<List<WorkProject>> = MutableStateFlow(rows.toList())
        override fun observeAllByLifecycle(): Flow<List<WorkProject>> = MutableStateFlow(rows.toList())
        override fun observeByDomain(domain: String): Flow<List<WorkProject>> =
            MutableStateFlow(rows.filter { it.domain == domain })
        override fun observeByStatus(status: String?): Flow<List<WorkProject>> =
            MutableStateFlow(if (status == null) rows else rows.filter { it.status == status })
        override suspend fun byId(id: Long): WorkProject? = rows.find { it.id == id }
        override suspend fun all(): List<WorkProject> = rows.toList()
        override suspend fun setStatus(id: Long, status: String) {
            val i = rows.indexOfFirst { it.id == id }
            if (i >= 0) rows[i] = rows[i].copy(status = status)
        }
        override suspend fun insert(project: WorkProject): Long {
            val id = nextId++
            rows += project.copy(id = id)
            return id
        }
        override suspend fun insertAll(projects: List<WorkProject>) {
            projects.forEach { insert(it) }
        }
        override suspend fun update(project: WorkProject) {
            val i = rows.indexOfFirst { it.id == project.id }
            if (i >= 0) rows[i] = project
        }
        override suspend fun delete(id: Long) {
            rows.removeAll { it.id == id }
        }
        override suspend fun clearAll() {
            rows.clear()
        }
    }

    private class FakeMilestoneDao : MilestoneDao {
        val rows = mutableListOf<Milestone>()
        private var nextId = 1L

        override fun observeByProject(projectId: Long): Flow<List<Milestone>> =
            MutableStateFlow(rows.filter { it.projectId == projectId })
        override suspend fun all(): List<Milestone> = rows.toList()
        override fun observeActiveByProject(projectId: Long): Flow<List<Milestone>> =
            MutableStateFlow(rows.filter { it.projectId == projectId && it.status == "ACTIVE" })
        override suspend fun byId(id: Long): Milestone? = rows.find { it.id == id }
        override suspend fun insert(milestone: Milestone): Long {
            val id = nextId++
            rows += milestone.copy(id = id)
            return id
        }
        override suspend fun insertAll(milestones: List<Milestone>) {
            milestones.forEach { insert(it) }
        }
        override suspend fun update(milestone: Milestone) {
            val i = rows.indexOfFirst { it.id == milestone.id }
            if (i >= 0) rows[i] = milestone
        }
        override suspend fun delete(id: Long) {
            rows.removeAll { it.id == id }
        }
        override suspend fun deleteByProject(projectId: Long) {
            rows.removeAll { it.projectId == projectId }
        }
        override suspend fun clearAll() {
            rows.clear()
        }
    }

    private class FakeMeetingNoteDao : MeetingNoteDao {
        val rows = mutableListOf<MeetingNote>()
        private var nextId = 1L

        override fun observeByProject(projectId: Long): Flow<List<MeetingNote>> =
            MutableStateFlow(rows.filter { it.projectId == projectId })
        override suspend fun all(): List<MeetingNote> = rows.toList()
        override fun observeByMilestone(projectId: Long, milestoneId: Long): Flow<List<MeetingNote>> =
            MutableStateFlow(rows.filter { it.projectId == projectId && it.milestoneId == milestoneId })
        override fun observeSharedByProject(projectId: Long): Flow<List<MeetingNote>> =
            MutableStateFlow(rows.filter { it.projectId == projectId && !it.isPrivate })
        override suspend fun byId(id: Long): MeetingNote? = rows.find { it.id == id }
        override suspend fun insert(note: MeetingNote): Long {
            val id = nextId++
            rows += note.copy(id = id)
            return id
        }
        override suspend fun insertAll(notes: List<MeetingNote>) {
            notes.forEach { insert(it) }
        }
        override suspend fun update(note: MeetingNote) {
            val i = rows.indexOfFirst { it.id == note.id }
            if (i >= 0) rows[i] = note
        }
        override suspend fun delete(id: Long) {
            rows.removeAll { it.id == id }
        }
        override suspend fun deleteByProject(projectId: Long) {
            rows.removeAll { it.projectId == projectId }
        }
        override suspend fun clearAll() {
            rows.clear()
        }
    }
}
