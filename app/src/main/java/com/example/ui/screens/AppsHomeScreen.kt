package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.TunnelMetadata
import com.example.data.model.TunnelTelemetry
import com.example.data.model.WebAppProfile
import com.example.ui.components.LastRouteBadge
import com.example.ui.components.TunnelStatePill
import com.example.ui.components.statusDotColor
import com.example.ui.theme.LocalStatusPalette
import com.example.ui.theme.MonoTextStyle

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppsHomeScreen(
    apps: List<WebAppProfile>,
    tunnelMetadata: TunnelMetadata?,
    tunnelTelemetry: TunnelTelemetry,
    onLaunchApp: (WebAppProfile) -> Unit,
    onAddApp: () -> Unit,
    onEditApp: (WebAppProfile) -> Unit,
    onDeleteApp: (WebAppProfile) -> Unit,
    onToggleDefault: (WebAppProfile) -> Unit,
    onOpenTunnelTab: () -> Unit,
    onImportConf: () -> Unit,
    onScanQr: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDeleteApp by remember { mutableStateOf<WebAppProfile?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useTwoColumns = maxWidth >= 600.dp && apps.size >= 2

            LazyVerticalGrid(
                columns = GridCells.Fixed(if (useTwoColumns) 2 else 1),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 880.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 16.dp,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    HomeHeader(
                        tunnelMetadata = tunnelMetadata,
                        tunnelTelemetry = tunnelTelemetry,
                        onOpenTunnelTab = onOpenTunnelTab
                    )
                }

                if (apps.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyAppsCard(
                            hasTunnelConfig = tunnelMetadata != null,
                            onAddApp = onAddApp,
                            onImportConf = onImportConf,
                            onScanQr = onScanQr
                        )
                    }
                } else {
                    if (tunnelMetadata == null) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            MissingTunnelBanner(
                                onImportConf = onImportConf,
                                onScanQr = onScanQr
                            )
                        }
                    }

                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = if (apps.size == 1) "Saved app" else "Saved apps (${apps.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }

                    items(apps, key = { it.id }) { app ->
                        WebAppCard(
                            app = app,
                            onLaunch = { onLaunchApp(app) },
                            onEdit = { onEditApp(app) },
                            onToggleDefault = { onToggleDefault(app) },
                            onRequestDelete = { pendingDeleteApp = app }
                        )
                    }
                }
            }
        }

        if (apps.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = onAddApp,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Add App") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 20.dp)
                    .testTag("add_app_fab")
            )
        }
    }

    pendingDeleteApp?.let { app ->
        AlertDialog(
            onDismissRequest = { pendingDeleteApp = null },
            title = { Text("Remove ${app.name}?") },
            text = { Text("This deletes the saved web app bookmark from HomeGate.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteApp(app)
                        pendingDeleteApp = null
                    },
                    modifier = Modifier.testTag("confirm_delete_app_button")
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteApp = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun HomeHeader(
    tunnelMetadata: TunnelMetadata?,
    tunnelTelemetry: TunnelTelemetry,
    onOpenTunnelTab: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Direct at home, WireGuard when away",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenTunnelTab)
                    .testTag("header_tunnel_pill")
            ) {
                TunnelStatePill(
                    state = tunnelTelemetry.state,
                    externalVpn = tunnelTelemetry.externalVpnDetected
                )
            }
        }

        if (tunnelMetadata != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                onClick = onOpenTunnelTab,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Fallback tunnel: ${tunnelMetadata.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = tunnelMetadata.peerEndpoint,
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyAppsCard(
    hasTunnelConfig: Boolean,
    onAddApp: () -> Unit,
    onImportConf: () -> Unit,
    onScanQr: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_apps)
    } else {
        null
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AsyncImage(
                model = R.drawable.img_empty_apps,
                contentDescription = stringResource(R.string.cd_app_illustration),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(16.dp))
            )

            Text(
                text = stringResource(R.string.empty_apps_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.empty_apps_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = onAddApp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("empty_add_app_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text(stringResource(R.string.action_add_app))
            }

            if (!hasTunnelConfig) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onImportConf,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("empty_import_conf_button")
                    ) {
                        Icon(
                            Icons.Rounded.FileOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Import .conf", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onScanQr,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("empty_scan_qr_button")
                    ) {
                        Icon(
                            Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Scan QR", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingTunnelBanner(
    onImportConf: () -> Unit,
    onScanQr: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Add a WireGuard config for remote access",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = "Home apps work directly on your LAN right now. Add a .conf file or QR code so HomeGate can connect when you're away.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onImportConf,
                    modifier = Modifier.testTag("banner_import_conf_button")
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Import .conf")
                }
                OutlinedButton(
                    onClick = onScanQr,
                    modifier = Modifier.testTag("banner_scan_qr_button")
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Scan QR")
                }
            }
        }
    }
}

@Composable
private fun WebAppCard(
    app: WebAppProfile,
    onLaunch: () -> Unit,
    onEdit: () -> Unit,
    onToggleDefault: () -> Unit,
    onRequestDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val statusPalette = LocalStatusPalette.current
    val initial = remember(app.name) {
        app.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "W"
    }

    Card(
        onClick = onLaunch,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_card_${app.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .padding(1.5.dp)
                            .clip(CircleShape)
                            .background(statusDotColor(app.lastRoute))
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = app.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (app.isDefault) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Pinned default app",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = app.hostLabel,
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("app_menu_${app.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Open") },
                            leadingIcon = { Icon(Icons.Rounded.OpenInBrowser, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onLaunch()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (app.isDefault) "Unpin default" else "Pin as default") },
                            leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onToggleDefault()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_edit)) },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(R.string.action_delete),
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onRequestDelete()
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LastRouteBadge(route = app.lastRoute, latencyMs = app.lastLatencyMs)
                if (!app.autoConnectVpn) {
                    Text(
                        text = "Direct only",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (app.allowSelfSignedTls) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = "Self-signed HTTPS allowed",
                        tint = statusPalette.connectingFg,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
