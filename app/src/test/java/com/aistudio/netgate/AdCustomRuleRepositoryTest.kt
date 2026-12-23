package com.aistudio.netgate

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.repository.FirewallRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
class AdCustomRuleRepositoryTest {

    private lateinit var context: Context
    private lateinit var database: NetGateDatabase
    private lateinit var preferences: FirewallPreferences
    private lateinit var repository: FirewallRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, NetGateDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = FirewallPreferences(context)
        repository = FirewallRepository(
            context = context,
            ruleDao = database.appNetworkRuleDao(),
            trafficUsageDao = database.appTrafficUsageDao(),
            websiteRuleDao = database.websiteRuleDao(),
            appTimerDao = database.appTimerDao(),
            adFilterListDao = database.adFilterListDao(),
            connectionHistoryDao = database.connectionHistoryDao(),
            preferences = preferences,
            database = database
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `custom rules support create update delete and read`() = runTest {
        val created = repository.addCustomAdRule(
            ruleType = "BLOCK",
            domainRaw = "tracker.example.com"
        )
        assertTrue(created.isSuccess)
        val rule = created.getOrThrow()
        assertEquals("tracker.example.com", rule.domain)

        val current = repository.adCustomRulesFlow.first()
        assertEquals(1, current.size)
        assertEquals(rule.id, current.first().id)

        val updated = rule.copy(isEnabled = false)
        assertTrue(repository.updateCustomAdRule(updated).isSuccess)
        assertEquals(false, repository.getCustomAdRules(rule.profileId).first().isEnabled)

        assertTrue(repository.setCustomAdRuleEnabled(rule.id, true).isSuccess)
        assertEquals(true, repository.getCustomAdRules(rule.profileId).first().isEnabled)

        assertTrue(repository.deleteCustomAdRule(rule.id).isSuccess)
        assertTrue(repository.getCustomAdRules(rule.profileId).isEmpty())
    }

    @Test
    fun `custom rules stay isolated across protection profiles`() = runTest {
        repository.applySmartProtectionProfile(SmartProtectionProfile.BALANCED)
        val balanced = repository.addCustomAdRule(
            ruleType = "BLOCK",
            domainRaw = "balanced.example.com"
        ).getOrThrow()

        repository.applySmartProtectionProfile(SmartProtectionProfile.MAXIMUM_PROTECTION)
        val maximum = repository.addCustomAdRule(
            ruleType = "ALLOW",
            domainRaw = "maximum.example.com"
        ).getOrThrow()

        assertEquals(1, repository.adCustomRulesFlow.first().size)
        assertEquals("maximum.example.com", repository.adCustomRulesFlow.first().first().domain)

        repository.applySmartProtectionProfile(SmartProtectionProfile.BALANCED)
        val balancedRules = repository.adCustomRulesFlow.first()
        assertEquals(1, balancedRules.size)
        assertEquals("balanced.example.com", balancedRules.first().domain)

        assertEquals(2, repository.getAllCustomAdRules().size)
    }
}
