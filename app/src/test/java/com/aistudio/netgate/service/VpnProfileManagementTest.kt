package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.VpnGateServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VpnProfileManagementTest {

    private fun server(ip: String): VpnGateServer = VpnGateServer(
        hostName = "vpn777",
        ip = ip,
        score = 900000L,
        pingMs = 19,
        speedBps = 72_000_000L,
        countryLong = "Japan",
        countryShort = "JP",
        numVpnSessions = 12,
        uptimeMs = 100000L,
        totalUsers = 300L,
        totalTrafficBytes = 500000L,
        logType = "2weeks",
        operatorName = "Tsukuba",
        message = "",
        ovpnConfig = "client\ndev tun\nproto udp\nremote $ip 1195\n<ca>\ndummy\n</ca>"
    )

    @Test
    fun `vpngate profile id stays stable when server ip changes`() {
        val first = OpenVpnConfigHelper.fromVpnGateServer(server("203.0.113.77"))
        val second = OpenVpnConfigHelper.fromVpnGateServer(server("198.51.100.9"))
        assertEquals(first.id, second.id)
        assertEquals("vpngate_vpn777", first.id)
    }

    @Test
    fun `credentials can be updated without reimporting config`() {
        val base = "client\ndev tun\nremote example.org 1194\nauth-user-pass\n"
        val withCreds = OpenVpnConfigHelper.embedCredentialsMetadata(base, "alice", "secret")
        val extracted = OpenVpnConfigHelper.extractCredentials(withCreds)
        assertEquals("alice" to "secret", extracted)
        assertTrue(OpenVpnConfigHelper.looksLikeOpenVpnConfig(withCreds))
    }
}
