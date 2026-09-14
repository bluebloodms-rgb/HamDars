package com.hamdars.app.ui.ip

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Thin status strip shown above the bottom NavigationBar: the current public IP
 * plus the flag/country it belongs to. Runs through the active network, so when
 * a proxy (NekoBox / NekoRay) is connected the IP shown is the proxy's exit IP;
 * when it is not, the direct IP. Tapping re-resolves immediately.
 */
@Composable
fun IpStatusBar(modifier: Modifier = Modifier) {
    val vm: IpStatusViewModel = hiltViewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme

    Surface(
        color = colors.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .clickable { vm.refreshNow() },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            val ip = state.ip
            val country = state.country
            when {
                ip != null -> {
                    Text(
                        text = state.flagEmoji ?: "🌐",
                        fontSize = 16.sp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = ip,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )
                    if (!country.isNullOrBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = country,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    if (state.viaProxy) {
                        Spacer(Modifier.width(8.dp))
                        ProxyBadge()
                    }
                }
                state.offline -> {
                    Text(
                        text = "بدون اتصال",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                else -> {
                    Text(
                        text = "در حال بهروزرسانی…",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Tiny "VPN" pill next to the IP when a proxy session is tunnelling traffic. */
@Composable
private fun ProxyBadge() {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        shape = RoundedCornerShape(50),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(text = "VPN", style = MaterialTheme.typography.labelSmall)
        }
    }
}