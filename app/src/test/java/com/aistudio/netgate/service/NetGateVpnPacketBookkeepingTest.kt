package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.DnsQueryLogEntry
import com.aistudio.netgate.data.model.SiteConnectionRecord
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnPacketBookkeepingTest {

    private fun createService(deepMonitor: Boolean): NetGateVpnService {
        val service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
        val stoppingField = NetGateVpnService::class.java.getDeclaredField("stoppingState")
        stoppingField.isAccessible = true
        stoppingField.setBoolean(service, true)
        val deepMonitorField = NetGateVpnService::class.java.getDeclaredField("latestIsDeepMonitorEnabled")
        deepMonitorField.isAccessible = true
        deepMonitorField.setBoolean(service, deepMonitor)
        clearState(service)
        return service
    }

    private fun clearState(service: NetGateVpnService) {
        val recentLockField = NetGateVpnService::class.java.getDeclaredField("recentBlockedLock")
        recentLockField.isAccessible = true
        val recentQueueField = NetGateVpnService::class.java.getDeclaredField("recentBlockedQueue")
        recentQueueField.isAccessible = true
        synchronized(recentLockField.get(service)) {
            (recentQueueField.get(service) as kotlin.collections.ArrayDeque<*>).clear()
        }
        NetGateVpnService.clearRecentDnsLogs()
        val mapField = NetGateVpnService::class.java.getDeclaredField("packetLogThrottleMap")
        mapField.isAccessible = true
        synchronized(mapField.get(service)) {
            (mapField.get(service) as java.util.HashMap<*, *>).clear()
        }
        ConnectionMonitorHub.clearLiveFeed()
    }

    private fun makeHeaderAndPacket(): Pair<IpHeaderView, ByteArray> {
        val header = IpHeaderView()
        header.version = 4
        header.protocol = TunPacketInspector.IPPROTO_TCP
        header.srcPort = 12345
        header.dstPort = 80
        header.srcIpOffset = 0
        header.dstIpOffset = 4
        header.ipAddressLength = 4
        header.totalLength = 8
        val packet = byteArrayOf(10, 0, 0, 1, 192.toByte(), 168.toByte(), 1, 1)
        return header to packet
    }

    private fun invokeHeaderRecord(
        service: NetGateVpnService,
        header: IpHeaderView,
        packet: ByteArray,
        blockedPackages: List<String>,
        domainOrHost: String?,
        resolveOwner: Boolean
    ) {
        val method = NetGateVpnService::class.java.getDeclaredMethod(
            "recordInterceptedAppPacket",
            IpHeaderView::class.java,
            ByteArray::class.java,
            List::class.java,
            String::class.java,
            Boolean::class.javaPrimitiveType
        )
        method.isAccessible = true
        method.invoke(service, header, packet, blockedPackages, domainOrHost, resolveOwner)
    }

    private fun invokeParsedRecord(
        service: NetGateVpnService,
        parsed: ParsedIpPacket,
        domainOrHost: String,
        blockedPackages: List<String>
    ) {
        val method = NetGateVpnService::class.java.getDeclaredMethod(
            "recordInterceptedAppPacket",
            ParsedIpPacket::class.java,
            String::class.java,
            List::class.java
        )
        method.isAccessible = true
        method.invoke(service, parsed, domainOrHost, blockedPackages)
    }

    private fun recentBlocked(service: NetGateVpnService): List<String> {
        val lockField = NetGateVpnService::class.java.getDeclaredField("recentBlockedLock")
        lockField.isAccessible = true
        val queueField = NetGateVpnService::class.java.getDeclaredField("recentBlockedQueue")
        queueField.isAccessible = true
        synchronized(lockField.get(service)) {
            @Suppress("UNCHECKED_CAST")
            return (queueField.get(service) as kotlin.collections.ArrayDeque<String>).toList()
        }
    }

    private fun dnsLogs(): List<DnsQueryLogEntry> {
        val lockField = NetGateVpnService::class.java.getDeclaredField("dnsLogLock")
        lockField.isAccessible = true
        val queueField = NetGateVpnService::class.java.getDeclaredField("dnsLogQueue")
        queueField.isAccessible = true
        synchronized(lockField.get(null)) {
            @Suppress("UNCHECKED_CAST")
            return (queueField.get(null) as kotlin.collections.ArrayDeque<DnsQueryLogEntry>).toList()
        }
    }

    private fun liveConnectionCount(): Int {
        val field = ConnectionMonitorHub::class.java.getDeclaredField("_liveConnectionsFlow")
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val flow = field.get(null) as MutableStateFlow<List<SiteConnectionRecord>>
        return flow.value.size
    }

    private fun throttleMap(service: NetGateVpnService): java.util.HashMap<Any, Any> {
        val field = NetGateVpnService::class.java.getDeclaredField("packetLogThrottleMap")
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        return field.get(service) as java.util.HashMap<Any, Any>
    }

    private fun assertLogEquivalent(expected: DnsQueryLogEntry?, actual: DnsQueryLogEntry?) {
        assertEquals(expected?.domain, actual?.domain)
        assertEquals(expected?.status, actual?.status)
        assertEquals(expected?.reason, actual?.reason)
        assertEquals(expected?.appName, actual?.appName)
        assertEquals(expected?.appPackage, actual?.appPackage)
        assertEquals(expected?.filterListName, actual?.filterListName)
        assertEquals(expected?.blockReason, actual?.blockReason)
    }

    @Test
    fun `repeated identical rejected packet is throttled within window`() {
        val service = createService(false)
        val (header, packet) = makeHeaderAndPacket()
        val blocked = listOf("com.example.app")

        invokeHeaderRecord(service, header, packet, blocked, null, true)
        val firstSize = throttleMap(service).size
        invokeHeaderRecord(service, header, packet, blocked, null, true)
        val secondSize = throttleMap(service).size

        assertEquals(1, firstSize)
        assertEquals(firstSize, secondSize)
        assertEquals(1, dnsLogs().size)
    }

    @Test
    fun `throttle map stays bounded under many distinct flows`() {
        val service = createService(false)

        repeat(300) { index ->
            val header = IpHeaderView()
            header.version = 4
            header.protocol = TunPacketInspector.IPPROTO_TCP
            header.srcPort = 1000 + index
            header.dstPort = 80
            header.srcIpOffset = 0
            header.dstIpOffset = 4
            header.ipAddressLength = 4
            header.totalLength = 8
            val packet = byteArrayOf(
                10, 0, 0, (index % 250).toByte(),
                192.toByte(), 168.toByte(), 1, 1
            )
            invokeHeaderRecord(service, header, packet, listOf("com.example.app"), null, true)
        }

        assertTrue(throttleMap(service).size <= 257)
    }

    @Test
    fun `silently dropped multi-app packet preserves attribution`() {
        val service = createService(false)
        val (header, packet) = makeHeaderAndPacket()
        val blocked = listOf("com.example.app", "com.example.other")

        invokeHeaderRecord(service, header, packet, blocked, null, true)

        val log = dnsLogs().first()
        assertEquals("BLOCKED_APP", log.status.name)
        assertTrue(recentBlocked(service).contains("192.168.1.1"))
    }

    @Test
    fun `header and parsed records are equivalent for drop silently single app`() {
        val service = createService(false)
        val (header, packet) = makeHeaderAndPacket()
        val blocked = listOf("com.example.app")
        val parsed = TunPacketInspector.toParsedIpPacket(packet, header)

        invokeParsedRecord(service, parsed, "", blocked)
        val expectedRecent = recentBlocked(service)
        val expectedLog = dnsLogs().firstOrNull()
        clearState(service)

        invokeHeaderRecord(service, header, packet, blocked, null, true)
        val actualRecent = recentBlocked(service)
        val actualLog = dnsLogs().firstOrNull()

        assertEquals(expectedRecent, actualRecent)
        assertLogEquivalent(expectedLog, actualLog)
    }

    @Test
    fun `header and parsed records are equivalent for drop silently multi app`() {
        val service = createService(false)
        val (header, packet) = makeHeaderAndPacket()
        val blocked = listOf("com.example.app", "com.example.other")
        val parsed = TunPacketInspector.toParsedIpPacket(packet, header)

        invokeParsedRecord(service, parsed, "", blocked)
        val expectedRecent = recentBlocked(service)
        val expectedLog = dnsLogs().firstOrNull()
        clearState(service)

        invokeHeaderRecord(service, header, packet, blocked, null, true)
        val actualRecent = recentBlocked(service)
        val actualLog = dnsLogs().firstOrNull()

        assertEquals(expectedRecent, actualRecent)
        assertLogEquivalent(expectedLog, actualLog)
    }

    @Test
    fun `header and parsed records are equivalent for dns nxdomain`() {
        val service = createService(false)
        val (header, packet) = makeHeaderAndPacket()
        val blocked = listOf("com.example.app")
        val parsed = TunPacketInspector.toParsedIpPacket(packet, header)
        val domain = "blocked.example"

        invokeParsedRecord(service, parsed, domain, blocked)
        val expectedRecent = recentBlocked(service)
        val expectedLog = dnsLogs().firstOrNull()
        clearState(service)

        invokeHeaderRecord(service, header, packet, blocked, domain, true)
        val actualRecent = recentBlocked(service)
        val actualLog = dnsLogs().firstOrNull()

        assertEquals(expectedRecent, actualRecent)
        assertLogEquivalent(expectedLog, actualLog)
        assertEquals(domain, actualLog?.domain)
    }

    @Test
    fun `header and parsed records are equivalent for tcp reset style logging`() {
        val service = createService(false)
        val (header, packet) = makeHeaderAndPacket()
        header.protocol = TunPacketInspector.IPPROTO_TCP
        val blocked = listOf("com.example.app")
        val parsed = TunPacketInspector.toParsedIpPacket(packet, header)

        invokeParsedRecord(service, parsed, "", blocked)
        val expectedRecent = recentBlocked(service)
        val expectedLog = dnsLogs().firstOrNull()
        clearState(service)

        invokeHeaderRecord(service, header, packet, blocked, null, true)
        val actualRecent = recentBlocked(service)
        val actualLog = dnsLogs().firstOrNull()

        assertEquals(expectedRecent, actualRecent)
        assertLogEquivalent(expectedLog, actualLog)
    }

    @Test
    fun `deep monitoring disabled does not record connection`() {
        val service = createService(false)
        val (header, packet) = makeHeaderAndPacket()
        val blocked = listOf("com.example.app")

        ConnectionMonitorHub.clearLiveFeed()
        invokeHeaderRecord(service, header, packet, blocked, null, true)

        assertEquals(0, liveConnectionCount())
    }

    @Test
    fun `deep monitoring enabled records connection`() {
        val service = createService(true)
        val (header, packet) = makeHeaderAndPacket()
        val blocked = listOf("com.example.app")

        ConnectionMonitorHub.clearLiveFeed()
        invokeHeaderRecord(service, header, packet, blocked, null, true)
        Thread.sleep(300)

        assertEquals(1, liveConnectionCount())
        val log = dnsLogs().first()
        assertEquals("BLOCKED_APP", log.status.name)
    }

    @Test
    fun `different owners targeting same destination are throttled independently`() {
        val service = createService(false)
        val (headerA, packetA) = makeHeaderAndPacket()
        val (headerB, packetB) = makeHeaderAndPacket()

        invokeHeaderRecord(service, headerA, packetA, listOf("com.example.appA"), null, true)
        invokeHeaderRecord(service, headerB, packetB, listOf("com.example.appB"), null, true)

        assertEquals(2, dnsLogs().size)
    }

    @Test
    fun `throttle expiry allows a new record`() {
        val service = createService(false)
        val (header, packet) = makeHeaderAndPacket()
        val blocked = listOf("com.example.app")

        invokeHeaderRecord(service, header, packet, blocked, null, true)
        assertEquals(1, dnsLogs().size)

        val key = "com.example.app|192.168.1.1|80"
        val map = throttleMap(service)
        synchronized(map) { map[key] = 0L }

        invokeHeaderRecord(service, header, packet, blocked, null, true)
        assertEquals(2, dnsLogs().size)
    }

    @Test
    fun `failed parsed packet construction does not consume throttle window`() {
        val service = createService(false)
        val header = IpHeaderView()
        header.version = 4
        header.protocol = TunPacketInspector.IPPROTO_TCP
        header.srcPort = 12345
        header.dstPort = 80
        header.srcIpOffset = 0
        header.dstIpOffset = 100
        header.ipAddressLength = 4
        header.totalLength = 8
        val packet = byteArrayOf(10, 0, 0, 1, 192.toByte(), 168.toByte(), 1, 1)
        val blocked = listOf("com.example.app")

        invokeHeaderRecord(service, header, packet, blocked, null, true)
        assertEquals(0, dnsLogs().size)
        assertTrue(throttleMap(service).isEmpty())

        header.dstIpOffset = 4
        invokeHeaderRecord(service, header, packet, blocked, null, true)
        assertEquals(1, dnsLogs().size)
    }

    @Test
    fun `header and parsed owner resolution are equivalent`() {
        val service = createService(false)
        val (header, packet) = makeHeaderAndPacket()
        val blocked = listOf("com.example.app", "com.example.other")

        val headerMethod = NetGateVpnService::class.java.getDeclaredMethod(
            "resolveInterceptedPacketPackage",
            IpHeaderView::class.java,
            ByteArray::class.java,
            List::class.java
        )
        headerMethod.isAccessible = true
        val parsedMethod = NetGateVpnService::class.java.getDeclaredMethod(
            "resolveInterceptedPacketPackage",
            ParsedIpPacket::class.java,
            List::class.java
        )
        parsedMethod.isAccessible = true
        val parsed = TunPacketInspector.toParsedIpPacket(packet, header)

        val headerResult = headerMethod.invoke(service, header, packet, blocked) as String
        val parsedResult = parsedMethod.invoke(service, parsed, blocked) as String

        assertEquals(parsedResult, headerResult)
    }

    @Test
    fun `single app owner resolution returns blocked package`() {
        val service = createService(false)
        val (header, packet) = makeHeaderAndPacket()
        val blocked = listOf("com.example.app")

        val headerMethod = NetGateVpnService::class.java.getDeclaredMethod(
            "resolveInterceptedPacketPackage",
            IpHeaderView::class.java,
            ByteArray::class.java,
            List::class.java
        )
        headerMethod.isAccessible = true
        val result = headerMethod.invoke(service, header, packet, blocked) as String

        assertEquals("com.example.app", result)
    }
}
