package com.aistudio.netgate

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdFilterListDao
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.AdFilterListRefreshManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertArrayEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdFilterListRefreshManagerTest {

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
        kotlinx.coroutines.runBlocking { dao.insertMissingFilterLists(AdBlockFilterEngine.DEFAULT_AD_FILTER_LISTS) }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun successfulRefreshUpdatesTimestampAndCount() = runTest {
        val calls = AtomicInteger(0)
        val manager = AdFilterListRefreshManager(
            dao = dao,
            download = { _ ->
                calls.incrementAndGet()
                Result.success(42)
            },
            connectivityAvailable = { true },
            sleeper = { }
        )

        val result = manager.refresh("oisd_big")
        assertTrue(result.isSuccess)
        assertEquals(42, result.getOrThrow())
        assertEquals(1, calls.get())
        val entity = dao.getAllFilterListsOnce().first { it.id == "oisd_big" }
        assertEquals(42, entity.domainCount)
        assertTrue(entity.lastSyncedAt > 0L)
    }

    @Test
    fun failedRefreshRetriesAndPreservesTimestamp() = runTest {
        val calls = AtomicInteger(0)
        val manager = AdFilterListRefreshManager(
            dao = dao,
            download = { _ ->
                calls.incrementAndGet()
                Result.failure(IOException("boom"))
            },
            connectivityAvailable = { true },
            sleeper = { },
            maxRetries = 2
        )

        val before = dao.getAllFilterListsOnce().first { it.id == "oisd_big" }.lastSyncedAt
        val result = manager.refresh("oisd_big")
        assertTrue(result.isFailure)
        assertEquals(3, calls.get())
        val after = dao.getAllFilterListsOnce().first { it.id == "oisd_big" }.lastSyncedAt
        assertEquals(before, after)
    }

    @Test
    fun noConnectivityFailsWithoutDownload() = runTest {
        val calls = AtomicInteger(0)
        val manager = AdFilterListRefreshManager(
            dao = dao,
            download = { _ ->
                calls.incrementAndGet()
                Result.success(1)
            },
            connectivityAvailable = { false },
            sleeper = { }
        )

        val result = manager.refresh("oisd_big")
        assertTrue(result.isFailure)
        assertEquals(0, calls.get())
    }

    @Test
    fun overlappingRefreshesAreSerialized() = runTest {
        val active = AtomicInteger(0)
        val maxActive = AtomicInteger(0)
        val manager = AdFilterListRefreshManager(
            dao = dao,
            download = { _ ->
                val current = active.incrementAndGet()
                maxActive.updateAndGet { maxOf(it, current) }
                delay(50)
                active.decrementAndGet()
                Result.success(7)
            },
            connectivityAvailable = { true },
            sleeper = { }
        )

        coroutineScope {
            val first = async { manager.refresh("oisd_big") }
            val second = async { manager.refresh("oisd_big") }
            first.await()
            second.await()
        }

        assertTrue(maxActive.get() <= 1)
    }

    @Test
    fun sanitizesLongAndSensitiveErrorMessage() = runTest {
        val raw = "https://secret.example.com/path?token=abc 192.168.1.1 bad.example.org " + "x".repeat(300)
        val sanitized = AdFilterListRefreshManager.sanitizeRefreshError(IOException(raw))
        assertNotNull(sanitized)
        assertTrue(sanitized!!.length <= 200)
        assertTrue(!sanitized.contains("secret.example.com"))
        assertTrue(!sanitized.contains("192.168.1.1"))
        assertTrue(!sanitized.contains("bad.example.org"))
        assertTrue(sanitized.contains("[url]") || sanitized.contains("[host]") || sanitized.contains("[ip]"))
    }

    @Test
    fun failedRefreshPersistsSanitizedError() = runTest {
        val manager = AdFilterListRefreshManager(
            dao = dao,
            download = { Result.failure(IOException("https://secret.example.com/x?token=abc 10.0.0.1")) },
            connectivityAvailable = { true },
            sleeper = { },
            maxRetries = 0
        )
        assertTrue(manager.refresh("oisd_big").isFailure)
        val entity = dao.getAllFilterListsOnce().first { it.id == "oisd_big" }
        val error = entity.lastRefreshError!!
        assertTrue(!error.contains("secret.example.com"))
        assertTrue(!error.contains("10.0.0.1"))
        assertTrue(error.length <= 200)
    }

    @Test
    fun failedRefreshPreservesPreviousCacheAndSyncTimestamp() = runTest {
        val id = "oisd_big"
        val successManager = AdFilterListRefreshManager(
            dao = dao,
            download = { _ -> Result.success(42) },
            connectivityAvailable = { true },
            sleeper = { }
        )
        assertTrue(successManager.refresh(id).isSuccess)
        val before = dao.getAllFilterListsOnce().first { it.id == id }
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("preserved.example.com"))
        val cacheBefore = AdBlockFilterEngine.getCacheFile(context, id).readBytes()
        val hashBefore = AdBlockFilterEngine.getCacheHashFile(context, id).readText()

        val failManager = AdFilterListRefreshManager(
            dao = dao,
            download = { Result.failure(IOException("boom")) },
            connectivityAvailable = { true },
            sleeper = { },
            maxRetries = 0
        )
        assertTrue(failManager.refresh(id).isFailure)

        val after = dao.getAllFilterListsOnce().first { it.id == id }
        assertEquals(before.lastSyncedAt, after.lastSyncedAt)
        assertArrayEquals(cacheBefore, AdBlockFilterEngine.getCacheFile(context, id).readBytes())
        assertEquals(hashBefore, AdBlockFilterEngine.getCacheHashFile(context, id).readText())
    }

    @Test
    fun cancellationPropagates() = runTest {
        val manager = AdFilterListRefreshManager(
            dao = dao,
            download = { _ ->
                delay(10_000)
                Result.success(1)
            },
            connectivityAvailable = { true },
            sleeper = { }
        )

        val job = async {
            try {
                manager.refresh("oisd_big")
            } catch (e: CancellationException) {
                throw e
            }
        }
        delay(20)
        job.cancel()
        try {
            job.await()
            assertFalse("Expected cancellation", true)
        } catch (e: CancellationException) {
            assertTrue(true)
        }
    }
}
