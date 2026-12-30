package com.example.network

import com.example.data.model.ParsedWireGuardConfig

/**
 * Pure-Kotlin parser and validator for standard WireGuard .conf files and QR payloads.
 * Runs cleanly in unit tests without native libraries and masks sensitive keys for display.
 */
object WireGuardConfigParser {
    private val base64KeyRegex = Regex("^[A-Za-z0-9+/]{43}=$")

    fun parse(rawText: String, fileNameHint: String? = null): Result<ParsedWireGuardConfig> {
        val cleaned = rawText.trim().removePrefix("\uFEFF")
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("The WireGuard configuration is empty."))
        }

        var currentSection: String? = null
        val interfaceMap = mutableMapOf<String, MutableList<String>>()
        val peers = mutableListOf<MutableMap<String, MutableList<String>>>()

        cleaned.lineSequence().forEachIndexed { index, rawLine ->
            val lineNumber = index + 1
            val uncommented = rawLine.substringBefore('#').trim()
            if (uncommented.isEmpty()) return@forEachIndexed

            if (uncommented.startsWith("[") && uncommented.endsWith("]")) {
                val section = uncommented.substring(1, uncommented.length - 1).trim()
                when (section.lowercase()) {
                    "interface" -> currentSection = "interface"
                    "peer" -> {
                        currentSection = "peer"
                        peers.add(mutableMapOf())
                    }
                    else -> {
                        return Result.failure(
                            IllegalArgumentException("Line $lineNumber: Unknown section [$section].")
                        )
                    }
                }
                return@forEachIndexed
            }

            val equalsIdx = uncommented.indexOf('=')
            if (equalsIdx <= 0) {
                return Result.failure(
                    IllegalArgumentException("Line $lineNumber: Expected 'Key = Value'.")
                )
            }
            val key = uncommented.substring(0, equalsIdx).trim().lowercase()
            val value = uncommented.substring(equalsIdx + 1).trim()
            if (value.isEmpty()) {
                return Result.failure(
                    IllegalArgumentException("Line $lineNumber: Value for '$key' cannot be empty.")
                )
            }

            when (currentSection) {
                "interface" -> interfaceMap.getOrPut(key) { mutableListOf() }.add(value)
                "peer" -> peers.last().getOrPut(key) { mutableListOf() }.add(value)
                else -> {
                    return Result.failure(
                        IllegalArgumentException("Line $lineNumber: Entry found outside [Interface] or [Peer].")
                    )
                }
            }
        }

        val privateKey = interfaceMap["privatekey"]?.lastOrNull()
            ?: return Result.failure(IllegalArgumentException("Missing PrivateKey in [Interface]."))
        if (!base64KeyRegex.matches(privateKey)) {
            return Result.failure(
                IllegalArgumentException("Interface PrivateKey must be a valid 44-character base64 key.")
            )
        }

        val addresses = interfaceMap["address"]
            ?.flatMap { it.split(',') }
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        if (addresses.isEmpty()) {
            return Result.failure(IllegalArgumentException("Missing Address in [Interface]."))
        }

        val dns = interfaceMap["dns"]
            ?.flatMap { it.split(',') }
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        val mtu = interfaceMap["mtu"]?.lastOrNull()?.let { rawMtu ->
            rawMtu.toIntOrNull()?.takeIf { it in 576..9000 }
                ?: return Result.failure(IllegalArgumentException("Invalid MTU value '$rawMtu'."))
        }

        if (peers.isEmpty()) {
            return Result.failure(IllegalArgumentException("At least one [Peer] section is required."))
        }

        val endpoints = mutableListOf<String>()
        val allowedIps = mutableListOf<String>()
        var hasPresharedKey = false
        var firstPublicKey: String? = null
        var keepalive: Int? = null

        peers.forEachIndexed { idx, peer ->
            val label = "Peer #${idx + 1}"
            val pubKey = peer["publickey"]?.lastOrNull()
                ?: return Result.failure(IllegalArgumentException("$label is missing PublicKey."))
            if (!base64KeyRegex.matches(pubKey)) {
                return Result.failure(
                    IllegalArgumentException("$label PublicKey must be a valid 44-character base64 key.")
                )
            }
            if (firstPublicKey == null) firstPublicKey = pubKey

            val psk = peer["presharedkey"]?.lastOrNull()
            if (psk != null) {
                if (!base64KeyRegex.matches(psk)) {
                    return Result.failure(
                        IllegalArgumentException("$label PresharedKey must be a valid 44-character base64 key.")
                    )
                }
                hasPresharedKey = true
            }

            val peerAllowed = peer["allowedips"]
                ?.flatMap { it.split(',') }
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            if (peerAllowed.isEmpty()) {
                return Result.failure(IllegalArgumentException("$label is missing AllowedIPs."))
            }
            allowedIps.addAll(peerAllowed)

            peer["endpoint"]?.lastOrNull()?.let { endpoint ->
                if (!endpoint.contains(':')) {
                    return Result.failure(
                        IllegalArgumentException("$label Endpoint '$endpoint' must include host:port.")
                    )
                }
                endpoints.add(endpoint)
            }

            peer["persistentkeepalive"]?.lastOrNull()?.let { rawKeep ->
                val parsedKeep = rawKeep.toIntOrNull()?.takeIf { it in 0..65535 }
                    ?: return Result.failure(
                        IllegalArgumentException("$label has invalid PersistentKeepalive '$rawKeep'.")
                    )
                if (keepalive == null) keepalive = parsedKeep
            }
        }

        val suggestedName = fileNameHint
            ?.substringBeforeLast('.')
            ?.replace('_', ' ')
            ?.replace('-', ' ')
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: endpoints.firstOrNull()?.substringBeforeLast(':')?.let { "WG $it" }
            ?: "Home WireGuard"

        return Result.success(
            ParsedWireGuardConfig(
                suggestedName = suggestedName.take(32),
                rawConfig = cleaned,
                interfaceAddresses = addresses,
                dnsServers = dns,
                mtu = mtu,
                peerEndpoints = endpoints.ifEmpty { listOf("Dynamic / Not specified") },
                allowedIps = allowedIps,
                hasPresharedKey = hasPresharedKey,
                publicKeyPreview = maskKey(firstPublicKey.orEmpty()),
                privateKeyPreview = maskKey(privateKey),
                persistentKeepalive = keepalive
            )
        )
    }

    fun maskKey(key: String): String {
        if (key.length < 10) return "••••"
        return "${key.take(4)}••••••••${key.takeLast(4)}"
    }
}
