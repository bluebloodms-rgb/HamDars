package com.hamdars.app.service

import com.hamdars.app.core.model.BiteKind
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.Chelleh
import com.hamdars.app.data.db.ChellehDao
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.DailyBite
import com.hamdars.app.data.db.GrowthHabit
import com.hamdars.app.data.db.Habit
import com.hamdars.app.data.db.HabitCheck
import com.hamdars.app.data.db.HabitDao
import com.hamdars.app.data.db.Session
import com.hamdars.app.data.db.SessionDao
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice 6: the daily briefing card composes classes / deadlines / habits /
 * chelleh into Persian lines — and does it READ-ONLY (the chelleh line comes
 * from the lazy projection, so building a briefing must never write).
 */
class BriefingServiceTest {

    // Saturday 2026-10-31, 09:30 — within the grace window (before noon).
    private val now: LocalDateTime = LocalDateTime.of(2026, 10, 31, 9, 30)

    private val clock = object : AppClock {
        override fun now(): LocalDateTime = now
    }

    private class FakeCourseDao(vararg courses: Course) : CourseDao {
        val rows = courses.toMutableList()
        override fun observeAll(): Flow<List<Course>> = MutableStateFlow(rows.toList())
        override suspend fun allOrdered(): List<Course> = rows.toList()
        override suspend fun byId(id: Long): Course? = rows.find { it.id == id }
        override suspend fun insert(course: Course): Long = 0
        override suspend fun update(course: Course) = Unit
        override suspend fun delete(id: Long) = Unit
        override suspend fun clearAll() = Unit
    }

    private class FakeSessionDao(vararg sessions: Session) : SessionDao {
        val rows = sessions.toMutableList()
        override fun observeAll(): Flow<List<Session>> = MutableStateFlow(rows.toList())
        override suspend fun byDay(day: Int): List<Session> = rows.filter { it.dayOfWeek == day }
        override suspend fun all(): List<Session> = rows.toList()
        override suspend fun byId(id: Long): Session? = rows.find { it.id == id }
        override suspend fun insert(session: Session): Long = 0
        override suspend fun update(session: Session) = Unit
        override suspend fun delete(id: Long) = Unit
        override suspend fun clearAll() = Unit
    }

    private class FakeTaskDao(vararg tasks: Task) : TaskDao {
        val rows = tasks.toMutableList()
        override fun observeAll(): Flow<List<Task>> = MutableStateFlow(rows.toList())
        override fun observeByDomain(domain: String?): Flow<List<Task>> =
            MutableStateFlow(rows.filter { it.domain == domain })
        override fun observeByProject(projectId: Long): Flow<List<Task>> =
            MutableStateFlow(rows.filter { it.projectId == projectId })
        override fun observeOpenCountForProject(projectId: Long): Flow<Int> =
            MutableStateFlow(rows.count { it.projectId == projectId && it.status != "DONE" })
        override suspend fun byId(id: Long): Task? = rows.find { it.id == id }
        override suspend fun openTasks(): List<Task> = rows.filter { it.status != "DONE" }
        override fun observeOverdueCount(nowIso: String): Flow<Int> = MutableStateFlow(0)
        override suspend fun all(): List<Task> = rows.toList()
        override suspend fun insert(task: Task): Long = 0
        override suspend fun insertAllAtomic(tasks: List<Task>): List<Long> = emptyList()
        override suspend fun deleteByIds(ids: List<Long>) = Unit
        override suspend fun update(task: Task) = Unit
        override suspend fun delete(id: Long) = Unit
        override suspend fun setStatus(id: Long, status: String, completedAt: String?) = Unit
        override suspend fun clearAll() = Unit
    }

    private class FakeHabitDao(vararg habits: Habit) : HabitDao {
        val rows = habits.toMutableList()
        val checks = mutableListOf<HabitCheck>()
        override fun observeAll(): Flow<List<Habit>> = MutableStateFlow(rows.toList())
        override suspend fun all(): List<Habit> = rows.toList()
        override suspend fun allChecks(): List<HabitCheck> = checks.toList()
        override suspend fun insert(habit: Habit): Long = 0
        override suspend fun update(habit: Habit) = Unit
        override suspend fun delete(id: Long) = Unit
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
        override suspend fun insertCheck(check: HabitCheck): Long = 0
        override suspend fun deleteCheck(habitId: Long, date: String) = Unit
        override suspend fun clearHabits() = Unit
        override suspend fun clearChecks() = Unit
        override suspend fun clearAll() = Unit
    }

    /** Only the paths BriefingService + ChellehService.computeEvaluation touch. */
    private class FakeChellehDao(
        val habits: List<GrowthHabit> = emptyList(),
        val chellehs: List<Chelleh> = emptyList(),
        val bites: List<DailyBite> = emptyList(),
    ) : ChellehDao {
        var writes = 0
        override fun observeHabits(): Flow<List<GrowthHabit>> = MutableStateFlow(habits)
        override suspend fun allHabits(): List<GrowthHabit> = habits
        override suspend fun habitById(id: Long): GrowthHabit? = habits.find { it.id == id }
        override suspend fun activeHabits(): List<GrowthHabit> = habits.filter { it.status == "ACTIVE" }
        override suspend fun insertHabit(habit: GrowthHabit): Long { writes++; return 0 }
        override suspend fun updateHabit(habit: GrowthHabit) { writes++ }
        override suspend fun setHabitStatus(habitId: Long, status: String) { writes++ }
        override suspend fun deleteHabit(id: Long) { writes++ }
        override suspend fun activeChelleh(habitId: Long): Chelleh? =
            chellehs.find { it.habitId == habitId && it.status == "ACTIVE" }
        override suspend fun chellehsFor(habitId: Long): List<Chelleh> =
            chellehs.filter { it.habitId == habitId }
        override suspend fun allChellehs(): List<Chelleh> = chellehs
        override suspend fun insertChelleh(chelleh: Chelleh): Long { writes++; return 0 }
        override suspend fun updateChelleh(chelleh: Chelleh) { writes++ }
        override suspend fun biteForDate(habitId: Long, date: String): DailyBite? =
            bites.find { it.habitId == habitId && it.date == date }
        override fun observeBiteForDate(habitId: Long, date: String): Flow<DailyBite?> =
            MutableStateFlow(bites.find { it.habitId == habitId && it.date == date })
        override suspend fun bitesForChelleh(chellehId: Long): List<DailyBite> =
            bites.filter { it.chellehId == chellehId }
        override suspend fun bitesForHabit(habitId: Long): List<DailyBite> =
            bites.filter { it.habitId == habitId }
        override suspend fun bitesBetween(fromIso: String, toIso: String): List<DailyBite> =
            bites.filter { it.date in fromIso..toIso }
        override suspend fun allBites(): List<DailyBite> = bites
        override suspend fun insertBite(bite: DailyBite): Long { writes++; return 0 }
        override suspend fun updateBite(bite: DailyBite) { writes++ }
        override suspend fun deleteBite(habitId: Long, date: String) { writes++ }
        override suspend fun clearBites() { writes++ }
        override suspend fun clearChellehs() { writes++ }
        override suspend fun clearGrowthHabits() { writes++ }
        override fun observeGrowthWithProgress(): Flow<List<ChellehDao.GrowthWithProgress>> =
            MutableStateFlow(
                habits.map { ChellehDao.GrowthWithProgress(it, chellehs.filter { c -> c.habitId == it.id }) },
            )
    }

    private val settings = object : ChellehSettingsStore {
        override suspend fun graceEnabled(): Boolean = true
        override suspend fun nudgeTime(): Int = 21 * 60
    }

    private fun service(
        courses: Array<out Course> = emptyArray(),
        sessions: Array<out Session> = emptyArray(),
        tasks: Array<out Task> = emptyArray(),
        habits: Array<out Habit> = emptyArray(),
        chellehDao: FakeChellehDao = FakeChellehDao(),
    ): BriefingService {
        val chellehService = ChellehService(chellehDao, clock, settings)
        return BriefingService(
            sessionDao = FakeSessionDao(*sessions),
            courseDao = FakeCourseDao(*courses),
            taskDao = FakeTaskDao(*tasks),
            habitDao = FakeHabitDao(*habits),
            chellehDao = chellehDao,
            chellehService = chellehService,
            clock = clock,
        )
    }

    @Test
    fun `empty day produces an empty briefing`() = runTest {
        val b = service().build()
        assertTrue(b.isEmpty)
    }

    @Test
    fun `classes deadlines and habits land in the briefing with Persian digits`() = runTest {
        // 2026-10-31 is a Saturday → Iranian dow 0.
        val b = service(
            courses = arrayOf(Course(id = 1, name = "مدار", color = "#fff")),
            sessions = arrayOf(
                Session(courseId = 1, dayOfWeek = JalaliDate.iranDayOfWeek(now.toLocalDate()), startMinute = 10 * 60 + 30, endMinute = 12 * 60, location = null, type = "LECTURE"),
            ),
            tasks = arrayOf(
                Task(id = 1, title = "گزارش آزمایشگاه", type = "LAB_REPORT", dueAt = "2026-10-31T18:00", priority = "HIGH", status = "TODO", createdAt = "2026-10-30T09:00"),
                Task(id = 2, title = "عقب‌افتاده قدیمی", type = "OTHER", dueAt = "2026-10-01T09:00", priority = "LOW", status = "TODO", createdAt = "2026-09-30T09:00"),
            ),
            habits = arrayOf(Habit(id = 1, name = "مطالعه", targetPerWeek = 5)),
        ).build()

        val text = b.lines.joinToString("\n")
        assertTrue(text.contains("مدار"))
        assertTrue(text.contains("۱۰:۳۰"))
        assertTrue(text.contains("گزارش آزمایشگاه"))
        assertTrue(text.contains("عقب‌افتاده"))
        assertTrue(text.contains("عادت‌ها"))
    }

    @Test
    fun `chelleh line comes from the lazy projection and writes nothing`() = runTest {
        val habit = GrowthHabit(
            id = 1, name = "ورزش", emoji = "🏃", metric = "QUANTITY", unit = "کیلومتر",
            finalValue = 10.0, startDate = "2026-10-27", status = "ACTIVE",
            createdAt = "2026-10-27T09:00",
        )
        val chelleh = Chelleh(
            id = 10, habitId = 1, attempt = 1, number = 1, startDate = "2026-10-27",
            status = "ACTIVE", smallValue = 3.0, specialValue = 0.0, emergencyValue = 0.0,
        )
        val bites = listOf("2026-10-27", "2026-10-28", "2026-10-29", "2026-10-30").map { d ->
            DailyBite(habitId = 1, chellehId = 10, date = d, bite = BiteKind.SMALL.name, recordedAt = "${d}T20:00")
        }
        val chellehDao = FakeChellehDao(listOf(habit), listOf(chelleh), bites)
        val b = service(chellehDao = chellehDao).build()

        val chellehLine = b.lines.first { it.contains("چله") }
        // Day 5 of the chelleh, all bites in place → the healthy line with the day.
        assertTrue(chellehLine.contains("روز"))
        assertTrue("building a briefing must not write the chelleh tables", chellehDao.writes == 0)
    }
}
