package com.aistudio.netgate.data.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DataSpikeDetectorTest {

    private val threshold = 100L

    @Test
    fun `a burst inside the window crosses the threshold`() {
        val detector = DataSpikeDetector(windowMs = 60_000L, cooldownMs = 300_000L)
        detector.record(1_000L, 40L)
        detector.record(2_000L, 70L)
        assertTrue(detector.shouldAlert(2_000L, threshold))
    }

    @Test
    fun `bytes older than the window do not count`() {
        val detector = DataSpikeDetector(windowMs = 60_000L, cooldownMs = 300_000L)
        detector.record(1_000L, 90L)
        detector.record(70_000L, 20L)
        assertFalse(detector.shouldAlert(70_000L, threshold))
    }

    @Test
    fun `a second alert waits for the cooldown`() {
        val detector = DataSpikeDetector(windowMs = 60_000L, cooldownMs = 300_000L)
        detector.record(1_000L, 150L)
        assertTrue(detector.shouldAlert(1_000L, threshold))
        detector.record(2_000L, 150L)
        assertFalse(detector.shouldAlert(2_000L, threshold))
        detector.record(301_000L, 150L)
        assertTrue(detector.shouldAlert(301_000L, threshold))
    }

    @Test
    fun `a zero configured threshold never alerts`() {
        val detector = DataSpikeDetector()
        detector.record(1_000L, 1_000L)
        assertFalse(detector.shouldAlert(1_000L, 0L))
    }
}
