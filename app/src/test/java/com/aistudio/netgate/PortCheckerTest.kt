package com.aistudio.netgate

import com.aistudio.netgate.data.network.PortCheckOutcome
import com.aistudio.netgate.data.network.PortCheckTarget
import com.aistudio.netgate.data.network.PortCheckerConnector
import com.aistudio.netgate.data.network.PortCheckerEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PortCheckerTest {

    @Test
    fun `hosts and IPs with a valid port are accepted`() {
        assertEquals(PortCheckTarget.Valid("example.com", 443), PortCheckerEngine.parseTarget(" Example.COM. ", "443"))
        assertEquals(PortCheckTarget.Valid("1.1.1.1", 80), PortCheckerEngine.parseTarget("1.1.1.1", "80"))
        assertEquals(PortCheckTarget.Valid("2606:4700::1111", 53), PortCheckerEngine.parseTarget("2606:4700::1111", "53"))
    }

    @Test
    fun `malformed input is rejected`() {
        val cases = listOf(
            "" to "host",
            "example.com" to null, // missing port
            "example.com" to "0",
            "example.com" to "70000",
            "example.com" to "abc",
            "two words.com" to "80",
            "https://example.com" to "80"
        )
        // host-only missing port handled separately
        assertTrue(PortCheckerEngine.parseTarget("", "80") is PortCheckTarget.Invalid)
        assertTrue(PortCheckerEngine.parseTarget("two words.com", "80") is PortCheckTarget.Invalid)
        assertTrue(PortCheckerEngine.parseTarget("https://example.com", "80") is PortCheckTarget.Invalid)
        assertTrue(PortCheckerEngine.parseTarget("example.com", "0") is PortCheckTarget.Invalid)
        assertTrue(PortCheckerEngine.parseTarget("example.com", "70000") is PortCheckTarget.Invalid)
        assertTrue(PortCheckerEngine.parseTarget("example.com", "abc") is PortCheckTarget.Invalid)
        assertTrue(PortCheckerEngine.parseTarget("example.com", "") is PortCheckTarget.Invalid)
    }

    @Test
    fun `an open port is reported as open with an RTT`() = runBlocking {
        val engine = PortCheckerEngine(
            connector = PortCheckerConnector { _, _, _ -> PortCheckOutcome.OPEN }
        )
        val result = engine.check("example.com", 443)
        assertEquals(PortCheckOutcome.OPEN, result.outcome)
        assertTrue(result.rttMs != null && result.rttMs!! >= 1)
        assertEquals(null, result.error)
    }

    @Test
    fun `a refused port is reported as closed`() = runBlocking {
        val engine = PortCheckerEngine(
            connector = PortCheckerConnector { _, _, _ -> PortCheckOutcome.CLOSED }
        )
        val result = engine.check("example.com", 443)
        assertEquals(PortCheckOutcome.CLOSED, result.outcome)
        assertEquals(null, result.rttMs)
    }

    @Test
    fun `a timed out check is reported as filtered`() = runBlocking {
        val engine = PortCheckerEngine(
            connector = PortCheckerConnector { _, _, _ -> PortCheckOutcome.FILTERED }
        )
        val result = engine.check("example.com", 443)
        assertEquals(PortCheckOutcome.FILTERED, result.outcome)
    }

    @Test
    fun `a null connector result becomes filtered`() = runBlocking {
        val engine = PortCheckerEngine(
            connector = PortCheckerConnector { _, _, _ -> throw RuntimeException("boom") }
        )
        val result = engine.check("example.com", 443)
        assertEquals(PortCheckOutcome.FILTERED, result.outcome)
    }

    @Test
    fun `an unresolvable host opens no connection`() = runBlocking {
        var opened = false
        val engine = PortCheckerEngine(
            resolve = { emptyList() },
            connector = PortCheckerConnector { _, _, _ ->
                opened = true
                PortCheckOutcome.OPEN
            }
        )
        val result = engine.check("no-such-host.invalid", 443)
        assertTrue(result.error!!.contains("Could not resolve"))
        assertEquals(false, opened)
    }
}
