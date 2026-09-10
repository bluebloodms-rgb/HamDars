package com.hamdars.app.core.format

import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** Countdown chip text for deadlines (§4.1): "۳ روز مونده", "امروز!", overdue in red. */
object Countdown {

    data class Info(val text: String, val overdue: Boolean)

    fun text(due: LocalDateTime, now: LocalDateTime, persianDigits: Boolean = true): Info {
        fun num(n: Long) = PersianDigits.num(n.toInt(), persianDigits)
        val today = now.toLocalDate()
        val dueDate = due.toLocalDate()
        return if (now.isAfter(due)) {
            // Overdue — must render red in the UI.
            val daysLate = ChronoUnit.DAYS.between(dueDate, today)
            if (daysLate <= 0L) Info("عقب افتاده!", true)
            else Info(num(daysLate) + " روز عقب افتاده", true)
        } else {
            val days = ChronoUnit.DAYS.between(today, dueDate)
            when {
                days <= 0L -> Info("امروز!", false)
                days == 1L -> Info("فردا", false)
                else -> Info(num(days) + " روز مونده", false)
            }
        }
    }
}
