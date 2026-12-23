package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import com.aistudio.netgate.service.AdFilterListRefreshScheduler
import com.aistudio.netgate.service.AdFilterListRefreshWorker
import kotlinx.coroutines.delay
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdFilterListRefreshWorkerSchedulerTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val config = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.DEBUG)
            .build()
        runCatching { WorkManager.initialize(context, config) }
        AdFilterListRefreshWorker.refreshOverride = null
        AdFilterListRefreshScheduler.cancel(context)
    }

    @After
    fun tearDown() {
        AdFilterListRefreshWorker.refreshOverride = null
        AdFilterListRefreshScheduler.cancel(context)
    }

    @Test
    fun workerReportsSuccess() {
        AdFilterListRefreshWorker.refreshOverride = { androidx.work.ListenableWorker.Result.success() }
        val worker = TestListenableWorkerBuilder<AdFilterListRefreshWorker>(context).build()
        val result = worker.startWork().get()
        assertEquals(androidx.work.ListenableWorker.Result.success(), result)
    }

    @Test
    fun workerReportsFailure() {
        AdFilterListRefreshWorker.refreshOverride = { androidx.work.ListenableWorker.Result.failure() }
        val worker = TestListenableWorkerBuilder<AdFilterListRefreshWorker>(context).build()
        val result = worker.startWork().get()
        assertEquals(androidx.work.ListenableWorker.Result.failure(), result)
    }

    @Test
    fun workerCancellationCancelsWork() {
        AdFilterListRefreshWorker.refreshOverride = {
            delay(10_000)
            androidx.work.ListenableWorker.Result.success()
        }
        val worker = TestListenableWorkerBuilder<AdFilterListRefreshWorker>(context).build()
        val future = worker.startWork()
        future.cancel(true)
        assertTrue(future.isCancelled)
    }

    @Test
    fun schedulerCreatesUniqueConnectedPeriodicWork() {
        AdFilterListRefreshScheduler.schedule(context)
        val infos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork("netgate_ad_filter_refresh")
            .get()
        assertEquals(1, infos.size)
        val constraints = infos.first().constraints
        assertEquals(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(), constraints)
    }

    @Test
    fun schedulerPreservesExistingWorkWithKeep() {
        AdFilterListRefreshScheduler.schedule(context)
        val firstId = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork("netgate_ad_filter_refresh")
            .get().first().id
        AdFilterListRefreshScheduler.schedule(context)
        val secondId = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork("netgate_ad_filter_refresh")
            .get().first().id
        assertEquals(firstId, secondId)
    }

    @Test
    fun schedulerCancellationTargetsUniqueWork() {
        AdFilterListRefreshScheduler.schedule(context)
        AdFilterListRefreshScheduler.cancel(context)
        val infos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork("netgate_ad_filter_refresh")
            .get()
        assertTrue(infos.isEmpty() || infos.all { it.state == WorkInfo.State.CANCELLED })
    }
}
