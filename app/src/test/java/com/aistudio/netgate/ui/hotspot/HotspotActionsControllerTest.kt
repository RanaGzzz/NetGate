package com.aistudio.netgate.ui.hotspot

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.local.FirewallPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HotspotActionsControllerTest {

    @Test
    fun `approving a client updates the store and posts the snackbar`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val advanced = AdvancedPreferences(context)
        val prefs = FirewallPreferences(context)
        val snackbars = mutableListOf<String>()
        val controller = HotspotActionsController(
            appContext = context as android.app.Application,
            scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO),
            advancedPreferencesStore = advanced,
            readPreferences = { prefs },
            sendSnackbar = { snackbars += it },
            resetClientStats = {},
            clearAllClientStats = {},
            refreshEnvironment = {}
        )

        runBlocking {
            controller.approveHotspotClient("192.168.43.5")
            delay(500)
            assertTrue(snackbars.contains("Device 192.168.43.5 approved"))
            assertTrue(advanced.snapshot().hotspotApprovedClientIps.contains("192.168.43.5"))
        }
    }

    @Test
    fun `blocking a client updates the store and posts the snackbar`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val advanced = AdvancedPreferences(context)
        val prefs = FirewallPreferences(context)
        val snackbars = mutableListOf<String>()
        val controller = HotspotActionsController(
            appContext = context as android.app.Application,
            scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO),
            advancedPreferencesStore = advanced,
            readPreferences = { prefs },
            sendSnackbar = { snackbars += it },
            resetClientStats = {},
            clearAllClientStats = {},
            refreshEnvironment = {}
        )

        runBlocking {
            controller.blockHotspotClient("192.168.43.9")
            delay(500)
            assertTrue(snackbars.contains("Device 192.168.43.9 blocked"))
            assertTrue(prefs.preferencesFlow.first().hotspotBlockedClientIps.contains("192.168.43.9"))
        }
    }

    @Test
    fun `resetHotspotClientStats calls the manager once`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val advanced = AdvancedPreferences(context)
        val prefs = FirewallPreferences(context)
        val snackbars = mutableListOf<String>()
        var calls = 0
        val controller = HotspotActionsController(
            appContext = context as android.app.Application,
            scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO),
            advancedPreferencesStore = advanced,
            readPreferences = { prefs },
            sendSnackbar = { snackbars += it },
            resetClientStats = { calls++ },
            clearAllClientStats = {},
            refreshEnvironment = {}
        )

        controller.resetHotspotClientStats("192.168.43.7")
        assertEquals(1, calls)
        assertTrue(snackbars.contains("Cleared usage counter for 192.168.43.7"))
    }
}
