package com.aistudio.netgate.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ServiceEventLogPersistenceTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun setUp() {
        ServiceEventLog.install(context, reload = true)
        ServiceEventLog.clear()
    }

    @Test
    fun `only the tail and the counters survive a reload`() {
        repeat(ServiceEventLog.PERSISTED_EVENTS + 10) { index ->
            ServiceEventLog.record(
                LiveServiceId.HOTSPOT,
                ServiceEventKind.INFO,
                "event $index",
                index.toLong(),
                if (index == 0) ServiceEventCounter.RECOVERY else null
            )
        }

        ServiceEventLog.install(context, reload = true)

        val restored = ServiceEventLog.recent()
        assertEquals(ServiceEventLog.PERSISTED_EVENTS, restored.size)
        assertEquals("event ${ServiceEventLog.PERSISTED_EVENTS + 9}", restored.last().message)
        assertEquals(ServiceEventLog.PERSISTED_EVENTS + 9L, restored.last().timestampMs)
        assertEquals(1, ServiceEventLog.counters.value.recoveries)
    }

    @Test
    fun `clear removes the persisted tail and counters`() {
        ServiceEventLog.record(
            LiveServiceId.VPN_GUARD,
            ServiceEventKind.RECOVERY,
            "recovered",
            1L,
            ServiceEventCounter.RECOVERY
        )

        ServiceEventLog.clear()
        ServiceEventLog.install(context, reload = true)

        assertTrue(ServiceEventLog.recent().isEmpty())
        assertEquals(ServiceEventCounters(), ServiceEventLog.counters.value)
    }

    @Test
    fun `corrupt state is ignored instead of crashing`() {
        context.getSharedPreferences("netgate_service_events", Context.MODE_PRIVATE)
            .edit()
            .putString("state_v1", "{not json")
            .commit()

        ServiceEventLog.install(context, reload = true)

        assertTrue(ServiceEventLog.recent().isEmpty())
        assertEquals(ServiceEventCounters(), ServiceEventLog.counters.value)
    }
}
