package com.aistudio.netgate.service.recovery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminationClassificationTest {

    @Test
    fun allClassificationValuesExist() {
        val expected = setOf(
            TerminationClassification.CONFIRMED_ABNORMAL_TERMINATION,
            TerminationClassification.SUSPECTED_ABNORMAL_TERMINATION,
            TerminationClassification.RECOVERABLE_SERVICE_FAILURE,
            TerminationClassification.INTENTIONAL_SHUTDOWN,
            TerminationClassification.USER_DISABLED,
            TerminationClassification.PERMISSION_TRANSITION,
            TerminationClassification.NETWORK_TRANSITION,
            TerminationClassification.STALE_LIFECYCLE_OPERATION,
            TerminationClassification.REBOOT_INTERRUPTION,
            TerminationClassification.UNKNOWN_TERMINATION
        )
        assertEquals(10, TerminationClassification.values().size)
        assertEquals(expected, TerminationClassification.values().toSet())
    }

    @Test
    fun allConfidenceValuesExist() {
        assertEquals(3, TerminationConfidence.values().size)
        assertEquals(
            setOf(TerminationConfidence.LOW, TerminationConfidence.MEDIUM, TerminationConfidence.HIGH),
            TerminationConfidence.values().toSet()
        )
    }

    @Test
    fun evidenceConstructionWithBootIdentity() {
        val evidence = TerminationEvidence(
            classification = TerminationClassification.REBOOT_INTERRUPTION,
            confidence = TerminationConfidence.MEDIUM,
            reason = "boot identity changed",
            timestampMillis = 1234L,
            bootIdentity = "boot-42"
        )
        assertEquals(TerminationClassification.REBOOT_INTERRUPTION, evidence.classification)
        assertEquals(TerminationConfidence.MEDIUM, evidence.confidence)
        assertEquals("boot identity changed", evidence.reason)
        assertEquals(1234L, evidence.timestampMillis)
        assertEquals("boot-42", evidence.bootIdentity)
    }

    @Test
    fun evidenceConstructionWithoutBootIdentity() {
        val evidence = TerminationEvidence(
            classification = TerminationClassification.UNKNOWN_TERMINATION,
            confidence = TerminationConfidence.LOW,
            reason = "no evidence",
            timestampMillis = 0L
        )
        assertNull(evidence.bootIdentity)
    }

    @Test
    fun evidenceValueSemantics() {
        val a = TerminationEvidence(
            TerminationClassification.INTENTIONAL_SHUTDOWN,
            TerminationConfidence.HIGH,
            "clean stop",
            10L
        )
        val b = TerminationEvidence(
            TerminationClassification.INTENTIONAL_SHUTDOWN,
            TerminationConfidence.HIGH,
            "clean stop",
            10L
        )
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
    }

}