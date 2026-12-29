package com.aistudio.netgate.service

import com.aistudio.netgate.service.TlsSniFlowKey
import com.aistudio.netgate.service.TlsSniInspection
import com.aistudio.netgate.service.TlsSniInspectionStatus
import com.aistudio.netgate.service.TlsSniInspector
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.test.core.app.ApplicationProvider

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TlsSniFlowStateCleanupTest {

    @After
    fun tearDown() {
        TlsSniInspector.clearFlowStates()
    }

    @Test
    fun `clearFlowStates empties seeded flow state`() {
        val key = TlsSniFlowKey("10.0.0.1", "10.0.0.2", 1234, 443)
        val inspection = TlsSniInspection("ads.example", TlsSniInspectionStatus.BLOCKED)
        TlsSniInspector.tryEmitDiagnostic(key, inspection)
        assertEquals(1, TlsSniInspector.flowStateCount())

        TlsSniInspector.clearFlowStates()

        assertEquals(0, TlsSniInspector.flowStateCount())
    }

    @Test
    fun `repeated clearFlowStates is safe`() {
        TlsSniInspector.clearFlowStates()
        TlsSniInspector.clearFlowStates()
        assertEquals(0, TlsSniInspector.flowStateCount())
    }

    @Test
    fun `concurrent inspection and cleanup do not corrupt state`() {
        TlsSniInspector.clearFlowStates()
        val threads = (1..8).map { index ->
            Thread {
                val key = TlsSniFlowKey("10.0.0.$index", "10.0.0.99", 1000 + index, 443)
                val inspection = TlsSniInspection("ads.example", TlsSniInspectionStatus.BLOCKED)
                repeat(100) {
                    TlsSniInspector.tryEmitDiagnostic(key, inspection)
                }
            }
        }
        val cleaner = Thread {
            repeat(50) {
                TlsSniInspector.clearFlowStates()
                Thread.yield()
            }
        }
        threads.forEach { it.start() }
        cleaner.start()
        threads.forEach { it.join() }
        cleaner.join()
        assertTrue(TlsSniInspector.flowStateCount() <= TlsSniInspector.MAX_FLOW_STATES)
    }
}
