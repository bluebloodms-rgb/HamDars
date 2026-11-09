package com.hamdars.app.ui.lazhvard.kit

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.hamdars.app.ui.lazhvard.theme.MinTarget
import com.hamdars.app.ui.lazhvard.theme.Space

/**
 * Title bar for every non-tab screen. The back arrow is AutoMirrored, so in RTL
 * it points right and sits on the start (right) edge.
 */
@Composable
fun LzTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().statusBarsPadding().heightIn(min = MinTarget + Space.S2)
            .padding(horizontal = Space.S2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            LzIconButton(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت", onBack)
        } else {
            androidx.compose.foundation.layout.Spacer(Modifier.padding(start = Space.S2))
        }
        Text(
            title,
            modifier = Modifier.weight(1f).padding(horizontal = Space.S2),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}
