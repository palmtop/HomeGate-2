package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.TunnelConnectionState
import com.example.data.model.TunnelMetadata
import com.example.data.model.TunnelTelemetry
import com.example.ui.components.ConfigDetailRow
import com.example.ui.components.TunnelStatePill
import com.example.ui.components.formatBytes
import com.example.ui.theme.LocalStatusPalette
import com.example.ui.theme.MonoTextStyle

@Composable
fun TunnelScreen(
    tunnelMetadata: TunnelMetadata?,
    telemetry: TunnelTelemetry,
    disconnectOnBackground: Boolean,
    onImportConf: () -> Unit,
    onScanQr: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onRecheck: () -> Unit,
    onDeleteTunnel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val statusPalette = LocalStatusPalette.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "WireGuard Tunnel",
                    style = MaterialTheme.typography.headlineLarge
                )
                Text(
                    text = "Built-in fallback used only when a saved web app isn't reachable.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Read-only external VPN indicator
        if (telemetry.externalVpnDetected && telemetry.state == TunnelConnectionState.IDLE) {
            item {
                Surface(
                    color = statusPalette.externalVpnBg,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.VpnLock,
                            contentDescription = null,
                            tint = statusPalette.externalVpnFg
                        )
                        Text(
                            text = "Another VPN is active on this device. HomeGate leaves it untouched whenever your web app is reachable through it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = statusPalette.externalVpnFg
                        )
                    }
                }
            }
        }

        // Status & Controls Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = tunnelMetadata?.name ?: "Built-in Client",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        TunnelStatePill(
                            state = telemetry.state,
                            externalVpn = telemetry.externalVpnDetected
                        )
                    }

                    telemetry.errorMessage?.let { err ->
                        Surface(
                            color = statusPalette.offlineBg,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = statusPalette.offlineFg,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (telemetry.state == TunnelConnectionState.CONNECTED) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MetricChip(
                                label = "Received",
                                value = formatBytes(telemetry.rxBytes),
                                modifier = Modifier.weight(1f)
                            )
                            MetricChip(
                                label = "Sent",
                                value = formatBytes(telemetry.txBytes),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (tunnelMetadata != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (telemetry.state == TunnelConnectionState.CONNECTED ||
                                telemetry.state == TunnelConnectionState.CONNECTING
                            ) {
                                Button(
                                    onClick = onDisconnect,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tunnel_disconnect_button")
                                ) {
                                    Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(stringResource(R.string.action_disconnect))
                                }
                            } else {
                                Button(
                                    onClick = onConnect,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tunnel_connect_button")
                                ) {
                                    Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(stringResource(R.string.action_connect))
                                }
                            }
                            OutlinedButton(
                                onClick = onRecheck,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tunnel_recheck_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Re-check")
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.no_tunnel_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (disconnectOnBackground) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Disconnects automatically when HomeGate moves to the background.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Import / Replace Config Card
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (tunnelMetadata == null) "Configure WireGuard" else "Replace configuration",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onImportConf,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tunnel_import_conf_button")
                        ) {
                            Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(stringResource(R.string.action_import_conf))
                        }
                        OutlinedButton(
                            onClick = onScanQr,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tunnel_scan_qr_button")
                        ) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Scan QR")
                        }
                    }
                    Text(
                        text = stringResource(R.string.tip_separate_peer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Masked Configuration Details
        if (tunnelMetadata != null) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("Saved configuration", style = MaterialTheme.typography.titleMedium)
                            }
                            TextButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.testTag("tunnel_delete_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(
                                    stringResource(R.string.action_delete),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        ConfigDetailRow("Interface IP", tunnelMetadata.interfaceAddresses)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ConfigDetailRow("Peer endpoint", tunnelMetadata.peerEndpoint)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ConfigDetailRow("Allowed IPs", tunnelMetadata.allowedIps)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ConfigDetailRow("DNS", tunnelMetadata.dnsServers)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ConfigDetailRow("Peer public key", tunnelMetadata.publicKeyPreview)
                        if (tunnelMetadata.hasPresharedKey) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ConfigDetailRow("Preshared key", "Encrypted on device")
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete WireGuard config?") },
            text = { Text("The encrypted configuration will be permanently removed from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteTunnel()
                    },
                    modifier = Modifier.testTag("confirm_delete_tunnel_button")
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun MetricChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
