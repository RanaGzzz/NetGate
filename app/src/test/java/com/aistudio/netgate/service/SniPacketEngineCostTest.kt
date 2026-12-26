package com.aistudio.netgate.service

import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

/**
 * Phase 8.5.1 baseline and Phase 8.5.2 after measurements for the SNI inspection and flow-state
 * components, plus correctness tests for the Phase 8.5.2 optimizations.
 *
 * These are JVM unit-test measurements on the host, not Android VPN throughput or battery
 * measurements. The VPN loops themselves need Android TUN and binder access and a physical
 * device, so they are not invoked here; instead the exact helper calls made by
 * `runDnsProxyLoop` for a TCP packet are timed as a "packet-path observation" sequence. The
 * legacy sequence helper keeps the pre-8.5.2 two-parse call order so before/after numbers can be
 * compared on the same machine in one run.
 *
 * Each measurement runs warm-up iterations, then several measured rounds, and reports the best
 * (lowest) per-operation time with the allocation per operation from that same round. Numbers
 * are printed for the record; assertions cover correctness and structural facts only.
 * Allocation counters come from the JVM [ThreadMXBean]; when unavailable they are reported as
 * n/a and allocation assertions are skipped.
 */
class SniPacketEngineCostTest {

    private val allocationBean: ThreadMXBean? =
        (ManagementFactory.getThreadMXBean() as? ThreadMXBean)

    private fun allocatedBytes(): Long =
        allocationBean?.getCurrentThreadAllocatedBytes() ?: -1L

    @Volatile
    private var sink: Any? = null

    @Volatile
    private var intSink: Int = 0

    private data class Stats(
        val nsPerOp: Double,
        val bytesPerOp: Double,
        val minBytesPerOp: Double = Double.NaN,
        val maxBytesPerOp: Double = Double.NaN
    )

    private fun measure(
        label: String,
        iterations: Int,
        rounds: Int = 3,
        warmup: Int = maxOf(iterations / 10, 10),
        block: () -> Unit
    ): Stats {
        repeat(warmup) { block() }
        var bestNs = Double.MAX_VALUE
        val roundBytes = mutableListOf<Double>()
        repeat(rounds) {
            val beforeBytes = allocatedBytes()
            val start = System.nanoTime()
            repeat(iterations) { block() }
            val elapsed = System.nanoTime() - start
            val afterBytes = allocatedBytes()
            val nsPerOp = elapsed.toDouble() / iterations
            if (nsPerOp < bestNs) bestNs = nsPerOp
            if (beforeBytes >= 0L && afterBytes >= 0L) {
                roundBytes.add((afterBytes - beforeBytes).toDouble() / iterations)
            }
        }
        val medianBytes = median(roundBytes)
        val minBytes = roundBytes.minOrNull() ?: Double.NaN
        val maxBytes = roundBytes.maxOrNull() ?: Double.NaN
        val stats = Stats(bestNs, medianBytes, minBytes, maxBytes)
        report(label, stats, iterations, rounds, roundBytes)
        return stats
    }

    private fun report(label: String, stats: Stats, iterations: Int, rounds: Int, samples: List<Double>) {
        val median = if (stats.bytesPerOp.isNaN()) "n/a" else "%.1f B/op".format(stats.bytesPerOp)
        val min = if (stats.minBytesPerOp.isNaN()) "n/a" else "%.1f".format(stats.minBytesPerOp)
        val max = if (stats.maxBytesPerOp.isNaN()) "n/a" else "%.1f".format(stats.maxBytesPerOp)
        println(
            "sni-cost %-58s %9.2f us/op  median=%s (min=%s max=%s) B/op  (%d iters/round x%d, best time, median allocation)"
                .format(label, stats.nsPerOp / 1_000.0, median, min, max, iterations, rounds)
        )
    }

    private fun median(values: List<Double>): Double {
        if (values.isEmpty()) return Double.NaN
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 0) (sorted[mid - 1] + sorted[mid]) / 2.0 else sorted[mid]
    }

    @After
    fun tearDown() {
        TlsSniInspector.clearFlowStates()
    }

    private val snapshot = AdBlockMatcherSnapshot(
        blockedDomains = setOf("blocked.example.test"),
        exceptionDomains = emptySet()
    )

    private val appSnapshot = AdBlockMatcherSnapshot(
        blockedDomains = setOf("blocked.example.test"),
        exceptionDomains = emptySet(),
        customAppAllowedDomains = mapOf("com.example.app" to setOf("blocked.example.test")),
        customAppBlockedDomains = mapOf("com.example.app" to mapOf("app-block.example.test" to "1"))
    )

    private val ordinaryTcp1400 = buildIpv4TcpPacket(
        payload = ByteArray(1360) { 'G'.code.toByte() },
        srcPort = 40000
    )
    private val tlsAppData1400 = buildIpv4TcpPacket(
        payload = ByteArray(1360).also { it[0] = 0x17 },
        srcPort = 40001
    )
    private val ackOnly40 = buildIpv4TcpPacket(ByteArray(0), srcPort = 40002, flags = 0x10)
    private val allowedHello = buildIpv4TcpPacket(buildClientHello("allowed.example.test"), srcPort = 40003)
    private val blockedHello = buildIpv4TcpPacket(buildClientHello("blocked.example.test"), srcPort = 40004)
    private val appBlockedHello = buildIpv4TcpPacket(buildClientHello("app-block.example.test"), srcPort = 40005)
    private val essentialHello = buildIpv4TcpPacket(buildClientHello("accounts.google.com"), srcPort = 40006)
    private val noSniHello = buildIpv4TcpPacket(buildClientHello("ignored.example.test", includeSni = false), srcPort = 40007)

    // ---------------------------------------------------------------- individual helpers

    @Test
    fun `inspectPacket cost by packet type`() {
        TlsSniInspector.clearFlowStates()
        val cases = listOf(
            "ordinary non-TLS TCP 1400 B" to ordinaryTcp1400,
            "TLS app-data TCP 1400 B" to tlsAppData1400,
            "ACK-only TCP 40 B" to ackOnly40,
            "allowed ClientHello" to allowedHello,
            "blocked ClientHello" to blockedHello
        )
        for ((label, packet) in cases) {
            val inspection = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot)
            val expected = when (label) {
                "allowed ClientHello" -> TlsSniInspectionStatus.ALLOWED
                "blocked ClientHello" -> TlsSniInspectionStatus.BLOCKED
                else -> TlsSniInspectionStatus.NOT_TLS
            }
            assertEquals("status for $label", expected, inspection.status)
            measure("inspectPacket: $label", iterations = 20_000) {
                sink = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot)
            }
        }
    }

    @Test
    fun `flowKey cost is independent of TCP payload size`() {
        val cases = listOf(
            "ordinary non-TLS TCP 1400 B" to ordinaryTcp1400,
            "ACK-only TCP 40 B" to ackOnly40,
            "allowed ClientHello" to allowedHello,
            "blocked ClientHello" to blockedHello
        )
        var smallBytes = Double.NaN
        var largeBytes = Double.NaN
        for ((label, packet) in cases) {
            val key = TlsSniInspector.flowKey(packet, packet.size)
            assertNotNull("flowKey for $label", key)
            val stats = measure("flowKey: $label", iterations = 20_000) {
                sink = TlsSniInspector.flowKey(packet, packet.size)
            }
            if (label.startsWith("ordinary non-TLS")) largeBytes = stats.bytesPerOp
            if (label.startsWith("ACK-only")) smallBytes = stats.bytesPerOp
        }
        val header = IpHeaderView()
        assertTrue(TunPacketInspector.parseIpHeader(ordinaryTcp1400, ordinaryTcp1400.size, header))
        measure("flowKey with parsed header: ordinary non-TLS 1400 B", iterations = 20_000) {
            sink = TlsSniInspector.flowKey(ordinaryTcp1400, ordinaryTcp1400.size, header)
        }

        assertEquals(
            TlsSniInspector.flowKey(ordinaryTcp1400, ordinaryTcp1400.size),
            TlsSniInspector.flowKey(ordinaryTcp1400, ordinaryTcp1400.size, header)
        )
        if (!smallBytes.isNaN() && !largeBytes.isNaN()) {
            // Phase 8.5.2 removes the TCP segment copy, so payload size no longer changes allocation.
            assertTrue(
                "flowKey allocation must not grow with TCP payload size (40 B packet=$smallBytes B, 1400 B packet=$largeBytes B)",
                abs(largeBytes - smallBytes) < 200.0
            )
            assertTrue(
                "flowKey allocation must be small (measured $largeBytes B for a 1400 B packet)",
                largeBytes < 1_200.0
            )
        }
    }

    @Test
    fun `legacy duplicate parse cost versus single parse plus re-evaluate`() {
        val host = TlsSniInspector.extractSni(blockedHello, blockedHello.size)
        assertEquals("blocked.example.test", host)
        val inspection = TlsSniInspector.inspectPacket(blockedHello, blockedHello.size, snapshot = snapshot)
        assertEquals(TlsSniInspectionStatus.BLOCKED, inspection.status)

        // extractSni is an inspect with snapshot = null, so it parses the packet but never blocks.
        val around = measure("extractSni alone: blocked ClientHello", iterations = 20_000) {
            sink = TlsSniInspector.extractSni(blockedHello, blockedHello.size)
        }
        val inspect = measure("inspectPacket alone: blocked ClientHello", iterations = 20_000) {
            sink = TlsSniInspector.inspectPacket(blockedHello, blockedHello.size, snapshot = snapshot)
        }
        val both = measure("legacy extractSni + inspectPacket: blocked ClientHello", iterations = 20_000) {
            val extracted = TlsSniInspector.extractSni(blockedHello, blockedHello.size)
            val result = TlsSniInspector.inspectPacket(blockedHello, blockedHello.size, snapshot = snapshot)
            sink = if (extracted != null) result else null
        }
        val single = measure("optimized parse + match(no app): blocked ClientHello", iterations = 20_000) {
            val parsed = TlsSniInspector.parseSniPacket(blockedHello, blockedHello.size)
            sink = TlsSniInspector.completeInspection(parsed, snapshot = snapshot)
        }
        val legacyApp = measure("direct inspectPacket(appPackage): app-blocked ClientHello", iterations = 20_000) {
            sink = TlsSniInspector.inspectPacket(
                appBlockedHello,
                appBlockedHello.size,
                snapshot = appSnapshot,
                appPackage = "com.example.app"
            )
        }
        val optimizedApp = measure("optimized parse + match(exact app): app-blocked", iterations = 20_000) {
            val parsed = TlsSniInspector.parseSniPacket(appBlockedHello, appBlockedHello.size)
            sink = TlsSniInspector.completeInspection(
                parsed,
                snapshot = appSnapshot,
                appPackage = "com.example.app"
            )
        }

        val appBase = TlsSniInspector.inspectPacket(appBlockedHello, appBlockedHello.size, snapshot = appSnapshot)
        val appReevaluated = TlsSniInspector.reEvaluateWithAppPackage(
            appBase,
            "com.example.app",
            snapshot = appSnapshot
        )
        assertEquals("app-specific block must still apply", TlsSniInspectionStatus.BLOCKED, appReevaluated.status)
        assertEquals(TlsSniInspectionStatus.ALLOWED, appBase.status)
        val parsedApp = TlsSniInspector.parseSniPacket(appBlockedHello, appBlockedHello.size)
        val completedApp = TlsSniInspector.completeInspection(
            parsedApp,
            snapshot = appSnapshot,
            appPackage = "com.example.app"
        )
        assertInspectionEquivalent("parse + complete app-specific", appReevaluated, completedApp)
        println(
            "sni-cost duplicate-parse summary: extractSni=%.2f us (%s), inspectPacket=%.2f us (%s), legacy-both=%.2f us (%s), optimized-single=%.2f us (%s), direct-app=%.2f us (%s), optimized-app=%.2f us (%s)"
                .format(
                    around.nsPerOp / 1_000.0, formatBytes(around.bytesPerOp),
                    inspect.nsPerOp / 1_000.0, formatBytes(inspect.bytesPerOp),
                    both.nsPerOp / 1_000.0, formatBytes(both.bytesPerOp),
                    single.nsPerOp / 1_000.0, formatBytes(single.bytesPerOp),
                    legacyApp.nsPerOp / 1_000.0, formatBytes(legacyApp.bytesPerOp),
                    optimizedApp.nsPerOp / 1_000.0, formatBytes(optimizedApp.bytesPerOp)
                )
        )
        // Timing assertions are avoided here: best-of-round timings are noisy on a shared host.
        // Allocation from the minimum round is stable enough for structural checks with a margin.
        if (!both.bytesPerOp.isNaN() && !single.bytesPerOp.isNaN()) {
            assertTrue(
                "single parse must allocate less than the legacy double parse (single=${single.bytesPerOp}, both=${both.bytesPerOp})",
                single.bytesPerOp + 200.0 < both.bytesPerOp
            )
        }
        if (!legacyApp.bytesPerOp.isNaN() && !optimizedApp.bytesPerOp.isNaN()) {
            assertTrue(
                "parse + match with app rules must not allocate more than direct inspect (direct=${legacyApp.bytesPerOp}, optimized=${optimizedApp.bytesPerOp})",
                optimizedApp.bytesPerOp <= legacyApp.bytesPerOp + 200.0
            )
        }
    }

    @Test
    fun `flow state helper cost by case`() {
        TlsSniInspector.clearFlowStates()
        val now = 1_000_000L
        val blockedInspection = TlsSniInspector.inspectPacket(blockedHello, blockedHello.size, snapshot = snapshot)
        val blockedKey = TlsSniInspector.flowKey(blockedHello, blockedHello.size)!!
        assertEquals(TlsSniInspectionStatus.BLOCKED, blockedInspection.status)
        assertTrue(TlsSniInspector.tryEmitSniDiagnostic(blockedKey, blockedInspection, nowMillis = now))
        assertTrue(TlsSniInspector.tryEmitDiagnostic(blockedKey, blockedInspection, nowMillis = now))
        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(blockedKey, nowMillis = now))

        val notTlsInspection = TlsSniInspector.inspectPacket(ackOnly40, ackOnly40.size, snapshot = snapshot)
        assertEquals(TlsSniInspectionStatus.NOT_TLS, notTlsInspection.status)
        val notTlsKey = TlsSniInspector.flowKey(ackOnly40, ackOnly40.size)!!
        assertFalse(TlsSniInspector.tryEmitSniDiagnostic(notTlsKey, notTlsInspection, nowMillis = now))

        val missingKey = TlsSniFlowKey("10.9.9.9", "1.1.1.1", 55555, 443)

        val allowedInspection = TlsSniInspector.inspectPacket(allowedHello, allowedHello.size, snapshot = snapshot)
        assertEquals(TlsSniInspectionStatus.ALLOWED, allowedInspection.status)
        val freshKeys = List(1_200) { i ->
            TlsSniFlowKey("10.0.0.1", "93.184.216.34", 45000 + i, 443)
        }
        val freshIndex = AtomicInteger(0)

        measure("tryEmitSniDiagnostic: repeated blocked flow hit", iterations = 20_000) {
            sink = TlsSniInspector.tryEmitSniDiagnostic(blockedKey, blockedInspection, nowMillis = now)
        }
        measure("tryEmitSniDiagnostic: new NOT_TLS flow (no insert)", iterations = 20_000) {
            sink = TlsSniInspector.tryEmitSniDiagnostic(notTlsKey, notTlsInspection, nowMillis = now)
        }
        measure("tryEmitSniDiagnostic: new allowed flow insert", iterations = 300) {
            sink = TlsSniInspector.tryEmitSniDiagnostic(
                freshKeys[freshIndex.getAndIncrement()],
                allowedInspection,
                nowMillis = now
            )
        }
        // Remove the freshly inserted allowed flows so the blocked flow remains confirmed.
        TlsSniInspector.clearFlowStates()
        assertTrue(TlsSniInspector.tryEmitSniDiagnostic(blockedKey, blockedInspection, nowMillis = now))
        assertTrue(TlsSniInspector.tryEmitDiagnostic(blockedKey, blockedInspection, nowMillis = now))

        measure("tryEmitDiagnostic: repeated blocked flow hit", iterations = 20_000) {
            sink = TlsSniInspector.tryEmitDiagnostic(blockedKey, blockedInspection, nowMillis = now)
        }
        measure("isConfirmedBlockedFlow: confirmed flow hit", iterations = 20_000) {
            sink = TlsSniInspector.isConfirmedBlockedFlow(blockedKey, nowMillis = now)
        }
        measure("isConfirmedBlockedFlow: absent flow miss", iterations = 20_000) {
            sink = TlsSniInspector.isConfirmedBlockedFlow(missingKey, nowMillis = now)
        }

        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(blockedKey, nowMillis = now))
        assertFalse(TlsSniInspector.isConfirmedBlockedFlow(notTlsKey, nowMillis = now))
        assertEquals("NOT_TLS must not create a flow state", 1, TlsSniInspector.flowStateCount())
    }

    // ---------------------------------------------------------------- correctness of optimizations

    @Test
    fun `flowKey identifies IPv4 and IPv6 flows exactly`() {
        // Exact identity: same dotted-decimal / dotted-byte address strings as before.
        val v4Key = TlsSniInspector.flowKey(ordinaryTcp1400, ordinaryTcp1400.size)!!
        assertEquals(
            TlsSniFlowKey("10.0.0.1", "93.184.216.34", 40000, 443),
            v4Key
        )
        val v6Packet = buildIpv6TcpPacket(ByteArray(0), srcPort = 40000)
        val v6Key = TlsSniInspector.flowKey(v6Packet, v6Packet.size)!!
        val expectedV6 = TlsSniFlowKey(
            srcIp = (0 until 16).joinToString(".") { "32" },
            dstIp = (0 until 16).joinToString(".") { "38" },
            srcPort = 40000,
            dstPort = 443
        )
        assertEquals(expectedV6, v6Key)

        // Header overload must match the 2-arg call for IPv4, IPv4 with options and IPv6.
        val v4Header = IpHeaderView()
        assertTrue(TunPacketInspector.parseIpHeader(ordinaryTcp1400, ordinaryTcp1400.size, v4Header))
        assertEquals(v4Key, TlsSniInspector.flowKey(ordinaryTcp1400, ordinaryTcp1400.size, v4Header))

        val withOptions = buildIpv4TcpPacket(
            payload = ByteArray(0),
            srcPort = 40000,
            ipOptions = byteArrayOf(0x01, 0x01, 0x01, 0x01)
        )
        val optionsHeader = IpHeaderView()
        assertTrue(TunPacketInspector.parseIpHeader(withOptions, withOptions.size, optionsHeader))
        assertEquals(v4Key, TlsSniInspector.flowKey(withOptions, withOptions.size))
        assertEquals(v4Key, TlsSniInspector.flowKey(withOptions, withOptions.size, optionsHeader))

        val v6Header = IpHeaderView()
        assertTrue(TunPacketInspector.parseIpHeader(v6Packet, v6Packet.size, v6Header))
        assertEquals(v6Key, TlsSniInspector.flowKey(v6Packet, v6Packet.size, v6Header))

        // Flow separation: different source port, destination port, source IP, destination IP.
        val v4OtherPort = buildIpv4TcpPacket(ByteArray(0), srcPort = 40001)
        val v4OtherDstPort = buildIpv4TcpPacket(ByteArray(0), srcPort = 40000, dstPort = 8443)
        val v4OtherSrcIp = byteArrayOf(10, 0, 0, 2)
        val v4OtherSrc = buildIpv4TcpPacket(ByteArray(0), srcPort = 40000, srcIp = v4OtherSrcIp)
        val v4OtherDst = buildIpv4TcpPacket(
            ByteArray(0),
            srcPort = 40000,
            dstIp = byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 35)
        )
        assertNotEquals(v4Key, TlsSniInspector.flowKey(v4OtherPort, v4OtherPort.size))
        assertNotEquals(v4Key, TlsSniInspector.flowKey(v4OtherDstPort, v4OtherDstPort.size))
        assertNotEquals(v4Key, TlsSniInspector.flowKey(v4OtherSrc, v4OtherSrc.size))
        assertNotEquals(v4Key, TlsSniInspector.flowKey(v4OtherDst, v4OtherDst.size))

        val v6OtherPort = buildIpv6TcpPacket(ByteArray(0), srcPort = 40001)
        val v6OtherDst = buildIpv6TcpPacket(ByteArray(0), srcPort = 40000, dstIp = ByteArray(16) { 0x27 })
        assertNotEquals(v6Key, TlsSniInspector.flowKey(v6OtherPort, v6OtherPort.size))
        assertNotEquals(v6Key, TlsSniInspector.flowKey(v6OtherDst, v6OtherDst.size))
        assertNotEquals("IPv4 and IPv6 flows must stay separate", v4Key, v6Key)

        // Invalid or short packets still produce no key.
        assertNull(TlsSniInspector.flowKey(ByteArray(10), 10))
        val shortTcp = buildIpv4TcpPacket(ByteArray(0), srcPort = 40000).copyOf(22)
        assertNull(TlsSniInspector.flowKey(shortTcp, shortTcp.size))
    }

    @Test
    fun `re-evaluated inspection equals direct app-package inspection`() {
        val packets = listOf(
            "allowed" to allowedHello,
            "blocked" to blockedHello,
            "app-blocked" to appBlockedHello,
            "essential" to essentialHello,
            "no-sni" to noSniHello,
            "not-tls" to ackOnly40
        )
        for ((label, packet) in packets) {
            for (snap in listOf(snapshot, appSnapshot)) {
                for (appPackage in listOf(null, "com.example.app", "com.other.app")) {
                    val expected = TlsSniInspector.inspectPacket(
                        packet,
                        packet.size,
                        snapshot = snap,
                        appPackage = appPackage
                    )
                    val base = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snap)
                    val actual = TlsSniInspector.reEvaluateWithAppPackage(
                        base,
                        appPackage,
                        snapshot = snap
                    )
                    assertInspectionEquivalent("$label app=$appPackage", expected, actual)
                }
            }
        }

        // Direct blockedDomains / exceptionDomains arguments keep the same precedence.
        val expectedBlocked = TlsSniInspector.inspectPacket(
            blockedHello,
            blockedHello.size,
            snapshot = snapshot,
            blockedDomains = setOf("blocked.example.test"),
            appPackage = "com.example.app"
        )
        val baseDirect = TlsSniInspector.inspectPacket(
            blockedHello,
            blockedHello.size,
            snapshot = snapshot,
            blockedDomains = setOf("blocked.example.test")
        )
        val actualDirect = TlsSniInspector.reEvaluateWithAppPackage(
            baseDirect,
            "com.example.app",
            snapshot = snapshot,
            blockedDomains = setOf("blocked.example.test")
        )
        assertInspectionEquivalent("direct blockedDomains", expectedBlocked, actualDirect)

        val expectedException = TlsSniInspector.inspectPacket(
            blockedHello,
            blockedHello.size,
            snapshot = snapshot,
            blockedDomains = setOf("blocked.example.test"),
            exceptionDomains = setOf("blocked.example.test"),
            appPackage = "com.example.app"
        )
        val baseException = TlsSniInspector.inspectPacket(
            blockedHello,
            blockedHello.size,
            snapshot = snapshot,
            blockedDomains = setOf("blocked.example.test"),
            exceptionDomains = setOf("blocked.example.test")
        )
        val actualException = TlsSniInspector.reEvaluateWithAppPackage(
            baseException,
            "com.example.app",
            snapshot = snapshot,
            blockedDomains = setOf("blocked.example.test"),
            exceptionDomains = setOf("blocked.example.test")
        )
        assertInspectionEquivalent("direct exceptionDomains", expectedException, actualException)
        assertEquals(TlsSniInspectionStatus.ALLOWED, actualException.status)

        // A null app package returns the same object (no extra work).
        val base = TlsSniInspector.inspectPacket(blockedHello, blockedHello.size, snapshot = snapshot)
        val same = TlsSniInspector.reEvaluateWithAppPackage(base, null, snapshot = snapshot)
        assertTrue("null app package must return the parsed inspection unchanged", same === base)
    }

    @Test
    fun `ordinary non-tls tcp does not create flow state and later clienthello still inspects`() {
        val now = 4_000_000L
        for (packet in listOf(ackOnly40, ordinaryTcp1400, tlsAppData1400)) {
            TlsSniInspector.clearFlowStates()
            val inspection = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot)
            assertEquals(TlsSniInspectionStatus.NOT_TLS, inspection.status)
            assertEquals("inspection alone must not create flow state", 0, TlsSniInspector.flowStateCount())

            val key = TlsSniInspector.flowKey(packet, packet.size)!!
            assertFalse(TlsSniInspector.tryEmitSniDiagnostic(key, inspection, nowMillis = now))
            assertEquals("ordinary NOT_TLS must not consume a flow-state slot", 0, TlsSniInspector.flowStateCount())
            assertFalse(TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = now))
        }

        // A later eligible ClientHello on the same flow still creates state and blocks.
        TlsSniInspector.clearFlowStates()
        val srcPort = 42100
        val ack = buildIpv4TcpPacket(ByteArray(0), srcPort = srcPort, flags = 0x10)
        val clientHello = buildIpv4TcpPacket(buildClientHello("blocked.example.test"), srcPort = srcPort)
        val ackInspection = TlsSniInspector.inspectPacket(ack, ack.size, snapshot = snapshot)
        val ackKey = TlsSniInspector.flowKey(ack, ack.size)!!
        assertFalse(TlsSniInspector.tryEmitSniDiagnostic(ackKey, ackInspection, nowMillis = now))
        assertEquals(0, TlsSniInspector.flowStateCount())

        val helloInspection = TlsSniInspector.inspectPacket(clientHello, clientHello.size, snapshot = snapshot)
        assertEquals(TlsSniInspectionStatus.BLOCKED, helloInspection.status)
        assertEquals(ackKey, TlsSniInspector.flowKey(clientHello, clientHello.size))
        assertTrue(TlsSniInspector.tryEmitSniDiagnostic(ackKey, helloInspection, nowMillis = now))
        assertTrue(TlsSniInspector.tryEmitDiagnostic(ackKey, helloInspection, nowMillis = now))
        assertEquals(1, TlsSniInspector.flowStateCount())
        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(ackKey, nowMillis = now + 1L))
    }

    @Test
    fun `confirmed blocked flow suppresses ack fin and retransmitted clienthello`() {
        val now = 4_500_000L
        TlsSniInspector.clearFlowStates()
        val blockedInspection = TlsSniInspector.inspectPacket(blockedHello, blockedHello.size, snapshot = snapshot)
        val key = TlsSniInspector.flowKey(blockedHello, blockedHello.size)!!
        assertEquals(TlsSniInspectionStatus.BLOCKED, blockedInspection.status)
        assertTrue(TlsSniInspector.tryEmitSniDiagnostic(key, blockedInspection, nowMillis = now))
        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, blockedInspection, nowMillis = now))
        assertEquals(1, TlsSniInspector.flowStateCount())

        val ack = buildIpv4TcpPacket(ByteArray(0), srcPort = 40004, flags = 0x10)
        val fin = buildIpv4TcpPacket(ByteArray(0), srcPort = 40004, flags = 0x11)
        for (packet in listOf(ack, fin, blockedHello)) {
            val inspection = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot)
            TlsSniInspector.tryEmitSniDiagnostic(key, inspection, nowMillis = now + 1L)
            if (inspection.status == TlsSniInspectionStatus.BLOCKED) {
                assertFalse(
                    "retransmitted blocked ClientHello must not enforce twice",
                    TlsSniInspector.tryEmitDiagnostic(key, inspection, nowMillis = now + 1L)
                )
            } else {
                assertTrue(
                    "follow-up ${inspection.status} packet must stay suppressed",
                    TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = now + 1L)
                )
            }
            assertEquals(1, TlsSniInspector.flowStateCount())
        }
        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = now + 2L))
    }

    // ---------------------------------------------------------------- flow-state capacity / expiry

    @Test
    fun `flow state cost at maximum capacity`() {
        val now = 2_000_000L
        fillBlockedFlows(now)
        assertEquals(TlsSniInspector.MAX_FLOW_STATES, TlsSniInspector.flowStateCount())

        val hitKey = keyFor(0)
        val hitNow = now + 10L
        val insertNow = now + 5L
        val missingKey = TlsSniFlowKey("10.9.9.9", "1.1.1.1", 55555, 443)
        // Refresh the hit flow so inserts at full capacity evict older filled flows, not this one.
        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(hitKey, nowMillis = hitNow))
        assertFalse(TlsSniInspector.isConfirmedBlockedFlow(missingKey, nowMillis = hitNow))

        val allowedInspection = TlsSniInspector.inspectPacket(allowedHello, allowedHello.size, snapshot = snapshot)
        val insertKeys = List(600) { i ->
            TlsSniFlowKey("10.0.0.1", "93.184.216.34", 50000 + i, 443)
        }
        val insertIndex = AtomicInteger(0)

        measure("isConfirmedBlockedFlow: hit at full capacity (1024 flows)", iterations = 3_000) {
            sink = TlsSniInspector.isConfirmedBlockedFlow(hitKey, nowMillis = hitNow)
        }
        measure("isConfirmedBlockedFlow: miss at full capacity (1024 flows)", iterations = 3_000) {
            sink = TlsSniInspector.isConfirmedBlockedFlow(missingKey, nowMillis = hitNow)
        }
        measure("tryEmitSniDiagnostic: new flow insert at full capacity", iterations = 150) {
            sink = TlsSniInspector.tryEmitSniDiagnostic(
                insertKeys[insertIndex.getAndIncrement() % insertKeys.size],
                allowedInspection,
                nowMillis = insertNow
            )
        }
        assertEquals(TlsSniInspector.MAX_FLOW_STATES, TlsSniInspector.flowStateCount())
        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(hitKey, nowMillis = now + 20L))

        // Expiry over a full map removes every stale entry in one pass.
        val expiryNow = now + TlsSniInspector.FLOW_EXPIRY_MILLIS + 1L
        // Warm up the expiry path (JIT compilation, map growth) before timing it.
        repeat(3) {
            fillBlockedFlows(now)
            TlsSniInspector.expireFlows(expiryNow)
            assertEquals(0, TlsSniInspector.flowStateCount())
        }
        val expirySamples = mutableListOf<Long>()
        repeat(12) {
            fillBlockedFlows(now)
            assertEquals(TlsSniInspector.MAX_FLOW_STATES, TlsSniInspector.flowStateCount())
            val start = System.nanoTime()
            TlsSniInspector.expireFlows(expiryNow)
            expirySamples.add(System.nanoTime() - start)
            assertEquals(0, TlsSniInspector.flowStateCount())
        }
        val sortedExpiry = expirySamples.sorted()
        println(
            "sni-cost %-58s %9.2f us/op  %12s  (1024 stale entries removed, min/median/max of 12 after warmup: %.1f / %.1f / %.1f us)"
                .format(
                    "expireFlows: full map clear",
                    sortedExpiry.first() / 1_000.0,
                    "n/a",
                    sortedExpiry.first() / 1_000.0,
                    sortedExpiry[sortedExpiry.size / 2] / 1_000.0,
                    sortedExpiry.last() / 1_000.0
                )
        )
    }

    @Test
    fun `capacity eviction removes the oldest last-seen flow`() {
        val now = 2_500_000L
        fillBlockedFlows(now, stepMillis = 1L)
        assertEquals(TlsSniInspector.MAX_FLOW_STATES, TlsSniInspector.flowStateCount())
        val insertNow = now + 1_024L

        val allowedInspection = TlsSniInspector.inspectPacket(allowedHello, allowedHello.size, snapshot = snapshot)
        val newKey = TlsSniFlowKey("10.0.0.1", "93.184.216.34", 60000, 443)
        TlsSniInspector.tryEmitSniDiagnostic(newKey, allowedInspection, nowMillis = insertNow)
        assertEquals(TlsSniInspector.MAX_FLOW_STATES, TlsSniInspector.flowStateCount())
        assertFalse(
            "oldest last-seen flow must be evicted first",
            TlsSniInspector.isConfirmedBlockedFlow(keyFor(0), nowMillis = insertNow)
        )
        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(keyFor(1), nowMillis = insertNow))
        assertTrue(
            "newest last-seen flow must be kept",
            TlsSniInspector.isConfirmedBlockedFlow(keyFor(1023), nowMillis = insertNow)
        )
    }

    @Test
    fun `expired blocked flow stops suppressing and can be re-enforced`() {
        val now = 8_000_000L
        TlsSniInspector.clearFlowStates()
        val blockedInspection = TlsSniInspector.inspectPacket(blockedHello, blockedHello.size, snapshot = snapshot)
        val key = TlsSniInspector.flowKey(blockedHello, blockedHello.size)!!
        val otherKey = keyFor(999)
        assertTrue(TlsSniInspector.tryEmitSniDiagnostic(key, blockedInspection, nowMillis = now))
        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, blockedInspection, nowMillis = now))
        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = now))

        val afterExpiry = now + TlsSniInspector.FLOW_EXPIRY_MILLIS + 1L
        assertFalse(
            "expired blocked flow must not suppress traffic",
            TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = afterExpiry)
        )
        assertFalse(TlsSniInspector.isConfirmedBlockedFlow(otherKey, nowMillis = afterExpiry))
        // The next eligible ClientHello on the expired flow can be enforced again.
        assertTrue(TlsSniInspector.tryEmitSniDiagnostic(key, blockedInspection, nowMillis = afterExpiry))
        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, blockedInspection, nowMillis = afterExpiry))
        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = afterExpiry + 1L))
    }

    @Test
    fun `expiry scan cost is not on every lookup`() {
        val now = 3_000_000L
        TlsSniInspector.clearFlowStates()
        val blockedInspection = TlsSniInspector.inspectPacket(blockedHello, blockedHello.size, snapshot = snapshot)
        val key = keyFor(0)
        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, blockedInspection, nowMillis = now))
        measure("isConfirmedBlockedFlow: hit with 1 flow", iterations = 20_000) {
            sink = TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = now)
        }

        TlsSniInspector.clearFlowStates()
        fillBlockedFlows(now)
        assertEquals(TlsSniInspector.MAX_FLOW_STATES, TlsSniInspector.flowStateCount())
        measure("isConfirmedBlockedFlow: hit with 1024 flows", iterations = 20_000) {
            sink = TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = now)
        }
        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = now))
        TlsSniInspector.expireFlows(now + TlsSniInspector.FLOW_EXPIRY_MILLIS + 1L)
        assertEquals(0, TlsSniInspector.flowStateCount())
    }

    @Test
    fun `concurrent flow-state access preserves capacity and single diagnostic`() {
        TlsSniInspector.clearFlowStates()
        val now = 9_000_000L
        val blockedInspection = TlsSniInspector.inspectPacket(blockedHello, blockedHello.size, snapshot = snapshot)
        val sharedKey = TlsSniFlowKey("10.20.0.1", "93.184.216.34", 44300, 443)
        val threads = 8
        val start = CountDownLatch(1)
        val sharedDone = CountDownLatch(threads)
        val done = CountDownLatch(threads)
        val pool = Executors.newFixedThreadPool(threads)
        val emitted = AtomicInteger(0)
        val failures = AtomicReference<Throwable?>(null)
        try {
            repeat(threads) { t ->
                pool.submit {
                    runCatching {
                        start.await()
                        if (TlsSniInspector.tryEmitSniDiagnostic(sharedKey, blockedInspection, nowMillis = now)) {
                            emitted.incrementAndGet()
                        }
                        // Finish all shared-key calls before any thread fills the map and evicts it.
                        sharedDone.countDown()
                        if (!sharedDone.await(10, TimeUnit.SECONDS)) {
                            throw IllegalStateException("shared diagnostic phase timed out")
                        }
                        repeat(150) { i ->
                            val key = TlsSniFlowKey("10.20.0.$t", "93.184.216.34", 45000 + i, 443)
                            TlsSniInspector.tryEmitDiagnostic(key, blockedInspection, nowMillis = now)
                            TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = now)
                        }
                    }.onFailure { failures.set(it) }
                    done.countDown()
                }
            }
            start.countDown()
            assertTrue(done.await(30, TimeUnit.SECONDS))
        } finally {
            pool.shutdownNow()
        }
        assertNull("concurrent access must not throw", failures.get())
        assertEquals("one diagnostic for one flow", 1, emitted.get())
        assertTrue(
            "flow state must stay capped",
            TlsSniInspector.flowStateCount() <= TlsSniInspector.MAX_FLOW_STATES
        )
    }

    // ---------------------------------------------------------------- packet-path observation

    /**
     * Legacy `runDnsProxyLoop` helper sequence for one TCP packet: parses the IP header in the
     * loop, then parses the same packet again in extractSni, again in inspectPacket, and again in
     * flowKey (which copies the TCP segment). Keeps the old two-parse order for before/after
     * comparison only.
     */
    private fun simulateDnsProxyLoopTcpLegacy(packet: ByteArray, now: Long, snap: AdBlockMatcherSnapshot = snapshot, appPackage: String? = null): String {
        val header = IpHeaderView()
        if (!TunPacketInspector.parseIpHeader(packet, packet.size, header)) return "parse-fail"
        if (header.protocol != TunPacketInspector.IPPROTO_TCP) return "non-tcp"
        val extractedHost = TlsSniInspector.extractSni(packet, packet.size)
        val inspection = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snap, appPackage = appPackage)
        val key = TlsSniInspector.flowKey(packet, packet.size)
        val shouldRecordDiagnostic = key == null ||
            TlsSniInspector.tryEmitSniDiagnostic(key, inspection, nowMillis = now)
        if (shouldRecordDiagnostic && inspection.status != TlsSniInspectionStatus.NOT_TLS) {
            intSink++
        }
        if (inspection.status == TlsSniInspectionStatus.BLOCKED && !inspection.host.isNullOrBlank()) {
            val shouldRecord = key == null || TlsSniInspector.tryEmitDiagnostic(key, inspection, nowMillis = now)
            return if (shouldRecord) "blocked-reset-record" else "blocked-suppressed"
        }
        if (key != null && TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = now)) return "blocked-suppressed"
        sink = extractedHost
        return inspection.status.name
    }

    /**
     * Phase 8.5.2 `runDnsProxyLoop` helper sequence for one TCP packet, without Android TUN IO,
     * owner resolution, record writes, or the streaming diagnostics observer. Parses the IP
     * header once, inspects the packet once, re-evaluates only when an exact app package is
     * provided, and builds the flow key from the already parsed header.
     */
    private fun simulateDnsProxyLoopTcp(
        packet: ByteArray,
        now: Long,
        snap: AdBlockMatcherSnapshot = snapshot,
        appPackage: String? = null
    ): String {
        val header = IpHeaderView()
        if (!TunPacketInspector.parseIpHeader(packet, packet.size, header)) return "parse-fail"
        if (header.protocol != TunPacketInspector.IPPROTO_TCP) return "non-tcp"
        val baseInspection = TlsSniInspector.parseSniPacket(packet, packet.size)
        val extractedHost = baseInspection.host
        val inspection = TlsSniInspector.completeInspection(
            parsed = baseInspection,
            snapshot = snap,
            appPackage = appPackage
        )
        val key = TlsSniInspector.flowKey(packet, packet.size, header)
        val shouldRecordDiagnostic = key == null ||
            TlsSniInspector.tryEmitSniDiagnostic(key, inspection, nowMillis = now)
        if (shouldRecordDiagnostic && inspection.status != TlsSniInspectionStatus.NOT_TLS) {
            intSink++
        }
        if (inspection.status == TlsSniInspectionStatus.BLOCKED && !inspection.host.isNullOrBlank()) {
            val shouldRecord = key == null || TlsSniInspector.tryEmitDiagnostic(key, inspection, nowMillis = now)
            return if (shouldRecord) "blocked-reset-record" else "blocked-suppressed"
        }
        if (key != null && TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = now)) return "blocked-suppressed"
        sink = extractedHost
        return inspection.status.name
    }

    @Test
    fun `packet path helper sequence steady state by packet type`() {
        val now = 5_000_000L
        val cases = listOf(
            "ordinary non-TLS TCP 1400 B" to ordinaryTcp1400,
            "TLS app-data TCP 1400 B" to tlsAppData1400,
            "ACK-only TCP 40 B" to ackOnly40,
            "allowed ClientHello" to allowedHello,
            "blocked ClientHello" to blockedHello
        )
        for ((label, packet) in cases) {
            TlsSniInspector.clearFlowStates()
            val first = simulateDnsProxyLoopTcp(packet, now)
            repeat(3) { simulateDnsProxyLoopTcp(packet, now) }
            val repeated = simulateDnsProxyLoopTcp(packet, now)
            TlsSniInspector.clearFlowStates()
            val legacyFirst = simulateDnsProxyLoopTcpLegacy(packet, now)
            repeat(3) { simulateDnsProxyLoopTcpLegacy(packet, now) }
            val legacyRepeated = simulateDnsProxyLoopTcpLegacy(packet, now)
            when (label) {
                "allowed ClientHello" -> {
                    assertEquals("ALLOWED", repeated)
                    assertEquals(legacyRepeated, repeated)
                }
                "blocked ClientHello" -> {
                    assertEquals("blocked-reset-record", first)
                    assertEquals("blocked-suppressed", repeated)
                    assertEquals(legacyFirst, first)
                    assertEquals(legacyRepeated, repeated)
                }
                else -> {
                    assertEquals("NOT_TLS", first)
                    assertEquals("NOT_TLS", repeated)
                    assertEquals(legacyFirst, first)
                    assertEquals(legacyRepeated, repeated)
                }
            }
            TlsSniInspector.clearFlowStates()
            repeat(4) { simulateDnsProxyLoopTcp(packet, now) }
            measure("optimized loop helper sequence (steady state): $label", iterations = 5_000) {
                sink = simulateDnsProxyLoopTcp(packet, now)
            }
            TlsSniInspector.clearFlowStates()
            repeat(4) { simulateDnsProxyLoopTcpLegacy(packet, now) }
            measure("legacy loop helper sequence (steady state): $label", iterations = 5_000) {
                sink = simulateDnsProxyLoopTcpLegacy(packet, now)
            }
        }
    }

    @Test
    fun `packet path helper sequence first packet per flow before and after`() {
        val now = 6_000_000L
        val cases = listOf(
            "ordinary non-TLS TCP 1400 B" to ordinaryTcp1400,
            "ACK-only TCP 40 B" to ackOnly40,
            "allowed ClientHello" to allowedHello,
            "blocked ClientHello" to blockedHello
        )
        for ((label, packet) in cases) {
            measureSingleFirstPacket("optimized first packet: $label") {
                simulateDnsProxyLoopTcp(packet, now)
            }
            measureSingleFirstPacket("legacy first packet: $label") {
                simulateDnsProxyLoopTcpLegacy(packet, now)
            }
        }
        TlsSniInspector.clearFlowStates()
        assertEquals("blocked-reset-record", simulateDnsProxyLoopTcp(blockedHello, now))
        assertEquals("blocked-suppressed", simulateDnsProxyLoopTcp(blockedHello, now))
    }

    @Test
    fun `app specific rule path before and after`() {
        val now = 6_500_000L
        TlsSniInspector.clearFlowStates()
        assertEquals(
            "blocked-reset-record",
            simulateDnsProxyLoopTcpLegacy(appBlockedHello, now, appSnapshot, "com.example.app")
        )
        TlsSniInspector.clearFlowStates()
        assertEquals(
            "blocked-reset-record",
            simulateDnsProxyLoopTcp(appBlockedHello, now, appSnapshot, "com.example.app")
        )
        TlsSniInspector.clearFlowStates()
        assertEquals(
            "ALLOWED",
            simulateDnsProxyLoopTcp(appBlockedHello, now, appSnapshot, "com.other.app")
        )
        TlsSniInspector.clearFlowStates()
        assertEquals(
            "ALLOWED",
            simulateDnsProxyLoopTcp(appBlockedHello, now, appSnapshot, null)
        )
        TlsSniInspector.clearFlowStates()
        repeat(4) { simulateDnsProxyLoopTcp(appBlockedHello, now, appSnapshot, "com.example.app") }
        val optimizedLoop = measure("optimized loop + exact app (one match): app-blocked", iterations = 5_000) {
            sink = simulateDnsProxyLoopTcp(appBlockedHello, now, appSnapshot, "com.example.app")
        }
        TlsSniInspector.clearFlowStates()
        repeat(4) { simulateDnsProxyLoopTcpLegacy(appBlockedHello, now, appSnapshot, "com.example.app") }
        val legacyLoop = measure("legacy loop + app package: app-blocked", iterations = 5_000) {
            sink = simulateDnsProxyLoopTcpLegacy(appBlockedHello, now, appSnapshot, "com.example.app")
        }
        if (!optimizedLoop.bytesPerOp.isNaN() && !legacyLoop.bytesPerOp.isNaN()) {
            assertTrue(
                "app loop must allocate less than the legacy app loop (optimized=${optimizedLoop.bytesPerOp}, legacy=${legacyLoop.bytesPerOp})",
                optimizedLoop.bytesPerOp + 200.0 < legacyLoop.bytesPerOp
            )
        }
    }

    private fun measureSingleFirstPacket(label: String, block: () -> Any?) {
        val nsSamples = mutableListOf<Double>()
        val byteSamples = mutableListOf<Double>()
        repeat(5) {
            TlsSniInspector.clearFlowStates()
            val beforeBytes = allocatedBytes()
            val start = System.nanoTime()
            val result = block()
            val elapsed = System.nanoTime() - start
            val afterBytes = allocatedBytes()
            sink = result
            nsSamples.add(elapsed.toDouble())
            if (beforeBytes >= 0L && afterBytes >= 0L) {
                byteSamples.add((afterBytes - beforeBytes).toDouble())
            }
        }
        val bestNs = nsSamples.minOrNull() ?: Double.NaN
        val medianNs = median(nsSamples)
        val medianBytes = median(byteSamples)
        val minBytes = byteSamples.minOrNull() ?: Double.NaN
        val maxBytes = byteSamples.maxOrNull() ?: Double.NaN
        val bytes = if (medianBytes.isNaN()) "n/a" else "%.1f B (min=%s max=%s)".format(
            medianBytes,
            if (minBytes.isNaN()) "n/a" else "%.1f".format(minBytes),
            if (maxBytes.isNaN()) "n/a" else "%.1f".format(maxBytes)
        )
        println(
            "sni-cost %-58s %9.2f us/op  %s  (single first packet after clear, best of 5; median time %.2f us)"
                .format(label, bestNs / 1_000.0, bytes, medianNs / 1_000.0)
        )
    }

    // ---------------------------------------------------------------- helpers

    private fun assertInspectionEquivalent(label: String, expected: TlsSniInspection, actual: TlsSniInspection) {
        assertEquals("$label host", expected.host, actual.host)
        assertEquals("$label status", expected.status, actual.status)
        assertEquals("$label ipVersion", expected.ipVersion, actual.ipVersion)
        assertEquals("$label protocol", expected.protocol, actual.protocol)
        assertEquals("$label evidence", expected.evidence, actual.evidence)
        assertEquals("$label appPackage", expected.appPackage, actual.appPackage)
        assertEquals("$label blockReason", expected.blockReason, actual.blockReason)
        assertEquals("$label provenance", expected.provenance, actual.provenance)
        assertEquals("$label filterListName", expected.filterListName, actual.filterListName)
        assertEquals("$label matchedRuleDomain", expected.matchedRuleDomain, actual.matchedRuleDomain)
        assertEquals("$label allowReason", expected.allowReason, actual.allowReason)
    }

    private fun formatBytes(value: Double): String =
        if (value.isNaN()) "n/a" else "%.1f B/op".format(value)

    private fun keyFor(index: Int): TlsSniFlowKey =
        TlsSniFlowKey("10.0.0.1", "93.184.216.34", 41000 + index, 443)

    private fun fillBlockedFlows(
        now: Long,
        count: Int = TlsSniInspector.MAX_FLOW_STATES,
        stepMillis: Long = 0L
    ) {
        TlsSniInspector.clearFlowStates()
        for (i in 0 until count) {
            val inspection = TlsSniInspection(
                host = "blocked$i.example.test",
                status = TlsSniInspectionStatus.BLOCKED
            )
            TlsSniInspector.tryEmitDiagnostic(keyFor(i), inspection, nowMillis = now + i * stepMillis)
        }
    }

    private fun buildClientHello(host: String, includeSni: Boolean = true): ByteArray {
        val hostBytes = host.toByteArray(Charsets.US_ASCII)
        val extensions = if (includeSni) {
            val sniEntryLen = 1 + 2 + hostBytes.size
            val sniExtData = java.io.ByteArrayOutputStream().apply {
                write((sniEntryLen shr 8) and 0xFF)
                write(sniEntryLen and 0xFF)
                write(0x00)
                write((hostBytes.size shr 8) and 0xFF)
                write(hostBytes.size and 0xFF)
                write(hostBytes)
            }.toByteArray()
            java.io.ByteArrayOutputStream().apply {
                write(0x00); write(0x00)
                write((sniExtData.size shr 8) and 0xFF)
                write(sniExtData.size and 0xFF)
                write(sniExtData)
            }.toByteArray()
        } else {
            ByteArray(0)
        }
        val body = java.io.ByteArrayOutputStream().apply {
            write(0x03); write(0x03)
            repeat(32) { write(0x11) }
            write(0x00)
            write(0x00); write(0x02); write(0x13); write(0x01)
            write(0x01); write(0x00)
            if (includeSni) {
                write((extensions.size shr 8) and 0xFF)
                write(extensions.size and 0xFF)
                write(extensions)
            } else {
                write(0x00); write(0x00)
            }
        }.toByteArray()
        val handshake = java.io.ByteArrayOutputStream().apply {
            write(0x01)
            write((body.size shr 16) and 0xFF)
            write((body.size shr 8) and 0xFF)
            write(body.size and 0xFF)
            write(body)
        }.toByteArray()
        return java.io.ByteArrayOutputStream().apply {
            write(0x16); write(0x03); write(0x01)
            write((handshake.size shr 8) and 0xFF)
            write(handshake.size and 0xFF)
            write(handshake)
        }.toByteArray()
    }

    private fun buildIpv4TcpPacket(
        payload: ByteArray,
        srcPort: Int,
        dstPort: Int = 443,
        flags: Int = 0x02,
        ipOptions: ByteArray = ByteArray(0),
        srcIp: ByteArray = byteArrayOf(10, 0, 0, 1),
        dstIp: ByteArray = byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34)
    ): ByteArray {
        require(ipOptions.size % 4 == 0)
        val ipHeaderLen = 20 + ipOptions.size
        val total = ipHeaderLen + 20 + payload.size
        val packet = ByteArray(total)
        packet[0] = (0x40 or (ipHeaderLen / 4)).toByte()
        packet[2] = (total shr 8).toByte()
        packet[3] = (total and 0xFF).toByte()
        packet[9] = TunPacketInspector.IPPROTO_TCP.toByte()
        if (ipOptions.isNotEmpty()) System.arraycopy(ipOptions, 0, packet, 20, ipOptions.size)
        System.arraycopy(srcIp, 0, packet, 12, 4)
        System.arraycopy(dstIp, 0, packet, 16, 4)
        val tcp = ipHeaderLen
        packet[tcp] = (srcPort shr 8).toByte(); packet[tcp + 1] = srcPort.toByte()
        packet[tcp + 2] = (dstPort shr 8).toByte(); packet[tcp + 3] = dstPort.toByte()
        packet[tcp + 12] = 0x50.toByte(); packet[tcp + 13] = flags.toByte()
        System.arraycopy(payload, 0, packet, tcp + 20, payload.size)
        return packet
    }

    private fun buildIpv6TcpPacket(
        payload: ByteArray,
        srcPort: Int,
        dstPort: Int = 443,
        flags: Int = 0x02,
        srcIp: ByteArray = ByteArray(16) { 0x20 },
        dstIp: ByteArray = ByteArray(16) { 0x26 }
    ): ByteArray {
        val total = 40 + 20 + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x60
        val payloadLength = total - 40
        packet[4] = (payloadLength shr 8).toByte()
        packet[5] = (payloadLength and 0xFF).toByte()
        packet[6] = TunPacketInspector.IPPROTO_TCP.toByte()
        packet[7] = 64
        System.arraycopy(srcIp, 0, packet, 8, 16)
        System.arraycopy(dstIp, 0, packet, 24, 16)
        val tcp = 40
        packet[tcp] = (srcPort shr 8).toByte(); packet[tcp + 1] = srcPort.toByte()
        packet[tcp + 2] = (dstPort shr 8).toByte(); packet[tcp + 3] = dstPort.toByte()
        packet[tcp + 12] = 0x50.toByte(); packet[tcp + 13] = flags.toByte()
        System.arraycopy(payload, 0, packet, tcp + 20, payload.size)
        return packet
    }

    companion object {
        @JvmStatic
        @BeforeClass
        fun environment() {
            println(
                "sni-cost environment: java=%s os=%s arch=%s cpus=%d maxHeapMB=%d (JVM unit-test measurement, not Android device)"
                    .format(
                        System.getProperty("java.version"),
                        System.getProperty("os.name"),
                        System.getProperty("os.arch"),
                        Runtime.getRuntime().availableProcessors(),
                        Runtime.getRuntime().maxMemory() / (1024 * 1024)
                    )
            )
        }
    }
}
