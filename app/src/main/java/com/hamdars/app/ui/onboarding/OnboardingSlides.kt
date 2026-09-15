package com.hamdars.app.ui.onboarding

import com.hamdars.app.core.format.PersianDigits

/** One welcome slide: flat-drawn art + short Persian copy (§16.1). */
data class OnboardingSlide(val title: String, val body: String, val art: SlideArt)

enum class SlideArt { TODAY, TASKS, PROGRESS, COURSE, START }

/**
 * Five slides: value prop → Today → tasks+planner → Chelleh method → CTA.
 * Slide copy uses §14.6 terminology; the 40-day count goes through
 * [PersianDigits] so Latin-digit mode stays Latin.
 */
object OnboardingSlides {
    val all: List<OnboardingSlide>
        get() {
            val forty = PersianDigits.num(40)
            return listOf(
                OnboardingSlide(
                    title = "هم‌درس، برنامه‌ریز درسی تو",
                    body = "کلاس‌ها، تسک‌ها، عادت‌ها و مطالعه‌ات — همه آفلاین و فارسی، در یک برنامه.",
                    art = SlideArt.TODAY,
                ),
                OnboardingSlide(
                    title = "صفحه «امروز»",
                    body = "تایم‌لاین روز، ددلاین‌های نزدیک با شمارش معکوس، و عادت‌های امروز — یک نگاه و شروع.",
                    art = SlideArt.TASKS,
                ),
                OnboardingSlide(
                    title = "تسک‌ها + چیدن خودکار",
                    body = "ددلاین را ثبت کن؛ دکمه «برنامه امروز رو بچین» آن‌ها را در وقت‌های خالی می‌چیند — قابل ویرایش و سنجاق.",
                    art = SlideArt.PROGRESS,
                ),
                OnboardingSlide(
                    title = "روش چله: $forty روز، لقمه‌لقمه",
                    body = "هر عادت چله‌ای روزانه یک لقمه کوچک می‌خواهد؛ اگر سخت بود لقمه ویژه، و برای روز خیلی سخت لقمه اضطراری. $forty روز پیاپی = پایان یک چله و شروع چله بعد با لقمه بزرگ‌تر — تا به لقمه نهایی برسی.",
                    art = SlideArt.COURSE,
                ),
                OnboardingSlide(
                    title = "از اولین درست شروع کن",
                    body = "اول درس‌ها و کلاس‌هات را اضافه کن، بعد تسک‌ها را ثبت کن و برنامه امروز را بچین.",
                    art = SlideArt.START,
                ),
            )
        }
}
