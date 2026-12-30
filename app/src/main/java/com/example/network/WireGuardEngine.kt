package com.example.network

import android.content.Context
import android.content.Intent
import com.example.data.model.TunnelConnectionState
import com.example.data.model.TunnelTelemetry
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.StringReader

interface VpnEngine {
    val telemetry: StateFlow<TunnelTelemetry>
    fun prepareVpnPermissionIntent(): Intent?
    suspend fun connect(tunnelName: String, rawConfig: String): Result<Unit>
    suspend fun disconnect(): Result<Unit>
    suspend fun refreshStats()
    fun updateExternalVpnFlag(externalDetected: Boolean)
    fun isBuiltInActive(): Boolean
}

class WireGuardEngine(context: Context) : VpnEngine {
    private val appContext = context.applicationContext

    private val _telemetry = MutableStateFlow(TunnelTelemetry())
    override val telemetry: StateFlow<TunnelTelemetry> = _telemetry.asStateFlow()

    private val backend: GoBackend? by lazy {
        runCatching { GoBackend(appContext) }.getOrNull()
    }

    private var activeTunnel: HomeGateTunnel? = null

    private inner class HomeGateTunnel(private val tunnelName: String) : Tunnel {
        override fun getName(): String = sanitizeTunnelName(tunnelName)

        override fun onStateChange(newState: Tunnel.State) {
            _telemetry.update { current ->
                when (newState) {
                    Tunnel.State.UP -> current.copy(
                        state = TunnelConnectionState.CONNECTED,
                        connectedSinceMs = current.connectedSinceMs ?: System.currentTimeMillis(),
                        errorMessage = null
                    )
                    Tunnel.State.DOWN -> current.copy(
                        state = TunnelConnectionState.IDLE,
                        connectedSinceMs = null,
                        rxBytes = 0L,
                        txBytes = 0L
                    )
                    Tunnel.State.TOGGLE -> current
                }
            }
        }
    }

    override fun prepareVpnPermissionIntent(): Intent? {
        return runCatching { GoBackend.VpnService.prepare(appContext) }.getOrNull()
    }

    override suspend fun connect(tunnelName: String, rawConfig: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val goBackend = backend
                ?: return@withContext Result.failure(
                    IllegalStateException("WireGuard engine is unavailable on this device.")
                )

            _telemetry.update {
                it.copy(state = TunnelConnectionState.CONNECTING, errorMessage = null)
            }

            runCatching {
                val parsedConfig = BufferedReader(StringReader(rawConfig)).use { reader ->
                    Config.parse(reader)
                }
                val tunnel = activeTunnel?.takeIf { it.name == sanitizeTunnelName(tunnelName) }
                    ?: HomeGateTunnel(tunnelName).also { activeTunnel = it }

                goBackend.setState(tunnel, Tunnel.State.UP, parsedConfig)
                _telemetry.update {
                    it.copy(
                        state = TunnelConnectionState.CONNECTED,
                        connectedSinceMs = System.currentTimeMillis(),
                        errorMessage = null
                    )
                }
            }.onFailure { error ->
                _telemetry.update {
                    it.copy(
                        state = TunnelConnectionState.ERROR,
                        connectedSinceMs = null,
                        errorMessage = error.localizedMessage ?: "Failed to start WireGuard tunnel."
                    )
                }
            }
        }

    override suspend fun disconnect(): Result<Unit> = withContext(Dispatchers.IO) {
        val tunnel = activeTunnel
        val goBackend = backend
        if (tunnel == null || goBackend == null) {
            _telemetry.update {
                it.copy(
                    state = TunnelConnectionState.IDLE,
                    connectedSinceMs = null,
                    rxBytes = 0L,
                    txBytes = 0L,
                    errorMessage = null
                )
            }
            return@withContext Result.success(Unit)
        }
        if (_telemetry.value.state == TunnelConnectionState.IDLE) {
            return@withContext Result.success(Unit)
        }
        _telemetry.update { it.copy(state = TunnelConnectionState.DISCONNECTING) }
        runCatching {
            goBackend.setState(tunnel, Tunnel.State.DOWN, null)
            _telemetry.update {
                it.copy(
                    state = TunnelConnectionState.IDLE,
                    connectedSinceMs = null,
                    rxBytes = 0L,
                    txBytes = 0L,
                    errorMessage = null
                )
            }
        }.onFailure {
            _telemetry.update {
                it.copy(
                    state = TunnelConnectionState.IDLE,
                    connectedSinceMs = null,
                    errorMessage = null
                )
            }
        }
    }

    override suspend fun refreshStats(): Unit = withContext(Dispatchers.IO) {
        val tunnel = activeTunnel ?: return@withContext
        val goBackend = backend ?: return@withContext
        if (_telemetry.value.state != TunnelConnectionState.CONNECTED) return@withContext

        runCatching {
            val stats = goBackend.getStatistics(tunnel)
            _telemetry.update {
                it.copy(
                    rxBytes = stats.totalRx(),
                    txBytes = stats.totalTx()
                )
            }
        }
        Unit
    }

    override fun updateExternalVpnFlag(externalDetected: Boolean) {
        _telemetry.update { it.copy(externalVpnDetected = externalDetected) }
    }

    override fun isBuiltInActive(): Boolean {
        return _telemetry.value.state == TunnelConnectionState.CONNECTED ||
            _telemetry.value.state == TunnelConnectionState.CONNECTING
    }

    private fun sanitizeTunnelName(name: String): String {
        val filtered = name.replace(Regex("[^A-Za-z0-9_=+.-]"), "_")
            .trim('_')
            .take(15)
        return filtered.ifEmpty { "homegate" }
    }
}
