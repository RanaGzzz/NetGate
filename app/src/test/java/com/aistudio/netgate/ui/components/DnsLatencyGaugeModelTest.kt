package com.aistudio.netgate.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsLatencyGaugeModelTest {

    @Test
    fun `missing measurement maps to honest empty state`() {
        val state = dnsLatencyGaugeState(null)
        assertTrue(state.isEmpty)
        assertNull(state.measuredLatencyMs)
        assertEquals("—", state.valueLabel)
        assertEquals(0f, state.targetFraction, 0f)
    }

    @Test
    fun `zero and negative readings are not shown as measured latency`() {
        listOf(0, -1, -250).forEach { invalid ->
            val state = dnsLatencyGaugeState(invalid)
            assertTrue("Expected empty state for $invalid", state.isEmpty)
            assertNull(state.measuredLatencyMs)
            assertEquals("—", state.valueLabel)
            assertEquals(0f, state.targetFraction, 0f)
        }
    }

    @Test
    fun `measured label always uses the real source value`() {
        assertEquals("14 ms", dnsLatencyGaugeState(14).valueLabel)
        assertEquals(14, dnsLatencyGaugeState(14).measuredLatencyMs)
        assertEquals("37 ms", dnsLatencyGaugeState(37).valueLabel)
        assertEquals(37, dnsLatencyGaugeState(37).measuredLatencyMs)
        assertFalse(dnsLatencyGaugeState(14).isEmpty)
    }

    @Test
    fun `gauge fraction tracks latency and clamps at the scale edge`() {
        val medium = dnsLatencyGaugeState(100)
        val fast = dnsLatencyGaugeState(10)
        assertEquals(0.4f, medium.targetFraction, 0.001f)
        assertTrue(fast.targetFraction < medium.targetFraction)

        val beyondScale = dnsLatencyGaugeState(5_000)
        assertEquals(1f, beyondScale.targetFraction, 0f)
        // The label must still show the actual measured value, not the clamped scale value.
        assertEquals("5000 ms", beyondScale.valueLabel)
        assertFalse(beyondScale.isEmpty)
    }

    @Test
    fun `low medium and high latency produce clearly different gauge levels`() {
        val low = dnsLatencyGaugeState(20)
        val medium = dnsLatencyGaugeState(100)
        val high = dnsLatencyGaugeState(350)

        assertTrue(low.targetFraction < medium.targetFraction)
        assertTrue(medium.targetFraction < high.targetFraction)
        assertTrue("low should be short", low.targetFraction < 0.2f)
        assertTrue("medium should be mid-range", medium.targetFraction in 0.15f..0.45f)
        assertTrue("high should be long but below full", high.targetFraction > 0.6f && high.targetFraction < 1f)
        // Real numeric latency labels are preserved at every level.
        assertEquals("20 ms", low.valueLabel)
        assertEquals("100 ms", medium.valueLabel)
        assertEquals("350 ms", high.valueLabel)
    }

    @Test
    fun `full gauge only represents the upper range boundary`() {
        val justBelowFull = dnsLatencyGaugeState(DNS_LATENCY_GAUGE_SCALE_MS - 1)
        val atFull = dnsLatencyGaugeState(DNS_LATENCY_GAUGE_SCALE_MS)
        val aboveFull = dnsLatencyGaugeState(DNS_LATENCY_GAUGE_SCALE_MS + 500)

        assertTrue(justBelowFull.targetFraction < 1f)
        assertEquals(1f, atFull.targetFraction, 0f)
        assertEquals(1f, aboveFull.targetFraction, 0f)
        assertEquals("${DNS_LATENCY_GAUGE_SCALE_MS} ms", atFull.valueLabel)
        assertEquals("${DNS_LATENCY_GAUGE_SCALE_MS + 500} ms", aboveFull.valueLabel)
    }

    @Test
    fun `small valid measurement gets a visible minimum and is never full`() {
        val tiny = dnsLatencyGaugeState(1)
        assertFalse(tiny.isEmpty)
        assertEquals(1, tiny.measuredLatencyMs)
        assertEquals("1 ms", tiny.valueLabel)
        assertTrue(tiny.targetFraction > 0f)
        assertTrue(tiny.targetFraction < 0.12f)
    }
}
