package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.http.SslError
import android.view.View
import android.view.ViewGroup
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import com.example.R
import com.example.data.model.RouteState
import com.example.data.model.TunnelConnectionState
import com.example.data.model.TunnelTelemetry
import com.example.data.model.UrlValidator
import com.example.data.model.UserAgentMode
import com.example.data.model.WebAppProfile
import com.example.ui.components.RouteStatePill
import com.example.ui.theme.LocalStatusPalette
import com.example.ui.theme.MonoTextStyle
import java.net.URI

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewerScreen(
    app: WebAppProfile,
    allApps: List<WebAppProfile>,
    routeState: RouteState,
    tunnelTelemetry: TunnelTelemetry,
    userAgentMode: UserAgentMode,
    onBackToApps: () -> Unit,
    onRetryRoute: () -> Unit,
    onLoadAnyway: () -> Unit,
    onSwitchApp: (WebAppProfile) -> Unit,
    onEditApp: (WebAppProfile) -> Unit,
    onOpenTunnelTab: () -> Unit,
    onDisconnectTunnel: () -> Unit
) {
    val context = LocalContext.current
    val statusPalette = LocalStatusPalette.current

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isWebViewLaidOut by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var isPageLoading by remember { mutableStateOf(false) }
    var pageLoadError by remember { mutableStateOf<String?>(null) }
    var loadedUrlForAppId by remember { mutableStateOf<Long?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showSwitcherSheet by remember { mutableStateOf(false) }
    var showStatusSheet by remember { mutableStateOf(false) }

    val shouldShowWebView = routeState is RouteState.DirectAvailable ||
        routeState is RouteState.ExternalVpnAvailable ||
        routeState is RouteState.TunnelReady

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onBackToApps()
        }
    }

    LaunchedEffect(shouldShowWebView, isWebViewLaidOut, app.id, app.url) {
        if (shouldShowWebView && isWebViewLaidOut) {
            val wv = webViewRef
            if (wv != null && loadedUrlForAppId != app.id) {
                pageLoadError = null
                wv.loadUrl(app.url)
                loadedUrlForAppId = app.id
            }
        }
    }

    LaunchedEffect(app.id) {
        if (loadedUrlForAppId != app.id) {
            loadedUrlForAppId = null
            pageLoadError = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact top bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBackToApps,
                            modifier = Modifier.testTag("viewer_back_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 2.dp)
                        ) {
                            Text(
                                text = app.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = app.hostLabel,
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        RouteStatePill(
                            routeState = routeState,
                            onClick = { showStatusSheet = true },
                            modifier = Modifier.testTag("viewer_status_pill")
                        )

                        IconButton(
                            onClick = {
                                if (shouldShowWebView) {
                                    pageLoadError = null
                                    webViewRef?.reload()
                                } else {
                                    onRetryRoute()
                                }
                            },
                            modifier = Modifier.testTag("viewer_reload_button")
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.cd_reload)
                            )
                        }

                        if (allApps.size > 1) {
                            IconButton(
                                onClick = { showSwitcherSheet = true },
                                modifier = Modifier.testTag("viewer_switch_app_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Apps,
                                    contentDescription = stringResource(R.string.cd_switch_app)
                                )
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("viewer_overflow_button")
                            ) {
                                Icon(
                                    Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.cd_more_options)
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Back in page") },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                                    },
                                    enabled = canGoBack,
                                    onClick = {
                                        showOverflowMenu = false
                                        webViewRef?.goBack()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Forward in page") },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                                    },
                                    enabled = canGoForward,
                                    onClick = {
                                        showOverflowMenu = false
                                        webViewRef?.goForward()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.cd_open_browser)) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.OpenInBrowser, contentDescription = null)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        val target = webViewRef?.url?.takeIf {
                                            UrlValidator.isSafeWebNavigationUrl(it)
                                        } ?: app.url
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, target.toUri())
                                            )
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Edit app settings") },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onEditApp(app)
                                    }
                                )
                            }
                        }
                    }

                    val showDeterminateProgress = shouldShowWebView && isPageLoading && pageProgress in 1..99
                    val showIndeterminate = routeState is RouteState.Probing ||
                        routeState is RouteState.ConnectingTunnel ||
                        routeState is RouteState.VerifyingViaTunnel ||
                        routeState is RouteState.AwaitingVpnPermission

                    when {
                        showIndeterminate -> LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                        )
                        showDeterminateProgress -> LinearProgressIndicator(
                            progress = { pageProgress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                        )
                        else -> HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            thickness = 0.75.dp
                        )
                    }
                }
            }

            // Main content area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
            ) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
                            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
                            setInitialScale(0)
                            // Compose already applies WindowInsets.safeDrawing around the viewer.
                            // Consume insets here so Chromium does not double-pad CSS safe areas.
                            ViewCompat.setOnApplyWindowInsetsListener(this) { _, _ ->
                                WindowInsetsCompat.CONSUMED
                            }
                            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                                if (v.width > 0 && v.height > 0 && !isWebViewLaidOut) {
                                    isWebViewLaidOut = true
                                }
                            }
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.setSupportZoom(true)
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            settings.textZoom = 100
                            settings.layoutAlgorithm = WebSettings.LayoutAlgorithm.NORMAL
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            if (userAgentMode == UserAgentMode.DESKTOP) {
                                settings.userAgentString = DESKTOP_USER_AGENT
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    pageProgress = newProgress
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val url = request?.url?.toString()
                                    return !UrlValidator.isSafeWebNavigationUrl(url)
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    isPageLoading = true
                                    pageLoadError = null
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isPageLoading = false
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        pageLoadError = error?.description?.toString()
                                            ?: "Page failed to load."
                                    }
                                }

                                override fun onReceivedSslError(
                                    view: WebView?,
                                    handler: SslErrorHandler?,
                                    error: SslError?
                                ) {
                                    val errorHost = runCatching { URI(error?.url.orEmpty()).host }.getOrNull()
                                    val appHost = runCatching { URI(app.url).host }.getOrNull()
                                    val allowedForThisHost = app.allowSelfSignedTls &&
                                        errorHost != null &&
                                        errorHost.equals(appHost, ignoreCase = true)
                                    if (allowedForThisHost) {
                                        handler?.proceed()
                                    } else {
                                        handler?.cancel()
                                        pageLoadError = "Untrusted TLS certificate. If this is your local server, enable 'Allow self-signed HTTPS' in app settings."
                                    }
                                }
                            }
                            webViewRef = this
                        }
                    },
                    update = { wv ->
                        wv.settings.userAgentString = if (userAgentMode == UserAgentMode.DESKTOP) {
                            DESKTOP_USER_AGENT
                        } else {
                            null
                        }
                    }
                )

                // Connection check / VPN connecting overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = !shouldShowWebView,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        RouteTransitionOverlay(
                            routeState = routeState,
                            app = app,
                            onRetry = onRetryRoute,
                            onLoadAnyway = onLoadAnyway,
                            onOpenTunnelTab = {
                                onBackToApps()
                                onOpenTunnelTab()
                            },
                            onEditApp = { onEditApp(app) }
                        )
                    }
                }

                // Page load error inline banner when route succeeded but WebView failed
                if (shouldShowWebView && pageLoadError != null) {
                    Surface(
                        color = statusPalette.offlineBg,
                        shape = RoundedCornerShape(14.dp),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = statusPalette.offlineFg
                            )
                            Text(
                                text = pageLoadError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = statusPalette.offlineFg,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                pageLoadError = null
                                webViewRef?.reload()
                            }) {
                                Text("Retry", color = statusPalette.offlineFg)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSwitcherSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSwitcherSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "Switch web app",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(allApps, key = { it.id }) { candidate ->
                        val isCurrent = candidate.id == app.id
                        Surface(
                            color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showSwitcherSheet = false
                                    if (!isCurrent) onSwitchApp(candidate)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(candidate.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        candidate.hostLabel,
                                        style = MonoTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isCurrent) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = "Active app",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStatusSheet) {
        ModalBottomSheet(
            onDismissRequest = { showStatusSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Connection Details", style = MaterialTheme.typography.titleLarge)
                val description = when (routeState) {
                    is RouteState.DirectAvailable -> {
                        val ms = routeState.latencyMs?.let { " (${it}ms)" } ?: ""
                        "Connected directly on your home network$ms. Built-in WireGuard is not needed."
                    }
                    is RouteState.ExternalVpnAvailable -> {
                        val ms = routeState.latencyMs?.let { " (${it}ms)" } ?: ""
                        "Reached via an active VPN on this device$ms. HomeGate's built-in client stays off."
                    }
                    is RouteState.TunnelReady -> {
                        val ms = routeState.latencyMs?.let { " (${it}ms)" } ?: ""
                        "Connected through built-in WireGuard tunnel '${routeState.tunnelName}'$ms. Disconnects automatically when you leave HomeGate."
                    }
                    is RouteState.Error -> routeState.reason
                    else -> "Checking reachability to ${app.hostLabel}…"
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = app.url,
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            showStatusSheet = false
                            onRetryRoute()
                        }
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(stringResource(R.string.action_recheck))
                    }
                    if (tunnelTelemetry.state == TunnelConnectionState.CONNECTED) {
                        OutlinedButton(
                            onClick = {
                                showStatusSheet = false
                                onDisconnectTunnel()
                            }
                        ) {
                            Text(stringResource(R.string.action_disconnect))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteTransitionOverlay(
    routeState: RouteState,
    app: WebAppProfile,
    onRetry: () -> Unit,
    onLoadAnyway: () -> Unit,
    onOpenTunnelTab: () -> Unit,
    onEditApp: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
    ) {
        when (routeState) {
            is RouteState.Error -> {
                Icon(
                    imageVector = Icons.Rounded.WifiOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "${app.name} is unreachable",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = routeState.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (routeState.missingConfig) {
                        Button(
                            onClick = onOpenTunnelTab,
                            modifier = Modifier.testTag("overlay_setup_tunnel_button")
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Set Up WireGuard")
                        }
                    } else if (routeState.canRetry) {
                        Button(
                            onClick = onRetry,
                            modifier = Modifier.testTag("overlay_retry_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                    OutlinedButton(onClick = onEditApp) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Edit App")
                    }
                }
                if (routeState.canLoadAnyway) {
                    TextButton(
                        onClick = onLoadAnyway,
                        modifier = Modifier.testTag("overlay_load_anyway_button")
                    ) {
                        Text(stringResource(R.string.action_load_anyway))
                    }
                }
            }
            else -> {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(42.dp)
                )
                val headline = when (routeState) {
                    is RouteState.Probing -> "Checking ${app.name}…"
                    is RouteState.AwaitingVpnPermission -> "Waiting for VPN permission…"
                    is RouteState.ConnectingTunnel -> "Connecting WireGuard…"
                    is RouteState.VerifyingViaTunnel -> "Verifying reachability…"
                    else -> "Preparing ${app.name}…"
                }
                val subtitle = when (routeState) {
                    is RouteState.Probing -> "Testing direct reachability to ${app.hostLabel}"
                    is RouteState.AwaitingVpnPermission -> "Approve Android's VPN prompt to continue"
                    is RouteState.ConnectingTunnel -> "Starting built-in tunnel '${routeState.tunnelName}'"
                    is RouteState.VerifyingViaTunnel -> "Confirming ${app.hostLabel} responds through WireGuard"
                    else -> "HomeGate checks your local network first"
                }
                Text(
                    text = headline,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
