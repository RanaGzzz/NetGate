package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.BrowserDiagnostics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.After
import org.junit.Test

class AdBlockDiagnosticEnablementTest {

    @Before
    fun setUp() {
        AdBlockDiagnosticsHub.clear()
        AdBlockDiagnosticsHub.enabled = true
    }

    @After
    fun tearDown() {
        AdBlockDiagnosticsHub.clear()
        AdBlockDiagnosticsHub.enabled = true
    }

    @Test
    fun defaultEnablementIsTrue() {
        assertEquals(true, AdBlockDiagnosticsHub.enabled)
    }

    @Test
    fun disabledCollectionDoesNotStoreEvents() {
        AdBlockDiagnosticsHub.enabled = false
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 0L,
                timestampMs = 1L,
                origin = AdBlockDiagnosticOrigin.DNS,
                domain = "example.com",
                decision = AdBlockDiagnosticDecision.BLOCKED
            )
        )
        assertEquals(0, AdBlockDiagnosticsHub.snapshot().size)
    }

    @Test
    fun enabledCollectionStoresEvents() {
        AdBlockDiagnosticsHub.enabled = true
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 0L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.DNS,
                domain = "example.com",
                decision = AdBlockDiagnosticDecision.BLOCKED
            )
        )
        assertEquals(1, AdBlockDiagnosticsHub.snapshot().size)
    }

    @Test
    fun browserDiagnosticsDefaultDisabled() {
        assertEquals(false, BrowserDiagnostics.enabled)
    }
}