package com.hamdars.app.data.onboarding

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * First-launch gate (§16). Persisted "seen" flags live in a dedicated
 * SharedPreferences file so they survive DB wipes but reinstall starts fresh.
 *
 * Writes use commit() (not apply()) so the carousel/changelog decision is
 * durable before the gate advances — apply() batches to disk async and a
 * force-stop right after dismiss could otherwise lose the flag.
 *
 * - [carouselSeen]: welcome carousel shown once (16.1).
 * - [changelogSeenVersion]: آخرین نسخه‌ای که کاربر «تازه‌ها» را دیده (16.3).
 * - [coachSeen]: per-screen coach marks, one-shot each (16.2).
 */
@Singleton
class OnboardingStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val prefs: SharedPreferences
        get() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun carouselSeen(): Boolean = prefs.getBoolean(KEY_CAROUSEL, false)
    fun markCarouselSeen() { prefs.edit().putBoolean(KEY_CAROUSEL, true).commit() }

    /** For tests: clear the welcome-carousel flag so the gate can be re-exercised. */
    fun resetCarousel() { prefs.edit().remove(KEY_CAROUSEL).commit() }

    fun changelogSeenVersion(): Int = prefs.getInt(KEY_CHANGELOG, 0)
    fun markChangelogSeen(version: Int) { prefs.edit().putInt(KEY_CHANGELOG, version).commit() }

    /** For tests: clear the changelog flag so the gate can be re-exercised. */
    fun resetChangelog() { prefs.edit().remove(KEY_CHANGELOG).commit() }

    fun coachSeen(screen: String): Boolean = prefs.getBoolean("$KEY_COACH$screen", false)
    fun markCoachSeen(screen: String) { prefs.edit().putBoolean("$KEY_COACH$screen", true).commit() }
    fun resetCoach() {
        val editor = prefs.edit()
        CoachScreens.all.forEach { editor.remove("$KEY_COACH$it") }
        editor.commit()
    }

    /**
     * Reset helpers for the debug harness (§12.4) so the one-shot §16 gates can be
     * re-tested without wiping app data. Writes are committed so the reset is
     * durable before the process is force-stopped and relaunched.
     */
    fun resetAll() {
        prefs.edit().apply {
            remove(KEY_CAROUSEL)
            remove(KEY_CHANGELOG)
            CoachScreens.all.forEach { remove("$KEY_COACH$it") }
        }.commit()
    }

    companion object {
        const val PREFS = "hamdars_onboarding"
        const val KEY_CAROUSEL = "carousel_seen"
        const val KEY_CHANGELOG = "changelog_seen_v"
        const val KEY_COACH = "coach_"
    }
}

/** Screen keys with a built-in coach tour (§16.2: 2–4 highlights per screen). */
object CoachScreens {
    const val TODAY = "today"
    const val TIMETABLE = "timetable"
    const val TASKS = "tasks"
    const val CALENDAR = "calendar"
    const val HABITS = "habits"
    const val MORE = "more"
    /** Shown once inside Tasks after the first AI provider enablement (§7 coach mark). */
    const val AI_QUICKADD = "ai_quickadd"

    val all = listOf(TODAY, TIMETABLE, TASKS, CALENDAR, HABITS, MORE, AI_QUICKADD)
}

/** One highlight of a coach tour: anchor id + short Persian helper text. */
data class CoachTip(val anchor: String, val text: String)

/** 2–4 tips per screen (§16.2), all in plain Persian with the §14.6 terminology. */
object CoachTours {
    val today = listOf(
        CoachTip("timeline", "برنامه امروزت اینجاست: کلاس‌ها، بلوک‌های ثابت و لقمه‌های چیده‌شده، همه به ترتیب ساعت."),
        CoachTip("plan", "دکمه «برنامه امروز رو بچین» تسک‌ها را در وقت‌های خالی می‌چیند؛ لقمه‌های مهم را سنجاق کن تا با چیدن دوباره جابه‌جا نشوند."),
        CoachTip("deadlines", "این کارت نزدیک‌ترین ددلاین‌ها را با شمارش معکوس نشان می‌دهد؛ قرمز یعنی عقب افتاده‌ای."),
        CoachTip("growth", "عادت‌های چله‌ای را اینجا با یک لمس ثبت کن؛ برای لقمه ویژه یا اضطراری نگه دار یا روی ⋮ بزن."),
    )
    val timetable = listOf(
        CoachTip("grid", "برنامه هفتگی از شنبه تا پنجشنبه است؛ جمعه فقط وقتی نشان داده می‌شود که کلاسی داشته باشد."),
        CoachTip("overlap", "اگر دو کلاس هم‌پوشانی داشته باشند، نوار زرد هشدار می‌بینی — غیرمسدودکننده است."),
        CoachTip("edit", "روی یک کلاس بزن تا ویرایش شود؛ نگه‌دار تا با تایید حذف شود."),
    )
    val tasks = listOf(
        CoachTip("filters", "با این چیپ‌ها بر اساس درس، نوع و وضعیت فیلتر کن؛ عقب‌افتاده‌ها همیشه بالای لیست‌اند."),
        CoachTip("done", "تسک تمام‌شده را به «انجام‌شده» ببر؛ زمان پایان خودکار ثبت می‌شود."),
        CoachTip("pomodoro", "از جزئیات تسک می‌توانی مستقیم پومودورو را با همان تسک شروع کنی."),
    )
    val calendar = listOf(
        CoachTip("month", "ماه را ورق بزن؛ نقطه‌ها کلاس‌ها و کارهای هر روز را نشان می‌دهند، قرمز یعنی آزمون."),
        CoachTip("agenda", "روی هر روز بزن تا برنامه‌اش را ببینی؛ تیک تسک را همان‌جا بزن."),
        CoachTip("open", "روی کلاس بزن تا درسش باز شود؛ ساخت کار و کلاس تازه هنوز از صفحه‌های خودشان است."),
    )
    val habits = listOf(
        CoachTip("simple", "عادت‌های ساده را روزانه تیک بزن؛ درصد پایبندی و رکورد در گزارش هفتگی می‌آید."),
        CoachTip("growth", "«عادت چله‌ای» چرخه ۴۰روزه با لقمه کوچک/ویژه/اضطراری است؛ روز ازدست‌رفته یعنی شروع دوباره از چله ۱."),
        CoachTip("quota", "سهمیه‌ها روی دکمه‌ها نوشته می‌شود («ویژه: ۳ از ۷»)؛ تمام‌شده غیرفعال است."),
    )
    val more = listOf(
        CoachTip("manage", "درس‌ها، بلوک‌های ثابت و عادت‌ها را از اینجا مدیریت کن."),
        CoachTip("backup", "پیش از هر تغییر بزرگ، از «پشتیبان‌گیری» خروجی بگیر؛ بازیابی اول نسخه امن می‌سازد."),
        CoachTip("guide", "«راهنما» این تورها را هر وقت بخواهی دوباره نشان می‌دهد."),
    )
    val aiQuickAdd = listOf(
        CoachTip("quickadd", "جمله‌ات را اینجا بنویس و «تجزیه» را بزن؛ پیش‌نویس فوری ساخته می‌شود، بدون هوش مصنوعی هم کار می‌کند."),
        CoachTip("refine", "«بهبود با AI» همان پیش‌نویس را با مدل دقیق‌تر می‌کند؛ لغو همیشه در دسترس است."),
        CoachTip("confirm", "هیچ‌چیز خودکار ذخیره نمی‌شود؛ «تایید و ویرایش در فرم» فرم همیشگی را باز می‌کند و تو ذخیره می‌کنی."),
    )

    fun forScreen(screen: String): List<CoachTip> = when (screen) {
        CoachScreens.TODAY -> today
        CoachScreens.TIMETABLE -> timetable
        CoachScreens.TASKS -> tasks
        CoachScreens.CALENDAR -> calendar
        CoachScreens.HABITS -> habits
        CoachScreens.MORE -> more
        CoachScreens.AI_QUICKADD -> aiQuickAdd
        else -> emptyList()
    }
}

/**
 * Upgrade changelog (§16.3): shown once to existing installs after an update.
 * Keep the list short — 3 to 5 bullets in plain Persian. Increment
 * [CURRENT] whenever the notes change.
 */
object WhatsNew {
    const val CURRENT = 1
    val notes = listOf(
        "عادت‌های چله‌ای: چرخه ۴۰روزه با لقمه کوچک، ویژه و اضطراری.",
        "فرم‌ها ساده‌تر شدند: برگه‌های پایینی با بخش‌بندی و خطای داخل فیلد.",
        "راست‌به‌چپ، تاریخ جلالی و ارقام فارسی در همه صفحه‌ها.",
    )
}
