package com.aistudio.netgate.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoundedFlowCacheTest {

    private var now = 1_000L

    private fun cache(maxEntries: Int = 8, ttlMs: Long = 10_000L) =
        BoundedFlowCache<String>(maxEntries = maxEntries, ttlMs = ttlMs, clock = { now })

    private val srcA = byteArrayOf(10, 0, 0, 2)
    private val dstA = byteArrayOf(1, 1, 1, 1)

    @Test
    fun `a cached flow is returned without another lookup`() {
        val cache = cache()
        cache.put(TunPacketInspector.IPPROTO_UDP, srcA, 5555, dstA, 53, "com.example.browser")
        assertEquals(
            "com.example.browser",
            cache.get(TunPacketInspector.IPPROTO_UDP, srcA, 5555, dstA, 53)
        )
        assertEquals(1L, cache.hits)
        assertEquals(0L, cache.misses)
    }

    @Test
    fun `protocol ports and addresses are all part of the key`() {
        val cache = cache()
        cache.put(TunPacketInspector.IPPROTO_UDP, srcA, 5555, dstA, 53, "udp-owner")

        assertNull(cache.get(TunPacketInspector.IPPROTO_TCP, srcA, 5555, dstA, 53))
        assertNull(cache.get(TunPacketInspector.IPPROTO_UDP, srcA, 5556, dstA, 53))
        assertNull(cache.get(TunPacketInspector.IPPROTO_UDP, srcA, 5555, dstA, 54))
        assertNull(cache.get(TunPacketInspector.IPPROTO_UDP, dstA, 5555, dstA, 53))
        // A different destination address must miss even with identical ports.
        assertNull(cache.get(TunPacketInspector.IPPROTO_UDP, srcA, 5555, byteArrayOf(8, 8, 8, 8), 53))
    }

    @Test
    fun `entries expire`() {
        val cache = cache(ttlMs = 5_000L)
        cache.put(TunPacketInspector.IPPROTO_UDP, srcA, 5555, dstA, 53, "owner")
        now += 4_999L
        assertEquals("owner", cache.get(TunPacketInspector.IPPROTO_UDP, srcA, 5555, dstA, 53))
        now += 2L
        assertNull(cache.get(TunPacketInspector.IPPROTO_UDP, srcA, 5555, dstA, 53))
        assertEquals(0, cache.size)
    }

    @Test
    fun `the cache stays bounded under many distinct flows`() {
        val cache = cache(maxEntries = 8)
        repeat(200) { index ->
            cache.put(
                TunPacketInspector.IPPROTO_TCP,
                byteArrayOf(10, 0, 0, index.toByte()),
                40000 + index,
                dstA,
                443,
                "pkg-$index"
            )
        }
        assertEquals(8, cache.size)
        // The newest entry is still cached; the oldest ones were evicted.
        assertEquals(
            "pkg-199",
            cache.get(TunPacketInspector.IPPROTO_TCP, byteArrayOf(10, 0, 0, 199.toByte()), 40199, dstA, 443)
        )
        assertNull(
            cache.get(TunPacketInspector.IPPROTO_TCP, byteArrayOf(10, 0, 0, 0), 40000, dstA, 443)
        )
    }

    @Test
    fun `stored addresses are copied so caller buffers can be reused`() {
        val cache = cache()
        val mutable = byteArrayOf(10, 0, 0, 7)
        cache.put(TunPacketInspector.IPPROTO_TCP, mutable, 1234, dstA, 443, "owner")
        java.util.Arrays.fill(mutable, 0)
        assertEquals("owner", cache.get(TunPacketInspector.IPPROTO_TCP, byteArrayOf(10, 0, 0, 7), 1234, dstA, 443))
    }

    @Test
    fun `clear drops everything`() {
        val cache = cache()
        cache.put(TunPacketInspector.IPPROTO_UDP, srcA, 5555, dstA, 53, "owner")
        cache.clear()
        assertNull(cache.get(TunPacketInspector.IPPROTO_UDP, srcA, 5555, dstA, 53))
        assertTrue(cache.size == 0)
    }
}
