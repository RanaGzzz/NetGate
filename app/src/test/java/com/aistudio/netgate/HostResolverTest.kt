package com.aistudio.netgate

import com.aistudio.netgate.data.network.HostResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class HostResolverTest {

    private fun address(ip: String): InetAddress = InetAddress.getByName(ip)

    @Test
    fun `system resolution is used when it answers`() {
        var dohCalled = false
        val resolver = HostResolver(
            systemLookup = { listOf(address("93.184.216.34")) },
            dohLookup = { dohCalled = true; listOf("1.2.3.4") }
        )

        val result = resolver.resolve("example.com")

        assertEquals(listOf("93.184.216.34"), result.map { it.hostAddress })
        assertEquals(false, dohCalled)
    }

    @Test
    fun `doh fallback resolves when the system resolver returns nothing`() {
        val resolver = HostResolver(
            systemLookup = { emptyList() },
            dohLookup = { host -> if (host == "example.com") listOf("1.2.3.4", "5.6.7.8") else emptyList() }
        )

        val result = resolver.resolve("example.com")

        assertEquals(listOf("1.2.3.4", "5.6.7.8"), result.map { it.hostAddress })
    }

    @Test
    fun `system resolver failures fall through to doh`() {
        val resolver = HostResolver(
            systemLookup = { throw java.net.UnknownHostException("blocked") },
            dohLookup = { listOf("9.9.9.9") }
        )

        assertEquals(listOf("9.9.9.9"), resolver.resolve("example.com").map { it.hostAddress })
    }

    @Test
    fun `ip literals never touch either lookup`() {
        var called = false
        val resolver = HostResolver(
            systemLookup = { called = true; emptyList() },
            dohLookup = { called = true; emptyList() }
        )

        assertEquals("1.1.1.1", resolver.resolve("1.1.1.1").single().hostAddress)
        assertEquals(false, called)
    }

    @Test
    fun `no answer anywhere yields an empty list`() {
        val resolver = HostResolver(
            systemLookup = { emptyList() },
            dohLookup = { emptyList() }
        )

        assertTrue(resolver.resolve("no-such-host.invalid").isEmpty())
    }

    @Test
    fun `non-ip doh answers are ignored`() {
        val resolver = HostResolver(
            systemLookup = { emptyList() },
            dohLookup = { listOf("not-an-ip", "1.2.3.4") }
        )

        assertEquals(listOf("1.2.3.4"), resolver.resolve("example.com").map { it.hostAddress })
    }
}
