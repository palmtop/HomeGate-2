package com.example

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class HomeGateApp : Application(), DefaultLifecycleObserver {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super<Application>.onCreate()
        container = AppContainer(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    override fun onStop(owner: LifecycleOwner) {
        if (container.isAwaitingSystemDialog.get()) {
            return
        }
        appScope.launch {
            val shouldDisconnect = runCatching {
                container.settingsRepository.settings.first().disconnectOnBackground
            }.getOrDefault(true)
            if (shouldDisconnect) {
                container.smartRouteController.disconnectBuiltInTunnel()
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        container.isAwaitingSystemDialog.set(false)
        container.smartRouteController.refreshExternalVpnStatus()
    }
}
