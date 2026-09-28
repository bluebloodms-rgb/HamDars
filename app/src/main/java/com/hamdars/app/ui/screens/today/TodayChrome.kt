package com.hamdars.app.ui.screens.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hamdars.app.ui.kit.ham.HamMarginRule
import com.hamdars.app.ui.kit.ham.hamPress
import com.hamdars.app.ui.theme.HamShapes

/**
 * The «حاشیه‌نویس» page grammar, ported from
 * `docs/design/HamDars_Hashiynevis_Design_Package/mockups/01-today.html` and reusable by the
 * rest of Phase 3. Every value here is the mockup's, not a guess.
 *
 * The mockup is a *visual* reference, not a feature list: the app has planner
 * buttons, a week strip, chelleh habits and a deck picker that the mockup does
 * not draw, and those all stay. What moves is the visual language — hairline
 * outlines instead of tonal elevation, 12dp rows, 22dp hero, section heads
 * with a quiet action link, and a real margin rule.
 */

/** `.row .icon` — 34dp tile, 11dp radius, quiet surface fill, primary glyph. */
private val IconTileRadius = RoundedCornerShape(11.dp)

/** `.habit` card radius (16dp) — between a row and a card. */
private val SmallCardRadius = RoundedCornerShape(16.dp)

/** Hairline outline: the mockup's `color-mix(in srgb, var(--outline) 18%)`. */
@Composable
fun hairline(alpha: Float = 0.18f): Color =
    MaterialTheme.colorScheme.outline.copy(alpha = alpha)

/**
 * The page-level margin rule: a 4dp rule 12dp in from the right edge, running
 * the full height of the viewport, with three ticks.
 *
 * Viewport-fixed, not scrolling with the content, exactly as the mockup's
 * `position:absolute` does — a margin you have to scroll is not a margin.
 *
 * The tick positions are the mockup's pixels (128/306/512 of an 844px screen)
 * expressed as fractions, so they land in the same places on any height.
 * They are the "structural" argument for the rule: a page with no timeline
 * should not draw it at all.
 */
@Composable
fun MarginRuleHost(modifier: Modifier = Modifier) {
    HamMarginRule(
        ticks = listOf(128f / 844f, 306f / 844f, 512f / 844f),
        emphasized = setOf(1),
        ruleColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
        tickColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
        modifier = modifier,
    )
}

/**
 * The date line under the brand: weekday, day, month name, year — Jalali, with
 * Persian digits when the setting is on.
 *
 * Shared by every screen's top bar. It was written twice (Today, Timetable)
 * before being pulled out here, which is exactly how two screens end up
 * disagreeing about what today's date is.
 */
fun hamHeaderText(date: java.time.LocalDate, persian: Boolean): String {
    val j = com.hamdars.app.core.time.JalaliDate.fromGregorian(date)
    val dow = com.hamdars.app.core.time.JalaliDate.iranDayOfWeek(date)
    val raw = "${com.hamdars.app.core.time.JalaliDate.WEEKDAYS[dow]} ${j.jd} ${j.monthName} ${j.jy}"
    return if (persian) com.hamdars.app.core.format.PersianDigits.toPersian(raw) else raw
}

/** `.top` — brand and date on the start side, nothing competing on the other. */
@Composable
fun TodayTopBar(
    greeting: String,
    dateText: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                greeting,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                dateText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The top bar for a **pushed route** (pushed from a tab), as opposed to a tab.
 *
 * The mockups have no back control to copy, so this keeps a real one: a
 * `RouteBackButton` at the start side with an `AutoMirrored` arrow, then the
 * title and an optional subtitle stacked beside it.
 *
 * Written once after the fourth screen needed the same three lines. Four copies
 * of a header is how one of them ends up with the wrong padding and nobody
 * notices, because each looks fine in isolation.
 */
@Composable
fun RouteTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            RouteBackButton(onBack)
            Spacer(Modifier.padding(horizontal = 4.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The back affordance. `AutoMirrored` so the arrow points the way the user
 * actually came from, which in a forced-RTL layout is not the same as the
 * glyph's LTR direction.
 */
@Composable
fun RouteBackButton(onBack: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .hamPress(onClick = onBack),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "بازگشت",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * The standard page shell: a viewport-fixed margin rule plus the mockup's
 * content box. Screens that need scroll pass [scrollable] = true.
 *
 * The rule is a sibling of the content rather than part of it, and it is
 * [Modifier.align]ed with `CenterStart` — in forced RTL, `CenterEnd` is the
 * physical left, which is the bug that put Today's rule on the wrong side.
 */
@Composable
fun HamPage(
    modifier: Modifier = Modifier,
    scrollable: Boolean = false,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        MarginRuleHost(
            Modifier
                .align(Alignment.CenterStart)
                .padding(start = 12.dp),
        )
        Column(
            Modifier
                .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(start = 26.dp, end = 24.dp, top = 24.dp, bottom = 24.dp),
            content = content,
        )
    }
}

/** `.eyebrow` — the small quiet label that names what follows. */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/** `.section` + `.section-head` — 22dp above, title with an optional action. */
@Composable
fun SectionHead(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 22.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(
                    actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
}

/**
 * `.hero` — the page's one focal surface: 22dp radius, 20dp padding, a hairline
 * instead of a shadow, and a 4dp primary bar down the start edge.
 *
 * The bar is the same gesture as the margin rule, at reading distance: it says
 * "this is the thing to look at" without spending a colour on it.
 *
 * Taps use `hamPress` (scale, no ripple) rather than M3's clickable: a ripple
 * on a paper canvas reads as a smudge, and these cards are hairlines — an
 * ink-coloured ripple would look like a printing error.
 */
@Composable
fun PaperHeroCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(HamShapes.Hero),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, hairline(0.22f)),
        modifier = modifier.then(
            if (onClick != null) {
                Modifier.hamPress(onClick = onClick)
            } else {
                Modifier
            },
        ),
    ) {
        Box {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .size(width = 4.dp, height = 160.dp)
                    .background(MaterialTheme.colorScheme.primary),
            )
            Column(
                Modifier.padding(20.dp),
                content = content,
            )
        }
    }
}

/**
 * `.row` — the workhorse list card: hairline, 12dp radius, 12x14 padding.
 *
 * Always fills the available width. A list row that wrapped its content looked
 * fine in a two-line list and fell apart in the More screen, where every row
 * had a different label length and the column right-aligned them all to the
 * same start edge — a cascade of ragged left edges that read as a layout bug
 * rather than as a list. The mockup's `.row` is a block-level element; so is
 * this.
 */
@Composable
fun PaperRow(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(HamShapes.Row),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, hairline()),
        modifier = modifier.fillMaxWidth().then(
            if (onClick != null) Modifier.hamPress(onClick = onClick) else Modifier,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** `.row .icon` — the 34dp quiet tile that holds a row's glyph. */
@Composable
fun IconTile(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    Box(
        modifier = modifier
            .size(34.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, IconTileRadius),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(18.dp))
    }
}

/** `.chip` — the 999dp pill. `.p` for emphasis, plain otherwise. */
@Composable
fun PaperChip(
    text: String,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(HamShapes.Chip),
        color = if (emphasized) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        contentColor = if (emphasized) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
        )
    }
}

/** `.habit` — the small card used by the habit strip. */
@Composable
fun SmallCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = SmallCardRadius,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, hairline()),
        modifier = modifier.then(
            if (onClick != null) Modifier.hamPress(onClick = onClick) else Modifier,
        ),
    ) {
        Column(Modifier.padding(12.dp), content = content)
    }
}
