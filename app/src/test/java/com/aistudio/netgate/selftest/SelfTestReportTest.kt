package com.aistudio.netgate.selftest

import org.junit.Assert.assertFalse
import com.aistudio.netgate.selftest.SelfTestReportMetadata
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfTestReportTest {

    @Test
    fun `shared report redacts crash headline`() {
        val sentinel = "SECRET_CRASH_HEADLINE_MESSAGE"
        val metadata = SelfTestReportMetadata(
            appVersion = "3.11.0",
            versionCode = 26,
            buildType = "release",
            gitCommitSha = "334798a632c6edd1a7593abc02e285813112b00c",
            isMinified = true,
            androidApi = 35,
            deviceModel = "Test Device",
            generatedAtMs = 1L,
            latestCrashHeadline = "RuntimeException: $sentinel"
        )

        val markdown = SelfTestReport.markdown(metadata, emptyList())

        assertFalse(markdown.contains(sentinel))
        assertTrue(markdown.contains("RuntimeException"))
    }

    @Test
    fun `redact preserves NetGate stack trace and strips other packages`() {
        val stack = """
            java.lang.IllegalStateException: boom
                at com.aistudio.netgate.service.NetGateVpnService.rebuildTunnel(NetGateVpnService.kt:10)
                at com.example.otherapp.Foo.bar(Foo.kt:5)
                at java.lang.Thread.run(Thread.java:819)
                at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:33)
        """.trimIndent()

        val redacted = SelfTestReport.redact(stack)

        assertTrue(redacted.contains("com.aistudio.netgate.service.NetGateVpnService.rebuildTunnel"))
        assertTrue(redacted.contains("java.lang.IllegalStateException"))
        assertTrue(redacted.contains("kotlin.coroutines.jvm.internal.BaseContinuationImpl"))
        assertTrue(!redacted.contains("com.example.otherapp"))
        assertTrue(redacted.contains("<package>"))
    }

    @Test
    fun `redact keeps log timestamps`() {
        val text = "12:34:56.789 start and 09:08:07 end"
        val redacted = SelfTestReport.redact(text)
        assertTrue(redacted.contains("12:34:56.789"))
        assertTrue(redacted.contains("09:08:07"))
        assertTrue(!redacted.contains("<ip>"))
    }

    @Test
    fun `redact redacts hyphenated hostname prefixes as one token`() {
        val text = "Resolved amazon-tam-api.example.com"
        val redacted = SelfTestReport.redact(text)
        assertTrue(redacted.contains("<host>"))
        assertTrue(!redacted.contains("amazon-tam"))
    }

    @Test
    fun `redact masks mac addresses and wifi identities`() {
        val text = "BSSID aa:bb:cc:dd:ee:ff SSID: HomeNetwork MAC 11:22:33:44:55:66"
        val redacted = SelfTestReport.redact(text)

        assertTrue(redacted.contains("<bssid>"))
        assertTrue(redacted.contains("<ssid>"))
        assertTrue(redacted.contains("<mac>"))
        assertFalse(redacted.contains("aa:bb:cc:dd:ee:ff"))
        assertFalse(redacted.contains("HomeNetwork"))
        assertFalse(redacted.contains("11:22:33:44:55:66"))
    }

    @Test
    fun `redact strips ips and hostnames`() {
        val text = "Connected to 192.0.2.1 and api.example.com"
        val redacted = SelfTestReport.redact(text)
        assertTrue(!redacted.contains("192.0.2.1"))
        assertTrue(redacted.contains("<ip>"))
        assertTrue(redacted.contains("<host>") || redacted.contains("<package>"))
    }

    @Test
    fun `redact covers two-segment package names`() {
        val twoSegment = SelfTestReport.redact("com.example")
        val threeSegment = SelfTestReport.redact("com.example.netgate")

        assertTrue(!twoSegment.contains("com.example"))
        assertTrue(twoSegment.contains("<package>"))
        assertTrue(!threeSegment.contains("com.example.netgate"))
        assertTrue(threeSegment.contains("<package>"))
    }
}