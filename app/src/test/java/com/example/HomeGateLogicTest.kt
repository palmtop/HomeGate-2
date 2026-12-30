package com.example

import com.example.data.model.UrlValidator
import com.example.network.WireGuardConfigParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGateLogicTest {

    private val validPrivateKey = "cI7N7T4o5K0X8s9v2m3q4W5e6r7t8y9u0i1o2p3a4sQ="
    private val validPublicKey = "aB1cD2eF3gH4iJ5kL6mN7oP8qR9sT0uV1wX2yZ3a4bQ="
    private val validPsk = "mN1oP2qR3sT4uV5wX6yZ7aB8cD9eF0gH1iJ2kL3m4nQ="

    @Test
    fun parseValidWireGuardConfig_extractsAndMasksFields() {
        val raw = """
            # Home lab tunnel
            [Interface]
            PrivateKey = $validPrivateKey
            Address = 10.10.0.3/32, fd00::3/128
            DNS = 192.168.1.1

            [Peer]
            PublicKey = $validPublicKey
            PresharedKey = $validPsk
            Endpoint = vpn.example.com:51820
            AllowedIPs = 192.168.1.0/24, 10.10.0.0/24
            PersistentKeepalive = 25
        """.trimIndent()

        val result = WireGuardConfigParser.parse(raw, fileNameHint = "home_tablet.conf")
        assertTrue(result.isSuccess)
        val parsed = result.getOrThrow()
        assertEquals("home tablet", parsed.suggestedName)
        assertEquals(listOf("10.10.0.3/32", "fd00::3/128"), parsed.interfaceAddresses)
        assertEquals(listOf("192.168.1.1"), parsed.dnsServers)
        assertEquals(listOf("vpn.example.com:51820"), parsed.peerEndpoints)
        assertEquals(listOf("192.168.1.0/24", "10.10.0.0/24"), parsed.allowedIps)
        assertTrue(parsed.hasPresharedKey)
        assertEquals(25, parsed.persistentKeepalive)
        assertFalse(parsed.privateKeyPreview.contains(validPrivateKey))
        assertTrue(parsed.privateKeyPreview.contains("••••"))
    }

    @Test
    fun parseWireGuardConfig_rejectsInvalidPayloads() {
        assertTrue(WireGuardConfigParser.parse("").isFailure)
        assertTrue(WireGuardConfigParser.parse("[Interface]\nAddress = 10.0.0.2/32").isFailure)
        assertTrue(
            WireGuardConfigParser.parse(
                "[Interface]\nPrivateKey = shortkey\nAddress = 10.0.0.2/32\n[Peer]\nPublicKey = $validPublicKey\nAllowedIPs = 0.0.0.0/0"
            ).isFailure
        )
        assertTrue(
            WireGuardConfigParser.parse(
                "[Interface]\nPrivateKey = $validPrivateKey\nAddress = 10.0.0.2/32\n[Peer]\nPublicKey = $validPublicKey"
            ).isFailure
        )
    }

    @Test
    fun urlValidator_allowsHttpAndHttpsAndBlocksUnsafeSchemes() {
        assertEquals(
            "http://192.168.1.50:8123",
            UrlValidator.normalizeAndValidate("192.168.1.50:8123").getOrThrow()
        )
        assertEquals(
            "https://nas.home.arpa",
            UrlValidator.normalizeAndValidate("https://nas.home.arpa").getOrThrow()
        )
        assertTrue(UrlValidator.normalizeAndValidate("javascript:alert(1)").isFailure)
        assertTrue(UrlValidator.normalizeAndValidate("file:///etc/passwd").isFailure)
        assertTrue(UrlValidator.normalizeAndValidate("content://media/external").isFailure)
        assertFalse(UrlValidator.isSafeWebNavigationUrl("javascript:void(0)"))
        assertFalse(UrlValidator.isSafeWebNavigationUrl("data:text/html,<h1>hi</h1>"))
        assertTrue(UrlValidator.isSafeWebNavigationUrl("http://192.168.1.1/status"))
    }
}
