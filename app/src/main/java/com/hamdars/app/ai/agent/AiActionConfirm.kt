package com.hamdars.app.ai.agent

import com.google.gson.JsonObject
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.time.JalaliDate

/**
 * Everything the confirmation surface needs, already Persian and already
 * resolved. Pure and JVM-testable: the composable renders this and nothing else,
 * so the wording of a destructive confirmation is pinned by a test rather than
 * by a screenshot.
 */
data class AiActionConfirmModel(
    /** Dialog title. */
    val title: String,
    /** One line saying what will happen: «کار «گزارش کار» ساخته می‌شود». */
    val summary: String,
    /** True for DELETE_TASK, where the UI must look materially different. */
    val destructive: Boolean,
    /** The proposed values, in the order the tool declares them. */
    val rows: List<ConfirmRow>,
    val confirmLabel: String,
    val dismissLabel: String,
    /** Present only when destructive. */
    val warning: String?,
    /** The user's own words, so they can check the agent read them right. */
    val provenance: String?,
)

/** One proposed value. [label] is Persian and comes from the tool schema. */
data class ConfirmRow(val label: String, val value: String)

/**
 * Turns an [AiAction] into something a person can judge.
 *
 * This is the only place tool parameters become user-visible text, and it reads
 * the labels from [ToolRegistry] rather than hard-coding them — so a field added
 * to a spec appears in the dialog automatically, and a field the presenter does
 * not understand is rendered raw rather than silently dropped.
 */
object AiActionConfirmPresenter {

    /** The user's clause, trimmed for the «از جملهٔ …» line. */
    private const val PROVENANCE_MAX = 80

    fun present(action: AiAction, provenance: String? = null): AiActionConfirmModel {
        val spec = ToolRegistry.spec(action.tool)
        val rows = describe(action.tool, action.params)
        val frag = provenance?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { if (it.length > PROVENANCE_MAX) it.take(PROVENANCE_MAX) + "…" else it }
        return AiActionConfirmModel(
            title = if (spec.destructive) "این کار برگشت‌پذیر نیست" else "تایید عملیات",
            summary = action.summary,
            destructive = spec.destructive,
            rows = rows,
            confirmLabel = if (spec.destructive) "بله، حذف کن" else "بله، انجام بده",
            dismissLabel = "نه، بی‌خیال",
            warning = if (spec.destructive) "این کار برای همیشه پاک می‌شود و برنمی‌گردد." else null,
            provenance = frag,
        )
    }

    /**
     * Declared order, not param order: the user reads the fields the way the tool
     * documents them, not the order a JSON object happened to serialise in.
     */
    internal fun describe(tool: AiTool, params: JsonObject): List<ConfirmRow> {
        val spec = ToolRegistry.spec(tool)
        return spec.fields.mapNotNull { field ->
            val raw = params.get(field.name)?.takeIf { !it.isJsonNull }?.asString ?: return@mapNotNull null
            val value = render(field, raw) ?: return@mapNotNull null
            ConfirmRow(field.label, value)
        }
    }

    private fun render(field: ToolField, raw: String): String? = when (field.type) {
        FieldType.ENUM -> faFor(field.name, raw)
        // Stored dates are Gregorian ISO; a Persian user reads Jalali, and the
        // screens around this one already show Jalali.
        FieldType.STRING -> when (field.name) {
            "dueAt" -> jalaliFa(raw)
            "onlyOverdue" -> if (raw == "true") "بله" else "نه"
            else -> raw
        }
        FieldType.INT, FieldType.LONG -> PersianDigits.num(raw)
        FieldType.BOOLEAN -> if (raw == "true") "بله" else "نه"
    }

    /**
     * «2026-10-05T14:00» → «۱۳ مهر ۱۴۰۵، ساعت ۱۴:۰۰». Falls back to the raw text.
     *
     * The range check is load-bearing, not defensive noise: `JalaliDate`'s
     * converter NORMALISES out-of-range input rather than throwing, so
     * `fromGregorian(2026, 13, 45)` happily returns «۲۵ بهمن ۱۴۰۵» — a plausible
     * date that is simply wrong. In the one dialog whose entire job is letting
     * the user check what they are agreeing to, a confidently wrong date is worse
     * than an obviously unformatted one.
     */
    internal fun jalaliFa(raw: String): String {
        val t = raw.trim()
        val datePart = t.substringBefore('T')
        val timePart = t.substringAfter('T', "").take(5)
        val ymd = datePart.split("-").mapNotNull { it.toIntOrNull() }
        if (ymd.size != 3) return raw
        val (gy, gm, gd) = ymd
        if (gy !in 1..9999 || gm !in 1..12 || gd !in 1..31) return raw
        if (timePart.isNotBlank()) {
            val hm = timePart.split(":").mapNotNull { it.toIntOrNull() }
            if (hm.size != 2 || hm[0] !in 0..23 || hm[1] !in 0..59) return raw
        }
        val j = runCatching { JalaliDate.fromGregorian(gy, gm, gd) }.getOrNull()
            ?: return raw
        val head = "${PersianDigits.num(j.jd)} ${j.monthName} ${PersianDigits.num(j.jy)}"
        return if (timePart.isBlank()) head else "$head، ساعت ${PersianDigits.toPersian(timePart)}"
    }

    private fun faFor(field: String, raw: String): String = when (field) {
        "type" -> when (raw) {
            "ASSIGNMENT" -> "تکلیف"
            "LAB_REPORT" -> "گزارش کار"
            "EXAM_PREP" -> "آمادگی آزمون"
            "EXAM" -> "آزمون"
            "PROJECT" -> "پروژه"
            else -> "دیگر"
        }
        "priority" -> when (raw) {
            "HIGH" -> "بالا"
            "LOW" -> "کم"
            else -> "متوسط"
        }
        "status" -> when (raw) {
            "DONE" -> "تمام‌شده"
            "IN_PROGRESS" -> "در حال انجام"
            else -> "انجام‌نشده"
        }
        "kind" -> when (raw) {
            "SPECIAL" -> "ویژه"
            "EMERGENCY" -> "اضطراری"
            else -> "معمولی"
        }
        else -> raw
    }
}
