package com.hamdars.app.ui.kit.ham

import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamdars.app.ui.theme.HamDomain
import com.hamdars.app.ui.theme.Radius
import com.hamdars.app.ui.theme.Spacing
import com.hamdars.app.ui.theme.domainAccents

/**
 * Chip variants with domain-aware theming.
 * Minimum touch target 48dp height via minHeight.
 */
enum class HamChipVariant { Filter, Input, Choice, Action }

@Composable
fun HamChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: HamChipVariant = HamChipVariant.Filter,
    domain: HamDomain = HamDomain.Study,
    onCloseClick: (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
) {
    val accents = domainAccents()
    val primaryColor = accents.primary(domain)
    val onPrimaryContainerColor = accents.onPrimaryContainer(domain)

    when (variant) {
        HamChipVariant.Filter -> FilterChip(
            selected = selected,
            onClick = onClick,
            enabled = enabled,
            label = { Text(label) },
            shape = RoundedCornerShape(Radius.Chip),
            colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            modifier = modifier.defaultMinSize(minHeight = Spacing.S7),
        )

        HamChipVariant.Input -> FilterChip(
            selected = false,
            onClick = onClick,
            enabled = enabled,
            label = {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.padding(horizontal = Spacing.S2),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Spacing.S2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, color = primaryColor)
                    if (onCloseClick != null) {
                        androidx.compose.material3.IconButton(
                            onClick = onCloseClick,
                            modifier = Modifier.size(Spacing.S4),
                        ) {
                            Text("✕", color = primaryColor, fontSize = 16.sp)
                        }
                    }
                }
            },
            shape = RoundedCornerShape(Radius.Chip),
            colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            modifier = modifier.defaultMinSize(minHeight = Spacing.S7),
        )

        HamChipVariant.Choice -> FilterChip(
            selected = selected,
            onClick = onClick,
            enabled = enabled,
            label = {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.padding(horizontal = Spacing.S2),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Spacing.S2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selected) {
                        Text("✓", color = onPrimaryContainerColor, fontSize = 16.sp)
                    }
                    Text(label, color = if (selected) onPrimaryContainerColor else primaryColor)
                }
            },
            shape = RoundedCornerShape(Radius.Chip),
            colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            modifier = modifier.defaultMinSize(minHeight = Spacing.S7),
        )

        HamChipVariant.Action -> FilterChip(
            selected = false,
            onClick = onClick,
            enabled = enabled,
            label = {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.padding(horizontal = Spacing.S2),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Spacing.S2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (leadingIcon != null) {
                        leadingIcon()
                    }
                    Text(label, color = onPrimaryContainerColor)
                }
            },
            shape = RoundedCornerShape(Radius.Chip),
            colors = FilterChipDefaults.filterChipColors(
                containerColor = primaryColor,
            ),
            modifier = modifier
                .defaultMinSize(minHeight = Spacing.S7)
                .then(
                    if (enabled) Modifier
                    else Modifier
                ),
        )
    }
}