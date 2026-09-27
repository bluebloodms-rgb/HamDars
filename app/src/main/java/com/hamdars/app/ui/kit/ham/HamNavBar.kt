package com.hamdars.app.ui.kit.ham

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

/** One bottom-nav destination (v3): Persian label + single-family icon. */
data class HamNavItem(
    val label: String,
    val icon: ImageVector,
    val contentDescription: String,
)

/**
 * Bottom navigation bar.
 *
 * M3's default selected indicator is `secondaryContainer`, which under
 * «حاشیه‌نویس» is terracotta — the colour the spec reserves for urgency. A
 * permanently terracotta tab pill made "where am I" compete with "this is
 * late". The mockup's active pill is `primaryContainer` / `onPrimaryContainer`
 * (`.nav a.active`), and that is what ships.
 *
 * Still M3 `NavigationBar` rather than the mockup's floating 72dp pill: the
 * pill needs the app shell's Scaffold to inset it, which is a change to every
 * tab at once and belongs in the shell pass, not a screen restyle.
 */
@Composable
fun HamNavBar(
    items: List<HamNavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        items.forEachIndexed { i, item ->
            NavigationBarItem(
                selected = selected == i,
                onClick = { onSelect(i) },
                icon = { Icon(item.icon, contentDescription = item.contentDescription) },
                label = { Text(item.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}
