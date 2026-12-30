package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.data.model.ParsedWireGuardConfig
import com.example.ui.theme.MonoTextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TunnelReviewSheet(
    parsedConfig: ParsedWireGuardConfig,
    onConfirmSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tunnelName by remember(parsedConfig) { mutableStateOf(parsedConfig.suggestedName) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text("Review WireGuard Tunnel", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Verify details before encrypting on this device",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = tunnelName,
                onValueChange = { tunnelName = it.take(36) },
                label = { Text("Tunnel name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tunnel_name_input")
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ConfigDetailRow("Interface IP", parsedConfig.interfaceAddresses.joinToString(", "))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ConfigDetailRow("Private key", parsedConfig.privateKeyPreview)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ConfigDetailRow("Peer endpoint", parsedConfig.peerEndpoints.joinToString(", "))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ConfigDetailRow("Allowed IPs", parsedConfig.allowedIps.joinToString(", "))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ConfigDetailRow(
                        "DNS servers",
                        parsedConfig.dnsServers.joinToString(", ").ifBlank { "System default" }
                    )
                    if (parsedConfig.hasPresharedKey) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ConfigDetailRow("Preshared key", "Configured (masked)")
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.tip_separate_peer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = { onConfirmSave(tunnelName.trim().ifBlank { parsedConfig.suggestedName }) },
                    modifier = Modifier.testTag("confirm_save_tunnel_button")
                ) {
                    Text("Save Tunnel")
                }
            }
        }
    }
}

@Composable
fun ConfigDetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
