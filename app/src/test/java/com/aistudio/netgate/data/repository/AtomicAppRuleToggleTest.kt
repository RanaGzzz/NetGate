package com.aistudio.netgate.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AppNetworkRuleEntity
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import java.util.concurrent.CyclicBarrier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AtomicAppRuleToggleTest {
    private lateinit var context: Context
    private lateinit var database: NetGateDatabase
    private lateinit var repository: FirewallRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, NetGateDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = FirewallRepository(
            context = context,
            ruleDao = database.appNetworkRuleDao(),
            trafficUsageDao = database.appTrafficUsageDao(),
            websiteRuleDao = database.websiteRuleDao(),
            appTimerDao = database.appTimerDao(),
            adFilterListDao = database.adFilterListDao(),
            connectionHistoryDao = database.connectionHistoryDao(),
            preferences = FirewallPreferences(context),
            database = database
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `two concurrent wifi toggles from false result in false`() = runTest {
        val packageName = "com.toggle.wifi"
        val barrier = CyclicBarrier(2)
        val first = async(Dispatchers.IO) {
            barrier.await()
            repository.toggleWifiBlock(packageName)
        }
        val second = async(Dispatchers.IO) {
            barrier.await()
            repository.toggleWifiBlock(packageName)
        }
        awaitAll(first, second)

        val rule = database.appNetworkRuleDao().getRuleOnce(packageName)
        assertTrue(rule == null || (!rule.blockWifi && !rule.blockMobileData))
    }

    @Test
    fun `two concurrent data toggles from false result in false`() = runTest {
        val packageName = "com.toggle.data"
        val barrier = CyclicBarrier(2)
        val first = async(Dispatchers.IO) {
            barrier.await()
            repository.toggleDataBlock(packageName)
        }
        val second = async(Dispatchers.IO) {
            barrier.await()
            repository.toggleDataBlock(packageName)
        }
        awaitAll(first, second)

        val rule = database.appNetworkRuleDao().getRuleOnce(packageName)
        assertTrue(rule == null || (!rule.blockWifi && !rule.blockMobileData))
    }

    @Test
    fun `concurrent wifi and data toggles preserve both true flags`() = runTest {
        val packageName = "com.toggle.both"
        val barrier = CyclicBarrier(2)
        val wifi = async(Dispatchers.IO) {
            barrier.await()
            repository.toggleWifiBlock(packageName)
        }
        val data = async(Dispatchers.IO) {
            barrier.await()
            repository.toggleDataBlock(packageName)
        }
        awaitAll(wifi, data)

        val rule = database.appNetworkRuleDao().getRuleOnce(packageName)
        assertTrue(rule != null)
        assertTrue(rule!!.blockWifi)
        assertTrue(rule.blockMobileData)
    }

    @Test
    fun `missing rule toggle sets only requested flag`() = runTest {
        val packageName = "com.toggle.missing"
        repository.toggleWifiBlock(packageName)

        val rule = database.appNetworkRuleDao().getRuleOnce(packageName)
        assertTrue(rule != null)
        assertTrue(rule!!.blockWifi)
        assertEquals(false, rule.blockMobileData)
    }

    @Test
    fun `turning off final true flag deletes row`() = runTest {
        val packageName = "com.toggle.delete"
        database.appNetworkRuleDao().upsertRule(
            AppNetworkRuleEntity(
                packageName = packageName,
                blockWifi = true,
                blockMobileData = false,
                updatedAt = 1L
            )
        )

        repository.toggleWifiBlock(packageName)

        assertNull(database.appNetworkRuleDao().getRuleOnce(packageName))
    }

    @Test
    fun `toggleWifiBlock rethrows CancellationException`() = runTest {
        val realDao = database.appNetworkRuleDao()
        val cancellingDao = object : com.aistudio.netgate.data.local.AppNetworkRuleDao by realDao {
            override suspend fun upsertRule(rule: AppNetworkRuleEntity) {
                throw CancellationException("forced cancellation")
            }

            override suspend fun deleteRule(packageName: String) {
                throw CancellationException("forced cancellation")
            }
        }
        val cancellingRepository = FirewallRepository(
            context = context,
            ruleDao = cancellingDao,
            trafficUsageDao = database.appTrafficUsageDao(),
            websiteRuleDao = database.websiteRuleDao(),
            appTimerDao = database.appTimerDao(),
            adFilterListDao = database.adFilterListDao(),
            connectionHistoryDao = database.connectionHistoryDao(),
            preferences = FirewallPreferences(context),
            database = database
        )

        var thrown: Throwable? = null
        try {
            cancellingRepository.toggleWifiBlock("com.toggle.cancel")
        } catch (t: Throwable) {
            thrown = t
        }
        assertTrue(thrown is CancellationException)
    }

    @Test
    fun `toggleDataBlock rethrows CancellationException`() = runTest {
        val realDao = database.appNetworkRuleDao()
        val cancellingDao = object : com.aistudio.netgate.data.local.AppNetworkRuleDao by realDao {
            override suspend fun upsertRule(rule: AppNetworkRuleEntity) {
                throw CancellationException("forced cancellation")
            }

            override suspend fun deleteRule(packageName: String) {
                throw CancellationException("forced cancellation")
            }
        }
        val cancellingRepository = FirewallRepository(
            context = context,
            ruleDao = cancellingDao,
            trafficUsageDao = database.appTrafficUsageDao(),
            websiteRuleDao = database.websiteRuleDao(),
            appTimerDao = database.appTimerDao(),
            adFilterListDao = database.adFilterListDao(),
            connectionHistoryDao = database.connectionHistoryDao(),
            preferences = FirewallPreferences(context),
            database = database
        )

        var thrown: Throwable? = null
        try {
            cancellingRepository.toggleDataBlock("com.toggle.cancel.data")
        } catch (t: Throwable) {
            thrown = t
        }
        assertTrue(thrown is CancellationException)
    }
}
