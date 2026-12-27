package com.aistudio.netgate.service

import java.net.Socket
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Regression coverage for Phase 10.5.3.3C attribution semantics.
 *
 * These tests drive the real production attribution methods on [NetGateVpnService]. The socket
 * owner is simulated by seeding the existing production flow-owner caches, so no new test seam and
 * no netd binder call are required.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AttributionRegressionTest {

    private lateinit var service: NetGateVpnService

    private val packet = byteArrayOf(
        10, 0, 0, 1,
        192.toByte(), 168.toByte(), 1, 1
    )

    @Before
    fun setUp() {
        AppAttributionResolver.clearCache()
        service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
        flowOwnerCache().clear()
        negativeFlowOwnerCache().clear()
    }

    @Test
    fun `shared uid owner keeps both packages when one package is blocked`() {
        val header = makeHeader()
        val packages = arrayOf("com.blocked.app", "com.shared.sibling")
        val ownerAttribution = AppAttributionResolver.resolve(10201, packages)
        assertEquals(AppAttributionType.SHARED_UID, ownerAttribution.type)
        seedOwner(header, createPacketOwner(10201, "", packages, ownerAttribution))

        val result = resolveAttribution(header, listOf("com.blocked.app"))

        assertEquals(AppAttributionType.SHARED_UID, result.type)
        assertEquals(listOf("com.blocked.app", "com.shared.sibling"), result.packages)
        assertNull(result.primaryPackage)
    }

    @Test
    fun `one blocked package attributes the actual socket owner`() {
        val header = makeHeader()
        val ownerPackages = arrayOf("com.actual.owner")
        val ownerAttribution = AppAttributionResolver.resolve(10202, ownerPackages)
        seedOwner(header, createPacketOwner(10202, "com.actual.owner", ownerPackages, ownerAttribution))

        val result = resolveAttribution(header, listOf("com.blocked.app"))

        assertEquals(AppAttributionType.EXACT, result.type)
        assertEquals(10202, result.uid)
        assertEquals("com.actual.owner", result.primaryPackage)
        assertEquals(listOf("com.actual.owner"), result.packages)
        assertNotEquals("com.blocked.app", result.primaryPackage)
    }

    @Test
    fun `negative owner lookup maps to unresolved uid zero`() {
        val header = makeHeader()
        seedNegativeOwner(header)

        val result = resolveAttribution(header, listOf("com.blocked.one", "com.blocked.two"))

        assertEquals(0, result.uid)
        assertEquals(AppAttributionType.UNRESOLVED, result.type)
        assertNull(result.primaryPackage)
        assertFalse(result.resolved)
    }

    @Test
    fun `unsupported protocol with one blocked package is not exact`() {
        val header = makeHeader(protocol = 1)

        val result = resolveAttribution(header, listOf("com.blocked.app"))

        assertNotEquals(AppAttributionType.EXACT, result.type)
        assertEquals(AppAttributionType.UNRESOLVED, result.type)
        assertNull(result.primaryPackage)
    }

    @Test
    fun `invalid ports with one blocked package are not exact`() {
        val zeroDstPort = makeHeader(dstPort = 0)
        val zeroDstResult = resolveAttribution(zeroDstPort, listOf("com.blocked.app"))
        assertNotEquals(AppAttributionType.EXACT, zeroDstResult.type)
        assertEquals(AppAttributionType.UNRESOLVED, zeroDstResult.type)
        assertNull(zeroDstResult.primaryPackage)

        val zeroSrcPort = makeHeader(srcPort = 0)
        val zeroSrcResult = resolveAttribution(zeroSrcPort, listOf("com.blocked.app"))
        assertNotEquals(AppAttributionType.EXACT, zeroSrcResult.type)
        assertEquals(AppAttributionType.UNRESOLVED, zeroSrcResult.type)
        assertNull(zeroSrcResult.primaryPackage)
    }

    @Test
    fun `positive uid with no package metadata stays unknown`() {
        val header = makeHeader()
        val ownerAttribution = AppAttributionResolver.resolve(10003, emptyArray())
        assertEquals(AppAttributionType.UNKNOWN, ownerAttribution.type)
        seedOwner(header, createPacketOwner(10003, "", emptyArray(), ownerAttribution))

        val result = resolveAttribution(header, listOf("com.blocked.one", "com.blocked.two"))

        assertEquals(AppAttributionType.UNKNOWN, result.type)
        assertEquals(10003, result.uid)
        assertTrue(result.packages.isEmpty())
        assertNull(result.primaryPackage)
        assertFalse(result.resolved)
    }

    @Test
    fun `proxy shared uid logging does not pick one arbitrary package`() {
        val client = Socket()
        try {
            val packages = arrayOf("com.example.one", "com.example.two")
            val ownerClass = Class.forName("com.aistudio.netgate.service.NetGateVpnService\$ClientSocketOwner")
            val ctor = ownerClass.getDeclaredConstructor(
                Socket::class.java,
                Int::class.javaPrimitiveType,
                Array<String>::class.java
            )
            ctor.isAccessible = true
            val owner = ctor.newInstance(client, 10201, packages)
            val memoField = NetGateVpnService::class.java
                .getDeclaredField("clientSocketOwnerMemo")
                .apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            (memoField.get(service) as AtomicReference<Any?>).set(owner)

            val method = NetGateVpnService::class.java
                .getDeclaredMethod("resolveProxyClientApp", Socket::class.java)
                .apply { isAccessible = true }
            val result = method.invoke(service, client) as Pair<*, *>?

            assertTrue(
                "Shared-UID proxy attribution must not pick one package: $result",
                result == null || result.first !in packages.toList()
            )
        } finally {
            client.close()
        }
    }

    @Test
    fun `header and parsed attribution overloads agree on shared owner with one blocked package`() {
        val header = makeHeader()
        val packages = arrayOf("com.blocked.app", "com.shared.sibling")
        val ownerAttribution = AppAttributionResolver.resolve(10201, packages)
        seedOwner(header, createPacketOwner(10201, "", packages, ownerAttribution))
        val parsed = TunPacketInspector.toParsedIpPacket(packet, header)

        val fromHeader = resolveAttribution(header, listOf("com.blocked.app"))
        val fromParsed = resolveAttribution(parsed, listOf("com.blocked.app"))

        assertEquals(fromHeader, fromParsed)
        assertEquals(AppAttributionType.SHARED_UID, fromHeader.type)
        assertNull(fromHeader.primaryPackage)
    }

    private fun makeHeader(
        protocol: Int = TunPacketInspector.IPPROTO_TCP,
        srcPort: Int = 12345,
        dstPort: Int = 80
    ): IpHeaderView {
        val header = IpHeaderView()
        header.version = 4
        header.protocol = protocol
        header.srcPort = srcPort
        header.dstPort = dstPort
        header.srcIpOffset = 0
        header.dstIpOffset = 4
        header.ipAddressLength = 4
        header.totalLength = 8
        return header
    }

    private fun resolveAttribution(header: IpHeaderView, blockedPackages: List<String>): AppAttribution {
        val method = NetGateVpnService::class.java.getDeclaredMethod(
            "resolveInterceptedPacketAttribution",
            IpHeaderView::class.java,
            ByteArray::class.java,
            List::class.java
        )
        method.isAccessible = true
        return method.invoke(service, header, packet, blockedPackages) as AppAttribution
    }

    private fun resolveAttribution(parsed: ParsedIpPacket, blockedPackages: List<String>): AppAttribution {
        val method = NetGateVpnService::class.java.getDeclaredMethod(
            "resolveInterceptedPacketAttribution",
            ParsedIpPacket::class.java,
            List::class.java
        )
        method.isAccessible = true
        return method.invoke(service, parsed, blockedPackages) as AppAttribution
    }

    private fun createPacketOwner(
        uid: Int,
        primaryPackage: String,
        packages: Array<String>,
        attribution: AppAttribution
    ): Any {
        val ownerClass = Class.forName("com.aistudio.netgate.service.NetGateVpnService\$PacketOwner")
        val ctor = ownerClass.getDeclaredConstructor(
            Int::class.javaPrimitiveType,
            String::class.java,
            Array<String>::class.java,
            AppAttribution::class.java
        )
        ctor.isAccessible = true
        return ctor.newInstance(uid, primaryPackage, packages, attribution)
    }

    private fun seedOwner(header: IpHeaderView, owner: Any) {
        flowOwnerCache().put(
            header.protocol,
            packet.copyOfRange(header.srcIpOffset, header.srcIpOffset + header.ipAddressLength),
            header.srcPort,
            packet.copyOfRange(header.dstIpOffset, header.dstIpOffset + header.ipAddressLength),
            header.dstPort,
            owner
        )
    }

    private fun seedNegativeOwner(header: IpHeaderView) {
        negativeFlowOwnerCache().put(
            header.protocol,
            packet.copyOfRange(header.srcIpOffset, header.srcIpOffset + header.ipAddressLength),
            header.srcPort,
            packet.copyOfRange(header.dstIpOffset, header.dstIpOffset + header.ipAddressLength),
            header.dstPort,
            Unit
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun flowOwnerCache(): BoundedFlowCache<Any> {
        val field = NetGateVpnService::class.java
            .getDeclaredField("flowOwnerCache")
            .apply { isAccessible = true }
        return field.get(service) as BoundedFlowCache<Any>
    }

    @Suppress("UNCHECKED_CAST")
    private fun negativeFlowOwnerCache(): BoundedFlowCache<Any> {
        val field = NetGateVpnService::class.java
            .getDeclaredField("negativeFlowOwnerCache")
            .apply { isAccessible = true }
        return field.get(service) as BoundedFlowCache<Any>
    }
}
