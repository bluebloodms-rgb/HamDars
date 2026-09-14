package com.hamdars.app.core.chelleh

import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.model.ChellehMetric
import com.hamdars.app.data.db.GrowthHabit

/**
 * Persian display helpers for bite values (§17.4):
 * TIME → «۵ دقیقه», QUANTITY → «۱۰ صفحه» — Persian digits + fractional aware.
 */
object ChellehFormat {

    /** Render a bite value with its habit's unit (or دقیقه for TIME). */
    fun biteValue(habit: GrowthHabit, value: Double): String {
        val num = number(value)
        return if (habit.metric == ChellehMetric.TIME.name) {
            "$num دقیقه"
        } else {
            val unit = habit.unit?.takeIf { it.isNotBlank() } ?: "واحد"
            "$num $unit"
        }
    }

    /** «۵ دقیقه مطالعه» — sentence fragment for Today rows and nudges. */
    fun biteSentence(habit: GrowthHabit, value: Double): String =
        "${biteValue(habit, value)} ${habit.name}"

    /** Fractional-aware Persian number: 5 → «۵», 2.5 → «۲٫۵». */
    fun number(value: Double): String {
        val rounded = ChellehEngine.roundHalf(value)
        val text = if (rounded == rounded.toLong().toDouble()) {
            rounded.toLong().toString()
        } else {
            // roundHalf guarantees at most one decimal.
            rounded.toString().replace('.', '٫')
        }
        return PersianDigits.num(text)
    }
}

/** Status suffix for growth-habit list rows (§17.4b header states). */
fun growthStatusSuffix(status: String): String = when (status) {
    com.hamdars.app.core.model.GrowthStatus.GRADUATED.name -> " • فارغ‌التحصیل 🎓"
    com.hamdars.app.core.model.GrowthStatus.ARCHIVED.name -> " • بایگانی‌شده"
    else -> ""
}
