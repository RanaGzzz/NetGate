package com.aistudio.netgate

import com.aistudio.netgate.data.network.IcmpEcho
import com.aistudio.netgate.data.network.IcmpErrorQueue
import com.aistudio.netgate.data.network.TracerouteEngine
import com.aistudio.netgate.data.network.TracerouteFamily
import com.aistudio.netgate.data.network.TracerouteHopOutcome
import com.aistudio.netgate.data.network.TracerouteProbeOutcome
import com.aistudio.netgate.data.network.TracerouteSession
import com.aistudio.netgate.data.network.TracerouteSessionFactory
import com.aistudio.netgate.data.network.TracerouteTarget
import com.aistudio.netgate.data.network.TracerouteUnsupportedException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Traceroute contract.
 *
 * The parts that can be proven off-device: ICMP echo messages are well formed, a queued
 * `sock_extended_err` decodes to the router that sent it, the sweep stops at the destination and
 * reports every hop it tried, and a platform without ICMP sockets says so instead of drawing a path.
 */
class TracerouteTest {

    // ---- Input -------------------------------------------------------------------------------

    @Test
    fun `hostnames and IP literals are accepted`() {
        assertEquals(TracerouteTarget.Valid("example.com"), TracerouteEngine.parseTarget(" Example.COM. "))
        assertEquals(TracerouteTarget.Valid("1.1.1.1"), TracerouteEngine.parseTarget("1.1.1.1"))
        assertEquals(TracerouteTarget.Valid("2606:4700::1111"), TracerouteEngine.parseTarget("2606:4700::1111"))
    }

    @Test
    fun `malformed targets are rejected`() {
        val cases = mapOf(
            "" to "Enter a host",
            "two words.com" to "spaces",
            "https://example.com" to "hostname only",
            "example.com/trace" to "hostname only",
            "bad-.example.com" to "hyphen"
        )
        cases.forEach { (input, expected) ->
            val target = TracerouteEngine.parseTarget(input)
            assertTrue("expected rejection for '$input'", target is TracerouteTarget.Invalid)
            val reason = (target as TracerouteTarget.Invalid).reason
            assertTrue("'$input' should mention '$expected' but said: $reason", reason.contains(expected, ignoreCase = true))
        }
    }

    // ---- ICMP wire format --------------------------------------------------------------------

    @Test
    fun `echo requests are well formed for both families`() {
        val v4 = IcmpEcho.buildRequest(ipv6 = false, sequence = 0x1234)
        assertEquals(IcmpEcho.TYPE_ECHO_REQUEST, v4[0].toInt() and 0xFF)
        assertEquals(0x12, v4[6].toInt() and 0xFF)
        assertEquals(0x34, v4[7].toInt() and 0xFF)
        assertEquals("a valid checksum sums to zero", 0, IcmpEcho.checksum(v4))

        val v6 = IcmpEcho.buildRequest(ipv6 = true, sequence = 7)
        assertEquals(IcmpEcho.TYPE_ECHO_REQUEST_V6, v6[0].toInt() and 0xFF)
        assertEquals(7, IcmpEcho.sequenceOf(v6))
    }

    @Test
    fun `replies are distinguished from requests`() {
        val request = IcmpEcho.buildRequest(ipv6 = false, sequence = 1)
        assertFalse(IcmpEcho.isEchoReply(request, ipv6 = false))

        val reply = request.copyOf().also { it[0] = IcmpEcho.TYPE_ECHO_REPLY.toByte() }
        assertTrue(IcmpEcho.isEchoReply(reply, ipv6 = false))
        assertEquals(1, IcmpEcho.sequenceOf(reply))

        val request6 = IcmpEcho.buildRequest(ipv6 = true, sequence = 2)
        val reply6 = request6.copyOf().also { it[0] = IcmpEcho.TYPE_ECHO_REPLY_V6.toByte() }
        assertTrue(IcmpEcho.isEchoReply(reply6, ipv6 = true))
    }

    // ---- Error queue -------------------------------------------------------------------------

    @Test
    fun `a queued time exceeded decodes to the router address`() {
        val control = ByteArray(24)
        control[4] = 2 // ee_origin = SO_EE_ORIGIN_ICMP
        control[5] = 11 // ICMP Time Exceeded
        control[6] = 0
        // sockaddr_in sits after the 16-byte sock_extended_err: family/port then the address.
        control[20] = 192.toByte()
        control[21] = 168.toByte()
        control[22] = 1
        control[23] = 1

        val error = IcmpErrorQueue.parse(control, ipv6 = false)

        assertTrue(error != null)
        assertEquals("192.168.1.1", error!!.offenderAddress)
        assertTrue(error.isTimeExceeded)
        assertFalse(error.isUnreachable)
    }

    @Test
    fun `a queued IPv6 time exceeded decodes to the router address`() {
        val control = ByteArray(40)
        control[4] = 2
        control[5] = 3 // ICMPv6 Time Exceeded
        val router = byteArrayOf(0x20, 0x01, 0x0d, 0xb8.toByte(), 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1)
        router.copyInto(control, destinationOffset = 24)

        val error = IcmpErrorQueue.parse(control, ipv6 = true)

        assertTrue(error != null)
        assertTrue(error!!.isTimeExceeded)
        assertTrue("the address is not the unspecified address", error.offenderAddress!!.startsWith("2001"))
    }

    @Test
    fun `a local error origin is ignored`() {
        val control = ByteArray(24)
        control[4] = 4 // SO_EE_ORIGIN_LOCAL, not ICMP
        control[5] = 11
        assertNull("an unrelated error must not become a hop", IcmpErrorQueue.parse(control, ipv6 = false))
        assertNull(IcmpErrorQueue.parse(ByteArray(4), ipv6 = false))
    }

    // ---- Sweep -------------------------------------------------------------------------------

    @Test
    fun `the sweep stops at the destination and reports every hop`() = runBlocking {
        val session = ScriptedSession(
            listOf(
                TracerouteProbeOutcome.Hop("10.0.0.1", 4L),
                TracerouteProbeOutcome.Hop("203.0.113.9", 11L),
                TracerouteProbeOutcome.Destination("93.184.216.34", 18L)
            )
        )
        val engine = TracerouteEngine(sessionFactory = factory(session))

        val result = engine.trace("example.com", family = TracerouteFamily.IPV4)

        assertNull(result.error)
        assertTrue(result.reached)
        assertEquals(3, result.hops.size)
        assertEquals(listOf(1, 2, 3), result.hops.map { it.ttl })
        assertEquals(listOf("10.0.0.1", "203.0.113.9", "93.184.216.34"), result.hops.map { it.address })
        assertEquals(TracerouteHopOutcome.HOP, result.hops[0].outcome)
        assertEquals(TracerouteHopOutcome.DESTINATION, result.hops[2].outcome)
        assertEquals("IPv4", result.familyLabel)
        assertTrue("the socket is closed after the trace", session.closed)
    }

    @Test
    fun `a silent path is a result that explains filtered ICMP`() = runBlocking {
        val session = ScriptedSession(emptyList())
        val engine = TracerouteEngine(sessionFactory = factory(session))

        val result = engine.trace("example.com", maxHops = 5)

        assertNull(result.error)
        assertFalse(result.reached)
        assertEquals(5, result.hops.size)
        assertTrue(result.hops.all { it.outcome == TracerouteHopOutcome.TIMEOUT && it.address == null })
        assertTrue(result.notes.any { it.contains("did not answer within 5 hops") })
        assertTrue(result.notes.any { it.contains("filter ICMP") })
    }

    @Test
    fun `a platform without ICMP sockets says so`() = runBlocking {
        val engine = TracerouteEngine(
            sessionFactory = TracerouteSessionFactory { _, _ ->
                throw TracerouteUnsupportedException("This device does not allow apps to open ICMP sockets.")
            }
        )

        val result = engine.trace("example.com")

        assertTrue(result.hops.isEmpty())
        assertTrue(result.error!!.contains("does not allow apps"))
    }

    @Test
    fun `an unresolvable host opens no socket`() = runBlocking {
        var opened = false
        val engine = TracerouteEngine(
            sessionFactory = TracerouteSessionFactory { _, _ ->
                opened = true
                ScriptedSession(emptyList())
            },
            resolve = { emptyList() }
        )

        val result = engine.trace("no-such-host.invalid")

        assertTrue(result.error!!.contains("Could not resolve"))
        assertFalse("nothing is opened for a name that does not resolve", opened)
    }

    @Test
    fun `asking for IPv6 on a v4-only target explains why`() = runBlocking {
        val engine = TracerouteEngine(sessionFactory = factory(ScriptedSession(emptyList())))

        val result = engine.trace("127.0.0.1", family = TracerouteFamily.IPV6)

        assertTrue(result.error!!.contains("No IPv6 address"))
        assertFalse(result.reached)
    }

    // ---- Fixtures ----------------------------------------------------------------------------

    private fun factory(session: TracerouteSession) = TracerouteSessionFactory { _, _ -> session }

    private class ScriptedSession(
        private val outcomes: List<TracerouteProbeOutcome>
    ) : TracerouteSession {
        var closed = false

        override fun probe(ttl: Int, sequence: Int, timeoutMs: Int): TracerouteProbeOutcome =
            outcomes.getOrElse(ttl - 1) { TracerouteProbeOutcome.Timeout }

        override fun close() {
            closed = true
        }
    }
}
