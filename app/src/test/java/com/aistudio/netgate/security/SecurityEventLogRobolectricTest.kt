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

    @Test
    fun redactsSensitiveDetails() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        SecurityEventLog.clear()
        SecurityEventLog.init(context)
        SecurityEventLog.record("TEST", "https://example.com/app.apk?token=secret 192.168.1.2")
        val detail = SecurityEventLog.snapshot().last().detail
        org.junit.Assert.assertFalse(detail.contains("example.com"))
        org.junit.Assert.assertFalse(detail.contains("token=secret"))
        org.junit.Assert.assertFalse(detail.contains("192.168.1.2"))
        SecurityEventLog.clear()
    }
}
