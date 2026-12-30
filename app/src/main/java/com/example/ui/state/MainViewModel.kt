package com.example.ui.state

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.model.ParsedWireGuardConfig
import com.example.data.model.RouteState
import com.example.data.model.TunnelConnectionState
import com.example.data.model.TunnelMetadata
import com.example.data.model.TunnelTelemetry
import com.example.data.model.UserAgentMode
import com.example.data.model.UserSettings
import com.example.data.model.WebAppProfile
import com.example.network.WireGuardConfigParser
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class HomeGateTab {
    APPS,
    TUNNEL,
    SETTINGS
}

class MainViewModel(private val container: AppContainer) : ViewModel() {

    val apps: StateFlow<List<WebAppProfile>> = container.webAppRepository.apps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<UserSettings> = container.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val tunnelMetadata: StateFlow<TunnelMetadata?> = container.tunnelStore.metadata
    val tunnelTelemetry: StateFlow<TunnelTelemetry> = container.wireGuardEngine.telemetry
    val routeState: StateFlow<RouteState> = container.smartRouteController.routeState
    val pendingVpnPermissionIntent: StateFlow<Intent?> =
        container.smartRouteController.pendingVpnPermissionIntent

    private val _selectedTab = MutableStateFlow(HomeGateTab.APPS)
    val selectedTab: StateFlow<HomeGateTab> = _selectedTab.asStateFlow()

    private val _activeWebApp = MutableStateFlow<WebAppProfile?>(null)
    val activeWebApp: StateFlow<WebAppProfile?> = _activeWebApp.asStateFlow()

    private val _editingApp = MutableStateFlow<WebAppProfile?>(null)
    val editingApp: StateFlow<WebAppProfile?> = _editingApp.asStateFlow()

    private val _showAppEditor = MutableStateFlow(false)
    val showAppEditor: StateFlow<Boolean> = _showAppEditor.asStateFlow()

    private val _pendingParsedConfig = MutableStateFlow<ParsedWireGuardConfig?>(null)
    val pendingParsedConfig: StateFlow<ParsedWireGuardConfig?> = _pendingParsedConfig.asStateFlow()

    private val _showQrScanner = MutableStateFlow(false)
    val showQrScanner: StateFlow<Boolean> = _showQrScanner.asStateFlow()

    private val _importError = MutableStateFlow<String?>(null)
    val importError: StateFlow<String?> = _importError.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    private var activeRouteJob: Job? = null
    private var hasHandledAutoLaunch = false

    init {
        viewModelScope.launch {
            settings.collect { current ->
                container.smartRouteController.updateDefaultTimeout(current.defaultProbeTimeoutMs)
            }
        }
        viewModelScope.launch {
            // Keep stats fresh only while the built-in tunnel is actively connected.
            while (isActive) {
                if (tunnelTelemetry.value.state == TunnelConnectionState.CONNECTED) {
                    container.wireGuardEngine.refreshStats()
                }
                delay(2000L)
            }
        }
        viewModelScope.launch {
            apps.collect { list ->
                if (!hasHandledAutoLaunch && list.isNotEmpty()) {
                    hasHandledAutoLaunch = true
                    if (settings.value.autoOpenDefaultApp) {
                        list.firstOrNull { it.isDefault }?.let { launchWebApp(it) }
                    }
                }
            }
        }
    }

    fun selectTab(tab: HomeGateTab) {
        _selectedTab.value = tab
        if (tab == HomeGateTab.TUNNEL) {
            container.smartRouteController.refreshExternalVpnStatus()
        }
    }

    fun launchWebApp(app: WebAppProfile) {
        _activeWebApp.value = app
        activeRouteJob?.cancel()
        activeRouteJob = viewModelScope.launch {
            container.smartRouteController.resolveRoute(app)
        }
    }

    fun retryActiveApp() {
        val current = _activeWebApp.value ?: return
        launchWebApp(current)
    }

    fun recheckOnForeground() {
        container.smartRouteController.refreshExternalVpnStatus()
        val current = _activeWebApp.value ?: return
        val state = routeState.value
        if (state !is RouteState.AwaitingVpnPermission && state !is RouteState.ConnectingTunnel) {
            launchWebApp(current)
        }
    }

    fun loadActiveAppAnyway() {
        val current = _activeWebApp.value ?: return
        container.smartRouteController.markLoadAnyway(current)
    }

    fun closeWebViewer() {
        activeRouteJob?.cancel()
        _activeWebApp.value = null
        container.smartRouteController.resetState()
    }

    fun openAddAppEditor() {
        _editingApp.value = null
        _showAppEditor.value = true
    }

    fun openEditAppEditor(app: WebAppProfile) {
        _editingApp.value = app
        _showAppEditor.value = true
    }

    fun dismissAppEditor() {
        _showAppEditor.value = false
        _editingApp.value = null
    }

    fun saveWebApp(profile: WebAppProfile) {
        viewModelScope.launch {
            container.webAppRepository.save(profile)
            // Keep open viewer in sync if the active app was edited.
            if (_activeWebApp.value?.id == profile.id && profile.id != 0L) {
                _activeWebApp.value = profile
            }
            dismissAppEditor()
            _snackbarEvents.tryEmit(
                if (profile.id == 0L) "Saved ${profile.name}" else "Updated ${profile.name}"
            )
        }
    }

    fun deleteWebApp(app: WebAppProfile) {
        viewModelScope.launch {
            container.webAppRepository.delete(app.id)
            if (_activeWebApp.value?.id == app.id) {
                closeWebViewer()
            }
            _snackbarEvents.tryEmit("Removed ${app.name}")
        }
    }

    fun toggleDefaultApp(app: WebAppProfile) {
        viewModelScope.launch {
            container.webAppRepository.toggleDefault(app)
            _snackbarEvents.tryEmit(
                if (app.isDefault) "Unpinned ${app.name}" else "Pinned ${app.name} as default"
            )
        }
    }

    fun openQrScanner() {
        _importError.value = null
        _showQrScanner.value = true
    }

    fun closeQrScanner() {
        _showQrScanner.value = false
    }

    fun handleImportedConfigText(rawText: String, fileNameHint: String? = null) {
        _showQrScanner.value = false
        val result = WireGuardConfigParser.parse(rawText, fileNameHint)
        result.onSuccess { parsed ->
            _importError.value = null
            _pendingParsedConfig.value = parsed
        }.onFailure { err ->
            _importError.value = err.message ?: "Invalid WireGuard configuration."
        }
    }

    fun reportImportError(message: String) {
        _showQrScanner.value = false
        _importError.value = message
    }

    fun dismissImportError() {
        _importError.value = null
    }

    fun cancelConfigReview() {
        _pendingParsedConfig.value = null
    }

    fun confirmSaveTunnel(customName: String) {
        val parsed = _pendingParsedConfig.value ?: return
        viewModelScope.launch {
            val result = container.tunnelStore.saveTunnel(customName, parsed)
            result.onSuccess { saved ->
                _pendingParsedConfig.value = null
                _snackbarEvents.tryEmit("Saved tunnel '${saved.name}'")
            }.onFailure { err ->
                _importError.value = err.message ?: "Failed to encrypt and save WireGuard config."
                _pendingParsedConfig.value = null
            }
        }
    }

    fun deleteTunnel() {
        viewModelScope.launch {
            container.smartRouteController.disconnectBuiltInTunnel()
            container.tunnelStore.clearTunnel()
            _snackbarEvents.tryEmit("Deleted WireGuard configuration")
        }
    }

    fun connectTunnelManually() {
        viewModelScope.launch {
            val result = container.smartRouteController.connectManual()
            result.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Failed to start WireGuard tunnel")
            }
        }
    }

    fun disconnectTunnelManually() {
        viewModelScope.launch {
            container.smartRouteController.disconnectBuiltInTunnel()
            _snackbarEvents.tryEmit("WireGuard disconnected")
        }
    }

    fun recheckTunnelReachability() {
        container.smartRouteController.refreshExternalVpnStatus()
        val active = _activeWebApp.value ?: apps.value.firstOrNull()
        if (active == null) {
            _snackbarEvents.tryEmit("Add a web app to run a reachability probe")
            return
        }
        viewModelScope.launch {
            val result = container.reachabilityProbe.probe(
                targetUrl = active.effectiveProbeUrl,
                timeoutMs = active.probeTimeoutMs,
                allowSelfSignedTls = active.allowSelfSignedTls
            )
            if (result.reachable) {
                val ms = result.latencyMs?.let { " in ${it}ms" } ?: ""
                _snackbarEvents.tryEmit("${active.name} is reachable$ms")
            } else {
                _snackbarEvents.tryEmit("${active.name} is currently unreachable")
            }
        }
    }

    fun onVpnPermissionIntentLaunched() {
        container.smartRouteController.consumePendingVpnIntent()
    }

    fun onVpnPermissionResult(granted: Boolean) {
        container.isAwaitingSystemDialog.set(false)
        viewModelScope.launch {
            container.smartRouteController.onVpnPermissionResult(granted)
        }
    }

    fun setAwaitingSystemDialog(awaiting: Boolean) {
        container.isAwaitingSystemDialog.set(awaiting)
    }

    fun updateDefaultTimeout(timeoutMs: Int) {
        viewModelScope.launch { container.settingsRepository.setDefaultProbeTimeoutMs(timeoutMs) }
    }

    fun updateDisconnectOnBackground(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setDisconnectOnBackground(enabled) }
    }

    fun updateAutoOpenDefaultApp(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setAutoOpenDefaultApp(enabled) }
    }

    fun updateDynamicColor(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setDynamicColorEnabled(enabled) }
    }

    fun updateUserAgentMode(mode: UserAgentMode) {
        viewModelScope.launch { container.settingsRepository.setUserAgentMode(mode) }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
