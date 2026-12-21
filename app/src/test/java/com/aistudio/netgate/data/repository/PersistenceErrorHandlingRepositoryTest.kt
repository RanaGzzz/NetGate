package com.aistudio.netgate.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.local.WebsiteRuleDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PersistenceErrorHandlingRepositoryTest {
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
    fun `addWebsiteRule returns failure when persistence fails`() = runTest {
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_website_upsert BEFORE INSERT ON website_rules " +
                "BEGIN SELECT RAISE(ABORT, 'forced website upsert failure'); END;"
        )

        val result = repository.addWebsiteRule("example.com", isWhitelist = false)

        assertTrue(result.isFailure)
    }

    @Test
    fun `addWebsiteRule rethrows CancellationException`() = runTest {
        val realDao = database.websiteRuleDao()
        val cancellingDao = object : WebsiteRuleDao by realDao {
            override suspend fun upsertRule(rule: com.aistudio.netgate.data.local.WebsiteRuleEntity) {
                throw CancellationException("forced cancellation")
            }
        }
        val cancellingRepository = FirewallRepository(
            context = context,
            ruleDao = database.appNetworkRuleDao(),
            trafficUsageDao = database.appTrafficUsageDao(),
            websiteRuleDao = cancellingDao,
            appTimerDao = database.appTimerDao(),
            adFilterListDao = database.adFilterListDao(),
            connectionHistoryDao = database.connectionHistoryDao(),
            preferences = com.aistudio.netgate.data.local.FirewallPreferences(context),
            database = database
        )

        var thrown: Throwable? = null
        try {
            cancellingRepository.addWebsiteRule("example.com", isWhitelist = false)
        } catch (t: Throwable) {
            thrown = t
        }
        assertTrue(thrown is CancellationException)
    }

}
