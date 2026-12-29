package com.aistudio.netgate.ui

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.local.AppNetworkRuleEntity
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.repository.FirewallRepository
import kotlinx.coroutines.CancellationException
import com.aistudio.netgate.data.model.ManagedApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PersistenceErrorHandlingViewModelTest {
    private lateinit var app: Application
    private lateinit var vm: FirewallViewModel
    private lateinit var collector: Job
    private val messages = mutableListOf<String>()

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        runCatching {
            androidx.work.WorkManager.initialize(
                app,
                androidx.work.Configuration.Builder().build()
            )
        }
        runBlocking { AdvancedPreferences(app).setAutoCheckUpdates(false) }
        vm = FirewallViewModel(app)
        collector = CoroutineScope(Dispatchers.Default).launch {
            vm.snackbarMessages.collect { messages.add(it) }
        }
    }

    @After
    fun tearDown() {
        runCatching { collector.cancel() }
        val db = NetGateDatabase.getInstance(app)
        runCatching { db.openHelper.writableDatabase.execSQL("DROP TRIGGER IF EXISTS fail_app_rule_insert") }
        runCatching { db.openHelper.writableDatabase.execSQL("DROP TRIGGER IF EXISTS fail_app_rule_delete") }
        runCatching { db.openHelper.writableDatabase.execSQL("DROP TRIGGER IF EXISTS fail_website_rule_update") }
        runCatching { db.openHelper.writableDatabase.execSQL("DROP TRIGGER IF EXISTS fail_website_rule_delete") }
        runCatching { db.openHelper.writableDatabase.execSQL("DROP TRIGGER IF EXISTS fail_timer_delete") }
    }

    private fun waitFor(timeoutMs: Long = 10_000L, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return true
            Thread.sleep(10)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        return condition()
    }

    private fun failInsertAppRules() {
        NetGateDatabase.getInstance(app).openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_app_rule_insert BEFORE INSERT ON app_network_rules " +
                "BEGIN SELECT RAISE(ABORT, 'forced app rule failure'); END;"
        )
    }

    private fun failDeleteAppRules() {
        NetGateDatabase.getInstance(app).openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_app_rule_delete BEFORE DELETE ON app_network_rules " +
                "BEGIN SELECT RAISE(ABORT, 'forced app rule delete failure'); END;"
        )
    }

    private fun failUpdateWebsiteRules() {
        NetGateDatabase.getInstance(app).openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_website_rule_update BEFORE UPDATE ON website_rules " +
                "BEGIN SELECT RAISE(ABORT, 'forced website rule update failure'); END;"
        )
    }

    private fun failDeleteWebsiteRules() {
        NetGateDatabase.getInstance(app).openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_website_rule_delete BEFORE DELETE ON website_rules " +
                "BEGIN SELECT RAISE(ABORT, 'forced website rule delete failure'); END;"
        )
    }

    private fun failDeleteTimers() {
        NetGateDatabase.getInstance(app).openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_timer_delete BEFORE DELETE ON app_network_timers " +
                "BEGIN SELECT RAISE(ABORT, 'forced timer delete failure'); END;"
        )
    }

    @Test
    fun `toggleWifiBlock reports persistence failure`() {
        failInsertAppRules()
        messages.clear()
        vm.toggleWifiBlock(
            ManagedApp(
                packageName = "com.persist.fail.wifi",
                appName = "Fail Wifi",
                isSystemApp = false,
                hasInternetPermission = true,
                blockWifi = false,
                blockMobileData = false
            )
        )
        assertTrue(waitFor { messages.isNotEmpty() })
    }

    @Test
    fun `toggleDataBlock reports persistence failure`() {
        failInsertAppRules()
        messages.clear()
        vm.toggleDataBlock(
            ManagedApp(
                packageName = "com.persist.fail.data",
                appName = "Fail Data",
                isSystemApp = false,
                hasInternetPermission = true,
                blockWifi = false,
                blockMobileData = false
            )
        )
        assertTrue(waitFor { messages.isNotEmpty() })
    }

    @Test
    fun `setAppRules reports persistence failure`() {
        failInsertAppRules()
        messages.clear()
        vm.setAppRules("com.persist.fail.rules", blockWifi = true, blockMobileData = false)
        assertTrue(waitFor { messages.isNotEmpty() })
    }

    @Test
    fun `quickBlockAppFromMonitor reports persistence failure`() {
        failInsertAppRules()
        messages.clear()
        vm.quickBlockAppFromMonitor("com.persist.fail.quickblock")
        assertTrue(waitFor { messages.isNotEmpty() })
    }

    @Test
    fun `quickAllowAppFromMonitor reports persistence failure`() {
        runBlocking {
            NetGateDatabase.getInstance(app).appNetworkRuleDao().upsertRule(
                com.aistudio.netgate.data.local.AppNetworkRuleEntity(
                    packageName = "com.persist.fail.quickallow",
                    blockWifi = true,
                    blockMobileData = true,
                    updatedAt = 1L
                )
            )
        }
        failDeleteAppRules()
        messages.clear()
        vm.quickAllowAppFromMonitor("com.persist.fail.quickallow")
        assertTrue(waitFor { messages.isNotEmpty() })
    }

    @Test
    fun `cancelAppTimer reports persistence failure`() {
        runBlocking {
            NetGateDatabase.getInstance(app).appTimerDao().upsertTimer(
                com.aistudio.netgate.data.local.AppTimerEntity(
                    packageName = "com.persist.fail.timer",
                    blockWifiOnExpire = true,
                    blockMobileDataOnExpire = false,
                    durationMillis = 60_000L,
                    expiresAtMillis = 1_700_000_000_000L,
                    createdAtMillis = 1_700_000_000_000L
                )
            )
        }
        failDeleteTimers()
        messages.clear()
        vm.cancelAppTimer("com.persist.fail.timer")
        assertTrue(waitFor { messages.isNotEmpty() })
    }

    @Test
    fun `toggleWebsiteRuleEnabled reports persistence failure`() {
        runBlocking {
            NetGateDatabase.getInstance(app).websiteRuleDao().upsertRule(
                com.aistudio.netgate.data.local.WebsiteRuleEntity(
                    domain = "fail.example.com",
                    ruleType = com.aistudio.netgate.data.local.WebsiteRuleType.BLOCK,
                    isEnabled = true,
                    createdAt = 1L
                )
            )
        }
        failUpdateWebsiteRules()
        messages.clear()
        vm.toggleWebsiteRuleEnabled("fail.example.com", enabled = false)
        assertTrue(waitFor { messages.isNotEmpty() })
    }

    @Test
    fun `deleteWebsiteRule reports persistence failure`() {
        runBlocking {
            NetGateDatabase.getInstance(app).websiteRuleDao().upsertRule(
                com.aistudio.netgate.data.local.WebsiteRuleEntity(
                    domain = "deletefail.example.com",
                    ruleType = com.aistudio.netgate.data.local.WebsiteRuleType.BLOCK,
                    isEnabled = true,
                    createdAt = 1L
                )
            )
        }
        failDeleteWebsiteRules()
        messages.clear()
        vm.deleteWebsiteRule("deletefail.example.com")
        assertTrue(waitFor { messages.isNotEmpty() })
    }

    @Test
    fun `toggleWebsiteRuleEnabled succeeds without error message`() {
        runBlocking {
            NetGateDatabase.getInstance(app).websiteRuleDao().upsertRule(
                com.aistudio.netgate.data.local.WebsiteRuleEntity(
                    domain = "success.example.com",
                    ruleType = com.aistudio.netgate.data.local.WebsiteRuleType.BLOCK,
                    isEnabled = true,
                    createdAt = 1L
                )
            )
        }
        messages.clear()
        vm.toggleWebsiteRuleEnabled("success.example.com", enabled = false)
        assertTrue(
            waitFor {
                runBlocking {
                    NetGateDatabase.getInstance(app).websiteRuleDao().getAllRulesOnce()
                        .firstOrNull { it.domain == "success.example.com" }?.isEnabled == false
                }
            }
        )
        assertTrue(messages.isEmpty())
        runBlocking {
            val rule = NetGateDatabase.getInstance(app).websiteRuleDao().getAllRulesOnce()
                .first { it.domain == "success.example.com" }
            assertFalse(rule.isEnabled)
        }
    }

    @Test
    fun `toggleWifiBlock does not send snackbar on cancellation`() {
        val realDb = NetGateDatabase.getInstance(app)
        val cancellingRuleDao = object : com.aistudio.netgate.data.local.AppNetworkRuleDao by realDb.appNetworkRuleDao() {
            override suspend fun upsertRule(rule: AppNetworkRuleEntity) {
                throw CancellationException("forced cancellation")
            }
            override suspend fun deleteRule(packageName: String) {
                throw CancellationException("forced cancellation")
            }
        }
        val cancellingRepository = FirewallRepository(
            context = app,
            ruleDao = cancellingRuleDao,
            trafficUsageDao = realDb.appTrafficUsageDao(),
            websiteRuleDao = realDb.websiteRuleDao(),
            appTimerDao = realDb.appTimerDao(),
            adFilterListDao = realDb.adFilterListDao(),
            connectionHistoryDao = realDb.connectionHistoryDao(),
            preferences = FirewallPreferences(app),
            database = realDb
        )

        val field = FirewallViewModel::class.java.getDeclaredField("repository")
        field.isAccessible = true
        field.set(vm, cancellingRepository)

        messages.clear()
        vm.toggleWifiBlock(
            ManagedApp(
                packageName = "com.persist.cancel.wifi",
                appName = "Cancel Wifi",
                isSystemApp = false,
                hasInternetPermission = true,
                blockWifi = false,
                blockMobileData = false
            )
        )
        waitFor(500) { false }
        assertTrue(messages.isEmpty())
    }
}
