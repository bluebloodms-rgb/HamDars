package com.hamdars.app.ai.parse

import com.hamdars.app.core.model.TaskPriority
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * EnhancedPersianParser — complex-sentence Persian, pure and JVM-only.
 *
 * The section that matters most is [splitting never breaks a word]: «و» occurs
 * inside «امروز» and «روز», so a naive split shreds the most common Persian
 * sentence there is. Those cases are pinned individually rather than through a
 * catch-all, because a regression here produces a wrong title with no error.
 */
class EnhancedPersianParserTest {

    /** Saturday. Chosen so weekday-relative expectations are unambiguous. */
    private val today = LocalDate.of(2026, 9, 26)
    private val courses = listOf("مدارهای الکتریکی", "زبان انگلیسی", "بیوالکتریک", "مبانی برنامه‌نویسی")

    private fun parse(text: String, courseNames: List<String> = emptyList()) =
        EnhancedPersianParser.parseComplexCommand(text, today, courseNames)

    // ---- splitting: the load-bearing part ----------------------------------

    @Test fun `splitting never breaks a word`() {
        // «و» is inside «امروز» and «روز»; neither may be treated as a conjunction.
        val out = EnhancedPersianParser.splitIntents(EnhancedPersianParser.normalize("کار امروز را بنویس"))
        assertEquals(listOf("کار امروز را بنویس"), out)

        val days = EnhancedPersianParser.splitIntents(
            EnhancedPersianParser.normalize("جلسه هفته بعد را بچین"),
        )
        assertEquals(listOf("جلسه هفته بعد را بچین"), days)
    }

    @Test fun `standalone و splits into two clauses`() {
        val out = EnhancedPersianParser.splitIntents(
            EnhancedPersianParser.normalize("فردا آزمون مدار دارم و گزارش کار را بنویسم"),
        )
        assertEquals(2, out.size)
        assertTrue(out[0].contains("آزمون"))
        assertTrue(out[1].contains("گزارش"))
    }

    @Test fun `a trailing و also splits`() {
        val out = EnhancedPersianParser.splitIntents(
            EnhancedPersianParser.normalize("گزارش کار را بنویس و"),
        )
        assertEquals(listOf("گزارش کار را بنویس"), out)
    }

    @Test fun `a leading و also splits`() {
        val out = EnhancedPersianParser.splitIntents(
            EnhancedPersianParser.normalize("و گزارش کار را بنویس"),
        )
        assertEquals(listOf("گزارش کار را بنویس"), out)
    }

    @Test fun `ZWNJ after و is a boundary and splits`() {
        // Normalization folds ZWNJ to a space, so «و\u200cفردا» becomes the same
        // boundary as «و فردا» and the clause splits. Pinned because ZWNJ-joined
        // Persian is the normal way people type, not an edge case.
        val out = EnhancedPersianParser.splitIntents(
            EnhancedPersianParser.normalize("گزارش کار را بنویس و\u200cفردا آزمون دارم"),
        )
        assertEquals(2, out.size)
        assertTrue(out[1].contains("آزمون"))
    }

    @Test fun `comma splits`() {
        val out = EnhancedPersianParser.splitIntents(
            EnhancedPersianParser.normalize("فردا آزمون مدار، گزارش کار را بنویسم"),
        )
        assertEquals(2, out.size)
    }

    @Test fun `and splits`() {
        val out = EnhancedPersianParser.splitIntents(
            EnhancedPersianParser.normalize("write the report and study circuits"),
        )
        assertEquals(2, out.size)
    }

    // ---- multi-intent, the brief's example ---------------------------------

    @Test fun `two tasks in one sentence`() {
        val r = parse("فردا آزمون مدار دارم و گزارش کار را ننوشتم")
        assertEquals(2, r.actions.size)
        val exam = r.actions.first { it.fragment.contains("آزمون") }
        assertEquals(ParsedIntent.CREATE_TASK, exam.intent)
        assertTrue(exam.draft!!.title.contains("مدار"))
        assertEquals(today.plusDays(1), exam.draft!!.dueAt!!.toLocalDate())
        val report = r.actions.first { it.fragment.contains("گزارش") }
        assertEquals(com.hamdars.app.core.model.TaskType.LAB_REPORT, report.draft!!.type)
    }

    @Test fun `three tasks in one sentence`() {
        val r = parse("فردا آزمون مدار، پس‌فردا گزارش کار و شنبه تمرین زبان")
        assertEquals(3, r.actions.size)
        assertTrue(r.actions.all { it.intent == ParsedIntent.CREATE_TASK })
    }

    @Test fun `a statement about an item titles it with the item, not the verb`() {
        // Found on device: «گزارش کار را ننوشتم» produced the task «ننوشتم»
        // ("I haven't written it"). The subject is the report.
        val r = parse("فردا آزمون مدار دارم و گزارش کار را ننوشتم", courses)
        val report = r.actions.first { it.draft?.type == com.hamdars.app.core.model.TaskType.LAB_REPORT }
        assertEquals("گزارش کار", report.draft!!.title)
    }

    @Test fun `a verb-only clause never yields a verb as the title`() {
        for (v in listOf("ننوشتم", "نکردم", "نیست", "ندارم", "نرفتم", "نخوندم")) {
            val a = parse("گزارش کار $v", courses).actions.single()
            assertFalse("verb survived as a title: ${a.draft?.title}", a.draft!!.title.contains(v))
        }
    }

    @Test fun `the order's three negation verbs never become a title`() {
        // «ننوشتم» was already handled; «نرفتم» and «نخوندم» were NOT, because
        // STATUS_VERBS was built as an ad-hoc list of the negations that happened
        // to be noticed on device. «ننوشتم» (ن+نوش+دم) and «ننوشدم» (ن+نوش+دم,
        // colloquial) are in it; «نرفتم» (ن+رفت+م) and «نخوندم» (ن+خوان+دم)
        // are not — they are just as much a statement about the item, and each
        // became a task titled "I didn't go" / "I didn't read".
        for (v in listOf("ننوشتم", "نرفتم", "نخوندم")) {
            val a = parse("گزارش کار $v", courses).actions.single()
            assertEquals("verb survived as a title: ${a.draft?.title}", "گزارش کار", a.draft!!.title)

            // And with a lead-in, in a real two-intent sentence.
            val r = parse("فردا آزمون مدار دارم و گزارش کار $v", courses)
            val report = r.actions.first { it.draft?.type == com.hamdars.app.core.model.TaskType.LAB_REPORT }
            assertEquals("verb survived as a title: ${report.draft?.title}", "گزارش کار", report.draft!!.title)
        }
    }

    @Test fun `a real title that merely CONTAINS a status word is not thrown away`() {
        // isSubjectless matched with String.contains, so any title with one of
        // these words ANYWHERE was treated as a verb and replaced by the type
        // keyword. «رفع جلوی مشکل» and «عقب‌نشینی از بابت» are ordinary task
        // titles; both contain a STATUS_VERBS entry as a substring.
        // Bare noun phrases only: «کار ناتمام را ببند» is a COMMAND ("close the
        // unfinished task"), so the parser is right to strip «را ببند» and keep
        // «کار ناتمام» — that is the request-stripping working, not this bug.
        for (t in listOf("رفع جلوی مشکل شبکه", "عقب نشینی از بابت هزینه", "بررسی کار ناتمام", "جبران کار ناتمام دیروز")) {
            val a = parse(t).actions.single()
            assertEquals("a legitimate title was discarded: ${a.draft?.title}", t, a.draft!!.title)
        }
    }

    // ---- relative dates QuickAddParser lacks -------------------------------

    @Test fun `آخر هفته resolves to the coming Friday`() {
        val r = parse("گزارش کار آخر هفته")
        assertEquals(LocalDate.of(2026, 10, 2), r.actions.single().draft!!.dueAt!!.toLocalDate())
    }

    @Test fun `آخر هفته on a Friday is today`() {
        val friday = LocalDate.of(2026, 10, 2)
        val r = EnhancedPersianParser.parseComplexCommand("گزارش کار آخر هفته", friday)
        assertEquals(friday, r.actions.single().draft!!.dueAt!!.toLocalDate())
    }

    @Test fun `هفته بعد is plus seven`() {
        val r = parse("جلسه مطالعه هفته بعد")
        assertEquals(today.plusDays(7), r.actions.single().draft!!.dueAt!!.toLocalDate())
    }

    @Test fun `این هفته keeps today and leaves no phrase in the title`() {
        val r = parse("تمرین زبان این هفته")
        val draft = r.actions.single().draft!!
        assertEquals(today, draft.dueAt!!.toLocalDate())
        assertFalse("phrase leaked into the title: ${draft.title}", draft.title.contains("این هفته"))
    }

    @Test fun `the brief's جلسه example produces three sessions of estimate`() {
        val r = parse("برای هفته بعد ۳ جلسه مطالعه بیوالکتریک بچین", courses)
        val a = r.actions.single()
        // 3 × AutoPlanner.CHUNK_MINUTES
        assertEquals(150, a.draft!!.estimateMinutes)
        assertEquals("بیوالکتریک", a.courseName)
        assertEquals(today.plusDays(7), a.draft!!.dueAt!!.toLocalDate())
    }

    @Test fun `a session count in Persian words is read`() {
        val r = parse("برای هفته بعد سه جلسه مطالعه بیوالکتریک بچین", courses)
        assertEquals(150, r.actions.single().draft!!.estimateMinutes)
    }

    @Test fun `a session count is bounded`() {
        val r = parse("۹۹ جلسه مطالعه بیوالکتریک")
        assertEquals(20 * 50, r.actions.single().draft!!.estimateMinutes)
    }

    // ---- priority ----------------------------------------------------------

    @Test fun `کار ثانیه is MEDIUM, not HIGH`() {
        val r = parse("گزارش کار مدار کار ثانیه")
        assertEquals(TaskPriority.MEDIUM, r.actions.single().draft!!.priority)
    }

    @Test fun `بعداً is LOW`() {
        val r = parse("مرور لغات بعداً")
        assertEquals(TaskPriority.LOW, r.actions.single().draft!!.priority)
    }

    @Test fun `فوری still wins over the lower priorities`() {
        val r = parse("مرور لغات فوری")
        assertEquals(TaskPriority.HIGH, r.actions.single().draft!!.priority)
    }

    @Test fun `priority phrases leave no residue in the title`() {
        val r = parse("مرور لغات بعداً")
        val title = r.actions.single().draft!!.title
        assertFalse(title.contains("بعداً"))
    }

    // ---- course matching ---------------------------------------------------

    @Test fun `fuzzy course match on a one-word name`() {
        assertEquals("بیوالکتریک", EnhancedPersianParser.matchCourse("۳ جلسه مطالعه بیوالکتریک", courses))
    }

    @Test fun `course match survives ZWNJ differences`() {
        // «مبانی برنامه‌نویسی» vs a fragment written with a space.
        assertEquals(
            "مبانی برنامه‌نویسی",
            EnhancedPersianParser.matchCourse("مبانی برنامه نویسی را بخوانم", courses),
        )
    }

    @Test fun `no match below the floor returns null rather than guessing`() {
        // A one-word course must not match a long unrelated sentence.
        assertNull(EnhancedPersianParser.matchCourse("یک کار کاملاً نامرتبط درباره هواشناسی", courses))
    }

    @Test fun `no course list means no matching`() {
        assertNull(EnhancedPersianParser.matchCourse("مدارهای الکتریکی", emptyList()))
    }

    @Test fun `the course name is removed from the title`() {
        val r = parse("برای هفته بعد ۳ جلسه مطالعه بیوالکتریک بچین", courses)
        val title = r.actions.single().draft!!.title
        assertFalse("course duplicated in the title: $title", title.contains("بیوالکتریک"))
    }

    @Test fun `a full two-word course name still matches`() {
        assertEquals("مدارهای الکتریکی", EnhancedPersianParser.matchCourse("گزارش مدارهای الکتریکی", courses))
    }

    // ---- intents beyond CREATE_TASK ---------------------------------------

    @Test fun `the brief's habit sentence is a habit, not a task`() {
        val r = parse("عادت مطالعه روزانه رو یادم نره")
        assertEquals(ParsedIntent.CREATE_HABIT, r.actions.single().intent)
        assertFalse(r.actions.single().confident)
    }

    @Test fun `the brief's chelleh sentence is a chelleh`() {
        val r = parse("چله بعدی رو برای زبان انگلیسی تنظیم کن", courses)
        val a = r.actions.single()
        assertEquals(ParsedIntent.SCHEDULE_CHELLEH, a.intent)
        assertEquals("زبان انگلیسی", a.courseName)
    }

    @Test fun `a word ending in کی is not a question`() {
        // REGRESSION. The question-word list contained «کی » with a trailing
        // space and no left boundary, so it matched inside «الکتریکی بچین» and
        // the whole clause came back as a QUESTION — no task created, silently.
        // Any word ending in «ـکی» would have triggered it.
        for (s in listOf(
            "برای هفته بعد ۳ جلسه مطالعه مدارهای الکتریکی بچین",
            "گزارش کار فیزیکی فردا",
            "تمرین شیمی یکشنبه",
            "امتحان آماری دوشنبه",
        )) {
            val r = parse(s, courses)
            assertTrue("«$s» was read as a question: ${r.question}", r.actions.isNotEmpty())
            assertNull(r.question)
        }
    }

    @Test fun `real question words are still questions`() {
        for (s in listOf("کی آزمون دارم؟", "چند کار باز دارم", "آیا فردا کلاس دارم", "چرا گزارش را ننوشتی")) {
            assertTrue("«$s» should be a question", parse(s).isQuestion)
        }
    }

    @Test fun `a question is not turned into a task`() {
        val r = parse("فردا چند تا کار دارم؟")
        assertTrue(r.actions.isEmpty())
        assertTrue(r.isQuestion)
        assertNotNull(r.question)
    }

    @Test fun `an explicit date makes a task confident`() {
        assertTrue(parse("فردا آزمون مدار").actions.single().confident)
    }

    @Test fun `a bare noun phrase is a task but not a confident one`() {
        // «جزوه» carries no date, no time, no type keyword and no request verb:
        // a task, but a guess, so the UI must not present it as certain.
        val a = parse("جزوه").actions.single()
        assertEquals(ParsedIntent.CREATE_TASK, a.intent)
        assertFalse(a.confident)
    }

    @Test fun `a type keyword alone IS confident`() {
        // «گزارش کار» is a type signal, so it is not a bare guess.
        assertTrue(parse("گزارش کار").actions.single().confident)
    }

    @Test fun `a clause that is only a request word is a question`() {
        // Found on device: «برای» alone was stripped to nothing by the
        // request-noise pass, so the draft came back null and the whole
        // never-null contract was a property of the phrase list, not a fact.
        for (s in listOf("برای", "بچین", "یادم نره", "اضافه کن", "برای بچین")) {
            val r = parse(s)
            assertTrue("expected a question for $s, got ${r.actions}", r.actions.isEmpty())
        }
    }

    @Test fun `draft is never null for any single-token input`() {
        // Belt and braces: the fallback inside buildDraft means an unhandled
        // phrase combination degrades to a worse title, never to a null.
        for (s in listOf("برای", "بچین", "کن", "مطالعه", "مدار", "زبان انگلیسی",
                         "گزارش", "۲ جلسه", "ساعت ۱۴", "۲۱ آبان", "فردا", "فردا ساعت ۱۴")) {
            val a = parse(s, courses).actions.firstOrNull()
            if (a != null) assertNotNull("null draft for $s", a.draft)
        }
    }

    @Test fun `a clause that is only a when is a question, not a null-draft task`() {
        // Regression: every date phrase gets consumed, so the title would be
        // empty and QuickAddParser returns null. Asking is the honest answer.
        for (s in listOf("هفته بعد", "فردا", "پس‌فردا", "شنبه", "۲۱ آبان")) {
            val r = parse(s)
            assertTrue("expected a question for $s, got ${r.actions}", r.actions.isEmpty())
            assertNotNull(r.question)
        }
    }

    // ---- the never-crash contract -----------------------------------------

    @Test fun `blank input yields nothing and does not throw`() {
        assertTrue(parse("").actions.isEmpty())
        assertTrue(parse("   \n  ").actions.isEmpty())
        assertNull(parse("").question)
    }

    @Test fun `garbage never crashes and is never empty`() {
        val samples = listOf(
            "؟؟؟", "&&&", "123456", "🎉🎉🎉", "a b c d e f",
            "و و و", "، ، ،", "فردا", "هفته بعد", "۳ جلسه",
            "ک".repeat(500), "و".repeat(300),
        )
        for (s in samples) {
            val r = parse(s, courses)
            // Contract: either something actionable, or a question to answer.
            assertTrue("no output at all for ${s.take(20)}", r.actions.isNotEmpty() || r.question != null)
            for (a in r.actions) {
                assertNotNull("null draft for ${s.take(20)}", a.draft)
            }
        }
    }

    @Test fun `a very long sentence is handled without throwing`() {
        val r = parse("فردا ".repeat(200) + "آزمون مدار")
        assertTrue(r.actions.isNotEmpty())
    }

    @Test fun `arabic yeh and kaf are folded before matching`() {
        // «مدارهاي» with Arabic yeh must still match the Persian course name.
        assertEquals("مدارهای الکتریکی", EnhancedPersianParser.matchCourse("گزارش مدارهاي", courses))
    }
}
