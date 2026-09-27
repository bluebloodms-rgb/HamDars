package com.hamdars.app.ai.chat

import com.hamdars.app.ai.agent.AiAction
import com.google.gson.JsonObject
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.model.TaskType
import com.hamdars.app.core.time.JalaliDate

/**
 * The user-visible text of a chat card. Pure and JVM-testable.
 *
 * This lives outside the ViewModel and the composable on purpose: a chip sits
 * inline in a conversation next to other Persian text, so a Gregorian date or a
 * Latin enum name in one is far more conspicuous than the same value inside a
 * dialog — and a test can only pin what it can call without a DI graph. One
 * source, testable, used by the ViewModel and rendered by the screen.
 */
object ChatFormat {

    /** The short chips the mockup draws under the action title (`.parsed`). */
    fun chips(action: AiAction): List<Pair<String, String>> {
        val p: JsonObject = action.params
        val out = mutableListOf<Pair<String, String>>()
        p.stringOrNull("title")?.let { out += "عنوان" to it }
        p.stringOrNull("courseName")?.let { out += "درس" to it }
        p.stringOrNull("dueAt")?.let { out += "مهلت" to dueFa(it) }
        // Persian digits: the raw param is a Latin "50", and a chip is inline
        // conversation text, not a form field. Found by the test that asserts
        // no Latin digit reaches a chip.
        p.stringOrNull("estimateMinutes")?.let { out += "زمان" to "${PersianDigits.num(it)} دقیقه" }
        p.stringOrNull("priority")?.let { out += "اولویت" to priorityFa(it) }
        p.stringOrNull("type")?.let { out += "نوع" to typeFa(it) }
        p.stringOrNull("taskId")?.let { out += "شناسه" to it }
        p.stringOrNull("habitId")?.let { out += "شناسه" to it }
        return out
    }

    /** Jalali, because every other date in the app is Jalali. */
    fun dueFa(raw: String): String {
        val date = raw.substringBefore('T')
        val time = raw.substringAfter('T', "").take(5)
        val ymd = date.split("-").mapNotNull { it.toIntOrNull() }
        if (ymd.size != 3) return raw
        val j = runCatching { JalaliDate.fromGregorian(ymd[0], ymd[1], ymd[2]) }.getOrNull()
            ?: return raw
        val head = "${PersianDigits.num(j.jd)} ${j.monthName}"
        return if (time.isBlank()) head else "$head · ${PersianDigits.toPersian(time)}"
    }

    fun priorityFa(raw: String): String = when (raw) {
        TaskPriority.HIGH.name -> "بالا"
        TaskPriority.LOW.name -> "کم"
        else -> "متوسط"
    }

    fun typeFa(raw: String): String = when (raw) {
        TaskType.ASSIGNMENT.name -> "تکلیف"
        TaskType.LAB_REPORT.name -> "گزارش کار"
        TaskType.EXAM_PREP.name -> "آمادگی آزمون"
        TaskType.EXAM.name -> "آزمون"
        TaskType.PROJECT.name -> "پروژه"
        else -> "دیگر"
    }

    /**
     * The card's headline. A decided card says what happened rather than still
     * asking — a card that keeps saying «این کار را انجام بدهم؟» after the user
     * pressed «انجام بده» is a lie about the app's state.
     */
    fun decidedTitle(state: ChatMessage.Proposal.State): String = when (state) {
        ChatMessage.Proposal.State.Pending -> "این کار را انجام بدهم؟"
        ChatMessage.Proposal.State.Done -> "انجام شد"
        ChatMessage.Proposal.State.Declined -> "بی‌خیال شد"
        ChatMessage.Proposal.State.Edited -> "برای ویرایش باز شد"
        ChatMessage.Proposal.State.Failed -> "انجام نشد"
    }

    /**
     * The bottom note, which the mockup keeps to ONE line.
     *
     * The mockup's long sentence
     * («گفتگو با همیار در حالت محلی فعال نیست؛ …») belongs in an AI *bubble* —
     * the assistant saying it. The static note at the bottom is the short form,
     * and squeezing the long one in there made it wrap to two lines and pushed
     * the wifi icon into the middle of the text.
     *
     * `NOT_CONFIGURED` is the one case that earns a specific instruction, because
     * there the fix is a settings field rather than a mode switch.
     */
    fun localNoteText(reason: ChatReason?): String = when (reason) {
        ChatReason.NOT_CONFIGURED -> "نشانی سرویس یا نام مدل هنوز تنظیم نشده است."
        else -> "چت فقط در حالت اتصال به سرور در دسترسه."
    }

    /**
     * What the assistant *says* when local mode blocks it. Never shown in the
     * static note — only in a bubble, if the thread has one.
     */
    fun reasonText(reason: ChatReason?): String = when (reason) {
        ChatReason.MODE_LOCAL ->
            "گفتگو با همیار در حالت محلی فعال نیست؛ برای استفاده از چت به اتصال به سرور نیاز داری."
        ChatReason.NOT_CONFIGURED -> "نشانی سرویس یا نام مدل هنوز تنظیم نشده است."
        else -> "چت فقط در حالت اتصال به سرور در دسترسه."
    }

    private fun JsonObject.stringOrNull(key: String): String? {
        val el = get(key) ?: return null
        if (el.isJsonNull || !el.isJsonPrimitive) return null
        return runCatching { el.asString }.getOrNull()?.takeIf { it.isNotBlank() }
    }


}
