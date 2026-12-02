package com.aistudio.netgate

import com.aistudio.netgate.data.network.ConnectivityDiagnosticsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectivityDiagnosticsTest {

    @Test
    fun `all checks pass when everything healthy`() {
        val engine = ConnectivityDiagnosticsEngine(
            gatewayAddress = { "192.168.1.1" },
            dnsServers = { listOf("1.1.1.1") },
            hasIpv4 = { true },
            hasIpv6 = { true },
            isVpnActive = { false },
            gatewayReachable = { true },
            resolveHost = { true },
            httpCheck = { true }
        )
        val result = engine.run()
        assertTrue(result.allPassed)
        assertEquals(6, result.checks.size)
    }

    @Test
    fun `missing gateway fails gateway check`() {
        val engine = ConnectivityDiagnosticsEngine(
            gatewayAddress = { null },
            dnsServers = { listOf("1.1.1.1") },
            hasIpv4 = { true },
            hasIpv6 = { false },
            isVpnActive = { false },
            resolveHost = { true },
            httpCheck = { true }
        )
        val result = engine.run()
        val gw = result.checks.first { it.name == "Gateway" }
        assertEquals(false, gw.passed)
    }

    @Test
    fun `no dns servers fails dns check`() {
        val engine = ConnectivityDiagnosticsEngine(
            gatewayAddress = { "192.168.1.1" },
            dnsServers = { emptyList() },
            hasIpv4 = { true },
            hasIpv6 = { false },
            isVpnActive = { false },
            gatewayReachable = { true },
            resolveHost = { true },
            httpCheck = { true }
        )
        val result = engine.run()
        val dns = result.checks.first { it.name == "DNS resolution" }
        assertEquals(false, dns.passed)
    }
}
