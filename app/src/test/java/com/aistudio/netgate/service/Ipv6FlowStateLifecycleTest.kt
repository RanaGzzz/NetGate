package com.aistudio.netgate.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.After
import org.junit.Test

class Ipv6FlowStateLifecycleTest {

    @Before
    fun setUp() {
        TlsSniInspector.clearFlowStates()
    }

    @After
    fun tearDown() {
        TlsSniInspector.clearFlowStates()
    }

    @Test
    fun `ipv4 and ipv6 flow keys do not collide`() {
        val ipv4Key = TlsSniFlowKey("10.0.0.1", "93.184.216.34", 40000, 443)
        val ipv6Key = TlsSniFlowKey("32.0.0.1.0.0.0.0.0.0.0.0.0.0.0.1", "38.0.0.1.0.0.0.0.0.0.0.0.0.0.0.2", 40000, 443)

        assertFalse(ipv4Key == ipv6Key)
    }

    @Test
    fun `distinct ipv6 addresses remain distinct flow keys`() {
        val first = TlsSniFlowKey("32.0.0.1.0.0.0.0.0.0.0.0.0.0.0.1", "38.0.0.1.0.0.0.0.0.0.0.0.0.0.0.2", 40000, 443)
        val second = TlsSniFlowKey("32.0.0.1.0.0.0.0.0.0.0.0.0.0.0.2", "38.0.0.1.0.0.0.0.0.0.0.0.0.0.0.2", 40000, 443)

        assertFalse(first == second)
    }

    @Test
    fun `distinct ports remain distinct flow keys`() {
        val first = TlsSniFlowKey("32.0.0.1.0.0.0.0.0.0.0.0.0.0.0.1", "38.0.0.1.0.0.0.0.0.0.0.0.0.0.0.2", 40000, 443)
        val second = TlsSniFlowKey("32.0.0.1.0.0.0.0.0.0.0.0.0.0.0.1", "38.0.0.1.0.0.0.0.0.0.0.0.0.0.0.2", 40001, 443)

        assertFalse(first == second)
    }

    @Test
    fun `repeated blocked ipv6 flow is deduplicated`() {
        val key = TlsSniFlowKey("32.0.0.1.0.0.0.0.0.0.0.0.0.0.0.1", "38.0.0.1.0.0.0.0.0.0.0.0.0.0.0.2", 40000, 443)
        val inspection = TlsSniInspection("blocked.example", TlsSniInspectionStatus.BLOCKED)

        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, inspection, nowMillis = 1000L))
        assertFalse(TlsSniInspector.tryEmitDiagnostic(key, inspection, nowMillis = 1000L))
    }

    @Test
    fun `ipv6 flow remains available within lifetime`() {
        val key = TlsSniFlowKey("32.0.0.1.0.0.0.0.0.0.0.0.0.0.0.1", "38.0.0.1.0.0.0.0.0.0.0.0.0.0.0.2", 40000, 443)
        val inspection = TlsSniInspection("blocked.example", TlsSniInspectionStatus.BLOCKED)

        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, inspection, nowMillis = 1000L))
        assertFalse(TlsSniInspector.tryEmitDiagnostic(key, inspection, nowMillis = 1000L + TlsSniInspector.FLOW_EXPIRY_MILLIS))
    }

    @Test
    fun `expired ipv6 flow starts fresh`() {
        val key = TlsSniFlowKey("32.0.0.1.0.0.0.0.0.0.0.0.0.0.0.1", "38.0.0.1.0.0.0.0.0.0.0.0.0.0.0.2", 40000, 443)
        val inspection = TlsSniInspection("blocked.example", TlsSniInspectionStatus.BLOCKED)

        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, inspection, nowMillis = 1000L))
        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, inspection, nowMillis = 1000L + TlsSniInspector.FLOW_EXPIRY_MILLIS + 1))
    }

    @Test
    fun `flow state stays within configured capacity`() {
        for (i in 0 until TlsSniInspector.MAX_FLOW_STATES + 10) {
            val key = TlsSniFlowKey("32.0.0.1.0.0.0.0.0.0.0.0.0.0.0.$i", "38.0.0.1.0.0.0.0.0.0.0.0.0.0.0.2", 40000 + i, 443)
            val inspection = TlsSniInspection("host$i.example", TlsSniInspectionStatus.BLOCKED)
            TlsSniInspector.tryEmitDiagnostic(key, inspection, nowMillis = 1000L)
        }

        assertTrue(TlsSniInspector.flowStateCount() <= TlsSniInspector.MAX_FLOW_STATES)
    }

    @Test
    fun `new ipv6 flow can be tracked after capacity pressure`() {
        for (i in 0 until TlsSniInspector.MAX_FLOW_STATES + 5) {
            val key = TlsSniFlowKey("32.0.0.1.0.0.0.0.0.0.0.0.0.0.0.$i", "38.0.0.1.0.0.0.0.0.0.0.0.0.0.0.2", 40000 + i, 443)
            val inspection = TlsSniInspection("host$i.example", TlsSniInspectionStatus.BLOCKED)
            TlsSniInspector.tryEmitDiagnostic(key, inspection, nowMillis = 1000L)
        }

        val newKey = TlsSniFlowKey("32.0.0.2.0.0.0.0.0.0.0.0.0.0.0.1", "38.0.0.1.0.0.0.0.0.0.0.0.0.0.0.2", 50000, 443)
        val newInspection = TlsSniInspection("new.example", TlsSniInspectionStatus.BLOCKED)
        assertTrue(TlsSniInspector.tryEmitDiagnostic(newKey, newInspection, nowMillis = 1000L))
    }

    @Test
    fun `clear removes stale ipv6 flow state`() {
        val key = TlsSniFlowKey("32.0.0.1.0.0.0.0.0.0.0.0.0.0.0.1", "38.0.0.1.0.0.0.0.0.0.0.0.0.0.0.2", 40000, 443)
        val inspection = TlsSniInspection("blocked.example", TlsSniInspectionStatus.BLOCKED)

        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, inspection, nowMillis = 1000L))
        TlsSniInspector.clearFlowStates()
        assertEquals(0, TlsSniInspector.flowStateCount())
        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, inspection, nowMillis = 1000L))
    }

    @Test
    fun `unsupported ipv6 inspection does not become a block`() {
        val key = TlsSniFlowKey("32.0.0.1.0.0.0.0.0.0.0.0.0.0.0.1", "38.0.0.1.0.0.0.0.0.0.0.0.0.0.0.2", 40000, 443)
        val inspection = TlsSniInspection(null, TlsSniInspectionStatus.UNSUPPORTED)

        assertFalse(TlsSniInspector.tryEmitDiagnostic(key, inspection, nowMillis = 1000L))
        assertFalse(TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = 1000L))
    }
}
