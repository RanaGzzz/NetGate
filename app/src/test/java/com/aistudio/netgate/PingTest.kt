package com.aistudio.netgate

import com.aistudio.netgate.data.network.PingEngine
import com.aistudio.netgate.data.network.PingProbeOutcome
import com.aistudio.netgate.data.network.PingSession
import com.aistudio.netgate.data.network.PingTarget
import com.aistudio.netgate.data.network.TracerouteFamily
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PingTest {

    @Test
    fun `hosts and IPs are accepted`() {
        assertEquals(PingTarget.Valid("example.com"), PingEngine.parseTarget(" Example.COM. "))
        assertEquals(PingTarget.Valid("1.1.1.1"), PingEngine.parseTarget("1.1.1.1"))
        assertEquals(PingTarget.Valid("2606:4700::1111"), PingEngine.parseTarget("2606:4700::1111"))
    }

    @Test
    fun `malformed targets are rejected`() {
        assertTrue(PingEngine.parseTarget("") is PingTarget.Invalid)
        assertTrue(PingEngine.parseTarget("two words.com") is PingTarget.Invalid)
        assertTrue(PingEngine.parseTarget("https://example.com") is PingTarget.Invalid)
        assertTrue(PingEngine.parseTarget("example.com/trace") is PingTarget.Invalid)
    }

    private fun session(outcomes: List<PingProbeOutcome>) = object : PingSession {
        private var i = 0
        override fun probe(sequence: Int, timeoutMs: Int): PingProbeOutcome =
            outcomes.getOrElse(i++) { PingProbeOutcome.Timeout }
        override fun close() {}
    }

    @Test
    fun `all replies produce zero loss and RTT stats`() = runBlocking {
        val outcomes = listOf(
            PingProbeOutcome.Reply(10L),
            PingProbeOutcome.Reply(20L),
            PingProbeOutcome.Reply(30L),
            PingProbeOutcome.Reply(40L)
        )
        val engine = PingEngine(
            sessionFactory = com.aistudio.netgate.data.network.PingSessionFactory { _, _ -> session(outcomes) }
        )
        val result = engine.ping("example.com", count = 4, intervalMs = 0)
        assertEquals(4, result.sent)
        assertEquals(4, result.received)
        assertEquals(0, result.lossPercent)
        assertEquals(10L, result.minRttMs)
        assertEquals(40L, result.maxRttMs)
        assertEquals(25L, result.avgRttMs)
        assertEquals(null, result.error)
    }

    @Test
    fun `timeouts count as loss`() = runBlocking {
        val outcomes = listOf(
            PingProbeOutcome.Reply(10L),
            PingProbeOutcome.Timeout,
            PingProbeOutcome.Timeout
        )
        val engine = PingEngine(
            sessionFactory = com.aistudio.netgate.data.network.PingSessionFactory { _, _ -> session(outcomes) }
        )
        val result = engine.ping("example.com", count = 3, intervalMs = 0)
        assertEquals(3, result.sent)
        assertEquals(1, result.received)
        assertEquals(66, result.lossPercent) // 2/3 = 66%
        assertEquals(10L, result.minRttMs)
    }

    @Test
    fun `an unresolvable host opens no socket`() = runBlocking {
        var opened = false
        val engine = PingEngine(
            resolve = { emptyList() },
            sessionFactory = com.aistudio.netgate.data.network.PingSessionFactory { _, _ ->
                opened = true
                session(emptyList())
            }
        )
        val result = engine.ping("no-such-host.invalid")
        assertTrue(result.error!!.contains("Could not resolve"))
        assertEquals(false, opened)
    }

    @Test
    fun `a platform without ICMP sockets says so`() = runBlocking {
        val engine = PingEngine(
            sessionFactory = com.aistudio.netgate.data.network.PingSessionFactory { _, _ ->
                throw com.aistudio.netgate.data.network.PingUnsupportedException("no icmp")
            }
        )
        val result = engine.ping("example.com")
        assertTrue(result.error!!.contains("no icmp"))
    }
}
