package com.aistudio.netgate.service.dns

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * Coalescing rules for duplicate concurrent DNS lookups.
 *
 * The contract that matters: one transport run per question per burst, every caller still gets an
 * answer stamped with its own transaction ID, different questions never share, and a failed or
 * slow upstream neither blocks followers forever nor leaks map entries.
 */
class DnsSingleFlightTest {

    private fun query(domain: String = "example.com", qType: Int = 1, txId: Int = 0x1234, edns: Int = 0): ByteArray {
        val dns = ByteArrayOutputStream()
        dns.write((txId ushr 8) and 0xFF)
        dns.write(txId and 0xFF)
        dns.write(0x01); dns.write(0x00)
        dns.write(0x00); dns.write(0x01)
        dns.write(ByteArray(6))
        for (label in domain.split('.').filter { it.isNotEmpty() }) {
            val bytes = label.toByteArray()
            dns.write(bytes.size)
            dns.write(bytes)
        }
        dns.write(0x00)
        dns.write((qType ushr 8) and 0xFF); dns.write(qType and 0xFF)
        dns.write(0x00); dns.write(0x01)
        if (edns > 0) {
            dns.write(0x00) // root name for OPT
            dns.write(0x00); dns.write(41) // OPT
            dns.write(0x10); dns.write(0x00) // advertised size
            dns.write(edns); dns.write(0x00); dns.write(0x00); dns.write(0x00)
        }
        return dns.toByteArray()
    }

    private fun answer(size: Int = 16): ByteArray = ByteArray(size) { 0x22 }

    /** A realistic answer: the upstream copies the query's transaction ID into the response. */
    private fun answered(queryPayload: ByteArray, size: Int = 16): ByteArray =
        answer(size).also { it[0] = queryPayload[0]; it[1] = queryPayload[1] }

    @Test
    fun `concurrent duplicates resolve once`() {
        val flight = DnsSingleFlight()
        val executions = AtomicInteger()
        val ready = CountDownLatch(6)
        val start = CountDownLatch(1)
        val results = arrayOfNulls<DnsUpstreamResponse>(6)
        val threads = (0 until 6).map { index ->
            thread(start = true) {
                val payload = query(txId = 0x5000 + index)
                ready.countDown()
                start.await()
                results[index] = flight.resolve(payload) {
                    executions.incrementAndGet()
                    Thread.sleep(80)
                    DnsUpstreamResponse(payload = answered(payload), label = "Test DoH")
                }
            }
        }
        assertTrue(ready.await(2, TimeUnit.SECONDS))
        start.countDown()
        threads.forEach { it.join(5_000) }

        assertEquals("one upstream run for six duplicates", 1, executions.get())
        results.forEachIndexed { index, result ->
            val payload = result?.payload
            assertEquals("caller $index answered", answer().size, payload?.size)
            assertEquals("txid rebound for caller $index", 0x50, payload!![0].toInt() and 0xFF)
            assertEquals(0x00 + index, payload[1].toInt() and 0xFF)
        }
        assertEquals("no entries left behind", 0, flight.inFlightCount())
    }

    @Test
    fun `different record types do not share`() {
        val flight = DnsSingleFlight()
        val executions = AtomicInteger()
        val start = CountDownLatch(1)
        val threads = listOf(1, 28).map { qType ->
            thread(start = true) {
                start.await()
                flight.resolve(query(qType = qType)) {
                    executions.incrementAndGet()
                    Thread.sleep(60)
                    DnsUpstreamResponse(payload = answer(), label = "Test DoH")
                }
            }
        }
        start.countDown()
        threads.forEach { it.join(5_000) }
        assertEquals(2, executions.get())
    }

    @Test
    fun `differently armed queries do not share`() {
        val flight = DnsSingleFlight()
        val executions = AtomicInteger()
        val start = CountDownLatch(1)
        val threads = listOf(0, 8).map { edns ->
            thread(start = true) {
                start.await()
                flight.resolve(query(edns = edns)) {
                    executions.incrementAndGet()
                    Thread.sleep(60)
                    DnsUpstreamResponse(payload = answer(), label = "Test DoH")
                }
            }
        }
        start.countDown()
        threads.forEach { it.join(5_000) }
        assertEquals("different EDNS options are different questions", 2, executions.get())
    }

    @Test
    fun `different names do not share`() {
        val flight = DnsSingleFlight()
        val executions = AtomicInteger()
        val start = CountDownLatch(1)
        val threads = listOf("one.test", "two.test").map { name ->
            thread(start = true) {
                start.await()
                flight.resolve(query(domain = name)) {
                    executions.incrementAndGet()
                    Thread.sleep(60)
                    DnsUpstreamResponse(payload = answer(), label = "Test DoH")
                }
            }
        }
        start.countDown()
        threads.forEach { it.join(5_000) }
        assertEquals(2, executions.get())
    }

    @Test
    fun `a failed answer is shared inside the burst`() {
        val flight = DnsSingleFlight()
        val executions = AtomicInteger()
        val start = CountDownLatch(1)
        val results = arrayOfNulls<DnsUpstreamResponse>(2)
        val threads = (0 until 2).map { index ->
            thread(start = true) {
                start.await()
                results[index] = flight.resolve(query(txId = 0x6000 + index)) {
                    executions.incrementAndGet()
                    Thread.sleep(60)
                    DnsUpstreamResponse(payload = null, label = "Test UDP")
                }
            }
        }
        start.countDown()
        threads.forEach { it.join(5_000) }
        assertEquals("a dead upstream is not retried per duplicate", 1, executions.get())
        assertNull(results[0]?.payload)
        assertNull(results[1]?.payload)
    }

    @Test
    fun `a throwing leader still releases its followers and the entry`() {
        val flight = DnsSingleFlight()
        val start = CountDownLatch(1)
        val followerResult = arrayOfNulls<DnsUpstreamResponse>(1)
        val leader = thread(start = true) {
            start.await()
            runCatching {
                flight.resolve(query(txId = 0x7000)) {
                    Thread.sleep(60)
                    throw IllegalStateException("transport exploded")
                }
            }
        }
        val follower = thread(start = true) {
            start.await()
            val ownQuery = query(txId = 0x7abc)
            followerResult[0] = flight.resolve(ownQuery) {
                DnsUpstreamResponse(payload = answered(ownQuery), label = "Own attempt")
            }
        }
        start.countDown()
        leader.join(5_000)
        follower.join(5_000)

        assertEquals("followers fall back to their own attempt", "Own attempt", followerResult[0]?.label)
        assertEquals("txid rebound on the fallback path", 0x7a, followerResult[0]!!.payload!![0].toInt() and 0xFF)
        assertEquals(0, flight.inFlightCount())
    }

    @Test
    fun `a slow leader does not hold a follower past its budget`() {
        val flight = DnsSingleFlight(awaitMs = 80)
        val executions = AtomicInteger()
        val start = CountDownLatch(1)
        val results = arrayOfNulls<DnsUpstreamResponse>(2)
        val leader = thread(start = true) {
            start.await()
            results[0] = flight.resolve(query(txId = 0x8000)) {
                executions.incrementAndGet()
                Thread.sleep(600)
                DnsUpstreamResponse(payload = answer(), label = "Slow")
            }
        }
        val follower = thread(start = true) {
            Thread.sleep(20)
            val ownQuery = query(txId = 0x8abc)
            results[1] = flight.resolve(ownQuery) {
                executions.incrementAndGet()
                DnsUpstreamResponse(payload = answered(ownQuery), label = "Own attempt")
            }
        }
        start.countDown()
        leader.join(5_000)
        follower.join(5_000)

        assertEquals(2, executions.get())
        assertEquals("Slow", results[0]?.label)
        assertEquals("Own attempt", results[1]?.label)
        assertEquals(0x8a, results[1]!!.payload!![0].toInt() and 0xFF)
    }

    @Test
    fun `the in-flight map stays bounded`() {
        val flight = DnsSingleFlight(maxInFlight = 1, awaitMs = 50)
        val executions = AtomicInteger()
        val start = CountDownLatch(1)
        val leader = thread(start = true) {
            start.await()
            flight.resolve(query(domain = "first.test", txId = 0x9000)) {
                executions.incrementAndGet()
                Thread.sleep(300)
                DnsUpstreamResponse(payload = answer(), label = "First")
            }
        }
        val second = thread(start = true) {
            Thread.sleep(40)
            flight.resolve(query(domain = "second.test", txId = 0x9abc)) {
                executions.incrementAndGet()
                DnsUpstreamResponse(payload = answer(), label = "Second")
            }
        }
        start.countDown()
        assertTrue("map never exceeds its bound", flight.inFlightCount() <= 1)
        leader.join(5_000)
        second.join(5_000)
        assertEquals(2, executions.get())
        assertEquals(0, flight.inFlightCount())
    }

    @Test
    fun `a payload too short to be DNS bypasses coalescing`() {
        val flight = DnsSingleFlight()
        val executions = AtomicInteger()
        repeat(2) {
            flight.resolve(ByteArray(5)) {
                executions.incrementAndGet()
                DnsUpstreamResponse(payload = answer(), label = "Short")
            }
        }
        assertEquals(2, executions.get())
        assertEquals(0, flight.inFlightCount())
    }

    @Test
    fun `a leader answer is returned unchanged to the leader`() {
        val flight = DnsSingleFlight()
        val payload = answer()
        val leaderPayload = query(txId = 0x0a0b)
        val result = flight.resolve(leaderPayload) {
            DnsUpstreamResponse(payload = payload, label = "Leader", antiPoisonTrips = 1)
        }
        assertArrayEquals("the leader keeps the resolver's own array", payload, result.payload)
        assertEquals("Leader", result.label)
        assertEquals(1, result.antiPoisonTrips)
    }

    @Test
    fun `follower waits are counted with their duration`() {
        val flight = DnsSingleFlight()
        val start = CountDownLatch(1)
        val leaderStarted = CountDownLatch(1)
        val ready = CountDownLatch(3)
        val results = arrayOfNulls<DnsUpstreamResponse>(4)
        val leader = thread(start = true) {
            start.await()
            results[0] = flight.resolve(query(txId = 0xa000)) {
                leaderStarted.countDown()
                Thread.sleep(500)
                DnsUpstreamResponse(payload = answer(), label = "Leader")
            }
        }
        val followers = (0 until 3).map { index ->
            thread(start = true) {
                start.await()
                assertTrue("leader registered the flight", leaderStarted.await(5, TimeUnit.SECONDS))
                ready.countDown()
                val ownQuery = query(txId = 0xa100 + index)
                results[index + 1] = flight.resolve(ownQuery) {
                    DnsUpstreamResponse(payload = answered(ownQuery), label = "Own attempt")
                }
            }
        }
        start.countDown()
        assertTrue("followers reached the flight", ready.await(5, TimeUnit.SECONDS))
        leader.join(10_000)
        followers.forEach { it.join(10_000) }

        val stats = flight.stats()
        assertEquals("three duplicates waited", 3, stats.followerWaits)
        assertEquals("none gave up", 0, stats.followerTimeouts)
        assertTrue("a slow leader makes slow waits", stats.followerSlowWaits >= 1)
        assertTrue("the wait duration is recorded", stats.followerWaitMaxMs >= 50)
        assertTrue("the mean is derived from the total", stats.followerWaitTotalMs >= stats.followerWaitMaxMs)
        assertEquals("no entries left behind", 0, stats.inFlight)
    }

    @Test
    fun `a follower that gives up is counted as a timeout`() {
        val flight = DnsSingleFlight(awaitMs = 80)
        val start = CountDownLatch(1)
        val results = arrayOfNulls<DnsUpstreamResponse>(2)
        val leader = thread(start = true) {
            start.await()
            results[0] = flight.resolve(query(txId = 0xb000)) {
                Thread.sleep(500)
                DnsUpstreamResponse(payload = answer(), label = "Slow")
            }
        }
        val follower = thread(start = true) {
            Thread.sleep(20)
            val ownQuery = query(txId = 0xb100)
            results[1] = flight.resolve(ownQuery) {
                DnsUpstreamResponse(payload = answered(ownQuery), label = "Own attempt")
            }
        }
        start.countDown()
        leader.join(5_000)
        follower.join(5_000)

        val stats = flight.stats()
        assertEquals(1, stats.followerWaits)
        assertEquals("budget exhaustion is visible", 1, stats.followerTimeouts)
        assertEquals("the follower still answered itself", "Own attempt", results[1]?.label)
        assertTrue("the timed wait lasted about the budget", stats.followerWaitMaxMs >= 60)
    }
}
