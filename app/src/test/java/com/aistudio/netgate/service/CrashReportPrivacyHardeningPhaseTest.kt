package com.aistudio.netgate.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.service.AppLogLevel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class CrashReportPrivacyHardeningPhaseTest {

    @Test
    fun crashReportDoesNotLeakExceptionMessagesHostnamesUrlsOrSecrets() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppLogCollector.clear(context)
        CrashLogRecorder.clear(context)

        val messageSentinel = "SECRET_CRASH_MESSAGE_111"
        val causeSentinel = "SECRET_CAUSE_MESSAGE_222"
        val suppressedSentinel = "SECRET_SUPPRESSED_MESSAGE_333"
        val urlSentinel = "https://secret.example.test/private?token=abc123"
        val hostSentinel = "secret-host.example.test"
        val configSentinel = "apiKey=supersecretvalue"
        val credentialSentinel = "Bearer topsecrettoken"

        val cause = IllegalStateException("$causeSentinel $urlSentinel")
        val suppressed = UnsupportedOperationException("$suppressedSentinel $hostSentinel")
        val throwable = RuntimeException("$messageSentinel $configSentinel $credentialSentinel")
        throwable.addSuppressed(suppressed)
        throwable.initCause(cause)

        CrashLogRecorder.writeCrashReport(context, Thread.currentThread(), throwable)

        val reports = CrashLogRecorder.reports(context)
        assertTrue(reports.isNotEmpty())
        val report = reports.first()

        assertFalse(report.headline.contains(messageSentinel))
        assertFalse(report.headline.contains(causeSentinel))
        assertFalse(report.headline.contains(suppressedSentinel))
        assertFalse(report.headline.contains(urlSentinel))
        assertFalse(report.headline.contains(hostSentinel))
        assertFalse(report.headline.contains(configSentinel))
        assertFalse(report.headline.contains(credentialSentinel))

        assertFalse(report.detail.contains(messageSentinel))
        assertFalse(report.detail.contains(causeSentinel))
        assertFalse(report.detail.contains(suppressedSentinel))
        assertFalse(report.detail.contains(urlSentinel))
        assertFalse(report.detail.contains(hostSentinel))
        assertFalse(report.detail.contains(configSentinel))
        assertFalse(report.detail.contains(credentialSentinel))
        assertFalse(report.detail.contains("topsecrettoken"))

        assertTrue(report.detail.contains("RuntimeException"))
        assertTrue(report.detail.contains("IllegalStateException"))
        assertTrue(report.detail.contains("UnsupportedOperationException"))

        Thread.sleep(350L)
        val crashEntries = AppLogCollector.entries.value.filter { it.level == AppLogLevel.CRASH }
        assertTrue(crashEntries.isNotEmpty())
        crashEntries.forEach { entry ->
            assertFalse(entry.message.contains(messageSentinel))
            assertFalse(entry.message.contains(urlSentinel))
            assertFalse(entry.message.contains(hostSentinel))
            assertFalse(entry.message.contains(configSentinel))
            assertFalse(entry.message.contains(credentialSentinel))
            entry.stackTrace?.let { stackTrace ->
                assertFalse(stackTrace.contains(messageSentinel))
                assertFalse(stackTrace.contains(causeSentinel))
                assertFalse(stackTrace.contains(suppressedSentinel))
            }
        }

        val exported = AppLogCollector.formatForExport(AppLogCollector.entries.value)
        assertFalse(exported.contains(messageSentinel))
        assertFalse(exported.contains(causeSentinel))
        assertFalse(exported.contains(suppressedSentinel))
        assertFalse(exported.contains(urlSentinel))
        assertFalse(exported.contains(hostSentinel))
        assertFalse(exported.contains(configSentinel))
        assertFalse(exported.contains(credentialSentinel))
        assertFalse(exported.contains("topsecrettoken"))
    }

    @Test
    fun diagnosticExportRedactsSensitiveLogContent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppLogCollector.clear(context)

        val host = "secret-diagnostic-host.example.test"
        val url = "https://secret-diagnostic-url.example.test/path"
        val config = "apiKey=diagnosticsecret"
        val credential = "Bearer diagnosticcredential"

        AppLogCollector.error(
            tag = "Test",
            title = "Failure for $host",
            message = "url=$url config=$config auth=$credential"
        )

        Thread.sleep(350L)
        val exported = AppLogCollector.formatForExport(AppLogCollector.entries.value)
        assertFalse(exported.contains(host))
        assertFalse(exported.contains(url))
        assertFalse(exported.contains(config))
        assertFalse(exported.contains(credential))
        assertFalse(exported.contains("diagnosticsecret"))
        assertFalse(exported.contains("diagnosticcredential"))
        assertTrue(exported.contains("<host>") || exported.contains("<url>"))
    }
}
