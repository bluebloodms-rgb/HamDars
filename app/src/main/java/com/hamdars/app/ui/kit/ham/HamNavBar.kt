package com.hamdars.app.ui.kit.ham

import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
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
 * Bottom navigation bar (v3): M3 NavigationBar with surface container color.
 * The app shell migrates here in D5 (with the shared-axis tab motion);
 * D3 previews it in the gallery only.
 */
@Composable
fun HamNavBar(
    items: List<HamNavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(modifier = modifier) {
        items.forEachIndexed { i, item ->
            NavigationBarItem(
                selected = selected == i,
                onClick = { onSelect(i) },
                icon = { Icon(item.icon, contentDescription = item.contentDescription) },
                label = { Text(item.label) },
            )
        }
    }
}
