package com.hamdars.app.ai.prompt

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Persian prompts (AI execution doc §5 / §11 phase 5). All prompt text lives
 * HERE and only here. Pure Kotlin — no Android dependencies, unit-testable.
 *
 * Output contract for NL_TASK_PARSE: STRICT JSON only (no markdown fence,
 * no prose). The parser is lenient anyway (it strips fences and extracts the
 * first balanced object), but strictness on the model side reduces retries.
 */
object PromptTemplates {

    private val ISO_DATE: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    private const val SCHEMA = """{
  "title": رشته (عنوان کوتاه بدون تاریخ و ساعت، الزامی),
  "type": یکی از ASSIGNMENT | LAB_REPORT | EXAM_PREP | EXAM | PROJECT | OTHER,
  "dueAt": رشته تاریخ‌ساعت مثل "1404-07-02T14:00" (اگر ساعت گفته نشده 23:59),
  "priority": یکی از HIGH | MEDIUM | LOW,
  "estimateMinutes": عدد صحیح,
  "courseName": رشته یا null (فقط اگر دقیقاً مطابق نام یکی از درس‌ها باشد),
  "notes": رشته یا null
}"""

    /**
     * System prompt for NL_TASK_PARSE. `today` comes from AppClock (never
     * system time directly) so SET_FAKE_NOW works end to end.
     */
    fun nlTaskParse(today: LocalDate): String = buildString {
        append("تو یک استخراج‌کننده ساختاریافته برای برنامه‌ریز دانشجویی «هم‌درس» هستی. ")
        append("کاربر یک جمله فارسی می‌نویسد و تو فقط یک شی JSON خروجی می‌دهی — بدون هیچ توضیح اضافه، بدون markdown.\n")
        append("امروز تاریخ ").append(today.format(ISO_DATE))
        append(" است (تقویم شمسی؛ تاریخ‌ها را به همین فرم ISO شمسی برگردان).\n")
        append("اسکیمای خروجی:\n").append(SCHEMA).append('\n')
        append("قواعد تاریخ (مهم — امروز ").append(today.format(ISO_DATE)).append(" است):\n")
        append("- «امروز/فردا/پس‌فردا/نام روز هفته» را نسبت به تاریخ امروز حل کن.\n")
        append("- «N ماه‌شمسی [سال]» (مثل «۲۱ آبان»، «اول فروردین»، «۲۱ آبان ۱۴۰۴»): روز Nام آن ماه؛ ")
        append("بدون سال یعنی نزدیک‌ترین وقوع آینده؛ با سال یعنی همان سال. ماه‌ها: فروردین=۱، اردیبهشت=۲، خرداد=۳، تیر=۴، مرداد=۵، شهریور=۶، مهر=۷، آبان=۸، آذر=۹، دی=۱۰، بهمن=۱۱، اسفند=۱۲.\n")
        append("- «آزمون/امتحان»→EXAM (رویداد تاریخ‌دار، نه مهلت)، «آماده‌سازی/خواندن برای آزمون»→EXAM_PREP، «تکلیف/تمرین»→ASSIGNMENT، «گزارش کار»→LAB_REPORT، «پروژه»→PROJECT، بی‌اشاره→OTHER.\n")
        append("- عنوان را بدون تاریخ و ساعت بنویس (مثلاً «آزمون سیگنال ۲۱ آبان»→ title «سیگنال»).\n")
        append("- فقط JSON معتبر بده؛ اگر چیزی نامشخص است null بگذار، حدس نزن.")
    }

    /** User prompt: raw sentence + optional course-name list for grounding. */
    fun nlTaskParseUser(sentence: String, courseNames: List<String>): String = buildString {
        append("جمله کاربر: «").append(sentence).append("»\n")
        if (courseNames.isNotEmpty()) {
            append("نام درس‌های موجود (فقط اگر یکی از این‌ها ذکر شده بود، courseName را پر کن): ")
            append(courseNames.joinToString("، "))
        }
    }

    /**
     * System prompt for STUDY_ADVISOR. Free Persian prose (short bullets),
     * grounded ONLY in the context block — no invented courses or numbers.
     */
    fun studyAdvisor(): String = buildString {
        append("تو مشاور تحصیلی «هم‌درس» هستی. خلاصه‌ای از درس‌ها، کلاس‌ها، کارها و مطالعه هفته کاربر می‌گیری.\n")
        append("فقط فارسی، فقط ۳ تا ۵ نکته کوتاه و کاربردی بنویس: کدام درس عقب است، هفته آینده روی چه تمرکز کند، و یک هشدار برای نزدیک‌ترین آزمون.\n")
        append("فقط از اعداد و نام‌های همین متن استفاده کن؛ چیزی حدس نزن. بدون مقدمه و بدون markdown.\n")
    }
}
