package com.hamdars.app.service

import com.hamdars.app.core.chelleh.ChellehEngine
import com.hamdars.app.core.model.BiteKind
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Chelleh
import com.hamdars.app.data.db.ChellehDao
import com.hamdars.app.data.db.DailyBite
import com.hamdars.app.data.db.GrowthHabit
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BUG-005 / PD-007 regression: **app launch must be strictly read-only**.
 *
 * The bug (re-observed 2026-10-13: chellehs 8→10 across relaunches with zero
 * user action): `HamdarsApp.onCreate()` ran `evaluateAll()`, so every cold
 * start wrote FAILED/COMPLETED transitions and even inserted new chelleh rows.
 *
 * These tests pin the new contract at the service level with a DAO double that
 * counts every write:
 *  1. `computeEvaluation` (the launch-time projection path) performs ZERO
 *     writes, no matter what the engine concludes;
 *  2. `evaluateAll` (the explicit persist path) still writes the transitions;
 *  3. the projection agrees with what the engine would persist.
 */
class ChellehServiceLazyTest {

    private val now: LocalDateTime = LocalDateTime.of(2026, 10, 31, 14, 0)

    private val clock = object : AppClock {
        override fun now(): LocalDateTime = now
    }

    private val settings = object : ChellehSettingsStore {
        override suspend fun graceEnabled(): Boolean = true
        override suspend fun nudgeTime(): Int = 21 * 60
    }

    /** A habit whose chelleh started 5 days ago, with bites only on days 1-3. */
    private fun seedFailingHabit(dao: WriteCountingChellehDao): Long {
        dao.habits += GrowthHabit(
            id = 1, name = "ورزش", emoji = "🏃", metric = "QUANTITY", unit = "کیلومتر",
            finalValue = 10.0, startDate = "2026-10-27", status = "ACTIVE",
            createdAt = "2026-10-27T09:00",
        )
        dao.chellehs += Chelleh(
            id = 10, habitId = 1, attempt = 1, number = 1, startDate = "2026-10-27",
            status = "ACTIVE", smallValue = 3.0, specialValue = 0.0, emergencyValue = 0.0,
        )
        // Bites on days 1-3; day 4 (10-30) missed and the grace window is closed
        // at 14:00 → the engine concludes FAILED(firstMissedDate = 2026-10-30).
        listOf("2026-10-27", "2026-10-28", "2026-10-29").forEach { d ->
            dao.bites += DailyBite(
                habitId = 1, chellehId = 10, date = d,
                bite = BiteKind.SMALL.name, recordedAt = "${d}T20:00",
            )
        }
        return 1L
    }

    @Test
    fun `launch projection writes nothing even when the engine concludes FAILED`() = runTest {
        val dao = WriteCountingChellehDao()
        seedFailingHabit(dao)
        val service = ChellehService(dao, clock, settings)

        val result = service.computeEvaluation(1L)

        // The engine DOES conclude a rollover…
        assertTrue(
            "seed must produce a non-healthy result",
            result != ChellehEngine.RolloverResult.Healthy,
        )
        // …but the launch path must not have written a single row.
        assertEquals(
            "computeEvaluation must be read-only (writes: ${dao.writeLog})",
            0,
            dao.writeCount,
        )
        // And the DB state is untouched: the chelleh is still ACTIVE in Room.
        assertEquals("ACTIVE", dao.activeChelleh(1L)!!.status)
    }

    @Test
    fun `projection is null when there is no active chelleh`() = runTest {
        val dao = WriteCountingChellehDao()
        val service = ChellehService(dao, clock, settings)
        assertNull(service.computeEvaluation(99L))
        assertEquals(0, dao.writeCount)
    }

    @Test
    fun `evaluateAll persists the transitions the projection only reports`() = runTest {
        val dao = WriteCountingChellehDao()
        seedFailingHabit(dao)
        val service = ChellehService(dao, clock, settings)

        val projected = service.computeEvaluation(1L)
        assertEquals(0, dao.writeCount)

        service.evaluateAll()

        assertTrue(
            "evaluateAll must write the FAILED transition",
            dao.writeLog.any { it.startsWith("updateChelleh") },
        )
        // Projection and persistence agree on the outcome.
        assertTrue(projected is ChellehEngine.RolloverResult.Failed)
        assertTrue(dao.chellehs.first { it.id == 10L }.status == "FAILED")
    }

    /** Counts every mutating DAO call; used by all tests above. */
    private class WriteCountingChellehDao : ChellehDao {
        val habits = mutableListOf<GrowthHabit>()
        val chellehs = mutableListOf<Chelleh>()
        val bites = mutableListOf<DailyBite>()
        val writeLog = mutableListOf<String>()
        val writeCount get() = writeLog.size

        private fun <T> write(name: String, block: () -> T): T {
            writeLog += name
            return block()
        }

        override fun observeHabits(): Flow<List<GrowthHabit>> =
            MutableStateFlow(habits.filter { it.status != "ARCHIVED" })

        override suspend fun allHabits(): List<GrowthHabit> = habits.toList()
        override suspend fun habitById(id: Long): GrowthHabit? = habits.find { it.id == id }
        override suspend fun activeHabits(): List<GrowthHabit> =
            habits.filter { it.status == "ACTIVE" }

        override suspend fun insertHabit(habit: GrowthHabit): Long =
            write("insertHabit") { habits += habit; habit.id }

        override suspend fun updateHabit(habit: GrowthHabit) =
            write("updateHabit") { habits.replaceAll { if (it.id == habit.id) habit else it } }

        override suspend fun setHabitStatus(habitId: Long, status: String) =
            write("setHabitStatus") {
                habits.replaceAll { if (it.id == habitId) it.copy(status = status) else it }
            }

        override suspend fun deleteHabit(id: Long) {
            write("deleteHabit") { habits.removeAll { it.id == id } }
        }

        override suspend fun activeChelleh(habitId: Long): Chelleh? =
            chellehs.find { it.habitId == habitId && it.status == "ACTIVE" }

        override suspend fun chellehsFor(habitId: Long): List<Chelleh> =
            chellehs.filter { it.habitId == habitId }

        override suspend fun allChellehs(): List<Chelleh> = chellehs.toList()

        override suspend fun insertChelleh(chelleh: Chelleh): Long =
            write("insertChelleh") { chellehs += chelleh; chelleh.id }

        override suspend fun updateChelleh(chelleh: Chelleh) =
            write("updateChelleh") { chellehs.replaceAll { if (it.id == chelleh.id) chelleh else it } }

        override suspend fun biteForDate(habitId: Long, date: String): DailyBite? =
            bites.find { it.habitId == habitId && it.date == date }

        override fun observeBiteForDate(habitId: Long, date: String): Flow<DailyBite?> =
            MutableStateFlow(biteForDateSync(habitId, date))

        private fun biteForDateSync(habitId: Long, date: String): DailyBite? =
            bites.find { it.habitId == habitId && it.date == date }

        override suspend fun bitesForChelleh(chellehId: Long): List<DailyBite> =
            bites.filter { it.chellehId == chellehId }

        override suspend fun bitesForHabit(habitId: Long): List<DailyBite> =
            bites.filter { it.habitId == habitId }

        override suspend fun bitesBetween(fromIso: String, toIso: String): List<DailyBite> =
            bites.filter { it.date in fromIso..toIso }

        override suspend fun allBites(): List<DailyBite> = bites.toList()

        override suspend fun insertBite(bite: DailyBite): Long =
            write("insertBite") { bites += bite; 1L }

        override suspend fun updateBite(bite: DailyBite) =
            write("updateBite") { bites.replaceAll { if (it.date == bite.date && it.habitId == bite.habitId) bite else it } }

        override suspend fun deleteBite(habitId: Long, date: String) {
            write("deleteBite") { bites.removeAll { it.habitId == habitId && it.date == date } }
        }

        override suspend fun clearBites() = write("clearBites") { bites.clear() }
        override suspend fun clearChellehs() = write("clearChellehs") { chellehs.clear() }
        override suspend fun clearGrowthHabits() = write("clearGrowthHabits") { habits.clear() }

        override fun observeGrowthWithProgress(): Flow<List<ChellehDao.GrowthWithProgress>> =
            MutableStateFlow(
                habits.filter { it.status != "ARCHIVED" }.map { h ->
                    ChellehDao.GrowthWithProgress(h, chellehs.filter { it.habitId == h.id })
                },
            )
    }
}
