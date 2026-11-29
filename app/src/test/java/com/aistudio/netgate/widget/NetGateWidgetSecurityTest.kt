package com.aistudio.netgate.widget

import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.MainActivity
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
}
