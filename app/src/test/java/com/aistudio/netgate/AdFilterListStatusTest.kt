package com.aistudio.netgate

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdFilterListDao
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.model.AdFilterCacheIntegrityStatus
import com.aistudio.netgate.data.model.AdFilterListStatus
import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.AdFilterListRefreshManager
import com.aistudio.netgate.service.AdFilterListStatusReporter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdFilterListStatusTest {

    private lateinit var context: Context
    private lateinit var database: NetGateDatabase
    private lateinit var dao: AdFilterListDao

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, NetGateDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.adFilterListDao()
        runBlocking { dao.insertMissingFilterLists(AdBlockFilterEngine.DEFAULT_AD_FILTER_LISTS) }
    }

    @After
    fun tearDown() {
        AdBlockFilterEngine.deleteCacheFiles(context, "oisd_big")
        AdBlockFilterEngine.deleteCacheFiles(context, "adguard_dns")
        database.close()
    }

    @Test
    fun successfulRefreshReportsSuccessfulStatus() = runTest {
        val manager = AdFilterListRefreshManager(
            dao = dao,
            download = { list ->
                AdBlockFilterEngine.writeCompressedCache(context, list.id, listOf("ad.example.com"))
                Result.success(3)
            },
            connectivityAvailable = { true },
            sleeper = { }
        )

        assertTrue(manager.refresh("oisd_big").isSuccess)
        val report = AdFilterListStatusReporter.report(context, dao, "oisd_big")!!
        assertEquals(AdFilterListStatus.SUCCESSFUL, report.status)
        assertEquals(AdFilterCacheIntegrityStatus.VALID, report.cacheIntegrity)
        assertTrue(report.lastRefreshAttemptAt > 0L)
        assertNull(report.lastRefreshError)
    }

    @Test
    fun failedRefreshReportsFailedAndPreservesLastSuccessfulSync() = runTest {
        dao.updateSyncStats("oisd_big", 5, 123L)
        val manager = AdFilterListRefreshManager(
            dao = dao,
            download = { Result.failure(IOException("boom")) },
            connectivityAvailable = { true },
            sleeper = { },
            maxRetries = 1
        )

        assertTrue(manager.refresh("oisd_big").isFailure)
        val report = AdFilterListStatusReporter.report(context, dao, "oisd_big")!!
        assertEquals(AdFilterListStatus.FAILED, report.status)
        assertEquals(123L, report.lastSuccessfulSyncAt)
        assertNotNull(report.lastRefreshError)
        assertTrue(report.retryCount >= 1)
    }

    @Test
    fun disabledListReportsDisabled() = runTest {
        dao.setListEnabled("oisd_big", false)
        val report = AdFilterListStatusReporter.report(context, dao, "oisd_big")!!
        assertEquals(AdFilterListStatus.DISABLED, report.status)
    }

    @Test
    fun invalidCacheReportsInvalidCache() = runTest {
        val cache = AdBlockFilterEngine.getCacheFile(context, "oisd_big")
        cache.parentFile?.mkdirs()
        cache.writeBytes(byteArrayOf(1, 2, 3, 4))
        val report = AdFilterListStatusReporter.report(context, dao, "oisd_big")!!
        assertEquals(AdFilterListStatus.INVALID_CACHE, report.status)
        assertEquals(AdFilterCacheIntegrityStatus.INVALID, report.cacheIntegrity)
    }

    @Test
    fun aggregateSummaryAndFailureIsolation() = runTest {
        val successManager = AdFilterListRefreshManager(
            dao = dao,
            download = { list ->
                AdBlockFilterEngine.writeCompressedCache(context, list.id, listOf("ok.example.com"))
                Result.success(2)
            },
            connectivityAvailable = { true },
            sleeper = { }
        )
        val failingManager = AdFilterListRefreshManager(
            dao = dao,
            download = { Result.failure(IOException("boom")) },
            connectivityAvailable = { true },
            sleeper = { },
            maxRetries = 0
        )

        assertTrue(successManager.refresh("oisd_big").isSuccess)
        assertTrue(failingManager.refresh("adguard_dns").isFailure)

        val summary = AdFilterListStatusReporter.healthSummary(context, dao)
        assertEquals(22, summary.totalLists)
        assertEquals(AdBlockFilterEngine.DEFAULT_AD_FILTER_LISTS.size, summary.totalLists)
        assertTrue(summary.healthyLists >= 1)
        assertTrue(summary.failedLists >= 1)
    }

    @Test
    fun missingCacheAfterPriorSyncReportsUnavailableWithHistory() = runTest {
        dao.updateSyncStats("oisd_big", 5, 123L)
        AdBlockFilterEngine.deleteCacheFiles(context, "oisd_big")
        val report = AdFilterListStatusReporter.report(context, dao, "oisd_big")!!
        assertEquals(AdFilterListStatus.UNAVAILABLE, report.status)
        assertEquals(AdFilterCacheIntegrityStatus.MISSING, report.cacheIntegrity)
        assertEquals(123L, report.lastSuccessfulSyncAt)
    }

    @Test
    fun missingCacheNeverSyncedReportsUnavailableWithoutHistory() = runTest {
        AdBlockFilterEngine.deleteCacheFiles(context, "oisd_big")
        val report = AdFilterListStatusReporter.report(context, dao, "oisd_big")!!
        assertEquals(AdFilterListStatus.UNAVAILABLE, report.status)
        assertEquals(AdFilterCacheIntegrityStatus.MISSING, report.cacheIntegrity)
        assertEquals(0L, report.lastSuccessfulSyncAt)
    }

    @Test
    fun databaseFailurePropagatesFromReport() = runTest {
        var thrown = false
        try {
            AdFilterListStatusReporter.report(context, throwingDao(), "oisd_big")
        } catch (e: IllegalStateException) {
            thrown = true
            assertEquals("db boom", e.message)
        }
        assertTrue(thrown)
    }

    @Test
    fun databaseFailurePropagatesFromReports() = runTest {
        var thrown = false
        try {
            AdFilterListStatusReporter.reports(context, throwingDao())
        } catch (e: IllegalStateException) {
            thrown = true
        }
        assertTrue(thrown)
    }

    @Test
    fun databaseFailurePropagatesFromHealthSummary() = runTest {
        var thrown = false
        try {
            AdFilterListStatusReporter.healthSummary(context, throwingDao())
        } catch (e: IllegalStateException) {
            thrown = true
        }
        assertTrue(thrown)
    }

    private fun throwingDao(): AdFilterListDao = object : AdFilterListDao {
        override fun observeAllFilterLists(): Flow<List<AdFilterListEntity>> = throw IllegalStateException("db boom")
        override suspend fun getAllFilterListsOnce(): List<AdFilterListEntity> = throw IllegalStateException("db boom")
        override suspend fun upsertFilterLists(lists: List<AdFilterListEntity>) = throw IllegalStateException("db boom")
        override suspend fun insertMissingFilterLists(lists: List<AdFilterListEntity>) = throw IllegalStateException("db boom")
        override suspend fun setListEnabled(id: String, enabled: Boolean) = throw IllegalStateException("db boom")
        override suspend fun updateSyncStats(id: String, domainCount: Int, syncedAt: Long) = throw IllegalStateException("db boom")
        override suspend fun updateRefreshStatus(
            id: String,
            status: String,
            attemptAt: Long,
            error: String?,
            retryCount: Int,
            nextRetryAtMs: Long,
            backoffMs: Long
        ) = throw IllegalStateException("db boom")
        override suspend fun deleteFilterList(id: String) = throw IllegalStateException("db boom")
        override suspend fun deleteFilterListsByIds(ids: List<String>) = throw IllegalStateException("db boom")
    }
}
