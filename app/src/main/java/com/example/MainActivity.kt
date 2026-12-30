package com.example

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.QrScannerScreen
import com.example.ui.components.TunnelReviewSheet
import com.example.ui.components.WebAppEditorSheet
import com.example.ui.screens.AppsHomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TunnelScreen
import com.example.ui.screens.WebViewerScreen
import com.example.ui.state.HomeGateTab
import com.example.ui.state.MainViewModel
import com.example.ui.theme.HomeGateTheme
import java.nio.charset.StandardCharsets

private const val MAX_CONF_BYTES = 128 * 1024

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory((application as HomeGateApp).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            HomeGateTheme(dynamicColor = settings.dynamicColorEnabled) {
                HomeGateRoot(viewModel = viewModel)
            }
        }
    }
}

private data class NavDestination(
    val tab: HomeGateTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val destinations = listOf(
    NavDestination(
        tab = HomeGateTab.APPS,
        labelRes = R.string.nav_apps,
        selectedIcon = Icons.Rounded.Apps,
        unselectedIcon = Icons.Outlined.Apps,
        testTag = "nav_apps"
    ),
    NavDestination(
        tab = HomeGateTab.TUNNEL,
        labelRes = R.string.nav_tunnel,
        selectedIcon = Icons.Rounded.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        testTag = "nav_tunnel"
    ),
    NavDestination(
        tab = HomeGateTab.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

@Composable
private fun HomeGateRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tunnelMetadata by viewModel.tunnelMetadata.collectAsStateWithLifecycle()
    val tunnelTelemetry by viewModel.tunnelTelemetry.collectAsStateWithLifecycle()
    val routeState by viewModel.routeState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val activeWebApp by viewModel.activeWebApp.collectAsStateWithLifecycle()
    val showAppEditor by viewModel.showAppEditor.collectAsStateWithLifecycle()
    val editingApp by viewModel.editingApp.collectAsStateWithLifecycle()
    val pendingParsedConfig by viewModel.pendingParsedConfig.collectAsStateWithLifecycle()
    val showQrScanner by viewModel.showQrScanner.collectAsStateWithLifecycle()
    val importError by viewModel.importError.collectAsStateWithLifecycle()
    val pendingVpnIntent by viewModel.pendingVpnPermissionIntent.collectAsStateWithLifecycle()

    val confPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        viewModel.setAwaitingSystemDialog(false)
        if (uri != null) {
            val readResult = readConfigFromUri(context, uri)
            readResult.onSuccess { (name, content) ->
                viewModel.handleImportedConfigText(content, name)
            }.onFailure { err ->
                viewModel.reportImportError(err.message ?: "Unable to read the selected configuration file.")
            }
        }
    }

    val launchConfPicker = {
        viewModel.setAwaitingSystemDialog(true)
        confPickerLauncher.launch(arrayOf("text/plain", "application/octet-stream", "*/*"))
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.onVpnPermissionResult(result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(pendingVpnIntent) {
        pendingVpnIntent?.let { intent ->
            viewModel.setAwaitingSystemDialog(true)
            viewModel.onVpnPermissionIntentLaunched()
            vpnPermissionLauncher.launch(intent)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                viewModel.recheckOnForeground()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    when {
        showQrScanner -> {
            QrScannerScreen(
                onQrCodeScanned = { rawValue ->
                    viewModel.handleImportedConfigText(rawValue, fileNameHint = "QR Tunnel")
                },
                onFallbackImportFile = {
                    viewModel.closeQrScanner()
                    launchConfPicker()
                },
                onSetAwaitingSystemDialog = viewModel::setAwaitingSystemDialog,
                onClose = viewModel::closeQrScanner
            )
        }

        activeWebApp != null -> {
            WebViewerScreen(
                app = activeWebApp!!,
                allApps = apps,
                routeState = routeState,
                tunnelTelemetry = tunnelTelemetry,
                userAgentMode = settings.userAgentMode,
                onBackToApps = viewModel::closeWebViewer,
                onRetryRoute = viewModel::retryActiveApp,
                onLoadAnyway = viewModel::loadActiveAppAnyway,
                onSwitchApp = viewModel::launchWebApp,
                onEditApp = viewModel::openEditAppEditor,
                onOpenTunnelTab = { viewModel.selectTab(HomeGateTab.TUNNEL) },
                onDisconnectTunnel = viewModel::disconnectTunnelManually
            )
        }

        else -> {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useNavigationRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                            ) {
                                destinations.forEach { dest ->
                                    val selected = selectedTab == dest.tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(dest.tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(dest.labelRes)) },
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavigationRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                            ) {
                                destinations.forEach { dest ->
                                    val selected = selectedTab == dest.tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(dest.tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(dest.labelRes)) },
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            when (selectedTab) {
                                HomeGateTab.APPS -> AppsHomeScreen(
                                    apps = apps,
                                    tunnelMetadata = tunnelMetadata,
                                    tunnelTelemetry = tunnelTelemetry,
                                    onLaunchApp = viewModel::launchWebApp,
                                    onAddApp = viewModel::openAddAppEditor,
                                    onEditApp = viewModel::openEditAppEditor,
                                    onDeleteApp = viewModel::deleteWebApp,
                                    onToggleDefault = viewModel::toggleDefaultApp,
                                    onOpenTunnelTab = { viewModel.selectTab(HomeGateTab.TUNNEL) },
                                    onImportConf = launchConfPicker,
                                    onScanQr = viewModel::openQrScanner
                                )

                                HomeGateTab.TUNNEL -> TunnelScreen(
                                    tunnelMetadata = tunnelMetadata,
                                    telemetry = tunnelTelemetry,
                                    disconnectOnBackground = settings.disconnectOnBackground,
                                    onImportConf = launchConfPicker,
                                    onScanQr = viewModel::openQrScanner,
                                    onConnect = viewModel::connectTunnelManually,
                                    onDisconnect = viewModel::disconnectTunnelManually,
                                    onRecheck = viewModel::recheckTunnelReachability,
                                    onDeleteTunnel = viewModel::deleteTunnel
                                )

                                HomeGateTab.SETTINGS -> SettingsScreen(
                                    settings = settings,
                                    onDisconnectOnBackgroundChange = viewModel::updateDisconnectOnBackground,
                                    onDefaultTimeoutChange = viewModel::updateDefaultTimeout,
                                    onAutoOpenDefaultAppChange = viewModel::updateAutoOpenDefaultApp,
                                    onDynamicColorChange = viewModel::updateDynamicColor,
                                    onUserAgentModeChange = viewModel::updateUserAgentMode
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAppEditor) {
        WebAppEditorSheet(
            existingApp = editingApp,
            defaultTimeoutMs = settings.defaultProbeTimeoutMs,
            onSave = viewModel::saveWebApp,
            onDismiss = viewModel::dismissAppEditor
        )
    }

    pendingParsedConfig?.let { parsed ->
        TunnelReviewSheet(
            parsedConfig = parsed,
            onConfirmSave = viewModel::confirmSaveTunnel,
            onDismiss = viewModel::cancelConfigReview
        )
    }

    importError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissImportError,
            title = { Text("Could not import WireGuard config") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissImportError) {
                    Text("OK")
                }
            }
        )
    }
}

private fun readConfigFromUri(context: Context, uri: Uri): Result<Pair<String?, String>> = runCatching {
    val displayName = context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null
    )?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }

    val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
        val buffer = stream.readBytes()
        if (buffer.size > MAX_CONF_BYTES) {
            throw IllegalArgumentException("Configuration file is too large.")
        }
        buffer
    } ?: throw IllegalArgumentException("Unable to read selected file.")

    displayName to String(bytes, StandardCharsets.UTF_8)
}
