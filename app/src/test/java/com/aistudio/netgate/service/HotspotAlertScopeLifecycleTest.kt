package com.aistudio.netgate.service

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HotspotAlertScopeLifecycleTest {

    @Test
    fun `hotspot stop cancels pending alert work`() {
        val scopeField = HotspotProxyManager::class.java.getDeclaredField("alertScope")
        scopeField.isAccessible = true
        val scope = scopeField.get(HotspotProxyManager) as CoroutineScope

        val neverCompletes = CompletableDeferred<Unit>()
        val job = scope.launch { neverCompletes.await() }

        HotspotProxyManager.stop(null)

        assertTrue(job.isCancelled)
    }

    @Test
    fun `hotspot restart can launch new alert work after stop`() {
        HotspotProxyManager.stop(null)

        val scopeField = HotspotProxyManager::class.java.getDeclaredField("alertScope")
        scopeField.isAccessible = true
        val scope = scopeField.get(HotspotProxyManager) as CoroutineScope

        val job = scope.launch { 42 }
        assertTrue(job.isActive || job.isCompleted)
    }

    @Test
    fun `hotspot alert job remains active after stop`() {
        val jobField = HotspotProxyManager::class.java.getDeclaredField("alertJob")
        jobField.isAccessible = true
        val job = jobField.get(HotspotProxyManager) as Job

        HotspotProxyManager.stop(null)

        assertTrue(job.isActive)
    }
}
