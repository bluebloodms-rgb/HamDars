package com.hamdars.app.ai.advisor

/**
 * Study advisor context + rule fallback. Pure Kotlin — the same snapshot
 * feeds the AI prompt (when a provider is on) and the offline summary
 * (when mode is NONE or AI fails), so the user always gets an answer.
 */
object StudyAdvisor {

    /** Everything the advisor knows about one course, as plain strings. */
    data class CourseSnapshot(
        val name: String,
        val importance: Int,
        val difficulty: Int,
        val volumePages: Int,
        /** e.g. «شنبه ۰۸:۰۰–۱۰:۰۰». */
        val sessions: List<String> = emptyList(),
        /** e.g. «تمرین فصل ۳ (۵۴ روز مونده)». */
        val openTasks: List<String> = emptyList(),
        val minutes7d: Int = 0,
        /** e.g. «۲۱ آبان» or null. */
        val nextExam: String? = null,
    )

    /**
     * Builds the user-prompt context block: the full course schedule plus
     * the week's progress, as compact Persian text. Truncated to [maxChars]
     * (AI payload guardrail — per-course lines, most important first).
     */
    fun buildContext(
        courses: List<CourseSnapshot>,
        totalMinutes7d: Int,
        todayFa: String,
        maxChars: Int = 4000,
    ): String {
        val out = StringBuilder()
        out.append("امروز ").append(todayFa).append(". خلاصه هفته:\n")
        out.append("مجموع مطالعه ۷ روز: ").append(totalMinutes7d).append(" دقیقه.\n")
        val ordered = courses.sortedByDescending { it.importance }
        for (c in ordered) {
            val line = StringBuilder()
            line.append("- ").append(c.name)
                .append(" (اهمیت ").append(c.importance).append("، سختی ").append(c.difficulty)
            if (c.volumePages > 0) line.append("، حجم ").append(c.volumePages).append(" صفحه")
            line.append("؛ مطالعه هفته: ").append(c.minutes7d).append(" دقیقه")
            if (c.sessions.isNotEmpty()) {
                line.append("؛ کلاس‌ها: ").append(c.sessions.take(7).joinToString("، "))
            }
            if (c.openTasks.isNotEmpty()) {
                line.append("؛ کارهای باز: ").append(c.openTasks.take(5).joinToString("؛ "))
            }
            if (c.nextExam != null) line.append("؛ آزمون: ").append(c.nextExam)
            line.append("\n")
            if (out.length + line.length > maxChars) break
            out.append(line)
        }
        return out.toString()
    }

    /**
     * Offline fallback: honest stats + one nudge per problem course.
     * Used when AI is off or fails — never empty, never crashes.
     */
    fun fallbackSummary(
        courses: List<CourseSnapshot>,
        totalMinutes7d: Int,
    ): String {
        if (courses.isEmpty()) return "هنوز درسی ثبت نشده؛ اول از «بیشتر» درس اضافه کن."
        val out = StringBuilder()
        out.append("هفته‌ای که گذشت ").append(totalMinutes7d).append(" دقیقه خواندی.\n")
        val ranked = courses.sortedByDescending { it.minutes7d }
        val top = ranked.firstOrNull()
        if (top != null && top.minutes7d > 0) {
            out.append("بیشترین وقت برای «").append(top.name).append("» بوده.\n")
        }
        for (c in courses.sortedByDescending { it.importance }) {
            if (c.importance >= 4 && c.minutes7d == 0) {
                out.append("«").append(c.name).append("» مهم است ولی این هفته به آن نرسیدی.\n")
            }
            if (c.nextExam != null && c.openTasks.isEmpty() && c.minutes7d < 60) {
                out.append("آزمون «").append(c.name).append("» نزدیک است (").append(c.nextExam)
                    .append(") و هنوز برایش وقت نگذاشتی.\n")
            }
        }
        if (out.lines().size <= 2) {
            out.append("روندت متعادل است؛ همین را نگه دار.")
        }
        return out.toString().trim()
    }
}
