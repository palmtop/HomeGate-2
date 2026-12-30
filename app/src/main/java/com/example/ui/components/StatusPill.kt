package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.LastRoute
import com.example.data.model.RouteState
import com.example.data.model.TunnelConnectionState
import com.example.ui.theme.LocalStatusPalette

enum class PillTone {
    HOME,
    WIREGUARD,
    EXTERNAL_VPN,
    CONNECTING,
    OFFLINE,
    IDLE
}

@Composable
fun StatusPill(
    label: String,
    tone: PillTone,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    showSpinner: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val palette = LocalStatusPalette.current
    val targetBg = when (tone) {
        PillTone.HOME -> palette.homeBg
        PillTone.WIREGUARD -> palette.wireGuardBg
        PillTone.EXTERNAL_VPN -> palette.externalVpnBg
        PillTone.CONNECTING -> palette.connectingBg
        PillTone.OFFLINE -> palette.offlineBg
        PillTone.IDLE -> palette.idleBg
    }
    val targetFg = when (tone) {
        PillTone.HOME -> palette.homeFg
        PillTone.WIREGUARD -> palette.wireGuardFg
        PillTone.EXTERNAL_VPN -> palette.externalVpnFg
        PillTone.CONNECTING -> palette.connectingFg
        PillTone.OFFLINE -> palette.offlineFg
        PillTone.IDLE -> palette.idleFg
    }
    val bgColor by animateColorAsState(targetBg, animationSpec = spring(), label = "pillBg")
    val fgColor by animateColorAsState(targetFg, animationSpec = spring(), label = "pillFg")

    val clickableModifier = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    } else {
        Modifier
    }

    Box(modifier = modifier.then(clickableModifier), contentAlignment = Alignment.Center) {
        Surface(
            color = bgColor,
            contentColor = fgColor,
            shape = RoundedCornerShape(50)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (showSpinner) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(11.dp),
                        strokeWidth = 1.8.dp,
                        color = fgColor
                    )
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = fgColor
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(fgColor)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun RouteStatePill(
    routeState: RouteState,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    when (routeState) {
        is RouteState.DirectAvailable -> StatusPill(
            label = stringResource(R.string.status_home_lan),
            tone = PillTone.HOME,
            icon = Icons.Rounded.Home,
            modifier = modifier,
            onClick = onClick
        )
        is RouteState.ExternalVpnAvailable -> StatusPill(
            label = stringResource(R.string.status_external_vpn),
            tone = PillTone.EXTERNAL_VPN,
            icon = Icons.Rounded.VpnLock,
            modifier = modifier,
            onClick = onClick
        )
        is RouteState.TunnelReady -> StatusPill(
            label = stringResource(R.string.status_wireguard),
            tone = PillTone.WIREGUARD,
            icon = Icons.Rounded.Shield,
            modifier = modifier,
            onClick = onClick
        )
        is RouteState.Probing -> StatusPill(
            label = stringResource(R.string.status_probing),
            tone = PillTone.CONNECTING,
            showSpinner = true,
            modifier = modifier,
            onClick = onClick
        )
        is RouteState.AwaitingVpnPermission,
        is RouteState.ConnectingTunnel,
        is RouteState.VerifyingViaTunnel -> StatusPill(
            label = stringResource(R.string.status_connecting),
            tone = PillTone.CONNECTING,
            showSpinner = true,
            modifier = modifier,
            onClick = onClick
        )
        is RouteState.Error -> StatusPill(
            label = stringResource(R.string.status_offline),
            tone = PillTone.OFFLINE,
            icon = Icons.Rounded.WifiOff,
            modifier = modifier,
            onClick = onClick
        )
        RouteState.Idle -> StatusPill(
            label = stringResource(R.string.status_idle),
            tone = PillTone.IDLE,
            icon = Icons.Rounded.Lan,
            modifier = modifier,
            onClick = onClick
        )
    }
}

@Composable
fun LastRouteBadge(route: LastRoute, latencyMs: Long?) {
    val suffix = latencyMs?.let { " · ${it}ms" } ?: ""
    when (route) {
        LastRoute.DIRECT -> StatusPill(
            label = "Home LAN$suffix",
            tone = PillTone.HOME,
            icon = Icons.Rounded.Home
        )
        LastRoute.EXTERNAL_VPN -> StatusPill(
            label = "External VPN$suffix",
            tone = PillTone.EXTERNAL_VPN,
            icon = Icons.Rounded.VpnLock
        )
        LastRoute.WIREGUARD -> StatusPill(
            label = "WireGuard$suffix",
            tone = PillTone.WIREGUARD,
            icon = Icons.Rounded.Shield
        )
        LastRoute.UNREACHABLE -> StatusPill(
            label = stringResource(R.string.status_offline),
            tone = PillTone.OFFLINE,
            icon = Icons.Rounded.WifiOff
        )
        LastRoute.NONE -> StatusPill(
            label = "Not checked",
            tone = PillTone.IDLE
        )
    }
}

@Composable
fun TunnelStatePill(state: TunnelConnectionState, externalVpn: Boolean) {
    when {
        state == TunnelConnectionState.CONNECTED -> StatusPill(
            label = "Connected",
            tone = PillTone.WIREGUARD,
            icon = Icons.Rounded.Shield
        )
        state == TunnelConnectionState.CONNECTING -> StatusPill(
            label = "Connecting",
            tone = PillTone.CONNECTING,
            showSpinner = true
        )
        state == TunnelConnectionState.DISCONNECTING -> StatusPill(
            label = "Disconnecting",
            tone = PillTone.CONNECTING,
            icon = Icons.Rounded.Sync
        )
        state == TunnelConnectionState.ERROR -> StatusPill(
            label = "Error",
            tone = PillTone.OFFLINE,
            icon = Icons.Rounded.WifiOff
        )
        externalVpn -> StatusPill(
            label = "External VPN active",
            tone = PillTone.EXTERNAL_VPN,
            icon = Icons.Rounded.VpnLock
        )
        else -> StatusPill(
            label = "Idle",
            tone = PillTone.IDLE
        )
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(java.util.Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(java.util.Locale.US, "%.2f MB", mb)
    val gb = mb / 1024.0
    return String.format(java.util.Locale.US, "%.2f GB", gb)
}

@Composable
fun statusDotColor(route: LastRoute): Color {
    val palette = LocalStatusPalette.current
    return when (route) {
        LastRoute.DIRECT -> palette.homeFg
        LastRoute.WIREGUARD -> palette.wireGuardFg
        LastRoute.EXTERNAL_VPN -> palette.externalVpnFg
        LastRoute.UNREACHABLE -> palette.offlineFg
        LastRoute.NONE -> palette.idleFg
    }
}
