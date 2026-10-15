package com.hamdars.app.ui.kit.ham

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hamdars.app.ui.theme.HamDomain
import com.hamdars.app.ui.theme.Spacing
import com.hamdars.app.ui.theme.domainAccents

/**
 * Button variants. Loading replaces content with a spinner.
 * Icon variant is a 48dp target; callers pass Persian contentDescription
 * to their own Icon composable (D7 rule).
 */
enum class HamButtonVariant {
    Filled, Tonal, Text, Icon,
    Primary, Secondary, Tertiary, Outlined
}

@Composable
fun HamButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: HamButtonVariant? = null,
    domain: HamDomain? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: @Composable (() -> Unit)? = null,
) {
    val accents = domainAccents()
    
    // Determine effective variant: domain takes precedence over explicit variant
    val effectiveVariant = if (domain != null) {
        when (domain) {
            HamDomain.Study -> HamButtonVariant.Primary
            HamDomain.Work -> HamButtonVariant.Primary
            HamDomain.Personal -> HamButtonVariant.Tertiary
        }
    } else {
        variant ?: HamButtonVariant.Filled
    }
    
    val content: @Composable () -> Unit = {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(Spacing.S4),
                strokeWidth = 2.dp,
                color = when (effectiveVariant) {
                    HamButtonVariant.Filled -> MaterialTheme.colorScheme.onPrimary
                    HamButtonVariant.Tonal -> MaterialTheme.colorScheme.onSecondaryContainer
                    HamButtonVariant.Primary -> accents.onPrimaryContainer(HamDomain.Study)
                    HamButtonVariant.Secondary -> MaterialTheme.colorScheme.onSecondary
                    HamButtonVariant.Tertiary -> accents.onPrimaryContainer(HamDomain.Personal)
                    HamButtonVariant.Outlined -> accents.primary(HamDomain.Study)
                    else -> MaterialTheme.colorScheme.primary
                },
            )
        } else {
            if (icon != null && effectiveVariant == HamButtonVariant.Icon) icon()
            else Text(label)
        }
    }
    when (effectiveVariant) {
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
        HamButtonVariant.Primary -> Button(
            onClick = onClick,
            enabled = enabled && !loading,
            modifier = modifier,
            colors = ButtonDefaults.buttonColors(
                containerColor = accents.primary(HamDomain.Study),
                contentColor = accents.onPrimaryContainer(HamDomain.Study),
            ),
            content = { content() },
        )
        HamButtonVariant.Secondary -> Button(
            onClick = onClick,
            enabled = enabled && !loading,
            modifier = modifier,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
            ),
            content = { content() },
        )
        HamButtonVariant.Tertiary -> Button(
            onClick = onClick,
            enabled = enabled && !loading,
            modifier = modifier,
            colors = ButtonDefaults.buttonColors(
                containerColor = accents.primary(HamDomain.Personal),
                contentColor = accents.onPrimaryContainer(HamDomain.Personal),
            ),
            content = { content() },
        )
        HamButtonVariant.Outlined -> OutlinedButton(
            onClick = onClick,
            enabled = enabled && !loading,
            modifier = modifier,
            content = {
                content()
            },
        )
    }
}