package com.aistudio.netgate.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

/**
 * Security checks for the proxy's CONNECT handling: authority parsing, the destination policy and
 * the bounded pre-handshake read.
 */
class ProxyConnectSecurityTest {

    private fun addresses(vararg ips: String): List<InetAddress> =
        ips.map { InetAddress.getByName(it) }

    private fun newProxy(connectPrefaceTimeoutMs: Int = 10_000) = LocalFilteringProxyServer(
        port = 0,
        stripTrackingParams = false,
        protectSocket = { true },
        evaluateRequest = { _, _ -> ProxyFilterDecision(allow = true, reason = "allowed") },
        resolveTargetAddresses = { listOf(InetAddress.getByName("127.0.0.1")) },
        connectPrefaceTimeoutMs = connectPrefaceTimeoutMs,
        onRequestLogged = { _, _ -> }
    )

    private fun connectRequest(proxyPort: Int, line: String): String {
        Socket("127.0.0.1", proxyPort).use { client ->
            client.soTimeout = 4_000
            client.getOutputStream().write("$line\r\nHost: example.com\r\n\r\n".toByteArray())
            client.getOutputStream().flush()
            val buffer = ByteArray(512)
            val read = runCatching { client.getInputStream().read(buffer) }.getOrDefault(-1)
            return if (read <= 0) "" else String(buffer, 0, read)
        }
    }

    @Test
    fun `parseAuthority rejects malformed authorities instead of defaulting the port`() {
        val invalid = listOf(
            "example.com:0",
            "example.com:70000",
            "example.com:99x",
            "example.com:-1",
            ":443",
            "[]:443",
            "[::1",
            "[::1]x",
            "exa mple.com:443",
            "user@example.com:443",
            "example.com/evil:443"
        )
        invalid.forEach { authority ->
            assertEquals("expected rejection of '$authority'", "", LocalFilteringProxyServer.parseAuthority(authority, 443).first)
        }
    }

    @Test
    fun `parseAuthority handles IPv4, bracketed and bare IPv6 targets`() {
        assertEquals("example.com" to 8443, LocalFilteringProxyServer.parseAuthority("example.com:8443", 443))
        assertEquals("example.com" to 443, LocalFilteringProxyServer.parseAuthority("example.com", 443))
        assertEquals("1.1.1.1" to 443, LocalFilteringProxyServer.parseAuthority("1.1.1.1", 443))
        assertEquals("::1" to 8080, LocalFilteringProxyServer.parseAuthority("[::1]:8080", 443))
        assertEquals("2001:db8::1" to 443, LocalFilteringProxyServer.parseAuthority("2001:db8::1", 443))
        // The last colon is part of the IPv6 address, not a port separator.
        assertEquals("2001:db8::1:443" to 443, LocalFilteringProxyServer.parseAuthority("2001:db8::1:443", 443))
    }

    @Test
    fun `forbidden destinations cover loopback, private, link-local and multicast in both families`() {
        listOf(
            "127.0.0.1", "127.9.9.9", "10.1.2.3", "172.16.0.1", "172.31.255.255",
            "192.168.43.1", "169.254.1.1", "0.0.0.0", "224.0.0.1", "255.255.255.255",
            "::1", "fe80::1", "fc00::1", "fd12:3456::1", "::"
        ).forEach { ip ->
            assertTrue("$ip must be a forbidden proxy destination", LocalFilteringProxyServer.isForbiddenProxyDestination(InetAddress.getByName(ip)))
        }

        listOf("1.1.1.1", "8.8.8.8", "172.32.0.1", "172.15.255.255", "2606:4700:4700::1111")
            .forEach { ip ->
                assertFalse("$ip must stay reachable", LocalFilteringProxyServer.isForbiddenProxyDestination(InetAddress.getByName(ip)))
            }
    }

    @Test
    fun `remote clients cannot tunnel to host-local destinations`() {
        assertEquals(
            "Destination not allowed",
            LocalFilteringProxyServer.connectDestinationRefusal("192.168.43.10", addresses("127.0.0.1"))
        )
        assertEquals(
            "Destination not allowed",
            LocalFilteringProxyServer.connectDestinationRefusal("192.168.43.10", addresses("10.0.0.5"))
        )
        // Mixed answers are refused as a whole: a private candidate must not be reachable through a
        // name that also resolves publicly.
        assertEquals(
            "Destination not allowed",
            LocalFilteringProxyServer.connectDestinationRefusal("192.168.43.10", addresses("1.1.1.1", "192.168.1.1"))
        )
        assertNull(LocalFilteringProxyServer.connectDestinationRefusal("192.168.43.10", addresses("1.1.1.1")))
        // Empty results are not a policy decision; the connect attempt fails on its own.
        assertNull(LocalFilteringProxyServer.connectDestinationRefusal("192.168.43.10", emptyList()))
    }

    @Test
    fun `device apps keep their existing access to host-local destinations`() {
        assertNull(LocalFilteringProxyServer.connectDestinationRefusal("127.0.0.1", addresses("127.0.0.1")))
        assertNull(LocalFilteringProxyServer.connectDestinationRefusal("::1", addresses("::1")))
        assertTrue(LocalFilteringProxyServer.isLoopbackClient("127.0.0.1"))
        assertTrue(LocalFilteringProxyServer.isLoopbackClient("::1"))
        assertFalse(LocalFilteringProxyServer.isLoopbackClient("192.168.43.10"))
        assertFalse(LocalFilteringProxyServer.isLoopbackClient(""))
    }

    @Test
    fun `invalid CONNECT authority is answered with 403 and leaves the listener usable`() {
        val proxy = newProxy()
        assertTrue(proxy.start())
        try {
            val bad = connectRequest(proxy.boundPort, "CONNECT example.com:0 HTTP/1.1")
            assertTrue("expected a 403 for a bad port, got '$bad'", bad.contains("403"))
            assertTrue(bad.lowercase().contains("invalid target host"))

            // A second, well-formed request still reaches the tunnel path.
            ServerSocket(0, 8, InetAddress.getByName("127.0.0.1")).use { upstream ->
                val ok = connectRequest(proxy.boundPort, "CONNECT example.com:${upstream.localPort} HTTP/1.1")
                assertTrue("expected 200 after a rejected request, got '$ok'", ok.contains("200"))
            }
        } finally {
            proxy.stop()
        }
    }

    @Test
    fun `malformed request lines are rejected without a tunnel`() {
        val proxy = newProxy()
        assertTrue(proxy.start())
        try {
            assertEquals("", connectRequest(proxy.boundPort, "CONNECT example.com:443 extra HTTP/1.1"))
            assertEquals("", connectRequest(proxy.boundPort, "CONNECT example.com:443 HTP/1.1"))
        } finally {
            proxy.stop()
        }
    }

    @Test
    fun `a client that never sends its tunnel payload is disconnected`() {
        val upstream = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val proxy = newProxy(connectPrefaceTimeoutMs = 250)
        assertTrue(proxy.start())
        try {
            Socket("127.0.0.1", proxy.boundPort).use { client ->
                client.soTimeout = 5_000
                client.getOutputStream().write(
                    "CONNECT 127.0.0.1:${upstream.localPort} HTTP/1.1\r\n\r\n".toByteArray()
                )
                client.getOutputStream().flush()

                val header = ByteArray(512)
                val headerLen = client.getInputStream().read(header)
                assertTrue(String(header, 0, headerLen).contains("200"))

                // Regression: the preface read used to block forever and pin a relay slot.
                val read = runCatching { client.getInputStream().read() }.getOrDefault(-1)
                assertEquals(-1, read)
            }
        } finally {
            proxy.stop()
            runCatching { upstream.close() }
        }
    }
}
