package com.aistudio.netgate

import com.aistudio.netgate.data.network.LanArpTable
import com.aistudio.netgate.data.network.LanScanTarget
import com.aistudio.netgate.data.network.LanScannerEngine
import com.aistudio.netgate.data.network.LanSubnets
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LanScannerTest {

    private fun target(
        hosts: List<String>,
        gateway: String? = "192.168.1.1"
    ) = LanScanTarget(
        localIp = "192.168.1.2",
        prefixLength = 24,
        subnetLabel = "192.168.1.0/24",
        gatewayIp = gateway,
        hosts = hosts,
        truncated = false
    )

    @Test
    fun `IPv4 subnet maths rejects malformed addresses`() {
        assertNull(LanSubnets.ipv4ToLong("192.168.1"))
        assertNull(LanSubnets.ipv4ToLong("192.168.1.300"))
        assertNull(LanSubnets.ipv4ToLong("1.2.3.4.5"))
        assertEquals(0xC0A80117L, LanSubnets.ipv4ToLong("192.168.1.23"))
        assertEquals("192.168.1.23", LanSubnets.longToIpv4(0xC0A80117L))
    }

    @Test
    fun `a 24 network scans 1 to 254 and skips the local device`() {
        val scanned = LanSubnets.targetFor("192.168.1.23", 24)!!
        assertEquals("192.168.1.0/24", scanned.subnetLabel)
        assertEquals(253, scanned.hosts.size) // 254 usable addresses minus this device
        assertFalse("192.168.1.23" in scanned.hosts)
        assertEquals("192.168.1.1", scanned.hosts.first())
        assertEquals("192.168.1.254", scanned.hosts.last())
        assertFalse(scanned.truncated)
        assertTrue(scanned.notes.isEmpty())
    }

    @Test
    fun `networks wider than a 24 are clipped to the local 24`() {
        val scanned = LanSubnets.targetFor("10.1.5.20", 16)!!
        assertEquals("10.1.5.0/24", scanned.subnetLabel)
        assertEquals(253, scanned.hosts.size)
        assertTrue(scanned.notes.any { "/24" in it })
    }

    @Test
    fun `maxHosts caps the scan and marks it truncated`() {
        val scanned = LanSubnets.targetFor("192.168.1.2", 24, maxHosts = 10)!!
        assertEquals(10, scanned.hosts.size)
        assertTrue(scanned.truncated)
        assertTrue(scanned.notes.any { "capped at 10" in it })
    }

    @Test
    fun `scan lists only answering hosts with mac hostname and gateway flag`() = runTest {
        val lookups = java.util.concurrent.atomic.AtomicInteger(0)
        val engine = LanScannerEngine(
            probe = { ip ->
                when (ip) {
                    "192.168.1.1" -> "TCP 80"
                    "192.168.1.5" -> "ICMP"
                    else -> null
                }
            },
            neighborTable = { mapOf("192.168.1.1" to "aa:bb:cc:dd:ee:ff") },
            hostnameLookup = { ip ->
                lookups.incrementAndGet()
                if (ip == "192.168.1.1") "router.lan" else null
            },
            dispatcher = StandardTestDispatcher(testScheduler),
            nowMs = { 0L }
        )

        val result = engine.scan(target(listOf("192.168.1.1", "192.168.1.3", "192.168.1.5")))

        assertEquals(listOf("192.168.1.1", "192.168.1.5"), result.devices.map { it.ip })
        assertEquals(2, result.reachableCount)
        assertEquals(3, result.probedHosts)
        assertEquals("aa:bb:cc:dd:ee:ff", result.devices[0].mac)
        assertEquals("router.lan", result.devices[0].hostname)
        assertTrue(result.devices[0].isGateway)
        assertEquals("TCP 80", result.devices[0].method)
        assertNull(result.devices[1].mac)
        assertEquals(2, lookups.get()) // hostnames are only resolved for hosts that answered
        assertTrue(result.notes.any { "Only devices that answered" in it })
    }

    @Test
    fun `includeUnreachable keeps silent hosts marked unreachable`() = runTest {
        val engine = LanScannerEngine(
            probe = { ip -> if (ip == "192.168.1.1") "ICMP" else null },
            neighborTable = { emptyMap() },
            nowMs = { 0L }
        )

        val result = engine.scan(
            target = target(listOf("192.168.1.1", "192.168.1.9")),
            includeUnreachable = true
        )

        assertEquals(2, result.devices.size)
        assertTrue(result.devices[0].reachable)
        assertFalse(result.devices[1].reachable)
        assertTrue(result.notes.any { "Android 10+" in it })
    }

    @Test
    fun `progress reports the final scanned count`() = runTest {
        val engine = LanScannerEngine(
            probe = { "ICMP" },
            hostnameLookup = { null },
            dispatcher = StandardTestDispatcher(testScheduler),
            nowMs = { 0L }
        )
        val seen = mutableListOf<Pair<Int, Int>>()

        engine.scan(target(listOf("192.168.1.1", "192.168.1.3", "192.168.1.4"))) { done, total ->
            seen += done to total
        }

        assertEquals(3, seen.size)
        assertEquals(3 to 3, seen.last())
    }

    @Test
    fun `a slow probe is cut off by the per-host deadline`() = runTest {
        val engine = LanScannerEngine(
            probe = { delay(5_000); "ICMP" },
            neighborTable = { emptyMap() },
            perHostTimeoutMs = 50,
            dispatcher = StandardTestDispatcher(testScheduler),
            nowMs = { 0L }
        )

        val result = engine.scan(target(listOf("192.168.1.1")))

        assertTrue(result.devices.isEmpty())
        assertEquals(0, result.reachableCount)
    }

    @Test
    fun `cancelling a scan stops further probes`() = runTest {
        var probes = 0
        val engine = LanScannerEngine(
            probe = { probes++; delay(1_000); null },
            dispatcher = StandardTestDispatcher(testScheduler),
            concurrency = 4,
            nowMs = { 0L }
        )
        val hosts = (1..20).map { "192.168.1.$it" }

        val job = launch { engine.scan(target(hosts)) }
        advanceTimeBy(10)
        assertEquals(4, probes)

        job.cancelAndJoin()
        advanceTimeBy(5_000)

        assertEquals(4, probes)
        assertTrue(job.isCancelled)
    }

    @Test
    fun `ip neigh output yields only usable IPv4 entries`() {
        val parsed = LanArpTable.parseIpNeigh(
            """
            192.168.1.1 dev wlan0 lladdr AA:BB:CC:DD:EE:FF REACHABLE
            192.168.1.2 dev wlan0  FAILED
            192.168.1.3 dev wlan0 lladdr 11:22:33:44:55:66 STALE
            fe80::1 dev wlan0 lladdr 22:33:44:55:66:77 router
            """.trimIndent()
        )

        assertEquals(
            mapOf(
                "192.168.1.1" to "aa:bb:cc:dd:ee:ff",
                "192.168.1.3" to "11:22:33:44:55:66"
            ),
            parsed
        )
    }

    @Test
    fun `proc net arp keeps only complete entries`() {
        val parsed = LanArpTable.parseProcNetArp(
            """
            IP address       HW type     Flags       HW address            Mask     Device
            192.168.1.1      0x1         0x2         AA:BB:CC:DD:EE:FF     *        wlan0
            192.168.1.2      0x1         0x0         00:00:00:00:00:00     *        wlan0
            """.trimIndent()
        )

        assertEquals(mapOf("192.168.1.1" to "aa:bb:cc:dd:ee:ff"), parsed)
    }
}
