package com.example.data.model

import java.net.URI

enum class LastRoute {
    NONE,
    DIRECT,
    EXTERNAL_VPN,
    WIREGUARD,
    UNREACHABLE
}

enum class UserAgentMode {
    MOBILE,
    DESKTOP
}

enum class TunnelConnectionState {
    IDLE,
    CONNECTING,
    CONNECTED,
    DISCONNECTING,
    ERROR
}

data class WebAppProfile(
    val id: Long = 0L,
    val name: String,
    val url: String,
    val probeUrl: String? = null,
    val probeTimeoutMs: Int = 2000,
    val autoConnectVpn: Boolean = true,
    val allowSelfSignedTls: Boolean = false,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val lastUsedAt: Long = 0L,
    val lastRoute: LastRoute = LastRoute.NONE,
    val lastLatencyMs: Long? = null
) {
    val effectiveProbeUrl: String
        get() = probeUrl?.takeIf { it.isNotBlank() } ?: url

    val hostLabel: String
        get() = runCatching {
            val uri = URI(url)
            val portSuffix = if (uri.port != -1) ":${uri.port}" else ""
            "${uri.host ?: url}$portSuffix"
        }.getOrDefault(url)
}

data class ParsedWireGuardConfig(
    val suggestedName: String,
    val rawConfig: String,
    val interfaceAddresses: List<String>,
    val dnsServers: List<String>,
    val mtu: Int?,
    val peerEndpoints: List<String>,
    val allowedIps: List<String>,
    val hasPresharedKey: Boolean,
    val publicKeyPreview: String,
    val privateKeyPreview: String,
    val persistentKeepalive: Int?
)

data class TunnelMetadata(
    val id: String,
    val name: String,
    val interfaceAddresses: String,
    val dnsServers: String,
    val peerEndpoint: String,
    val allowedIps: String,
    val hasPresharedKey: Boolean,
    val publicKeyPreview: String,
    val createdAt: Long
)

data class TunnelTelemetry(
    val state: TunnelConnectionState = TunnelConnectionState.IDLE,
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val connectedSinceMs: Long? = null,
    val errorMessage: String? = null,
    val externalVpnDetected: Boolean = false
)

data class UserSettings(
    val defaultProbeTimeoutMs: Int = 2000,
    val disconnectOnBackground: Boolean = true,
    val autoOpenDefaultApp: Boolean = false,
    val dynamicColorEnabled: Boolean = true,
    val userAgentMode: UserAgentMode = UserAgentMode.MOBILE
)

data class ProbeResult(
    val reachable: Boolean,
    val latencyMs: Long? = null,
    val httpCode: Int? = null,
    val method: String = "HTTP",
    val errorMessage: String? = null
)

sealed interface RouteState {
    data object Idle : RouteState
    data class Probing(val appName: String) : RouteState
    data class DirectAvailable(val appName: String, val latencyMs: Long?) : RouteState
    data class ExternalVpnAvailable(val appName: String, val latencyMs: Long?) : RouteState
    data class AwaitingVpnPermission(val appName: String) : RouteState
    data class ConnectingTunnel(val appName: String, val tunnelName: String) : RouteState
    data class VerifyingViaTunnel(val appName: String, val tunnelName: String) : RouteState
    data class TunnelReady(val appName: String, val tunnelName: String, val latencyMs: Long?) : RouteState
    data class Error(
        val appName: String,
        val reason: String,
        val canRetry: Boolean = true,
        val canLoadAnyway: Boolean = true,
        val missingConfig: Boolean = false
    ) : RouteState
}

object UrlValidator {
    private val allowedSchemes = setOf("http", "https")

    fun normalizeAndValidate(raw: String): Result<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a web app URL."))
        }
        val lower = trimmed.lowercase()
        val withScheme = when {
            lower.startsWith("http://") || lower.startsWith("https://") -> trimmed
            lower.contains("://") -> {
                val scheme = lower.substringBefore("://")
                return Result.failure(
                    IllegalArgumentException("Unsupported scheme '$scheme:'. Use http:// or https://.")
                )
            }
            else -> "http://$trimmed"
        }
        return runCatching {
            val uri = URI(withScheme)
            val scheme = uri.scheme?.lowercase()
            if (scheme !in allowedSchemes) {
                throw IllegalArgumentException("Only http:// and https:// URLs are allowed.")
            }
            val host = uri.host
            if (host.isNullOrBlank()) {
                throw IllegalArgumentException("URL must include a valid host or IP address.")
            }
            if (uri.port != -1 && (uri.port !in 1..65535)) {
                throw IllegalArgumentException("Port must be between 1 and 65535.")
            }
            withScheme
        }
    }

    fun isSafeWebNavigationUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return runCatching {
            val scheme = URI(url.trim()).scheme?.lowercase()
            scheme in allowedSchemes
        }.getOrDefault(false)
    }
}
