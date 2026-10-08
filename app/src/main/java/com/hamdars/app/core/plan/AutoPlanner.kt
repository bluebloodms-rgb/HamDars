package com.hamdars.app.core.plan

import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Pure, deterministic auto-planner logic (§5). No Android dependencies —
 * fully unit-testable with a fixed [now].
 *
 * Day convention: 0 = Saturday .. 6 = Friday (Iranian week).
 * Dates are ISO "yyyy-MM-dd" strings; dueAt is ISO "yyyy-MM-ddTHH:mm".
 */
object AutoPlanner {

    const val CHUNK_MINUTES = 50
    const val MIN_GAP_MINUTES = 30
    const val MAX_BOOK_RATIO = 0.8
    const val MAX_CONSECUTIVE_SAME_TASK = 2

    /**
     * Minutes added to "now" when planning today, so a chunk never starts at
     * the instant of planning (no time to actually begin) and never lands in
     * the past. 5 minutes: long enough to be useful, short enough that a
     * 23:50 plan is not thrown away entirely.
     */
    const val PAST_GUARD_MINUTES = 5

    /** Minute-of-day for a local time, 0..1439. */
    fun minuteOfDay(t: LocalDateTime): Int = t.hour * 60 + t.minute

    /** Task data the planner needs (decoupled from the Room entity for testability). */
    data class TaskInput(
        val id: Long,
        val dueAt: LocalDateTime,
        /** HIGH=0, MEDIUM=1, LOW=2 for sorting. */
        val priorityRank: Int,
        val estimateMinutes: Int,
        /**
         * Credits of the linked course (0 = none/unknown).
         * Drives study weight: 3-credit courses need more study time, so their
         * tasks get a scaled-up estimate (see [effectiveEstimate]) and sort
         * earlier on ties (see [sortTasks]).
         */
        val courseCredits: Int = 0,
        /**
         * Course importance 1..5 (0 = none/unknown → treated as 3).
         * More important courses sort earlier (see [sortTasks]).
         */
        val courseImportance: Int = 0,
        /**
         * Course difficulty 1..5 (0 = none/unknown → treated as 3).
         * Harder courses need more minutes per estimated minute
         * (see [difficultyFactor]).
         */
        val courseDifficulty: Int = 0,
    )

    /** Busy intervals (sessions + fixed blocks) for a day, minutes from midnight. */
    data class Busy(val startMinute: Int, val endMinute: Int)

    /** A kept chunk that must not be touched (MANUAL or pinned AUTO). */
    data class Kept(val startMinute: Int, val endMinute: Int)

    /** One placement decision produced by the planner. */
    data class Placement(
        val date: String,
        val startMinute: Int,
        val durationMinutes: Int,
        val taskId: Long,
        /** True when the chunk ends after the task's dueAt (§5 step 5). Shown red. */
        val atRisk: Boolean,
    )

    /** One day's inputs. */
    data class DayInput(
        val busy: List<Busy> = emptyList(),
        val kept: List<Kept> = emptyList(),
    )

    /** Free gaps = complement of busy within [dayStart, dayEnd], kept iff >= 30 min. */
    fun freeGaps(busy: List<Busy>, dayStart: Int, dayEnd: Int): List<IntRange> {
        val merged = busy.sortedBy { it.startMinute }.fold(mutableListOf<IntRange>()) { acc, b ->
            val last = acc.lastOrNull()
            if (last != null && b.startMinute <= last.last) {
                acc[acc.lastIndex] = last.first..maxOf(last.last, b.endMinute)
            } else {
                acc += b.startMinute..b.endMinute
            }
            acc
        }
        val gaps = mutableListOf<IntRange>()
        var cursor = dayStart
        for (m in merged) {
            val end = minOf(m.first, dayEnd)
            if (end - cursor >= MIN_GAP_MINUTES) gaps += cursor..end
            cursor = maxOf(cursor, minOf(m.last, dayEnd))
            if (cursor >= dayEnd) break
        }
        if (dayEnd - cursor >= MIN_GAP_MINUTES) gaps += cursor..dayEnd
        return gaps
    }

    /**
     * Scaled study estimate: credit weight (see CourseRules.studyWeight)
     * times the difficulty factor. 60 min x 3 credits x difficulty 3
     * -> 90 min. Unknown/0 credits or difficulty -> neutral (1.0 each).
     */
    fun effectiveEstimate(task: TaskInput): Int {
        val w = CourseRules.studyWeight(task.courseCredits) * difficultyFactor(task.courseDifficulty)
        return maxOf(1, (task.estimateMinutes * w).toInt())
    }

    /**
     * Difficulty multiplier: 1 -> 0.67x, 3 -> 1.0x, 5 -> 1.33x.
     * Out-of-range (incl. 0 = unknown) behaves as 3.
     */
    fun difficultyFactor(difficulty: Int): Double {
        val d = if (difficulty in 1..5) difficulty else 3
        return 0.5 + d / 6.0
    }

    /** Importance rank for sorting: 1..5, out-of-range (incl. 0) as 3. */
    fun importanceRank(importance: Int): Int = if (importance in 1..5) importance else 3

    /**
     * Candidate ordering (§5 step 3): overdue first, dueAt asc, priority,
     * course importance desc, then course credits desc, then scaled estimate
     * asc. A more important course jumps ahead on ties — the planner spends
     * the day's limited budget where it matters most.
     */
    fun sortTasks(tasks: List<TaskInput>, now: LocalDateTime): List<TaskInput> =
        tasks.sortedWith(
            compareBy<TaskInput> { if (it.dueAt.isBefore(now)) 0 else 1 }
                .thenBy { it.dueAt }
                .thenBy { it.priorityRank }
                .thenByDescending { importanceRank(it.courseImportance) }
                .thenByDescending { it.courseCredits }
                .thenBy { effectiveEstimate(it) },
        )
    /**
     * Plans one or more days. [days] maps each ISO date to its busy + kept intervals.
     * Returns placements in chronological order. Never overlaps busy/kept time.
     */
    fun plan(
        days: Map<String, DayInput>,
        tasks: List<TaskInput>,
        now: LocalDateTime,
        dayStart: Int,
        dayEnd: Int,
    ): List<Placement> {
        val ordered = sortTasks(tasks, now)
        if (ordered.isEmpty()) return emptyList()
        // Remaining work per task, split into 50-min chunks (last may be shorter).
        val remaining: MutableMap<Long, ArrayDeque<Int>> = ordered.associate { t ->
            var left = effectiveEstimate(t).coerceAtLeast(1)
            val chunks = ArrayDeque<Int>()
            while (left > 0) {
                val c = minOf(CHUNK_MINUTES, left)
                chunks += c
                left -= c
            }
            t.id to chunks
        }.toMutableMap()

        val out = mutableListOf<Placement>()
        val todayIso = now.toLocalDate().toString()
        for ((dateIso, day) in days.entries.sortedBy { it.key }) {
            val date = LocalDate.parse(dateIso)
            // BUG-001: a date strictly before today gets no new AUTO placement
            // AT ALL. The old `todayIso` special case below sent every past
            // date to plain `dayStart`, which is how a Wednesday tap produced
            // chunks dated three days earlier. generateWeekly() now also clips
            // its window at today; this is the defence in depth.
            if (date.isBefore(now.toLocalDate())) continue
            val busy = day.busy.toMutableList()
            // Kept chunks count as busy so we never overlap them.
            day.kept.forEach { busy += Busy(it.startMinute, it.endMinute) }
            // Today never starts at dayStart: the part of the day already spent
            // is gone. Placement begins at max(dayStart, now + guard) so a plan
            // made at 15:00 can never drop a chunk at 07:00. Future days keep
            // the normal dayStart, and `kept` (pinned/manual) chunks are never
            // moved or deleted by this bound — only new AUTO placement is.
            val earliest = if (dateIso == todayIso) {
                maxOf(dayStart, minuteOfDay(now) + PAST_GUARD_MINUTES)
            } else {
                dayStart
            }
            if (earliest >= dayEnd) continue // today is effectively over
            val gaps = freeGaps(busy, earliest, dayEnd)
                .map { it.first to it.last }.toMutableList()
            val freeTotal = gaps.sumOf { it.second - it.first }
            if (freeTotal <= 0) continue // no free gap on this day (§5 edge case)
            var booked = 0
            val budget = (freeTotal * MAX_BOOK_RATIO).toInt()
            var lastTaskId: Long? = null
            var consecutive = 0
            // Tasks blocked this day because their next chunk fits nowhere.
            val blocked = mutableSetOf<Long>()

            while (booked < budget) {
                // Pick next task honoring the max-2-consecutive rule (§5 step 6):
                // after 2 in a row, force a different task or stop for the day.
                val pick = ordered.firstOrNull { t ->
                    t.id !in blocked &&
                        (remaining[t.id]?.isNotEmpty() == true) &&
                        !(t.id == lastTaskId && consecutive >= MAX_CONSECUTIVE_SAME_TASK)
                } ?: break
                val chunkLen = remaining[pick.id]!!.first()
                var placed = false
                for (gi in gaps.indices) {
                    val (gStart, gEnd) = gaps[gi]
                    val room = gEnd - gStart
                    if (room <= 0) continue
                    val budgetLeft = budget - booked
                    if (budgetLeft <= 0) break
                    val take = minOf(chunkLen, room, budgetLeft)
                    // Allow a chunk that exactly fills the gap even if short;
                    // otherwise keep the 30-min minimum for fragments.
                    if (take < chunkLen && take < MIN_GAP_MINUTES) continue
                    if (take <= 0) continue
                    val chunkEndDt = date.atTime(gStart / 60, gStart % 60)
                        .plusMinutes(take.toLong())
                    val risk = chunkEndDt.isAfter(pick.dueAt)
                    out += Placement(dateIso, gStart, take, pick.id, risk)
                    gaps[gi] = (gStart + take) to gEnd
                    booked += take
                    if (take == chunkLen) remaining[pick.id]!!.removeFirst()
                    else remaining[pick.id]!![0] = chunkLen - take
                    if (pick.id == lastTaskId) consecutive++ else {
                        lastTaskId = pick.id; consecutive = 1
                    }
                    placed = true
                    break
                }
                if (!placed) blocked += pick.id
            }
        }
        return out
    }
}
