package com.example

import android.content.Context
import com.example.data.local.HomeGateDatabase
import com.example.data.local.SettingsRepository
import com.example.data.local.WebAppRepository
import com.example.data.security.EncryptedTunnelStore
import com.example.domain.SmartRouteController
import com.example.network.ReachabilityProbe
import com.example.network.WireGuardEngine
import java.util.concurrent.atomic.AtomicBoolean

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: HomeGateDatabase by lazy { HomeGateDatabase.getInstance(appContext) }
    val webAppRepository: WebAppRepository by lazy { WebAppRepository(database.webAppDao()) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(appContext) }
    val tunnelStore: EncryptedTunnelStore by lazy { EncryptedTunnelStore(appContext) }
    val reachabilityProbe: ReachabilityProbe by lazy { ReachabilityProbe(appContext) }
    val wireGuardEngine: WireGuardEngine by lazy { WireGuardEngine(appContext) }

    val smartRouteController: SmartRouteController by lazy {
        SmartRouteController(
            probe = reachabilityProbe,
            vpnEngine = wireGuardEngine,
            tunnelStore = tunnelStore,
            webAppRepository = webAppRepository
        )
    }

    /**
     * Prevents background auto-disconnect while transient Android system UI
     * (VPN permission dialog, .conf document picker, camera permission prompt) is open.
     */
    val isAwaitingSystemDialog = AtomicBoolean(false)
}
