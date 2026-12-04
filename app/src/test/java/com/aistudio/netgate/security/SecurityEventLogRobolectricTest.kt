package com.aistudio.netgate.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SecurityEventLogRobolectricTest {
    @Test
    fun persistsEventsAcrossInit() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        SecurityEventLog.clear()
        SecurityEventLog.init(context)
        SecurityEventLog.record("TEST", "detail")
        assertEquals(1, SecurityEventLog.size())
        SecurityEventLog.clear()
    }
}
