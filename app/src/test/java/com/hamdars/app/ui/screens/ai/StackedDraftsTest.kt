package com.hamdars.app.ui.screens.ai

import com.hamdars.app.ai.parse.TaskDraftResult
import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.model.TaskType
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The quick-add stacked card's rules, pinned as pure logic.
 *
 * These are the owner's four requirements for Phase 2, each one a rule that would
 * otherwise live inside a `Column { … }` and be untestable:
 * a row per clause, all checked by default; unchecking greys rather than removes;
 * one confirm applying only the checked rows; and a cap of 4 with a Persian note.
 */
class StackedDraftsTest {

    private fun p(title: String, course: String? = null, day: Int? = null) = TaskDraftResult.Parsed(
        title = title,
        type = TaskType.LAB_REPORT,
        courseName = course,
        dueAt = day?.let { LocalDateTime.of(2026, 9, 30, 23, 59) },
        priority = TaskPriority.MEDIUM,
        estimateMinutes = 60,
        notes = null,
    )

    private val four = listOf(
        p("گزارش کار", day = 1),
        p("گزارش کار", day = 2),
        p("گزارش کار", day = 3),
        p("رفع جلوی مشکل شبکه", course = "مدارهای الکتریکی", day = 4),
    )

    @Test fun `every clause gets a row, and all are checked by default`() {
        val stack = StackedDrafts.of(four)
        assertEquals(4, stack.visible.size)
        assertEquals("all four must start ticked", List(4) { true }, (0..3).map { stack.isChecked(it) })
        assertEquals(4, stack.selected.size)
        assertTrue(stack.isAllChecked)
    }

    @Test fun `unchecking one row leaves the other three selected`() {
        // The owner's scenario: a 4-intent sentence, untick one, get 3.
        val stack = StackedDrafts.of(four).toggle(1)
        assertFalse(stack.isChecked(1))
        assertTrue(stack.isChecked(0))
        assertTrue(stack.isChecked(2))
        assertTrue(stack.isChecked(3))
        assertEquals(
            listOf("گزارش کار", "گزارش کار", "رفع جلوی مشکل شبکه"),
            stack.selected.map { it.title },
        )
        assertEquals(3, stack.selected.size)
        // And it is visible-but-unticked, not removed: a row that disappeared
        // could not be brought back.
        assertEquals(4, stack.visible.size)
    }

    @Test fun `toggling is reversible`() {
        val once = StackedDrafts.of(four).toggle(2)
        assertEquals(StackedDrafts.of(four).checked, once.toggle(2).checked)
    }

    @Test fun `unticking every row disables the confirm and is reported distinctly`() {
        val none = four.indices.fold(StackedDrafts.of(four)) { acc, i -> acc.toggle(i) }
        assertFalse(none.hasSelection)
        assertTrue(none.selected.isEmpty())
        assertFalse(none.isAllChecked)
    }

    @Test fun `a single-clause sentence behaves exactly as before`() {
        // The regression the owner asked for: one clause, one row, ticked, and the
        // confirm still reads «تایید و ویرایش در فرم» because there is nothing to
        // batch.
        val stack = StackedDrafts.of(listOf(p("گزارش کار", day = 1)))
        assertEquals(1, stack.visible.size)
        assertTrue(stack.isChecked(0))
        assertEquals(1, stack.selected.size)
        assertEquals(0, stack.overflow)
        assertNull(StackedDrafts.overflowNote(stack.drafts))
    }

    @Test fun `the cap is four, and the note is the owner's wording`() {
        val six = (1..6).map { p("کار $it", day = it) }
        val stack = StackedDrafts.of(six)
        assertEquals(StackedDrafts.MAX_STACKED, stack.visible.size)
        assertEquals(2, stack.overflow)
        assertEquals("بیشتر از ۴ مورد؛ بقیه را جداگانه بگو", StackedDrafts.overflowNote(six))
        // The dropped clauses are NOT applied, and are NOT ticked — so a confirm
        // cannot smuggle them in.
        assertEquals(4, stack.selected.size)
    }

    @Test fun `no note when the sentence fits`() {
        assertNull(StackedDrafts.overflowNote(four))
        assertNull(StackedDrafts.overflowNote(emptyList()))
    }

    @Test fun `toggling past the cap is ignored, not a crash`() {
        val stack = StackedDrafts.of((1..6).map { p("کار $it") })
        // Row 5 exists in `drafts` but is not rendered, so it cannot be ticked.
        assertEquals(stack, stack.toggle(4))
        assertEquals(stack, stack.toggle(5))
        assertEquals(stack, stack.toggle(-1))
        assertEquals(stack, stack.toggle(99))
    }

    @Test fun `an empty parse produces an empty stack, not a phantom row`() {
        val stack = StackedDrafts.of(emptyList())
        assertTrue(stack.isEmpty)
        assertFalse(stack.hasSelection)
        assertEquals(0, stack.overflow)
    }

    @Test fun `selected keeps render order regardless of toggle order`() {
        // Ticking row 3 then row 0 must still apply 0 before 3: the user reads the
        // list top to bottom, and the order of their taps is not the order they
        // meant.
        // Ticking row 3 FIRST, then row 1, must still apply 1 before 3.
        val stack = StackedDrafts(four, emptySet()).toggle(3).toggle(1)
        assertEquals(listOf(1, 3), listOf(0, 1, 2, 3).filter { stack.isChecked(it) })
        assertEquals(
            listOf("گزارش کار", "رفع جلوی مشکل شبکه"),
            stack.selected.map { it.title },
        )
    }
}
