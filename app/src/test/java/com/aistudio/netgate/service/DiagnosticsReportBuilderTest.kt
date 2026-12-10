package com.aistudio.netgate.service

import com.aistudio.netgate.BuildConfig
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsReportBuilderTest {

    @Test
    fun `redacts sensitive data and keeps app version`() {
        val entry = AppLogEntry(
            id = 1L,
            timestampMs = System.currentTimeMillis(),
            level = AppLogLevel.INFO,
            tag = "Tag",
            title = "title 192.168.1.5 fe80::1 aa:bb:cc:dd:ee:ff SSID \"HomeWifi\" com.other.app example.com",
            message = "message"
        )
        val report = DiagnosticsReportBuilder.build(logs = listOf(entry))

        assertFalse(report.contains("192.168.1.5"))
        assertFalse(report.contains("fe80::1"))
        assertFalse(report.contains("aa:bb:cc:dd:ee:ff"))
        assertFalse(report.contains("HomeWifi"))
        assertFalse(report.contains("com.other.app"))
        assertFalse(report.contains("example.com"))
        assertTrue(report.contains("NetGate v${BuildConfig.VERSION_NAME}"))
    }

    @Test
    fun `optional backdrop capture summary is included when provided`() {
        val report = DiagnosticsReportBuilder.build(backdropCaptureSummary = "Backdrop summary text")

        assertTrue(report.contains("Backdrop capture:"))
        assertTrue(report.contains("Backdrop summary text"))
    }

    @Test
    fun `backdrop capture section is omitted when not provided`() {
        val report = DiagnosticsReportBuilder.build()

        assertFalse(report.contains("Backdrop capture:"))
    }
}
