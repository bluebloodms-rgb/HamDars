package com.hamdars.app.service

import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.Habit
import com.hamdars.app.data.db.HabitCheck
import com.hamdars.app.data.db.HabitDao
import com.hamdars.app.data.db.Session
import com.hamdars.app.data.db.SessionDao
import javax.inject.Inject
import javax.inject.Singleton

/**
 * BUG-014 / PD-008: WebRemote (and any future external caller) must not touch
 * DAOs directly — mutations route through services that own the validation.
 * These two services wrap exactly the surface WebApi used to reach into:
 * courses + sessions (one owner, they are one aggregate) and habits + checks.
 *
 * Contract for callers: missing rows return `null` (caller maps that to its
 * own 404), invalid input throws [IllegalArgumentException] with a Persian
 * message (caller maps that to 400). TaskService/ChellehService already
 * followed this shape.
 */
@Singleton
class CourseService @Inject constructor(
    private val courseDao: CourseDao,
    private val sessionDao: SessionDao,
) {
    // ---- reads ----

    suspend fun courses(): List<Course> = courseDao.allOrdered()

    suspend fun course(id: Long): Course? = courseDao.byId(id)

    suspend fun sessionsFor(courseId: Long): List<Session> =
        sessionDao.all().filter { it.courseId == courseId }
            .sortedWith(compareBy({ it.dayOfWeek }, { it.startMinute }))

    suspend fun sessionsByDay(day: Int): List<Session> = sessionDao.byDay(day)

    suspend fun session(id: Long): Session? = sessionDao.byId(id)

    // ---- writes (validation lives HERE, not in WebRemote) ----

    suspend fun createCourse(
        name: String,
        professor: String?,
        color: String,
        credits: Int?,
        notes: String?,
    ): Long {
        require(name.isNotBlank()) { "نام درس نمی‌تونه خالی باشه" }
        return courseDao.insert(
            Course(
                name = name.trim(),
                professor = professor?.trim()?.takeIf { it.isNotEmpty() },
                color = color,
                credits = credits,
                notes = notes?.trim()?.takeIf { it.isNotEmpty() },
            ),
        )
    }

    suspend fun updateCourse(course: Course): Course {
        require(course.name.isNotBlank()) { "نام درس نمی‌تونه خالی باشه" }
        courseDao.update(course)
        return course
    }

    suspend fun deleteCourse(id: Long) {
        courseDao.delete(id)
    }

    suspend fun createSession(
        courseId: Long,
        dayOfWeek: Int,
        startMinute: Int,
        endMinute: Int,
        location: String?,
        type: String,
    ): Long {
        require(dayOfWeek in 0..6) { "روز کلاس نامعتبر است" }
        require(endMinute > startMinute) { "ساعت پایان باید بعد از شروع باشد" }
        require(startMinute >= 0 && endMinute <= 24 * 60) { "ساعت کلاس نامعتبر است" }
        return sessionDao.insert(
            Session(
                courseId = courseId,
                dayOfWeek = dayOfWeek,
                startMinute = startMinute,
                endMinute = endMinute,
                location = location?.trim()?.takeIf { it.isNotEmpty() },
                type = type,
            ),
        )
    }

    suspend fun deleteSession(id: Long) {
        sessionDao.delete(id)
    }
}

@Singleton
class HabitService @Inject constructor(
    private val habitDao: HabitDao,
    private val clock: AppClock,
) {
    // ---- reads ----

    suspend fun habits(): List<Habit> = habitDao.all()

    suspend fun habit(id: Long): Habit? = habitDao.all().firstOrNull { it.id == id }

    suspend fun checksForDate(dateIso: String): List<HabitCheck> = habitDao.checksForDate(dateIso)

    suspend fun checkFor(habitId: Long, dateIso: String): HabitCheck? =
        habitDao.check(habitId, dateIso)

    suspend fun checksBetween(fromIso: String, toIso: String): List<HabitCheck> =
        habitDao.checksBetween(fromIso, toIso)

    // ---- writes ----

    suspend fun createHabit(name: String, targetPerWeek: Int): Long {
        require(name.isNotBlank()) { "نام عادت نمی‌تونه خالی باشه" }
        require(targetPerWeek in 1..7) { "هدف هفتگی باید بین ۱ تا ۷ باشد" }
        return habitDao.insert(Habit(name = name.trim(), targetPerWeek = targetPerWeek))
    }

    suspend fun updateHabit(habit: Habit): Habit {
        require(habit.name.isNotBlank()) { "نام عادت نمی‌تونه خالی باشه" }
        require(habit.targetPerWeek in 1..7) { "هدف هفتگی باید بین ۱ تا ۷ باشد" }
        habitDao.update(habit)
        return habit
    }

    suspend fun deleteHabit(id: Long) {
        habitDao.delete(id)
    }

    suspend fun setCheck(habitId: Long, dateIso: String, done: Boolean) {
        if (done) {
            if (habitDao.check(habitId, dateIso) == null) {
                habitDao.insertCheck(HabitCheck(habitId = habitId, date = dateIso))
            }
        } else {
            habitDao.deleteCheck(habitId, dateIso)
        }
    }
}
