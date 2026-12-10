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
class CrashLogRecorderPrivacyTest {

    @Test
    fun crashMessagesAreRedactedFromPersistedAndSharedDiagnostics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppLogCollector.clear(context)
        CrashLogRecorder.clear(context)

        val sentinel = "SECRET_CRASH_MESSAGE_SENTINEL_12345"
        val causeSentinel = "SECRET_CAUSE_MESSAGE_67890"
        val suppressedSentinel = "SECRET_SUPPRESSED_MESSAGE_54321"

        val cause = IllegalStateException(causeSentinel)
        val suppressed = UnsupportedOperationException(suppressedSentinel)
        val throwable = RuntimeException(sentinel)
        throwable.addSuppressed(suppressed)
        throwable.initCause(cause)

        CrashLogRecorder.writeCrashReport(context, Thread.currentThread(), throwable)

        val reports = CrashLogRecorder.reports(context)
        assertTrue(reports.isNotEmpty())
        val report = reports.first()
        assertFalse(report.headline.contains(sentinel))
        assertFalse(report.headline.contains(causeSentinel))
        assertFalse(report.headline.contains(suppressedSentinel))
        assertFalse(report.detail.contains(sentinel))
        assertFalse(report.detail.contains(causeSentinel))
        assertFalse(report.detail.contains(suppressedSentinel))
        assertTrue(report.detail.contains("RuntimeException"))
        assertTrue(report.detail.contains("IllegalStateException"))
        assertTrue(report.detail.contains("UnsupportedOperationException"))

        Thread.sleep(350L)
        val crashEntries = AppLogCollector.entries.value.filter { it.level == AppLogLevel.CRASH }
        assertTrue(crashEntries.isNotEmpty())
        crashEntries.forEach { entry ->
            assertFalse(entry.message.contains(sentinel))
            assertFalse(entry.message.contains(causeSentinel))
            assertFalse(entry.message.contains(suppressedSentinel))
            entry.stackTrace?.let { stackTrace ->
                assertFalse(stackTrace.contains(sentinel))
                assertFalse(stackTrace.contains(causeSentinel))
                assertFalse(stackTrace.contains(suppressedSentinel))
            }
        }

        val exported = AppLogCollector.formatForExport(AppLogCollector.entries.value)
        assertFalse(exported.contains(sentinel))
        assertFalse(exported.contains(causeSentinel))
        assertFalse(exported.contains(suppressedSentinel))
    }
}
