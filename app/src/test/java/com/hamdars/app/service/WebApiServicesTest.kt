package com.hamdars.app.service

import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.Habit
import com.hamdars.app.data.db.HabitCheck
import com.hamdars.app.data.db.HabitDao
import com.hamdars.app.data.db.Session
import com.hamdars.app.data.db.SessionDao
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * BUG-014: WebRemote mutates through CourseService/HabitService, and the
 * services own the validation — Persian IllegalArgumentExceptions that the
 * WebApi boundary maps to HTTP 400. These tests pin the rules themselves.
 */
class WebApiServicesTest {

    private val clock = object : AppClock {
        override fun now(): LocalDateTime = LocalDateTime.of(2026, 10, 31, 17, 0)
    }

    private class FakeCourseDao : CourseDao {
        val rows = mutableListOf<Course>()
        private var nextId = 1L

        override fun observeAll(): Flow<List<Course>> = MutableStateFlow(rows.toList())
        override suspend fun allOrdered(): List<Course> = rows.toList()
        override suspend fun byId(id: Long): Course? = rows.find { it.id == id }
        override suspend fun insert(course: Course): Long {
            val id = nextId++
            rows += course.copy(id = id)
            return id
        }
        override suspend fun update(course: Course) {
            val i = rows.indexOfFirst { it.id == course.id }
            if (i >= 0) rows[i] = course
        }
        override suspend fun delete(id: Long) {
            rows.removeAll { it.id == id }
        }
        override suspend fun clearAll() {
            rows.clear()
        }
    }

    private class FakeSessionDao : SessionDao {
        val rows = mutableListOf<Session>()
        private var nextId = 1L

        override fun observeAll(): Flow<List<Session>> = MutableStateFlow(rows.toList())
        override suspend fun byDay(day: Int): List<Session> = rows.filter { it.dayOfWeek == day }
        override suspend fun all(): List<Session> = rows.toList()
        override suspend fun byId(id: Long): Session? = rows.find { it.id == id }
        override suspend fun insert(session: Session): Long {
            val id = nextId++
            rows += session.copy(id = id)
            return id
        }
        override suspend fun update(session: Session) {
            val i = rows.indexOfFirst { it.id == session.id }
            if (i >= 0) rows[i] = session
        }
        override suspend fun delete(id: Long) {
            rows.removeAll { it.id == id }
        }
        override suspend fun clearAll() {
            rows.clear()
        }
    }

    private class FakeHabitDao : HabitDao {
        val habits = mutableListOf<Habit>()
        val checks = mutableListOf<HabitCheck>()

        override fun observeAll(): Flow<List<Habit>> = MutableStateFlow(habits.toList())
        override suspend fun all(): List<Habit> = habits.toList()
        override suspend fun allChecks(): List<HabitCheck> = checks.toList()
        override suspend fun insert(habit: Habit): Long {
            val id = (habits.maxOfOrNull { it.id } ?: 0L) + 1L
            habits += habit.copy(id = id)
            return id
        }
        override suspend fun update(habit: Habit) {
            val i = habits.indexOfFirst { it.id == habit.id }
            if (i >= 0) habits[i] = habit
        }
        override suspend fun delete(id: Long) {
            habits.removeAll { it.id == id }
        }
        override suspend fun checksForDate(date: String): List<HabitCheck> =
            checks.filter { it.date == date }
        override fun observeChecksForDate(date: String): Flow<List<HabitCheck>> =
            MutableStateFlow(checks.filter { it.date == date })
        override suspend fun checksBetween(fromIso: String, toIso: String): List<HabitCheck> =
            checks.filter { it.date in fromIso..toIso }
        override fun observeChecksBetween(fromIso: String, toIso: String): Flow<List<HabitCheck>> =
            MutableStateFlow(checks.filter { it.date in fromIso..toIso })
        override suspend fun check(habitId: Long, date: String): HabitCheck? =
            checks.find { it.habitId == habitId && it.date == date }
        override suspend fun insertCheck(check: HabitCheck): Long {
            checks += check
            return checks.size.toLong()
        }
        override suspend fun deleteCheck(habitId: Long, date: String) {
            checks.removeAll { it.habitId == habitId && it.date == date }
        }
        override suspend fun clearHabits() {
            habits.clear()
        }
        override suspend fun clearChecks() {
            checks.clear()
        }
        override suspend fun clearAll() {
            clearChecks(); clearHabits()
        }
    }

    // ---- CourseService ----

    @Test
    fun `course create validates name and trims`() = runTest {
        val svc = CourseService(FakeCourseDao(), FakeSessionDao())
        try {
            svc.createCourse("  ", null, "#fff", null, null)
            fail("blank name must be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("نام درس"))
        }
        val id = svc.createCourse("  مدار  ", null, "#fff", 3, null)
        assertEquals("مدار", svc.course(id)!!.name)
    }

    @Test
    fun `session create validates day and time order`() = runTest {
        val svc = CourseService(FakeCourseDao(), FakeSessionDao())
        try {
            svc.createSession(1, dayOfWeek = 7, 600, 660, null, "LECTURE")
            fail("day 7 must be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("روز کلاس"))
        }
        try {
            svc.createSession(1, 0, 660, 600, null, "LECTURE")
            fail("end before start must be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("ساعت پایان"))
        }
        val id = svc.createSession(1, 0, 600, 660, "سالن ۲", "LECTURE")
        assertEquals(600, svc.session(id)!!.startMinute)
    }

    // ---- HabitService ----

    @Test
    fun `habit create and update enforce the weekly target range`() = runTest {
        val svc = HabitService(FakeHabitDao(), clock)
        try {
            svc.createHabit("ورزش", 9)
            fail("target 9 must be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("هدف هفتگی"))
        }
        val id = svc.createHabit("ورزش", 3)
        try {
            svc.updateHabit(svc.habit(id)!!.copy(targetPerWeek = 0))
            fail("target 0 must be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("هدف هفتگی"))
        }
        assertEquals(3, svc.habit(id)!!.targetPerWeek)
    }

    @Test
    fun `habit check is idempotent and removable`() = runTest {
        val dao = FakeHabitDao()
        val svc = HabitService(dao, clock)
        val id = svc.createHabit("مطالعه", 5)

        svc.setCheck(id, "2026-10-31", true)
        svc.setCheck(id, "2026-10-31", true) // second check must not duplicate
        assertEquals(1, svc.checksForDate("2026-10-31").size)

        svc.setCheck(id, "2026-10-31", false)
        assertNull(svc.checkFor(id, "2026-10-31"))
    }
}
