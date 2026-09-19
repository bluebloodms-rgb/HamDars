package com.hamdars.app.ai.advisor

import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure context builder + offline fallback: never empty, never crashes. */
class StudyAdvisorTest {

    private fun snap(
        name: String = "ریاضی",
        importance: Int = 5,
        minutes: Int = 0,
        exam: String? = null,
    ) = StudyAdvisor.CourseSnapshot(
        name = name,
        importance = importance,
        difficulty = 3,
        volumePages = 200,
        sessions = listOf("شنبه ۰۸:۰۰–۱۰:۰۰"),
        openTasks = listOf("تمرین فصل ۳"),
        minutes7d = minutes,
        nextExam = exam,
    )

    @Test fun `context carries schedule lines`() {
        val ctx = StudyAdvisor.buildContext(listOf(snap()), 120, "۲۸ شهریور ۱۴۰۵")
        assertTrue(ctx.contains("ریاضی"))
        assertTrue(ctx.contains("شنبه ۰۸:۰۰–۱۰:۰۰"))
        assertTrue(ctx.contains("تمرین فصل ۳"))
        assertTrue(ctx.contains("۱۲۰ دقیقه") || ctx.contains("120 دقیقه"))
    }

    @Test fun `context respects cap`() {
        val many = (1..30).map { snap(name = "درس$it") }
        val ctx = StudyAdvisor.buildContext(many, 0, "امروز", maxChars = 300)
        assertTrue(ctx.length <= 300)
        assertTrue(ctx.contains("امروز"))
    }

    @Test fun `fallback empty courses`() {
        assertTrue(StudyAdvisor.fallbackSummary(emptyList(), 0).isNotBlank())
    }

    @Test fun `fallback nudges neglected important course`() {
        val text = StudyAdvisor.fallbackSummary(
            listOf(snap("فیزیک", importance = 5, minutes = 0, exam = "۲۱ آبان")),
            30,
        )
        assertTrue(text.contains("فیزیک"))
    }

    @Test fun `fallback steady when balanced`() {
        val text = StudyAdvisor.fallbackSummary(
            listOf(snap("ریاضی", importance = 3, minutes = 120)),
            120,
        )
        assertTrue(text.isNotBlank())
    }
}
