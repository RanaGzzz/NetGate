package com.aistudio.netgate.service

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GeoIpRepeatedIpCacheTest {

    @Before
    fun setUp() {
        GeoIpResolver.clearLookupState()
    }

    @After
    fun tearDown() {
        GeoIpResolver.clearLookupState()
    }

    @Test
    fun `repeated LAN IP resolution is cached`() {
        val first = GeoIpResolver.resolveImmediate("192.168.1.25")
        val second = GeoIpResolver.resolveImmediate("192.168.1.25")

        assertEquals(first, second)
        assertTrue(GeoIpResolver.cachedEntryCount() >= 1)
    }

    @Test
    fun `repeated known infrastructure IP resolution is cached`() {
        val first = GeoIpResolver.resolveImmediate("8.8.8.8")
        val second = GeoIpResolver.resolveImmediate("8.8.8.8")

        assertEquals(first, second)
        assertEquals(1, GeoIpResolver.cachedEntryCount())
    }
}
