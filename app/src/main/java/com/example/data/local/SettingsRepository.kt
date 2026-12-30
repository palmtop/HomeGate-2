package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.UserAgentMode
import com.example.data.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.homeGateSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "homegate_settings"
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val DEFAULT_PROBE_TIMEOUT_MS = intPreferencesKey("default_probe_timeout_ms")
        val DISCONNECT_ON_BACKGROUND = booleanPreferencesKey("disconnect_on_background")
        val AUTO_OPEN_DEFAULT_APP = booleanPreferencesKey("auto_open_default_app")
        val DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("dynamic_color_enabled")
        val USER_AGENT_MODE = stringPreferencesKey("user_agent_mode")
    }

    val settings: Flow<UserSettings> = context.homeGateSettingsDataStore.data
        .catch { ex ->
            if (ex is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw ex
            }
        }
        .map { prefs ->
            UserSettings(
                defaultProbeTimeoutMs = (prefs[Keys.DEFAULT_PROBE_TIMEOUT_MS] ?: 2000).coerceIn(500, 10000),
                disconnectOnBackground = prefs[Keys.DISCONNECT_ON_BACKGROUND] ?: true,
                autoOpenDefaultApp = prefs[Keys.AUTO_OPEN_DEFAULT_APP] ?: false,
                dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR_ENABLED] ?: true,
                userAgentMode = runCatching {
                    UserAgentMode.valueOf(prefs[Keys.USER_AGENT_MODE] ?: UserAgentMode.MOBILE.name)
                }.getOrDefault(UserAgentMode.MOBILE)
            )
        }

    suspend fun setDefaultProbeTimeoutMs(timeoutMs: Int) {
        context.homeGateSettingsDataStore.edit {
            it[Keys.DEFAULT_PROBE_TIMEOUT_MS] = timeoutMs.coerceIn(500, 10000)
        }
    }

    suspend fun setDisconnectOnBackground(enabled: Boolean) {
        context.homeGateSettingsDataStore.edit { it[Keys.DISCONNECT_ON_BACKGROUND] = enabled }
    }

    suspend fun setAutoOpenDefaultApp(enabled: Boolean) {
        context.homeGateSettingsDataStore.edit { it[Keys.AUTO_OPEN_DEFAULT_APP] = enabled }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.homeGateSettingsDataStore.edit { it[Keys.DYNAMIC_COLOR_ENABLED] = enabled }
    }

    suspend fun setUserAgentMode(mode: UserAgentMode) {
        context.homeGateSettingsDataStore.edit { it[Keys.USER_AGENT_MODE] = mode.name }
    }
}
