package com.hamdars.app.ai.agent

import com.google.gson.JsonObject

/**
 * What an agent is allowed to ask the app to do.
 *
 * The set is deliberately small and every entry is something the app can
 * *actually* service. Two things from the original brief are absent on purpose:
 *
 *  - `START_VOCAB_SESSION` — `VocabService` has no `startSession`; a review is a
 *    navigation event (see [AiNavigationEffect]), not a service call.
 *  - `SET_POMODORO` — `PomodoroController` is an `object` taking a `Context`, a
 *    `CoroutineScope` and a `schedule` lambda
 *    (`service/PomodoroController.kt:24,88`), so a pomodoro cannot be started
 *    headlessly. It is a navigation effect too.
 *
 * Listing a tool that the layer beneath cannot honour is how an agent ends up
 * half-implemented, so the enum is the contract and [ToolSpec] is its schema.
 */
enum class AiTool {
    // ---- queries: read-only, no confirmation, no side effects ----
    GET_TODAY,
    LIST_TASKS,
    GET_COURSE_INFO,
    GET_WEEKLY_REPORT,
    GET_VOCAB_PROGRESS,

    // ---- actions: mutate, and always require the user's confirmation first ----
    CREATE_TASK,
    UPDATE_TASK,
    DELETE_TASK,
    ADD_HABIT_CHECK,
}

/** True for tools that change data. Everything else is a read. */
val AiTool.mutates: Boolean
    get() = when (this) {
        AiTool.CREATE_TASK, AiTool.UPDATE_TASK, AiTool.DELETE_TASK, AiTool.ADD_HABIT_CHECK -> true
        else -> false
    }

/** One declared parameter. The schema is the test-pinned contract for a tool. */
data class ToolField(
    val name: String,
    /** «عنوان کار», «شناسهٔ درس» — Persian, because the confirmation UI shows it. */
    val label: String,
    val type: FieldType,
    val required: Boolean,
    /** Permitted values for an enum, in the app's own spelling. */
    val options: List<String> = emptyList(),
)

enum class FieldType { STRING, INT, LONG, ENUM, BOOLEAN }

/**
 * A tool plus everything a caller needs to show it to a human and to hand it to
 * a model later: the Persian title and description, the destructive flag, and
 * the parameter schema.
 *
 * The schema doubles as the future model tool-calling contract. It is written
 * out by hand rather than derived from Kotlin types, because a model needs
 * descriptions and enums — neither of which reflection over a `TaskDraft` would
 * produce. That is also why the app has no `kotlinx.serialization`: the schema
 * is data, and Gson already reads and writes JSON here.
 */
data class ToolSpec(
    val tool: AiTool,
    /** «ساخت کار» — the button/row label. */
    val title: String,
    /** One Persian sentence: what happens if this runs. */
    val description: String,
    val fields: List<ToolField>,
    /** True when the effect cannot be undone by the user from the UI. */
    val destructive: Boolean = false,
) {
    val requiredFields: List<ToolField> get() = fields.filter { it.required }
}

/** The registry. Pure data — no Android, no Room, no services. */
object ToolRegistry {

    private val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            tool = AiTool.GET_TODAY,
            title = "کارهای امروز",
            description = "کارها و کلاس‌های امروز را نشان می‌دهد.",
            fields = emptyList(),
        ),
        ToolSpec(
            tool = AiTool.LIST_TASKS,
            title = "فهرست کارها",
            description = "کارهای باز را با تاریخ و اولویت نشان می‌دهد.",
            fields = listOf(
                ToolField("onlyOverdue", "فقط عقب‌افتاده‌ها", FieldType.BOOLEAN, required = false),
            ),
        ),
        ToolSpec(
            tool = AiTool.GET_COURSE_INFO,
            title = "اطلاعات درس",
            description = "نام درس، کلاس‌ها و کارهای بازِ یک درس را نشان می‌دهد.",
            fields = listOf(
                ToolField("courseId", "شناسهٔ درس", FieldType.LONG, required = true),
            ),
        ),
        ToolSpec(
            tool = AiTool.GET_WEEKLY_REPORT,
            title = "گزارش هفتگی",
            description = "دقایق مطالعه و کارهای این هفته را نشان می‌دهد.",
            fields = emptyList(),
        ),
        ToolSpec(
            tool = AiTool.GET_VOCAB_PROGRESS,
            title = "پیشرفت واژگان",
            description = "تعداد کارت‌های آمادهٔ مرور در هر دسته را نشان می‌دهد.",
            fields = listOf(
                ToolField("deckId", "شناسهٔ دسته", FieldType.LONG, required = false),
            ),
        ),
        ToolSpec(
            tool = AiTool.CREATE_TASK,
            title = "ساخت کار",
            description = "یک کار تازه می‌سازد و یادآوری مهلتش را تنظیم می‌کند. "
                + "قالب مهلت روی سیم: yyyy-MM-ddTHH:mm (میلادی).",
            fields = listOf(
                ToolField("title", "عنوان", FieldType.STRING, required = true),
                ToolField(
                    "type", "نوع", FieldType.ENUM, required = false,
                    options = listOf("ASSIGNMENT", "LAB_REPORT", "EXAM_PREP", "EXAM", "PROJECT", "OTHER"),
                ),
                ToolField("courseId", "شناسهٔ درس", FieldType.LONG, required = false),
                // Label stays short: it is rendered next to a Jalali value, and a long
                // label squeezes the value into three wrapped lines. The wire format
                // lives in the tool description, which the dialog never shows.
                ToolField("dueAt", "مهلت", FieldType.STRING, required = true),
                ToolField(
                    "priority", "اولویت", FieldType.ENUM, required = false,
                    options = listOf("HIGH", "MEDIUM", "LOW"),
                ),
                ToolField("estimateMinutes", "زمان تخمینی (دقیقه)", FieldType.INT, required = false),
                ToolField("notes", "یادداشت", FieldType.STRING, required = false),
            ),
        ),
        ToolSpec(
            tool = AiTool.UPDATE_TASK,
            title = "ویرایش کار",
            description = "کار موجود را تغییر می‌دهد و یادآوری‌هایش را از نو می‌سازد. "
                + "قالب مهلت روی سیم: yyyy-MM-ddTHH:mm (میلادی).",
            fields = listOf(
                ToolField("taskId", "شناسهٔ کار", FieldType.LONG, required = true),
                ToolField("title", "عنوان تازه", FieldType.STRING, required = false),
                ToolField(
                    "priority", "اولویت تازه", FieldType.ENUM, required = false,
                    options = listOf("HIGH", "MEDIUM", "LOW"),
                ),
                ToolField("dueAt", "مهلت تازه", FieldType.STRING, required = false),
                ToolField("status", "وضعیت", FieldType.ENUM, required = false, options = listOf("TODO", "IN_PROGRESS", "DONE")),
            ),
        ),
        ToolSpec(
            tool = AiTool.DELETE_TASK,
            title = "حذف کار",
            description = "کار را برای همیشه حذف می‌کند. این کار برگشت‌پذیر نیست.",
            fields = listOf(
                ToolField("taskId", "شناسهٔ کار", FieldType.LONG, required = true),
            ),
            destructive = true,
        ),
        ToolSpec(
            tool = AiTool.ADD_HABIT_CHECK,
            title = "ثبت عادت",
            description = "عادت امروز را ثبت می‌کند.",
            fields = listOf(
                ToolField("habitId", "شناسهٔ عادت", FieldType.LONG, required = true),
                ToolField(
                    "kind", "نوع لقمه", FieldType.ENUM, required = false,
                    options = listOf("SMALL", "SPECIAL", "EMERGENCY"),
                ),
            ),
        ),
    )

    private val BY_TOOL: Map<AiTool, ToolSpec> = SPECS.associateBy { it.tool }

    fun all(): List<ToolSpec> = SPECS

    fun spec(tool: AiTool): ToolSpec =
        BY_TOOL[tool] ?: error("no spec registered for $tool")

    fun isRegistered(tool: AiTool): Boolean = BY_TOOL.containsKey(tool)

    /** The mutating tools, i.e. the ones that need a confirmation step. */
    fun mutating(): List<ToolSpec> = SPECS.filter { it.tool.mutates }
}

// A BOOLEAN field is read leniently on purpose: a value coming from a model or
// a hand-written payload can be "true", "1" or "بله", and ToolArgs accepts all
// three rather than failing a whole action over spelling.

/**
 * Typed access to a tool's JSON parameters.
 *
 * The wire type is Gson's [JsonObject] — that is what a real tool-calling loop
 * would hand over — but every read goes through here, so a wrong-typed or
 * missing field becomes a named [ToolArgError] instead of a
 * `ClassCastException` three frames deep. Read the args once at the boundary and
 * hand the executor a typed object.
 */
class ToolArgs(private val json: JsonObject) {
    private fun raw(name: String): String? {
        if (!json.has(name) || json.get(name).isJsonNull) return null
        val el = json.get(name)
        return if (el.isJsonPrimitive) el.asString else null
    }

    fun optionalString(name: String): String? = raw(name)?.trim()?.takeIf { it.isNotEmpty() }

    fun requiredString(name: String): String = optionalString(name)
        ?: throw ToolArgError(name, "Required text is missing")

    fun optionalLong(name: String): Long? = optionalString(name)?.toLongOrNull()
        ?: if (raw(name) == null) null else throw ToolArgError(name, "Expected a whole number")

    fun requiredLong(name: String): Long = optionalLong(name)
        ?: throw ToolArgError(name, "Required number is missing")

    fun optionalInt(name: String): Int? = optionalString(name)?.toIntOrNull()
        ?: if (raw(name) == null) null else throw ToolArgError(name, "Expected a whole number")

    /** Accepts the common spellings of yes/no; anything else is null, never a crash. */
    fun optionalBoolean(name: String): Boolean = when (optionalString(name)?.lowercase()) {
        "true", "1", "yes", "بله", "آره" -> true
        else -> false
    }

    /**
     * An enum value, matched case-insensitively against [options]. Returns null
     * when absent; throws when present but unrecognised, because silently
     * defaulting an enum is how a task ends up filed as OTHER without the user
     * ever being told.
     */
    fun optionalEnum(name: String, options: List<String>): String? {
        val v = optionalString(name) ?: return null
        return options.firstOrNull { it.equals(v, ignoreCase = true) }
            ?: throw ToolArgError(name, "Expected one of: ${options.joinToString("، ")}")
    }
}

/** A named parameter problem. Carries the field so the UI can point at it. */
class ToolArgError(val field: String, override val message: String) : Exception(message)

/**
 * A well-formed parameter naming a row that does not exist. Kept apart from
 * [ToolArgError] because the two need different user-facing replies: "that input
 * is wrong" versus "which task did you mean?". Collapsing them leaves
 * [ErrorKind.NOT_FOUND] unreachable and the user with nothing to act on.
 */
class ToolRefError(val field: String, override val message: String) : Exception(message)
