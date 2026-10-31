package com.hamdars.app.service

import com.google.gson.GsonBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Slice 4 backup tests (v7): the work tables round-trip through the SAME
 * parser the service uses ([BackupParser], extracted for exactly this), the
 * version gate accepts v1–v7 and rejects v8+, and the new FK sanity rules
 * fire with Persian errors before anything is written.
 *
 * Note: full export/import (Room round-trip) is an androidTest concern — the
 * connected suite covers it with a real DB. What is pinned here is the JSON
 * contract and the validation rules, which are pure JVM.
 */
class BackupParserV7Test {

    private val gson = GsonBuilder().setPrettyPrinting().create()

    private fun v7Json(work: String, tasks: String = "[]"): String = """
    {
      "version": 7,
      "exportedAt": "2026-10-31T12:00",
      "courses": [],
      "sessions": [],
      "tasks": $tasks,
      "fixed_blocks": [],
      "habits": [],
      "habit_checks": [],
      "plan_chunks": [],
      "study_logs": [],
      "growth_habits": [],
      "chellehs": [],
      "daily_bites": [],
      "settings": null,
      $work
    }
    """.trimIndent()

    private val project = """
      "work_projects": [
        {"id": 1, "name": "پروژه الکترونیک", "domain": "work", "color": "#FF315A4A",
         "createdAt": "2026-10-30T09:00", "status": "ACTIVE", "description": null,
         "startDate": null, "endDate": null}
      ],
      "milestones": [
        {"id": 1, "projectId": 1, "name": "آزمایش سخت‌افزار", "targetDate": "2026-11-01",
         "status": "ACTIVE", "createdAt": "2026-10-30T09:00"}
      ],
      "meeting_notes": [
        {"id": 1, "projectId": 1, "milestoneId": 1, "title": "جلسه هفتگی",
         "content": "متن جلسه", "isPrivate": false, "domain": "work",
         "createdAt": "2026-10-30T09:00", "actionItemsJson": "v1.AAAA.BBBB"}
      ],
      "notes": [
        {"id": 1, "domain": "WORK", "ownerEntity": "project", "ownerId": 1,
         "title": "یادداشت خصوصی", "payloadEncrypted": [1, 2, 3], "nonce": [4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15],
         "isPrivate": true, "createdAt": "2026-10-30T10:00", "updatedAt": "2026-10-30T10:00"}
      ]
    """

    @Test
    fun `work tables parse with every field intact`() {
        val parsed = BackupParser.parseAndValidate(v7Json(project))
        assertEquals(1, parsed.workProjects.size)
        val wp = parsed.workProjects.first()
        assertEquals("پروژه الکترونیک", wp.name)
        assertEquals("ACTIVE", wp.status)
        assertEquals(1, parsed.milestones.size)
        assertEquals("آزمایش سخت‌افزار", parsed.milestones.first().name)
        assertEquals(1, parsed.meetingNotes.size)
        assertEquals("v1.AAAA.BBBB", parsed.meetingNotes.first().actionItemsJson)
        assertEquals(1, parsed.notes.size)
        val note = parsed.notes.first()
        assertTrue(note.payloadEncrypted.contentEquals(byteArrayOf(1, 2, 3)))
        assertTrue(note.nonce.size == 12)
        assertTrue(note.isPrivate)
    }

    @Test
    fun `v6 backup without work sections imports as empty work domain`() {
        val v6 = v7Json(work = "\"placeholder\": []").replace("\"version\": 7", "\"version\": 6")
            .replace("\"placeholder\": [],", "")
        val parsed = BackupParser.parseAndValidate(v6)
        assertTrue(parsed.workProjects.isEmpty())
        assertTrue(parsed.milestones.isEmpty())
        assertTrue(parsed.meetingNotes.isEmpty())
        assertTrue(parsed.notes.isEmpty())
    }

    @Test
    fun `milestone with unknown project is rejected with Persian error`() {
        val broken = project.replace("\"projectId\": 1, \"name\": \"آزمایش سخت‌افزار\"",
                                     "\"projectId\": 99, \"name\": \"آزمایش سخت‌افزار\"")
        try {
            BackupParser.parseAndValidate(v7Json(broken))
            fail("orphan milestone must be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("میلستون"))
        }
    }

    @Test
    fun `meeting note with unknown milestone is rejected`() {
        val broken = project.replace("\"milestoneId\": 1, \"title\": \"جلسه هفتگی\"",
                                     "\"milestoneId\": 77, \"title\": \"جلسه هفتگی\"")
        try {
            BackupParser.parseAndValidate(v7Json(broken))
            fail("orphan note→milestone must be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("میلستون"))
        }
    }

    @Test
    fun `task pointing at a missing project is rejected`() {
        val tasks = """[{"id": 1, "title": "تسک پروژه", "type": "PROJECT", "courseId": null,
            "dueAt": "2026-11-02T18:00", "priority": "HIGH", "estimateMinutes": 60,
            "status": "TODO", "notes": null, "createdAt": "2026-10-30T09:00", "completedAt": null,
            "domain": "work", "projectId": 42, "milestoneId": null}]"""
        try {
            BackupParser.parseAndValidate(v7Json(project, tasks))
            fail("task with unknown project must be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("تسک"))
        }
    }

    @Test
    fun `task with a valid project passes the FK gate`() {
        val tasks = """[{"id": 1, "title": "تسک پروژه", "type": "PROJECT", "courseId": null,
            "dueAt": "2026-11-02T18:00", "priority": "HIGH", "estimateMinutes": 60,
            "status": "TODO", "notes": null, "createdAt": "2026-10-30T09:00", "completedAt": null,
            "domain": "work", "projectId": 1, "milestoneId": 1}]"""
        val parsed = BackupParser.parseAndValidate(v7Json(project, tasks))
        assertEquals(1L, parsed.tasks.first().projectId)
    }

    @Test
    fun `version gate accepts 1 through 7 and rejects future versions`() {
        (1..7).forEach { v ->
            val json = v7Json(project).replace("\"version\": 7", "\"version\": $v")
            // v1-v5 backups have no ai section; parser tolerates missing keys.
            BackupParser.parseAndValidate(json)
        }
        try {
            BackupParser.parseAndValidate(
                v7Json(project).replace("\"version\": 7", "\"version\": 8"),
            )
            fail("v8 must be rejected by this build")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("نسخه"))
        }
    }
}
