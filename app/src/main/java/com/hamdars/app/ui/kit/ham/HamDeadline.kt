package com.hamdars.app.ui.kit.ham

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hamdars.app.ui.theme.HamNumeralHero
import com.hamdars.app.ui.theme.HamPalettes
import com.hamdars.app.ui.theme.HamShapes
import com.hamdars.app.ui.theme.LocalHamDarkTheme
import com.hamdars.app.ui.theme.Spacing

/**
 * Bucket for a deadline's urgency. The wire values match the four buckets the
 * task service persists, so screens can pass their stored bucket straight
 * through instead of re-deriving urgency from a timestamp.
 */
enum class DeadlineBucket(val wire: String) {
    Normal("normal"),
    Soon("soon"),
    Urgent("urgent");

    companion object {
        /** Unknown/absent values fall back to [Normal] — an unparsed deadline is
         *  not evidence of an urgent one. */
        fun fromWire(value: String?): DeadlineBucket =
            entries.firstOrNull { it.wire == value } ?: Normal
    }
}

/**
 * The single place a `Countdown.Info` becomes an urgency bucket.
 *
 * Today and Tasks both render the same countdown, and they were picking
 * different buckets for the same state — Tasks showed due-today in terracotta
 * while Today showed it in amber, so the colour of a deadline depended on which
 * tab you were looking at. A shared derivation is the only thing that stops
 * that coming back.
 */
fun countdownBucket(overdue: Boolean, text: String): DeadlineBucket = when {
    overdue -> DeadlineBucket.Urgent
    text == "امروز!" -> DeadlineBucket.Soon
    else -> DeadlineBucket.Normal
}

/**
 * Deadline chip (DESIGN_SPEC §6): the ramp colour **plus an icon plus an
 * explicit Persian word**. Colour alone is never the signal — roughly one man
 * in twelve cannot separate the urgent terracotta from the amber, and a
 * deadline is exactly the thing you must not misread.
 *
 * The three buckets are distinct in *three* channels at once (hue, glyph,
 * word), so the chip survives both colour-blindness and greyscale printing.
 */
@Composable
fun HamDeadlineChip(
    bucket: DeadlineBucket,
    modifier: Modifier = Modifier,
    text: String? = null,
) {
    val ramp = HamPalettes.urgency(LocalHamDarkTheme.current, bucket.wire)
    val icon: ImageVector = when (bucket) {
        DeadlineBucket.Normal -> Icons.Outlined.CheckCircle
        DeadlineBucket.Soon -> Icons.Outlined.AccessTime
        DeadlineBucket.Urgent -> Icons.Filled.WarningAmber
    }
    val word = text ?: ramp.label
    Surface(
        color = ramp.container,
        contentColor = ramp.content,
        shape = RoundedCornerShape(HamShapes.Chip),
        modifier = modifier.semantics {
            // One announcement instead of three fragments.
            contentDescription = word
        },
    ) {
        Row(
            Modifier.padding(horizontal = Spacing.S3, vertical = Spacing.S2),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.S1),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(
                text = word,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The hero numeral (DESIGN_SPEC §5): the day's one number, large, with a
 * semantic label beneath. Sessions remaining, not a percentage — a percentage
 * invites comparison with other people, which is not what this app is for.
 */
@Composable
fun HamNumeralHero(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
) {
    androidx.compose.foundation.layout.Column(
        // Merged, not cleared: a screen reader must hear "۳ جلسه باقی مانده"
        // as one phrase, not three disconnected fragments.
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(Spacing.S1),
    ) {
        Text(
            text = value,
            style = HamNumeralHero,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (caption != null) {
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
