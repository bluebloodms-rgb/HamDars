package com.hamdars.app.ui.screens.ai

import com.google.gson.JsonObject
import com.hamdars.app.ai.agent.AiAction
import com.hamdars.app.ai.agent.AiActionConfirmPresenter
import com.hamdars.app.ai.agent.AiTool
import com.hamdars.app.ai.agent.FieldType
import com.hamdars.app.ai.agent.ToolRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The confirmation surface's *meaning*, pinned without a device.
 *
 * A dialog's wording is not decoration: "این کار برگشت‌پذیر نیست" over a create
 * action, or a Latin-digit date the user cannot read, are both correctness bugs
 * that a screenshot review would wave through. The composable therefore holds no
 * text of its own, and everything below is asserted on the presenter.
 */
class AiActionConfirmationTest {

    private fun action(tool: AiTool, build: JsonObject.() -> Unit): AiAction {
        val params = JsonObject().apply(build)
        val spec = ToolRegistry.spec(tool)
        return AiAction(
            tool = tool,
            params = params,
            summary = "یک کار تازه ساخته می‌شود",
            destructive = spec.destructive,
            suggestionId = 1L,
        )
    }

    private fun createTask(build: JsonObject.() -> Unit = {}) = action(AiTool.CREATE_TASK) {
        addProperty("title", "گزارش کار آزمایشگاه")
        addProperty("dueAt", "2026-10-05T14:00")
        addProperty("type", "LAB_REPORT")
        addProperty("priority", "HIGH")
        addProperty("estimateMinutes", 90)
        build()
    }

    // ---- the create case ---------------------------------------------------

    @Test fun `the two actions never share a label`() {
        // If they did, colour alone would be the only thing telling the user
        // which one they are about to press.
        for (variant in listOf(
            AiActionConfirmPresenter.present(action(AiTool.CREATE_TASK) {
                addProperty("title", "x"); addProperty("dueAt", "2026-10-05T14:00")
            }),
            AiActionConfirmPresenter.present(action(AiTool.DELETE_TASK) { addProperty("taskId", 5) }),
            AiActionConfirmPresenter.present(action(AiTool.UPDATE_TASK) { addProperty("taskId", 5) }),
            AiActionConfirmPresenter.present(action(AiTool.ADD_HABIT_CHECK) { addProperty("habitId", 1) }),
        )) {
            assertTrue(
                "${variant.confirmLabel} == ${variant.dismissLabel}",
                variant.confirmLabel != variant.dismissLabel,
            )
        }
    }

    @Test fun `only a destructive action carries a warning`() {
        // A create confirmation painted like a delete cry-wolves on every action.
        for (tool in listOf(AiTool.CREATE_TASK, AiTool.UPDATE_TASK, AiTool.ADD_HABIT_CHECK)) {
            val m = AiActionConfirmPresenter.present(
                action(tool) { ToolRegistry.spec(tool).requiredFields.forEach { addProperty(it.name, "1") } },
            )
            assertFalse("$tool", m.destructive)
            assertNull("$tool", m.warning)
        }
    }

    @Test fun `a create confirmation is not styled as a warning`() {
        val m = AiActionConfirmPresenter.present(createTask())
        assertFalse(m.destructive)
        assertNull("only a destructive action carries a warning", m.warning)
        assertEquals("تایید عملیات", m.title)
        assertEquals("بله، انجام بده", m.confirmLabel)
        assertEquals("نه، بی‌خیال", m.dismissLabel)
    }

    @Test fun `a delete confirmation says so and cannot be mistaken for a create`() {
        val m = AiActionConfirmPresenter.present(action(AiTool.DELETE_TASK) { addProperty("taskId", 5) })
        assertTrue(m.destructive)
        assertNotNull(m.warning)
        assertEquals("این کار برگشت‌پذیر نیست", m.title)
        assertEquals("بله، حذف کن", m.confirmLabel)
        // The two must never share a confirm label, or the colour alone is the
        // only thing telling the user which one they are about to press.
        assertTrue(m.confirmLabel != "بله، انجام بده")
    }

    // ---- the values the user reads -----------------------------------------

    @Test fun `every declared field appears, in schema order`() {
        val m = AiActionConfirmPresenter.present(createTask())
        assertEquals(
            listOf("عنوان", "نوع", "مهلت", "اولویت", "زمان تخمینی (دقیقه)"),
            m.rows.map { it.label },
        )
        assertEquals("گزارش کار آزمایشگاه", m.rows[0].value)
    }

    @Test fun `enums print in Persian, never as the app's enum name`() {
        val m = AiActionConfirmPresenter.present(createTask())
        val all = m.rows.joinToString(" ") { "${it.label} ${it.value}" }
        for (leak in listOf("LAB_REPORT", "HIGH", "EXAM", "MEDIUM", "SPECIAL")) {
            assertFalse("«$leak» leaked into the dialog: $all", all.contains(leak))
        }
        assertTrue(all.contains("گزارش کار"))
        assertTrue(all.contains("بالا"))
    }

    @Test fun `dates print as Jalali, the way the rest of the app does`() {
        // 2026-10-05 is 13 Mehr 1405.
        val m = AiActionConfirmPresenter.present(createTask())
        val due = m.rows.first { it.label.startsWith("مهلت") }.value
        assertTrue(due, due.contains("مهر"))
        assertTrue(due, due.contains("۱۴۰۵"))
        assertTrue(due, due.contains("۱۳"))
        assertTrue("the clock time must survive", due.contains("۱۴:۰۰"))
        assertFalse("no Gregorian may remain: $due", due.contains("2026"))
    }

    @Test fun `a malformed date falls back to the raw text instead of lying`() {
        assertEquals("فردا", AiActionConfirmPresenter.jalaliFa("فردا"))
        // REGRESSION: JalaliDate's converter NORMALISES out-of-range input rather
        // than throwing, so 2026-13-45 used to render as the plausible-looking
        // «۲۵ بهمن ۱۴۰۵، ساعت ۹۹:۹۹». In the one dialog whose job is letting the
        // user check what they agreed to, a confident wrong date is the worst
        // possible output.
        for (bad in listOf(
            "2026-13-45T99:99",   // month and day out of range, time out of range
            "2026-00-10T10:00",   // month 0
            "2026-10-00T10:00",   // day 0
            "2026-10-32T10:00",   // day past month length
            "2026-10-05T25:00",   // hour out of range
            "2026-10-05T10:61",   // minute out of range
            "2026-10-05T1",       // truncated time
        )) {
            assertEquals(bad, bad, AiActionConfirmPresenter.jalaliFa(bad))
        }
    }

    @Test fun `a valid boundary date is still converted`() {
        // The range check must not be so eager that it rejects real dates.
        assertTrue(AiActionConfirmPresenter.jalaliFa("2026-12-31T23:59").contains("ساعت ۲۳:۵۹"))
        assertTrue(AiActionConfirmPresenter.jalaliFa("2026-01-01T00:00").contains("۰۰:۰۰"))
        assertTrue(AiActionConfirmPresenter.jalaliFa("2026-03-20T12:00").contains("اسفند"))
    }

    @Test fun `no field label leaks wire-format text into the UI`() {
        // A label reading «مهلت (میلادی، yyyy-MM-ddTHH:mm)» next to a Jalali value
        // is self-contradictory, puts Latin in a Persian screen, and squeezes the
        // value into three wrapped lines. The format belongs in the tool
        // description, which the dialog never shows.
        for (spec in ToolRegistry.all()) {
            for (f in spec.fields) {
                assertFalse(
                    "${spec.tool}.${f.name} label leaks a format: ${f.label}",
                    f.label.contains("yyyy") || f.label.contains("HH") || f.label.contains("mm:"),
                )
            }
        }
    }

    @Test fun `the wire format is documented on the tool, not on the field`() {
        for (tool in listOf(AiTool.CREATE_TASK, AiTool.UPDATE_TASK)) {
            assertTrue(
                "$tool must document its date format somewhere",
                ToolRegistry.spec(tool).description.contains("yyyy-MM-ddTHH:mm"),
            )
        }
    }

    @Test fun `no Latin digit reaches the dialog, ever`() {
        val m = AiActionConfirmPresenter.present(createTask { addProperty("courseId", 1234) })
        val all = (listOf(m.title, m.summary, m.confirmLabel, m.dismissLabel) +
            m.rows.flatMap { listOf(it.label, it.value) } +
            listOfNotNull(m.warning, m.provenance)).joinToString(" ")
        val latin = all.filter { it in '0'..'9' }
        assertTrue("Latin digits in: $all", latin.isEmpty())
    }

    @Test fun `a field the presenter does not know still shows its value`() {
        // Dropping an unrecognised field would let the user confirm something
        // they were not shown.
        val m = AiActionConfirmPresenter.present(createTask { addProperty("notes", "با استاد چک کن") })
        assertTrue(m.rows.any { it.value == "با استاد چک کن" })
    }

    @Test fun `an absent optional field is not shown as an empty row`() {
        val m = AiActionConfirmPresenter.present(action(AiTool.CREATE_TASK) {
            addProperty("title", "مرور")
            addProperty("dueAt", "2026-10-05T23:59")
        })
        assertEquals(listOf("عنوان", "مهلت"), m.rows.map { it.label })
    }

    // ---- provenance --------------------------------------------------------

    @Test fun `the user's own words are shown back to them`() {
        val m = AiActionConfirmPresenter.present(createTask(), provenance = "فردا آزمون مدار دارم")
        assertEquals("فردا آزمون مدار دارم", m.provenance)
    }

    @Test fun `a long provenance is truncated rather than filling the dialog`() {
        val long = "word ".repeat(60)
        val m = AiActionConfirmPresenter.present(createTask(), provenance = long)
        assertNotNull(m.provenance)
        assertTrue(m.provenance!!.length <= 81)
        assertTrue(m.provenance!!.endsWith("…"))
    }

    @Test fun `blank provenance is omitted`() {
        for (p in listOf(null, "", "   ")) {
            assertNull(AiActionConfirmPresenter.present(createTask(), provenance = p).provenance)
        }
    }

    // ---- coverage: every tool can be presented -----------------------------

    @Test fun `every registered tool presents without throwing`() {
        for (spec in ToolRegistry.all()) {
            val params = JsonObject()
            for (f in spec.fields) {
                params.addProperty(
                    f.name,
                    when {
                        f.options.isNotEmpty() -> f.options.first()
                        f.type == FieldType.INT || f.type == FieldType.LONG -> "1"
                        f.name == "dueAt" -> "2026-10-05T14:00"
                        else -> "نمونه"
                    },
                )
            }
            val m = AiActionConfirmPresenter.present(
                AiAction(spec.tool, params, "خلاصه", spec.destructive, 1L),
            )
            assertTrue("${spec.tool} title", m.title.isNotBlank())
            assertTrue("${spec.tool} confirm", m.confirmLabel.isNotBlank())
            // Every required field must be visible, or the user confirms blind.
            for (f in spec.requiredFields) {
                assertTrue("${spec.tool} is missing required field ${f.name}", m.rows.any { it.label == f.label })
            }
        }
    }
}
