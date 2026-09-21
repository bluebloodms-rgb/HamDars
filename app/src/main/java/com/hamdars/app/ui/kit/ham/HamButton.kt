package com.hamdars.app.ui.kit.ham

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamdars.app.ui.theme.Spacing

/**
 * Button variants (v3 "Blossom"). Loading replaces content with a spinner.
 * Icon variant is a 48dp target; callers pass Persian contentDescription
 * to their own Icon composable (D7 rule).
 */
enum class HamButtonVariant { Filled, Tonal, Text, Icon }

@Composable
fun HamButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: HamButtonVariant = HamButtonVariant.Filled,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: @Composable (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(Spacing.S4),
                strokeWidth = 2.dp,
                color = when (variant) {
                    HamButtonVariant.Filled -> MaterialTheme.colorScheme.onPrimary
                    HamButtonVariant.Tonal -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.primary
                },
            )
        } else {
            if (icon != null && variant == HamButtonVariant.Icon) icon()
            else Text(label)
        }
    }
    when (variant) {
        HamButtonVariant.Filled -> Button(
            onClick = onClick, enabled = enabled && !loading, modifier = modifier,
            content = { content() },
        )
        HamButtonVariant.Tonal -> FilledTonalButton(
            onClick = onClick, enabled = enabled && !loading, modifier = modifier,
            content = { content() },
        )
        HamButtonVariant.Text -> TextButton(
            onClick = onClick, enabled = enabled && !loading, modifier = modifier,
            content = { content() },
        )
        HamButtonVariant.Icon -> IconButton(
            onClick = onClick,
            enabled = enabled && !loading,
            modifier = modifier.then(Modifier.size(48.dp)),
            content = {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Spacing.S4),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else if (icon != null) {
                    icon()
                } else {
                    Text(label, color = MaterialTheme.colorScheme.primary)
                }
            },
        )
    }
}
