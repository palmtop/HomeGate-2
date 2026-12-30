package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.model.ParsedWireGuardConfig
import com.example.data.model.TunnelMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores raw WireGuard configuration (including private/preshared keys) encrypted at rest
 * with an Android Keystore AES-256-GCM key, excluded from Android backups.
 * Non-sensitive display metadata is stored separately so keys are never exposed to the UI list.
 */
class EncryptedTunnelStore(context: Context) {
    private val appContext = context.applicationContext
    private val tunnelDir = File(appContext.filesDir, "wg_tunnels").apply { mkdirs() }
    private val encryptedConfigFile = File(tunnelDir, "active.wg.enc")
    private val prefs = appContext.getSharedPreferences("homegate_secure_prefs", Context.MODE_PRIVATE)

    private val _metadata = MutableStateFlow(loadMetadataSync())
    val metadata: StateFlow<TunnelMetadata?> = _metadata.asStateFlow()

    suspend fun saveTunnel(name: String, parsed: ParsedWireGuardConfig): Result<TunnelMetadata> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = name.trim().ifBlank { parsed.suggestedName }.take(40)
                val encrypted = encrypt(parsed.rawConfig.toByteArray(StandardCharsets.UTF_8))
                encryptedConfigFile.writeBytes(encrypted)

                val meta = TunnelMetadata(
                    id = UUID.randomUUID().toString(),
                    name = safeName,
                    interfaceAddresses = parsed.interfaceAddresses.joinToString(", "),
                    dnsServers = parsed.dnsServers.joinToString(", ").ifBlank { "System default" },
                    peerEndpoint = parsed.peerEndpoints.joinToString(", "),
                    allowedIps = parsed.allowedIps.joinToString(", "),
                    hasPresharedKey = parsed.hasPresharedKey,
                    publicKeyPreview = parsed.publicKeyPreview,
                    createdAt = System.currentTimeMillis()
                )
                prefs.edit()
                    .putString(KEY_ID, meta.id)
                    .putString(KEY_NAME, meta.name)
                    .putString(KEY_ADDRESSES, meta.interfaceAddresses)
                    .putString(KEY_DNS, meta.dnsServers)
                    .putString(KEY_ENDPOINT, meta.peerEndpoint)
                    .putString(KEY_ALLOWED_IPS, meta.allowedIps)
                    .putBoolean(KEY_HAS_PSK, meta.hasPresharedKey)
                    .putString(KEY_PUB_PREVIEW, meta.publicKeyPreview)
                    .putLong(KEY_CREATED_AT, meta.createdAt)
                    .apply()
                _metadata.value = meta
                meta
            }
        }

    suspend fun readRawConfig(): String? = withContext(Dispatchers.IO) {
        if (!encryptedConfigFile.exists()) return@withContext null
        runCatching {
            val bytes = encryptedConfigFile.readBytes()
            String(decrypt(bytes), StandardCharsets.UTF_8)
        }.getOrNull()
    }

    suspend fun clearTunnel() = withContext(Dispatchers.IO) {
        if (encryptedConfigFile.exists()) {
            encryptedConfigFile.delete()
        }
        prefs.edit().clear().apply()
        _metadata.value = null
    }

    private fun loadMetadataSync(): TunnelMetadata? {
        val id = prefs.getString(KEY_ID, null) ?: return null
        if (!encryptedConfigFile.exists()) return null
        return TunnelMetadata(
            id = id,
            name = prefs.getString(KEY_NAME, "Home Tunnel") ?: "Home Tunnel",
            interfaceAddresses = prefs.getString(KEY_ADDRESSES, "") ?: "",
            dnsServers = prefs.getString(KEY_DNS, "System default") ?: "System default",
            peerEndpoint = prefs.getString(KEY_ENDPOINT, "") ?: "",
            allowedIps = prefs.getString(KEY_ALLOWED_IPS, "") ?: "",
            hasPresharedKey = prefs.getBoolean(KEY_HAS_PSK, false),
            publicKeyPreview = prefs.getString(KEY_PUB_PREVIEW, "••••") ?: "••••",
            createdAt = prefs.getLong(KEY_CREATED_AT, 0L)
        )
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plaintext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext)
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        return "$ivB64:$ctB64".toByteArray(StandardCharsets.UTF_8)
    }

    private fun decrypt(payload: ByteArray): ByteArray {
        val text = String(payload, StandardCharsets.UTF_8)
        val sep = text.indexOf(':')
        require(sep > 0) { "Corrupted encrypted config payload." }
        val iv = Base64.decode(text.substring(0, sep), Base64.NO_WRAP)
        val ciphertext = Base64.decode(text.substring(sep + 1), Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "homegate_wg_config_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        private const val KEY_ID = "id"
        private const val KEY_NAME = "name"
        private const val KEY_ADDRESSES = "addresses"
        private const val KEY_DNS = "dns"
        private const val KEY_ENDPOINT = "endpoint"
        private const val KEY_ALLOWED_IPS = "allowed_ips"
        private const val KEY_HAS_PSK = "has_psk"
        private const val KEY_PUB_PREVIEW = "pub_preview"
        private const val KEY_CREATED_AT = "created_at"
    }
}
