package com.hamdars.app.ui.lazhvard.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import com.hamdars.app.ui.lazhvard.theme.MinTarget
import com.hamdars.app.ui.lazhvard.theme.Space
import com.hamdars.app.ui.lazhvard.theme.Stroke

/** One-pixel separator between rows. */
@Composable
fun LzHairline(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(Stroke.Hairline)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

/**
 * The basic list unit. Rows sit directly on the background, separated by a
 * hairline — not cards. Leading/trailing are on the start/end edges, so in RTL
 * leading is on the right.
 */
@Composable
fun LzRow(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    divider: Boolean = true,
    strike: Boolean = false,
) {
    Column(modifier.fillMaxWidth()) {
        val base = Modifier.fillMaxWidth().heightIn(min = MinTarget + Space.S1)
        Row(
            modifier = (if (onClick != null) base.lzPress(onClick, role = Role.Button) else base)
                .padding(horizontal = Space.S4, vertical = Space.S3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.S3),
        ) {
            if (leading != null) leading()
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (strike) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (strike) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (supporting != null) {
                    Text(
                        supporting,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailing != null) trailing()
        }
        if (divider) LzHairline(Modifier.padding(horizontal = Space.S4))
    }
}

/** Small section heading. Sentence case, no tracking, no caps. */
@Composable
fun LzSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.padding(horizontal = Space.S4, vertical = Space.S2),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
}
