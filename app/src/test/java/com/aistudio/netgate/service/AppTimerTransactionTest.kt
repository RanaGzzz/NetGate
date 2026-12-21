package com.aistudio.netgate.service

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AppNetworkRuleEntity
import com.aistudio.netgate.data.local.AppTimerEntity
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.repository.FirewallRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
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
class AppTimerTransactionTest {

    private lateinit var database: NetGateDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            NetGateDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `timer expiry merges current persisted rule`() = runTest {
        val ruleDao = database.appNetworkRuleDao()
        val timerDao = database.appTimerDao()
        val baseTime = 1_700_000_000_000L

        ruleDao.upsertRule(
            AppNetworkRuleEntity(
                packageName = "com.video.app",
                blockWifi = true,
                blockMobileData = false,
                updatedAt = baseTime
            )
        )
        timerDao.upsertTimer(
            AppTimerEntity(
                packageName = "com.video.app",
                blockWifiOnExpire = false,
                blockMobileDataOnExpire = true,
                durationMillis = 600_000L,
                expiresAtMillis = baseTime + 600_000L,
                createdAtMillis = baseTime
            )
        )

        val expired = AppTimerScheduler.processDueTimersWithDaos(
            database = database,
            nowMillis = baseTime + 600_000L
        )

        assertEquals(listOf("com.video.app"), expired)
        val rule = ruleDao.getAllRulesOnce().single()
        assertTrue(rule.blockWifi)
        assertTrue(rule.blockMobileData)
        assertTrue(timerDao.getAllTimersOnce().isEmpty())
    }

    @Test
    fun `timer expiry enforces target flags`() = runTest {
        val ruleDao = database.appNetworkRuleDao()
        val timerDao = database.appTimerDao()
        val baseTime = 1_700_000_000_000L

        timerDao.upsertTimer(
            AppTimerEntity(
                packageName = "com.social.app",
                blockWifiOnExpire = true,
                blockMobileDataOnExpire = true,
                durationMillis = 1_800_000L,
                expiresAtMillis = baseTime + 1_800_000L,
                createdAtMillis = baseTime
            )
        )

        val expired = AppTimerScheduler.processDueTimersWithDaos(
            database = database,
            nowMillis = baseTime + 1_800_000L
        )

        assertEquals(listOf("com.social.app"), expired)
        val rule = ruleDao.getAllRulesOnce().single()
        assertTrue(rule.blockWifi)
        assertTrue(rule.blockMobileData)
    }

    @Test
    fun `due timer is removed after processing`() = runTest {
        val timerDao = database.appTimerDao()
        val baseTime = 1_700_000_000_000L

        timerDao.upsertTimer(
            AppTimerEntity(
                packageName = "com.social.app",
                blockWifiOnExpire = true,
                blockMobileDataOnExpire = true,
                durationMillis = 1_800_000L,
                expiresAtMillis = baseTime + 1_800_000L,
                createdAtMillis = baseTime
            )
        )

        AppTimerScheduler.processDueTimersWithDaos(
            database = database,
            nowMillis = baseTime + 1_800_000L
        )

        val secondRun = AppTimerScheduler.processDueTimersWithDaos(
            database = database,
            nowMillis = baseTime + 1_800_000L
        )

        assertTrue(secondRun.isEmpty())
    }

    @Test
    fun `upsert failure rolls back timer deletion`() = runTest {
        val ruleDao = database.appNetworkRuleDao()
        val timerDao = database.appTimerDao()
        val baseTime = 1_700_000_000_000L

        timerDao.upsertTimer(
            AppTimerEntity(
                packageName = "com.rollback.app",
                blockWifiOnExpire = true,
                blockMobileDataOnExpire = false,
                durationMillis = 600_000L,
                expiresAtMillis = baseTime + 600_000L,
                createdAtMillis = baseTime
            )
        )

        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_rule_upsert BEFORE INSERT ON app_network_rules " +
                "BEGIN SELECT RAISE(ABORT, 'forced upsert failure'); END;"
        )

        var thrown = false
        try {
            AppTimerScheduler.processDueTimersWithDaos(
                database = database,
                nowMillis = baseTime + 600_000L
            )
        } catch (e: Exception) {
            thrown = true
        }

        assertTrue(thrown)
        assertTrue(ruleDao.getAllRulesOnce().isEmpty())
        assertEquals(1, timerDao.getAllTimersOnce().size)
    }

    @Test
    fun `timer deletion failure rolls back rule upsert`() = runTest {
        val ruleDao = database.appNetworkRuleDao()
        val timerDao = database.appTimerDao()
        val baseTime = 1_700_000_000_000L

        timerDao.upsertTimer(
            AppTimerEntity(
                packageName = "com.rollback.app",
                blockWifiOnExpire = true,
                blockMobileDataOnExpire = false,
                durationMillis = 600_000L,
                expiresAtMillis = baseTime + 600_000L,
                createdAtMillis = baseTime
            )
        )

        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_timer_delete BEFORE DELETE ON app_network_timers " +
                "BEGIN SELECT RAISE(ABORT, 'forced delete failure'); END;"
        )

        var thrown = false
        try {
            AppTimerScheduler.processDueTimersWithDaos(
                database = database,
                nowMillis = baseTime + 600_000L
            )
        } catch (e: Exception) {
            thrown = true
        }

        assertTrue(thrown)
        assertTrue(ruleDao.getAllRulesOnce().isEmpty())
        assertEquals(1, timerDao.getAllTimersOnce().size)
    }

    @Test
    fun `concurrent manual update is not lost`() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val repository = FirewallRepository(
            context = context,
            ruleDao = database.appNetworkRuleDao(),
            trafficUsageDao = database.appTrafficUsageDao(),
            websiteRuleDao = database.websiteRuleDao(),
            appTimerDao = database.appTimerDao(),
            adFilterListDao = database.adFilterListDao(),
            connectionHistoryDao = database.connectionHistoryDao(),
            preferences = com.aistudio.netgate.data.local.FirewallPreferences(context),
            database = database
        )
        val timerDao = database.appTimerDao()
        val baseTime = 1_700_000_000_000L
        val packageName = "com.concurrent.app"

        timerDao.upsertTimer(
            AppTimerEntity(
                packageName = packageName,
                blockWifiOnExpire = true,
                blockMobileDataOnExpire = true,
                durationMillis = 600_000L,
                expiresAtMillis = baseTime + 600_000L,
                createdAtMillis = baseTime
            )
        )

        val manual = async {
            repository.setAppRule(
                packageName = packageName,
                blockWifi = false,
                blockMobileData = false
            )
        }
        val timer = async {
            AppTimerScheduler.processDueTimersWithDaos(
                database = database,
                nowMillis = baseTime + 600_000L
            )
        }
        awaitAll(manual, timer)

        val rule = database.appNetworkRuleDao().getAllRulesOnce().single()
        assertTrue(rule.blockWifi)
        assertTrue(rule.blockMobileData)
    }
}
