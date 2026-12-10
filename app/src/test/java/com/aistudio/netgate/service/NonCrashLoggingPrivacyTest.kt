package com.aistudio.netgate.service

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.model.VpnDpiLogCategory
import com.aistudio.netgate.ui.VpnDpiLogMonitor
import com.aistudio.netgate.ui.update.AppUpdateController
import com.aistudio.netgate.data.model.VpnDpiLogSeverity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class NonCrashLoggingPrivacyTest {

    @Test
    fun appLogCollectorErrorDoesNotStoreThrowableMessages() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppLogCollector.clear(context)

        val sentinel = "SECRET_NONCRASH_MESSAGE_11111"
        val causeSentinel = "SECRET_NONCRASH_CAUSE_22222"
        val suppressedSentinel = "SECRET_NONCRASH_SUPPRESSED_33333"

        val cause = IllegalStateException(causeSentinel)
        val suppressed = UnsupportedOperationException(suppressedSentinel)
        val throwable = RuntimeException(sentinel)
        throwable.addSuppressed(suppressed)
        throwable.initCause(cause)

        AppLogCollector.error(
            tag = "Test",
            title = "Test failure",
            message = "Test failure",
            throwable = throwable
        )

        Thread.sleep(350L)
        val entries = AppLogCollector.entries.value
        assertTrue(entries.isNotEmpty())
        entries.forEach { entry ->
            assertFalse(entry.message.contains(sentinel))
            assertFalse(entry.message.contains(causeSentinel))
            assertFalse(entry.message.contains(suppressedSentinel))
            entry.stackTrace?.let { stackTrace ->
                assertFalse(stackTrace.contains(sentinel))
                assertFalse(stackTrace.contains(causeSentinel))
                assertFalse(stackTrace.contains(suppressedSentinel))
                assertTrue(stackTrace.contains("RuntimeException"))
                assertTrue(stackTrace.contains("IllegalStateException"))
                assertTrue(stackTrace.contains("UnsupportedOperationException"))
            }
        }

        val exported = AppLogCollector.formatForExport(entries)
        assertFalse(exported.contains(sentinel))
        assertFalse(exported.contains(causeSentinel))
        assertFalse(exported.contains(suppressedSentinel))
    }

    @Test
    fun vpnDpiLogMonitorMirrorsOnlySafeSummaries() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppLogCollector.clear(context)

        val profileName = "SECRET_PROFILE_NAME_44444"
        val endpoint = "SECRET_ENDPOINT_HOST_55555"
        val tunnelAddress = "10.99.88.77"
        val detail = "Endpoint $endpoint • Tunnel $tunnelAddress • Profile $profileName"

        val monitor = VpnDpiLogMonitor()
        monitor.record(
            category = VpnDpiLogCategory.VPN_GUARD,
            severity = VpnDpiLogSeverity.ERROR,
            title = "VPN Guard Error ($profileName)",
            detail = detail
        )

        // In-app log keeps full detail.
        assertTrue(monitor.logs.value.first().detail.contains(profileName))
        assertTrue(monitor.logs.value.first().detail.contains(endpoint))

        Thread.sleep(350L)
        val entries = AppLogCollector.entries.value
        assertTrue(entries.isNotEmpty())
        entries.forEach { entry ->
            assertFalse(entry.title.contains(profileName))
            assertFalse(entry.message.contains(profileName))
            assertFalse(entry.message.contains(endpoint))
            assertFalse(entry.message.contains(tunnelAddress))
        }

        val exported = AppLogCollector.formatForExport(entries)
        assertFalse(exported.contains(profileName))
        assertFalse(exported.contains(endpoint))
        assertFalse(exported.contains(tunnelAddress))
    }

    @Test
    fun appUpdateControllerDoesNotLogRawErrorMessages() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        AppLogCollector.clear(context)

        val sentinel = "SECRET_UPDATE_ERROR_MESSAGE_99999"
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val controller = AppUpdateController(
            appContext = context,
            scope = scope,
            sendSnackbar = {},
            readOtaManifestUrl = { "https://example.com/manifest" },
            readIncludeBeta = { false },
            checkOta = { _, _, _, _ ->
                Result.failure(RuntimeException(sentinel))
            },
            checkGitHub = { null }
        )

        controller.checkForGitHubUpdates(userInitiated = true)
        Thread.sleep(500L)

        val entries = AppLogCollector.entries.value
        assertTrue(entries.isNotEmpty())
        entries.forEach { entry ->
            assertFalse(entry.title.contains(sentinel))
            assertFalse(entry.message.contains(sentinel))
            entry.stackTrace?.let { stackTrace ->
                assertFalse(stackTrace.contains(sentinel))
            }
        }
        val exported = AppLogCollector.formatForExport(entries)
        assertFalse(exported.contains(sentinel))
    }
}
