package com.aistudio.netgate.health

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.ui.FirewallUiState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HealthCheckCollectorTest {

    @Test
    fun collectProducesReportWithCoreItems() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val collector = HealthCheckCollector(context)
        val report = collector.collect(FirewallUiState(), AdvancedPreferencesState())
        assertNotNull(report)
        assertTrue(report.items.isNotEmpty())
        val ids = report.items.map { it.id }
        assertTrue("vpn-consent" in ids)
        assertTrue("notifications" in ids)
        assertTrue("tunnel" in ids)
    }

    @Test
    fun notSupportedIsDistinctFromCritical() {
        // Severity enum semantics: NOT_SUPPORTED is not a failure severity.
        assertTrue(!HealthSeverity.NOT_SUPPORTED.isProblem)
        assertTrue(HealthSeverity.CRITICAL.isProblem)
        assertTrue(HealthSeverity.WARNING.isProblem)
    }
}
