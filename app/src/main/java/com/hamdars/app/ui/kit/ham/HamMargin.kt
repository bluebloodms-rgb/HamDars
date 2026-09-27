package com.hamdars.app.ui.kit.ham

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hamdars.app.ui.theme.HamShapes

/**
 * The «حاشیه‌نویس» signature (DESIGN_SPEC §8): a 4dp vertical rule on the
 * **right** edge — the RTL start edge — with short 8dp ticks aligned to
 * meaningful moments in the day.
 *
 * It is structural, not decorative. A study notebook has a margin because you
 * read position off it; this is the same affordance, and a screen without any
 * real timeline (e.g. the vocab deck detail) should not draw it at all.
 *
 * Ticks extend inward, toward the content, so they annotate the day instead of
 * hanging off the screen edge. `emphasized` turns a tick green: use it for
 * events that are actually happening rather than for every entry.
 *
 * Purely decorative — the content beside it carries the meaning, so the rule
 * is cleared from semantics rather than announced as an unlabeled line.
 *
 * @param ticks marker positions as a fraction of the height, 0f (top) to 1f
 *   (bottom). Values outside that range are skipped instead of throwing, since
 *   callers derive them from live data.
 */
@Composable
fun HamMarginRule(
    modifier: Modifier = Modifier,
    ticks: List<Float> = emptyList(),
    emphasized: Set<Int> = emptySet(),
    ruleColor: Color = MaterialTheme.colorScheme.outlineVariant,
    tickColor: Color = MaterialTheme.colorScheme.primary,
) {
    Canvas(
        modifier
            .fillMaxHeight()
            .width(HamShapes.MarginRuleWidth)
            .clearAndSetSemantics {},
    ) {
        val ruleWidth = HamShapes.MarginRuleWidth.toPx()
        val tickLength = HamShapes.MarginTickLength.toPx()
        val tickWidth = HamShapes.MarginTickWidth.toPx()
        val ruleX = size.width - ruleWidth / 2f
        drawLine(
            color = ruleColor,
            start = Offset(ruleX, 0f),
            end = Offset(ruleX, size.height),
            strokeWidth = ruleWidth,
        )
        ticks.forEachIndexed { index, fraction ->
            if (fraction < 0f || fraction > 1f) return@forEachIndexed
            val emphasizedTick = index in emphasized
            val y = fraction * size.height
            drawLine(
                color = if (emphasizedTick) tickColor else ruleColor,
                start = Offset(ruleX - tickLength, y),
                end = Offset(ruleX, y),
                strokeWidth = if (emphasizedTick) tickWidth else tickWidth * 0.6f,
            )
        }
    }
}

/**
 * A timeline block seated against the margin rule — the composition the Today
 * screen uses per event. The rule runs the full height of the block and a tick
 * marks where the block begins, so a column of these reads as a day.
 *
 * The rule is the Row's first child, which the app-wide forced RTL places on
 * the right. That is the whole point of the component: callers cannot put it on
 * the wrong side by accident.
 */
@Composable
fun HamTimelineRow(
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalAlignment = Alignment.Top,
    ) {
        HamMarginRule(
            modifier = Modifier.fillMaxHeight(),
            ticks = listOf(0f),
            emphasized = if (emphasized) setOf(0) else emptySet(),
        )
        Box(
            Modifier
                .weight(1f)
                .padding(start = 0.dp),
        ) {
            content()
        }
    }
}

/**
 * Four-shape corner mark (DESIGN_SPEC §8), used only on selected vocabulary and
 * report surfaces. A restrained nod to Persian tile motifs: a mark in the
 * corner, never a patterned background — a tiled fill would compete with the
 * Persian text it is supposed to frame.
 */
@Composable
fun HamTileMark(
    modifier: Modifier = Modifier,
    size: Dp = 10.dp,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Canvas(
        modifier
            .width(size)
            .height(size)
            .clearAndSetSemantics {},
    ) {
        val stroke = this.size.minDimension * 0.2f
        drawLine(
            color = color,
            start = Offset(this.size.width, stroke / 2f),
            end = Offset(this.size.width, this.size.height),
            strokeWidth = stroke,
        )
        drawLine(
            color = color,
            start = Offset(this.size.width - stroke, stroke / 2f),
            end = Offset(this.size.width - stroke, this.size.height),
            strokeWidth = stroke,
        )
    }
}
