package com.aistudio.netgate.widget

import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.MainActivity
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateWidgetSecurityTest {

    @Test
    fun `widget action receiver is not exported`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val info = context.packageManager.getReceiverInfo(
            android.content.ComponentName(context, NetGateWidgetActionReceiver::class.java),
            PackageManager.GET_META_DATA
        )
        assertFalse("NetGateWidgetActionReceiver must not be exported", info.exported)
    }

    @Test
    fun `widget provider remains exported for system updates`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val info = context.packageManager.getReceiverInfo(
            android.content.ComponentName(context, NetGateWidgetProvider::class.java),
            PackageManager.GET_META_DATA
        )
        assertTrue("NetGateWidgetProvider must remain exported for APPWIDGET_UPDATE", info.exported)
    }

    @Test
    fun `handleWidgetAction ignores unknown actions`() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        // Should not throw for an unknown/forged action string.
        NetGateWidgetProvider.handleWidgetAction(context, "com.attacker.FORGED_ACTION")
    }

    @Test
    fun `broadcast widget ids not owned by this provider are dropped`() {
        // APPWIDGET_UPDATE can be delivered to the exported provider by any app, so its id list is
        // untrusted: updating a foreign id throws SecurityException inside the update coroutine.
        val kept = NetGateWidgetProvider.filterOwnedWidgetIds(
            requested = intArrayOf(7, 424242, 8, 999999),
            owned = intArrayOf(7, 8)
        )
        assertArrayEquals(intArrayOf(7, 8), kept)
    }

    @Test
    fun `a broadcast with only forged ids updates nothing`() {
        val kept = NetGateWidgetProvider.filterOwnedWidgetIds(
            requested = intArrayOf(424242, 999999),
            owned = intArrayOf(7, 8)
        )
        assertEquals(0, kept.size)
    }

    @Test
    fun `duplicate requested ids are updated once`() {
        val kept = NetGateWidgetProvider.filterOwnedWidgetIds(
            requested = intArrayOf(7, 7, 7),
            owned = intArrayOf(7, 8)
        )
        assertArrayEquals(intArrayOf(7), kept)
    }

    @Test
    fun `no owned widgets means no update work`() {
        val kept = NetGateWidgetProvider.filterOwnedWidgetIds(
            requested = intArrayOf(7, 8),
            owned = IntArray(0)
        )
        assertEquals(0, kept.size)
    }
}
