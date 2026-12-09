package com.aistudio.netgate.selftest

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SelfTestChecksFilterTest {

    @Test
    fun `keeps non-active checks and drops all three active ones`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val all = SelfTestChecks.all(context)
        val filtered = all.filter { !it.active }

        assertEquals(3, all.count { it.active })
        assertEquals(all.size - 3, filtered.size)
        assertTrue(filtered.none { it.active })

        val filteredIds = filtered.map { it.id }
        assertFalse(filteredIds.contains("active-firewall-restart"))
        assertFalse(filteredIds.contains("active-speed-test"))
        assertFalse(filteredIds.contains("active-hotspot-bind"))
    }
}
