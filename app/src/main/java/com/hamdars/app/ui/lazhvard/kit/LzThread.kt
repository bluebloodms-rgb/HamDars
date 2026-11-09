package com.hamdars.app.ui.lazhvard.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.unit.dp
import com.hamdars.app.ui.lazhvard.theme.Space
import com.hamdars.app.ui.lazhvard.theme.Stroke
import com.hamdars.app.ui.lazhvard.theme.lz

enum class ThreadState { Past, Now, Future }

private val Gutter = 32.dp
private val DotY = 22.dp

/**
 * One stop on the «ریسمان زمان»: a vertical thread on the start edge with a dot.
 * Saffron dot = now; filled turquoise = done/past; hollow = upcoming.
 *
 * The canvas draws in a symmetric gutter (dot is centred), so it is
 * direction-agnostic — the gutter itself is placed by the Row, i.e. on the
 * physical right in RTL. RTL check: start edge ✔, reading order ✔.
 */
@Composable
fun LzThreadItem(
    state: ThreadState,
    modifier: Modifier = Modifier,
    first: Boolean = false,
    last: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val threadColor = MaterialTheme.lz.thread
    val nowColor = MaterialTheme.lz.now
    val doneColor = MaterialTheme.lz.done
    val bg = MaterialTheme.colorScheme.background
    val outline = MaterialTheme.colorScheme.outline
    Row(modifier.height(IntrinsicSize.Min)) {
        Canvas(Modifier.width(Gutter).fillMaxHeight()) {
            val x = size.width / 2f
            val y = DotY.toPx()
            val w = Stroke.Thread.toPx()
            if (!first) drawLine(threadColor, Offset(x, 0f), Offset(x, y), strokeWidth = w)
            if (!last) drawLine(threadColor, Offset(x, y), Offset(x, size.height), strokeWidth = w)
            when (state) {
                ThreadState.Past -> drawCircle(doneColor, radius = 5.dp.toPx(), center = Offset(x, y))
                ThreadState.Now -> {
                    drawCircle(nowColor.copy(alpha = 0.28f), radius = 11.dp.toPx(), center = Offset(x, y))
                    drawCircle(nowColor, radius = 7.dp.toPx(), center = Offset(x, y))
                }
                ThreadState.Future -> {
                    drawCircle(bg, radius = 5.dp.toPx(), center = Offset(x, y))
                    drawCircle(outline, radius = 5.dp.toPx(), center = Offset(x, y), style = DrawStroke(2.dp.toPx()))
                }
            }
        }
        Column(
            Modifier.weight(1f).padding(top = Space.S2, bottom = Space.S3, end = Space.S4),
            content = content,
        )
    }
}
