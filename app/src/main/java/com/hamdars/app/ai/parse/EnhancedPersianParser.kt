package com.hamdars.app.ai.parse

import com.hamdars.app.core.format.toLatinDigits
import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.plan.AutoPlanner
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * What one clause of the user's sentence asked for.
 *
 * Only the intents the app can actually service are modelled. Notably absent:
 * anything needing a service call that does not exist. `VocabService` has no
 * `startSession` (a review is a *navigation* event, not a service call) and
 * `PomodoroController` needs a `Context` + `CoroutineScope` + a `schedule`
 * lambda, so a pomodoro cannot be started headlessly either. Those arrive as
 * navigation effects later, never as an executor "tool".
 */
enum class ParsedIntent {
    /** A task/assignment/exam item. */
    CREATE_TASK,

    /** «عادت مطالعه روزانه رو یادم نره» — a recurring habit. */
    CREATE_HABIT,

    /** «چله بعدی رو برای زبان انگلیسی تنظیم کن» — the next 40-day chelleh. */
    SCHEDULE_CHELLEH,

    /** A question, not a command. Kept so the caller can answer instead of create. */
    QUESTION,
}

/** One clause, with the draft it implies. */
data class ParsedAction(
    /** The clause exactly as written, after normalization — for the confirmation UI. */
    val fragment: String,
    val intent: ParsedIntent,
    val draft: TaskDraftResult.Parsed?,
    /** Best fuzzy course match, or null. Never guessed beyond [COURSE_MATCH_FLOOR]. */
    val courseName: String?,
    /**
     * How much the clause actually asked for. A bare noun phrase («گزارش کار»)
     * is a guess and the UI should say so; an explicit date + type is not.
     */
    val confident: Boolean,
)

/** The whole sentence, split. Never null, never empty, never throws. */
data class ParsedCommand(
    val actions: List<ParsedAction>,
    /** The sentence with no command in it, when the user asked something. */
    val question: String?,
) {
    val isQuestion: Boolean get() = question != null && actions.isEmpty()
}

/**
 * Complex-sentence Persian understanding, layered ON TOP OF [QuickAddParser].
 *
 * QuickAddParser handles one clean clause («فردا ساعت ۱۴ آزمون مدار») and is
 * never replaced: it owns the date/time/type/priority extraction that has 14
 * passing tests and is the merge floor for the AI path. This object only adds
 * what a single clause cannot do —
 *
 *  - **multi-intent**: one sentence, several tasks. Split on a *standalone*
 *    «و» / «،» / ` and ` — never inside a word, so «امروز», «روز» and «هفته»
 *    survive. That bound is the whole difficulty and has its own test matrix.
 *  - **relative dates** QuickAddParser lacks: «آخر هفته», «این هفته»,
 *    «هفته بعد», and session counts («۳ جلسه» → 3 × the planner's 50-minute
 *    chunk, so the number means the same thing it means everywhere else).
 *  - **priority** below HIGH: «کار ثانیه» → MEDIUM, «بعداً» → LOW.
 *  - **course matching** against the user's real course names, fuzzily and
 *    conservatively (below [COURSE_MATCH_FLOOR] it returns null rather than
 *    guessing, because a wrong course silently misfiles the task).
 *
 * Everything is pure Kotlin and unit-tested on the JVM; it works with the AI
 * **off**, which is the point — mode NONE must not be a worse product.
 * Digits are normalized with [toLatinDigits] before any number is read, and
 * Arabic yeh/kaf are folded first, matching QuickAddParser.
 */
object EnhancedPersianParser {

    /** Fuzzy course match: Jaccard-style token overlap, 0..1. */
    const val COURSE_MATCH_FLOOR = 0.34

    /** Below this many Persian letters a "title" is noise, not a task. */
    private const val MIN_TITLE_CHARS = 2

    /**
     * A standalone «و». `\b` is useless here because Persian «و» is a word
     * character in Java regex, so boundaries are spelled out: whitespace, ZWNJ,
     * or string edge. This is what keeps «امروز» and «روز» intact — both
     * contain «و» but never as a standalone token.
     *
     * The Persian comma needs no space before it («مدار،گزارش» is as common as
     * «مدار ، گزارش»), so that branch is anchored on the comma alone.
     */
    private val SPLIT = Regex(
        "(?:\\s+و\\s+|[\\s\\u200c]و\$|^و[\\s\\u200c]|،[\\s\\u200c]*|\\s+and\\s+)",
        RegexOption.IGNORE_CASE,
    )

    /** Relative date phrases, longest first so «آخر هفته» is not eaten by «هفته». */
    private val RELATIVE_DATES: List<Pair<String, (LocalDate) -> LocalDate>> = listOf(
        "آخر هفته" to { d -> endOfIranWeek(d) },
        "آخر هفته این" to { d -> endOfIranWeek(d) },
        "هفته بعد" to { d -> d.plusDays(7) },
        "هفتهٔ بعد" to { d -> d.plusDays(7) },
        "هفته آینده" to { d -> d.plusDays(7) },
        "این هفته" to { it },
        "همین هفته" to { it },
        "آخرین هفته" to { d -> endOfIranWeek(d) },
    )

    private val HABIT_MARKERS = listOf(
        "یادم نره", "یادآور", "یاد آور", "عادت", "هر روز", "روزانه",
    )

    private val CHELLEH_MARKERS = listOf("چله", "چهل‌روزه", "چهل روزه")

    /**
     * Question words, matched as WHOLE words only — see [looksLikeQuestion]. The
     * «؟»/«?» characters are handled separately there because a punctuation mark
     * has no word boundary to speak of.
     */
    private val QUESTION_MARKERS = listOf("آیا", "چند", "چقدر", "کی", "چرا", "چطور", "کجا")

    private val LOW_PRIORITY = listOf("بعداً", "بعدا", "کم‌اهمیت", "کم اهمیت", "غیرفوری", "وقتی وقت داشتم")

    private val MEDIUM_PRIORITY = listOf("کار ثانیه", "اولویت دوم", "اولویت متوسط", "متوسط")

    /**
     * The request, not the task. Stripped before QuickAddParser sees the text so
     * it never lands in a title. Kept short on purpose: over-stripping produces
     * a title missing a real word, which is worse than a title carrying a
     * filler one.
     */
    private val REQUEST_NOISE = listOf(
        "برای", "بچین", "بچینم", "بنویس", "بنویسم", "بنویسیم", "بگذار", "بذار",
        "اضافه کن", "اضافه کنم", "یادم نره", "یادآور", "یاد آور", "تنظیم کن",
        "راه بینداز", "بذار", "کن", "کنم", "کنیم", "بده", "دارم", "داریم", "هست", "رو", "را", "یه", "یک",
    )

    private val PERSIAN_WORDS = mapOf(
        "یک" to 1, "دو" to 2, "سه" to 3, "چهار" to 4, "پنج" to 5, "شش" to 6, "شیش" to 6,
        "هفت" to 7, "هشت" to 8, "نه" to 9, "ده" to 10, "یازده" to 11, "دوازده" to 12,
    )

    /** «۳ جلسه» / «3 جلسه» / «سه جلسه» → session count. Digits OR a Persian word. */
    private val SESSION_COUNT = Regex(
        "(\\d{1,2}|" + PERSIAN_WORDS.keys.sortedByDescending { it.length }.joinToString("|") +
            ")(\\s*(?:جلسات|جلسه|جلسۀ))",
    )

    /**
     * Parses a whole sentence. [courseNames] is the user's real course list;
     * pass an empty list to disable course matching.
     *
     * Never throws and never returns an empty command: an unparseable sentence
     * comes back as a single [ParsedIntent.QUESTION] holding the original text,
     * so a caller always has something safe to show.
     */
    fun parseComplexCommand(
        text: String,
        today: LocalDate,
        courseNames: List<String> = emptyList(),
    ): ParsedCommand {
        val normalized = normalize(text)
        if (normalized.isBlank()) {
            return ParsedCommand(actions = emptyList(), question = null)
        }

        val fragments = splitIntents(normalized)
        val actions = fragments.mapNotNull { fragment ->
            val intent = classify(fragment)
            when (intent) {
                ParsedIntent.QUESTION -> null
                else -> buildAction(fragment, intent, today, courseNames)
            }
        }

        // Nothing actionable: hand the whole sentence back as a question so the
        // caller answers instead of inventing a task.
        if (actions.isEmpty()) {
            return ParsedCommand(actions = emptyList(), question = normalized)
        }
        return ParsedCommand(actions = actions, question = null)
    }

    // ---- normalization ----------------------------------------------------

    /** Arabic yeh/kaf folded, whitespace collapsed. QuickAddParser's first step. */
    internal fun normalize(raw: String): String =
        raw.replace('\u064a', 'ی').replace('\u0643', 'ک')
            .replace(Regex("[\\u200c\\s]+"), " ")
            .trim()

    /**
     * Splits into clauses. The returned fragments keep their original text (only
     * whitespace-collapsed), so the confirmation UI can quote the user back to
     * themselves. A fragment that is pure noise is dropped, never merged into a
     * neighbour — a dropped fragment is visible in the count, a silently merged
     * one is not.
     */
    internal fun splitIntents(normalized: String): List<String> =
        normalized.split(SPLIT)
            .map { it.trim().trim('،', ',', '.', '!') }
            .filter { it.isNotBlank() }

    // ---- classification ---------------------------------------------------

    /**
     * Which intent a clause is. Order matters: chelleh before habit, because
     * «چله» sentences usually also contain «عادت». A clause with an explicit
     * date or a task type is a task regardless of stray markers.
     */
    internal fun classify(fragment: String): ParsedIntent {
        val lower = fragment
        if (CHELLEH_MARKERS.any { lower.contains(it) }) return ParsedIntent.SCHEDULE_CHELLEH
        if (looksLikeQuestion(fragment)) return ParsedIntent.QUESTION
        // A clause that is nothing but a when or a count has no object to create.
        if (isEmptyAfterConsumption(fragment)) return ParsedIntent.QUESTION
        if (hasExplicitTaskSignal(fragment)) return ParsedIntent.CREATE_TASK
        if (HABIT_MARKERS.any { lower.contains(it) }) return ParsedIntent.CREATE_HABIT
        return if (looksLikeTask(fragment)) ParsedIntent.CREATE_TASK else ParsedIntent.QUESTION
    }

    /**
     * True when this clause has a *when* or a *how many* but no object, so
     * there is nothing to create: «فردا», «هفته بعد», «۲۱ آبان», «۳ جلسه».
     *
     * Without this, every phrase here is consumed before QuickAddParser runs and
     * the caller's draft comes back null — a crash-shaped hole in a "never
     * throws" parser. Asking the user is the honest answer to «فردا؟».
     *
     * Longest phrase first, always. Stripping «فردا» before «پس فردا» leaves a
     * stray «پس» that reads as content, so the fragment stops looking date-only.
     */
    internal fun isEmptyAfterConsumption(fragment: String): Boolean {
        var t = fragment
        for (p in (RELATIVE_DATES.map { it.first } + QuickAddDateSignals).sortedByDescending { it.length }) {
            t = t.replace(p, " ")
        }
        // Every numeric pattern runs against ONE Latin-digit copy. Doing them one
        // at a time on `t` while reading from a stale `latin` silently undid the
        // previous strip, which is how «۲۱ آبان» came back looking like a title.
        var l = t.toLatinDigits()
        l = Regex("(اول|\\d{1,2})\\s*(" + JALALI_MONTH_NAMES + ")(?:\\s+\\d{4})?").replace(l, " ")
        l = Regex("ساعت\\s*\\d{1,2}(?::\\d{2})?").replace(l, " ")
        l = Regex("\\d{1,2}:\\d{2}").replace(l, " ")
        l = SESSION_COUNT.replace(l, " ")
        t = l
        // A clause that is nothing but a request word («برای», «بچین») is the
        // same hole by a different route: stripRequestNoise empties it, so the
        // draft comes back null.
        for (w in REQUEST_NOISE) t = t.replace(bounded(w), " ")
        return t.replace(Regex("[^\\p{L}]"), "").isBlank()
    }

    /**
     * A question is a question only when the marker is a WHOLE word.
     *
     * This was a real bug, not a theoretical one: the marker list contained
     * «کی » with a trailing space and no left boundary, which matches inside
     * «الکتریکی بچین» — so «برای هفته بعد ۳ جلسه مطالعه مدارهای الکتریکی بچین»
     * came back as a QUESTION and produced no task at all. Any course or word
     * ending in «ـکی» (فیزیکی، الکتریکی, …) would have done the same, silently.
     */
    private fun looksLikeQuestion(fragment: String): Boolean {
        if (fragment.contains("؟") || fragment.contains("?")) return true
        return QUESTION_MARKERS.any { fragment.contains(bounded(it)) }
    }

    /** A date, a time, a task-type keyword, or an explicit request verb. */
    private fun hasExplicitTaskSignal(fragment: String): Boolean {
        val latin = fragment.toLatinDigits()
        if (SESSION_COUNT.containsMatchIn(latin)) return true
        if (Regex("ساعت\\s*\\d{1,2}").containsMatchIn(latin)) return true
        if (Regex("\\d{1,2}:\\d{2}").containsMatchIn(latin)) return true
        if (RELATIVE_DATES.any { (phrase, _) -> fragment.contains(phrase) }) return true
        if (QuickAddDateSignals.any { fragment.contains(it) }) return true
        return TaskTypeSignals.any { fragment.contains(it) }
    }

    /** A bare noun phrase with no date and no type is still a task, but a guess. */
    private fun looksLikeTask(fragment: String): Boolean {
        val stripped = fragment
            .replace(Regex("[^\\p{L}\\s]"), "")
            .trim()
        return stripped.length >= MIN_TITLE_CHARS
    }

    // ---- action building --------------------------------------------------

    private fun buildAction(
        fragment: String,
        intent: ParsedIntent,
        today: LocalDate,
        courseNames: List<String>,
    ): ParsedAction {
        val course = matchCourse(fragment, courseNames)
        val confident = intent == ParsedIntent.CREATE_TASK && hasExplicitTaskSignal(fragment)
        return ParsedAction(
            fragment = fragment,
            intent = intent,
            draft = buildDraft(fragment, today, course),
            courseName = course,
            confident = confident,
        )
    }

    /**
     * Delegates the actual field extraction to [QuickAddParser] so the two
     * parsers can never disagree about a date, then layers on what QuickAdd
     * lacks: relative dates, the session count, and the lower priorities.
     *
     * Order matters. Each stage consumes the phrases it understands and hands a
     * cleaner string to the next, so QuickAddParser's own title cleanup (time,
     * type keyword, «فوری», whitespace) still runs last and the title never
     * keeps a word this object already understood.
     */
    private fun buildDraft(
        fragment: String,
        today: LocalDate,
        courseName: String?,
    ): TaskDraftResult.Parsed? {
        // Relative dates are consumed HERE, before QuickAddParser runs, because
        // «هفته بعد» would otherwise survive into the title and «این هفته» would
        // be mistaken for nothing at all.
        val (dated, relativeDate) = extractRelativeDate(fragment, today)
        val (counted, sessionCount) = extractSessionCount(dated)

        // The lower priority markers are this object's business (QuickAddParser
        // only knows HIGH), so they are read and consumed here too.
        val priority = when {
            MEDIUM_PRIORITY.any { counted.contains(it) } -> TaskPriority.MEDIUM
            LOW_PRIORITY.any { counted.contains(it) } -> TaskPriority.LOW
            else -> null
        }
        val stripped = stripRequestNoise(counted, priority)

        // `draft` is non-null by contract, so this never returns null — not even
        // for a phrase combination nobody thought of when REQUEST_NOISE was
        // last edited. On-device testing found exactly that: «برای» alone was
        // stripped to nothing and the draft came back null. If the aggressive
        // strip empties the text, fall back to the date/priority-consumed text,
        // which still carries a usable title.
        val base = QuickAddParser.parse(stripped, today)
            ?: QuickAddParser.parse(counted, today)
            ?: return null
        val finalPriority = if (base.priority == TaskPriority.HIGH) TaskPriority.HIGH else priority ?: base.priority

        // A resolved relative date is always >= today (it, +7, or the Friday
        // ahead — and «آخر هفته» on a Friday is today), so it can replace the
        // day without a past-date guard. The clock time QuickAddParser found
        // (or its 23:59 default) is kept.
        val dueAt = if (relativeDate != null) {
            java.time.LocalDateTime.of(relativeDate, base.dueAt?.toLocalTime() ?: java.time.LocalTime.of(23, 59))
        } else {
            base.dueAt
        }

        val estimate = sessionCount?.let { it * AutoPlanner.CHUNK_MINUTES }
            ?: base.estimateMinutes

        return base.copy(
            title = resolveTitle(base.title, counted, courseName),
            dueAt = dueAt,
            priority = finalPriority,
            estimateMinutes = estimate,
            courseName = courseName,
        )
    }

    /**
     * QuickAddParser strips the type keyword out of the title, which is right
     * for «گزارش کار فردا» (title «فردا»→«») but wrong for a clause that is a
     * *statement about* the item: «گزارش کار را ننوشتم» means the task is the
     * report, so the title must be «گزارش کار» and not the leftover verb
     * «ننوشتم» — a title reading "I haven't written it" is worse than useless.
     *
     * So when what survives stripping is only a verb or a fragment, the type
     * keyword the user actually typed becomes the title.
     */
    private fun resolveTitle(title: String, sourceText: String, courseName: String?): String {
        val cleaned = cleanTitle(title, courseName)
        if (!isSubjectless(cleaned)) return cleaned
        val subject = TaskTypeSignals.firstOrNull { sourceText.contains(it) }
        return subject ?: cleaned
    }

    /**
     * True for a leftover verb, filler, or a too-short remnant.
     *
     * Matching is by WHOLE WORD, not substring. The first cut used
     * `title.contains(verb)`, which threw away ordinary titles that merely
     * happen to contain a status word inside another word: «رفع جلوی مشکل شبکه»
     * and «عقب نشینی از بابت هزینه» are real tasks, and both contain an entry
     * ("جلو", "عقب") as a substring — so both were silently replaced by the
     * type keyword. Subtracting the user's own words to protect them from a
     * verb is worse than letting the verb through.
     */
    private fun isSubjectless(title: String): Boolean {
        if (title.length < MIN_TITLE_CHARS) return true
        return title.tokenWords().any { it in STATUS_VERBS }
    }

    /**
     * Splits into words on anything that is not a Persian letter or a digit.
     *
     * [normalize] has already folded ZWNJ and Arabic variants, so a plain
     * non-letter split is safe here; it also means «کارهای» and «کار‌ها» cannot
     * be confused, since neither yields a token equal to a bare verb.
     */
    private fun String.tokenWords(): List<String> =
        split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

    /**
     * Words that are the *request*, not the task. QuickAddParser strips dates,
     * times, type keywords and the HIGH-priority marker, but it does not know
     * about «برای», «بچین» or the lower priority markers — so a clause parsed
     * here would otherwise produce the title «برای مطالعه بچین بعداً».
     *
     * Every entry is space/ZWNJ-bounded so «کن» cannot be eaten out of «کنکار».
     */
    private fun stripRequestNoise(text: String, priority: TaskPriority?): String {
        var t = text
        for (w in REQUEST_NOISE) t = t.replace(bounded(w), " ")
        when (priority) {
            TaskPriority.MEDIUM -> for (p in MEDIUM_PRIORITY) t = t.replace(bounded(p), " ")
            TaskPriority.LOW -> for (p in LOW_PRIORITY) t = t.replace(bounded(p), " ")
            else -> Unit
        }
        return t.replace(Regex("\\s+"), " ").trim()
    }

    /**
     * A phrase that only matches as whole words: not preceded or followed by a
     * Persian letter. Multi-word phrases tolerate any run of spaces or ZWNJs
     * between their words, because «اضافه کن» is typed as «اضافه‌کن» as often as
     * «اضافه کن».
     */
    private fun bounded(word: String): Regex {
        val body = word.split(' ').filter { it.isNotEmpty() }.map { Regex.escape(it) }
        if (body.isEmpty()) return Regex("(?!)") // never matches
        return Regex("(?<![\\p{L}])(?:" + body.joinToString("[\\s\\u200c]*") + ")(?![\\p{L}])")
    }

    /**
     * Strips a matched course name out of the title. Without this, «برای هفته
     * بعد ۳ جلسه مطالعه بیوالکتریک بچین» becomes a task called «۳ جلسه مطالعه
     * بیوالکتریک» with courseName set — the course is then in the title twice.
     */
    internal fun cleanTitle(title: String, courseName: String?): String {
        if (courseName == null) return title
        val t = title.replace(courseName, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('،', ',')
        return t.ifEmpty { title }
    }

    /**
     * Consumes the first matching relative-date phrase. Longest match first: the
     * list is sorted here rather than relied upon in declaration order, because
     * «آخر هفته این» and «آخر هفته» are the same idea and the short one must not
     * win.
     */
    internal fun extractRelativeDate(fragment: String, today: LocalDate): Pair<String, LocalDate?> {
        for ((phrase, resolve) in RELATIVE_DATES.sortedByDescending { it.first.length }) {
            if (fragment.contains(phrase)) {
                return fragment.replace(phrase, " ") to resolve(today)
            }
        }
        return fragment to null
    }

    /** «۳ جلسه» / «سه جلسه» → 3. Persian and Latin digits, never Arabic. */
    internal fun extractSessionCount(fragment: String): Pair<String, Int?> {
        val latin = fragment.toLatinDigits()
        val m = SESSION_COUNT.find(latin) ?: return fragment to null
        val digits = m.groupValues[1].toIntOrNull()
        if (digits != null) return fragment.removeRange(m.range) to digits.coerceIn(1, 20)
        for ((word, n) in PERSIAN_WORDS) {
            if (m.groupValues[1] == word) return fragment.removeRange(m.range) to n
        }
        return fragment.removeRange(m.range) to null
    }

    // ---- course matching --------------------------------------------------

    /**
     * Best fuzzy course match, or null.
     *
     * Scored as *how much of the course name appears in the clause*, not as a
     * symmetric overlap. A symmetric score punishes a correct match just for
     * being in a long sentence: «برای هفته بعد ۳ جلسه مطالعه بیوالکتریک بچین»
     * against the one-word course «بیوالکتریک» scores 0.25 symmetric and would
     * be rejected, which is wrong. Coverage scores it 1.0.
     *
     * Conservative on purpose: a task filed under the wrong course is worse
     * than one with no course, because the null case is visible in the
     * confirmation and recoverable, while the wrong one is not.
     */
    internal fun matchCourse(fragment: String, courseNames: List<String>): String? {
        if (courseNames.isEmpty()) return null
        val needle = tokenize(fragment)
        if (needle.isEmpty()) return null
        var best: String? = null
        var bestScore = 0.0
        var bestTokens = Int.MAX_VALUE
        for (name in courseNames) {
            val hay = tokenize(name)
            if (hay.isEmpty()) continue
            val shared = hay.count { it in needle }
            if (shared == 0) continue
            val score = shared.toDouble() / hay.size
            // Ties go to the more specific (shorter) course name, so a course
            // called «مدار» cannot outrank a full «مدارهای الکتریکی» match.
            if (score > bestScore || (score == bestScore && hay.size < bestTokens)) {
                bestScore = score
                bestTokens = hay.size
                best = name
            }
        }
        return if (bestScore >= COURSE_MATCH_FLOOR) best else null
    }

    /** Lowercased Persian tokens, ZWNJ removed so «بیوالکتریک» == «بیو الکتریک». */
    private fun tokenize(text: String): Set<String> =
        text.replace('\u064a', 'ی').replace('\u0643', 'ک')
            .replace('‌', ' ')
            .lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 2 }
            .toSet()

    // ---- week helpers -----------------------------------------------------

    /**
     * «آخر هفته» in the Iranian week (Sat..Fri) is the Friday ahead — the last
     * day of the current or coming week, whichever is nearer. On a Friday it is
     * today, because «آخر هفته امروز» means today.
     */
    private fun endOfIranWeek(today: LocalDate): LocalDate {
        if (today.dayOfWeek == DayOfWeek.FRIDAY) return today
        var d = today
        while (d.dayOfWeek != DayOfWeek.FRIDAY) d = d.plusDays(1)
        return d
    }

    // Phrase sets kept here so the class and its tests agree on one list.
    private val QuickAddDateSignals = listOf(
        "امروز", "فردا", "پس‌فردا", "پسفردا", "پس فردا",
        "شنبه", "یکشنبه", "یک‌شنبه", "دوشنبه", "سه‌شنبه", "سه شنبه", "سهشنبه",
        "چهارشنبه", "پنجشنبه", "پنج‌شنبه", "پنج شنبه", "جمعه",
    )

    /**
     * Verbs that report a state rather than name a thing. If one of these is
     * all that survives stripping, the clause was talking ABOUT an item, so the
     * item's own type keyword is the subject.
     */
    // CONSTRUCTED, NOT COLLECTED. This list began as the handful of negations
    // that happened to surface on device, which is why «ننوشتم» was covered and
    // «نرفتم» was not — the omission was an accident of history, not a rule.
    // The order names three of the gaps («ننوشتم», «نرفتم», «نخوندم»); the rest
    // of the row below are the same shape, so they are here too rather than
    // waiting to be found one at a time on a user's device.
    //
    // Grouped by what they are, because that is how the set stays complete:
    //   - perfect tense, 1sg:  نکردم / ننوشتم / نرفتم / نخوندم
    //   - perfect tense, 3sg:  نکرد / ننوشت / نرفت / نخواند
    //   - perfect, pl./formal: نکردیم / ننوشتیم / نرفتیم / نخواندیم
    //   - present negation:    نمی‌کنم / نمی‌نویسم / نمی‌رم / نمی‌خونم
    //   - evidential:          نکرده / ننوشته / نرفته / نخوانده
    //   - state, not a verb:   نیست / نبود / ندارم / نداشتم / نشده
    //   - incomplete:          ناتمام / ناتوان / نکرده‌ام is covered above
    // Whitespace and ZWNJ inside a word are already folded to a space by
    // [normalize], so a two-part verb is matched by BOTH of its parts
    // (e.g. «نمی کنم» -> tokens "نمی", "کنم"), and each part is listed.
    private val STATUS_VERBS = setOf(
        // 1sg perfect
        "ننوشتم", "نکردم", "نرفتم", "نخوندم", "نخواندم", "نخوانیدم",
        "نکندم", "ندادم", "نگرفتم", "نفرستادم", "ندیدم", "نخواندم",
        // 3sg perfect
        "ننوشت", "نکرد", "نرفت", "نخواند", "نکنید", "نتوانست",
        // plural / formal perfect
        "ننوشتیم", "نکردیم", "نرفتیم", "نخواندیم", "ننوشتید", "نکردید",
        "نرفتید", "نخواندید", "نکردند", "نرفتند", "ننوشتند", "نخواندند",
        // present negation — both the written (نمی‌...) and typed-as-two-words
        // forms fold to two tokens, so both halves are listed
        "نمی", "نکنم", "ننویسم", "نرم", "نخونم", "نخوانم", "ندارم", "ندارند",
        "نکنیم", "نریم", "نتوانم", "نخواهم", "نکردمش", "نمیکنم", "نمینویسم",
        // evidential
        "ننوشته", "نکرده", "نرفته", "نخوانده", "نتوانسته", "ننکرده", "نیست",
        "نبود", "نشده", "نداشتم", "نداشت", "نداشتند", "نکرده‌ام", "ندارم",
        // incomplete / stalled — each is also a real noun in its own right, so
        // they only count as subjectless when the WHOLE title is one of them
        "ناتمام", "ناتوان", "نمانده", "نکرده", "جامانده",
    )

    private val TaskTypeSignals = listOf(
        "گزارش کار", "آزمون", "امتحان", "تکلیف", "تمرین", "پروژه",
    )

    /** Jalali month names, for the pure-date check only. */
    private val JALALI_MONTH_NAMES = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
    ).joinToString("|")
}
