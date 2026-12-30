package com.example.domain

import android.content.Intent
import com.example.data.local.WebAppRepository
import com.example.data.model.LastRoute
import com.example.data.model.RouteState
import com.example.data.model.TunnelConnectionState
import com.example.data.model.WebAppProfile
import com.example.data.security.EncryptedTunnelStore
import com.example.network.NetworkProbe
import com.example.network.VpnEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Orchestrates HomeGate's routing policy:
 * 1. Probe target URL first.
 * 2. If reachable (directly on Home LAN OR via an already-active external VPN), load immediately.
 * 3. Otherwise, start the built-in WireGuard client (after Android VPN permission if needed),
 *    verify reachability, and load.
 * 4. On app background, disconnect the built-in client immediately (when enabled).
 */
class SmartRouteController(
    private val probe: NetworkProbe,
    private val vpnEngine: VpnEngine,
    private val tunnelStore: EncryptedTunnelStore,
    private val webAppRepository: WebAppRepository
) {
    private val _routeState = MutableStateFlow<RouteState>(RouteState.Idle)
    val routeState: StateFlow<RouteState> = _routeState.asStateFlow()

    private val _pendingVpnPermissionIntent = MutableStateFlow<Intent?>(null)
    val pendingVpnPermissionIntent: StateFlow<Intent?> = _pendingVpnPermissionIntent.asStateFlow()

    private var pendingAppAfterPermission: WebAppProfile? = null
    private var defaultTimeoutMs: Int = 2000

    fun updateDefaultTimeout(timeoutMs: Int) {
        defaultTimeoutMs = timeoutMs.coerceIn(500, 10000)
    }

    suspend fun resolveRoute(app: WebAppProfile) {
        refreshExternalVpnStatus()
        _routeState.value = RouteState.Probing(app.name)

        val timeout = if (app.probeTimeoutMs > 0) app.probeTimeoutMs else defaultTimeoutMs
        val initialProbe = probe.probe(
            targetUrl = app.effectiveProbeUrl,
            timeoutMs = timeout,
            allowSelfSignedTls = app.allowSelfSignedTls
        )

        val builtInActive = vpnEngine.isBuiltInActive()
        val anyVpnActive = probe.hasAnyVpnTransport()
        val externalVpnActive = anyVpnActive && !builtInActive
        vpnEngine.updateExternalVpnFlag(externalVpnActive)

        if (initialProbe.reachable) {
            when {
                builtInActive -> {
                    val tunnelName = tunnelStore.metadata.value?.name ?: "WireGuard"
                    _routeState.value = RouteState.TunnelReady(app.name, tunnelName, initialProbe.latencyMs)
                    webAppRepository.recordRoute(app.id, LastRoute.WIREGUARD, initialProbe.latencyMs)
                }
                externalVpnActive -> {
                    _routeState.value = RouteState.ExternalVpnAvailable(app.name, initialProbe.latencyMs)
                    webAppRepository.recordRoute(app.id, LastRoute.EXTERNAL_VPN, initialProbe.latencyMs)
                }
                else -> {
                    _routeState.value = RouteState.DirectAvailable(app.name, initialProbe.latencyMs)
                    webAppRepository.recordRoute(app.id, LastRoute.DIRECT, initialProbe.latencyMs)
                }
            }
            return
        }

        // Not reachable directly or via an active VPN.
        if (!app.autoConnectVpn) {
            _routeState.value = RouteState.Error(
                appName = app.name,
                reason = "Could not reach ${app.hostLabel}. Auto-connect WireGuard is turned off for this app.",
                canRetry = true,
                canLoadAnyway = true
            )
            webAppRepository.recordRoute(app.id, LastRoute.UNREACHABLE, null)
            return
        }

        val metadata = tunnelStore.metadata.value
        val rawConfig = tunnelStore.readRawConfig()
        if (metadata == null || rawConfig.isNullOrBlank()) {
            _routeState.value = RouteState.Error(
                appName = app.name,
                reason = "${app.hostLabel} is unreachable on your current network. Add a WireGuard config to connect remotely.",
                canRetry = true,
                canLoadAnyway = true,
                missingConfig = true
            )
            webAppRepository.recordRoute(app.id, LastRoute.UNREACHABLE, null)
            return
        }

        val permissionIntent = vpnEngine.prepareVpnPermissionIntent()
        if (permissionIntent != null) {
            pendingAppAfterPermission = app
            _routeState.value = RouteState.AwaitingVpnPermission(app.name)
            _pendingVpnPermissionIntent.value = permissionIntent
            return
        }

        connectAndVerify(app, metadata.name, rawConfig)
    }

    fun consumePendingVpnIntent() {
        _pendingVpnPermissionIntent.value = null
    }

    suspend fun onVpnPermissionResult(granted: Boolean) {
        val app = pendingAppAfterPermission
        pendingAppAfterPermission = null
        _pendingVpnPermissionIntent.value = null

        if (app == null) return
        if (!granted) {
            _routeState.value = RouteState.Error(
                appName = app.name,
                reason = "VPN permission was declined. Grant permission to connect WireGuard when away from home.",
                canRetry = true,
                canLoadAnyway = true
            )
            return
        }

        val metadata = tunnelStore.metadata.value
        val rawConfig = tunnelStore.readRawConfig()
        if (metadata == null || rawConfig.isNullOrBlank()) {
            _routeState.value = RouteState.Error(
                appName = app.name,
                reason = "No WireGuard configuration is available.",
                missingConfig = true
            )
            return
        }

        connectAndVerify(app, metadata.name, rawConfig)
    }

    private suspend fun connectAndVerify(
        app: WebAppProfile,
        tunnelName: String,
        rawConfig: String
    ) {
        _routeState.value = RouteState.ConnectingTunnel(app.name, tunnelName)
        val connectResult = vpnEngine.connect(tunnelName, rawConfig)
        if (connectResult.isFailure) {
            val message = connectResult.exceptionOrNull()?.localizedMessage
                ?: "Could not start WireGuard tunnel."
            _routeState.value = RouteState.Error(
                appName = app.name,
                reason = message,
                canRetry = true,
                canLoadAnyway = true
            )
            webAppRepository.recordRoute(app.id, LastRoute.UNREACHABLE, null)
            return
        }

        _routeState.value = RouteState.VerifyingViaTunnel(app.name, tunnelName)

        val retryDelays = listOf(400L, 900L, 1400L)
        val probeTimeout = app.probeTimeoutMs.coerceAtLeast(defaultTimeoutMs)
        for (waitMs in retryDelays) {
            delay(waitMs)
            val result = probe.probe(
                targetUrl = app.effectiveProbeUrl,
                timeoutMs = probeTimeout,
                allowSelfSignedTls = app.allowSelfSignedTls
            )
            if (result.reachable) {
                vpnEngine.refreshStats()
                _routeState.value = RouteState.TunnelReady(app.name, tunnelName, result.latencyMs)
                webAppRepository.recordRoute(app.id, LastRoute.WIREGUARD, result.latencyMs)
                return
            }
        }

        _routeState.value = RouteState.Error(
            appName = app.name,
            reason = "WireGuard connected, but ${app.hostLabel} did not respond. Check AllowedIPs, peer endpoint, or firewall rules.",
            canRetry = true,
            canLoadAnyway = true
        )
        webAppRepository.recordRoute(app.id, LastRoute.UNREACHABLE, null)
    }

    suspend fun connectManual(): Result<Unit> {
        val metadata = tunnelStore.metadata.value
            ?: return Result.failure(IllegalStateException("No WireGuard config saved yet."))
        val rawConfig = tunnelStore.readRawConfig()
            ?: return Result.failure(IllegalStateException("Unable to read encrypted WireGuard config."))

        val permissionIntent = vpnEngine.prepareVpnPermissionIntent()
        if (permissionIntent != null) {
            _pendingVpnPermissionIntent.value = permissionIntent
            return Result.success(Unit)
        }
        return vpnEngine.connect(metadata.name, rawConfig)
    }

    suspend fun disconnectBuiltInTunnel() {
        if (vpnEngine.telemetry.value.state != TunnelConnectionState.IDLE) {
            vpnEngine.disconnect()
        }
        refreshExternalVpnStatus()
    }

    fun refreshExternalVpnStatus() {
        val externalActive = probe.hasAnyVpnTransport() && !vpnEngine.isBuiltInActive()
        vpnEngine.updateExternalVpnFlag(externalActive)
    }

    fun markLoadAnyway(app: WebAppProfile) {
        if (vpnEngine.isBuiltInActive()) {
            val tunnelName = tunnelStore.metadata.value?.name ?: "WireGuard"
            _routeState.value = RouteState.TunnelReady(app.name, tunnelName, null)
        } else if (probe.hasAnyVpnTransport()) {
            _routeState.value = RouteState.ExternalVpnAvailable(app.name, null)
        } else {
            _routeState.value = RouteState.DirectAvailable(app.name, null)
        }
    }

    fun resetState() {
        _routeState.value = RouteState.Idle
    }
}
