package com.aistudio.netgate.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HotspotProxyManagerTest {

    @Test
    fun `queryOsTetheringBytesToday returns 0 when service is missing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val method = HotspotProxyManager::class.java.getDeclaredMethod(
            "queryOsTetheringBytesToday",
            Context::class.java
        )
        method.isAccessible = true
        val result = method.invoke(HotspotProxyManager, context) as Long
        assertEquals(0L, result)
    }
}
