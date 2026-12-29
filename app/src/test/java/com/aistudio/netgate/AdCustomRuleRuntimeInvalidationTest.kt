package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.repository.FirewallRepository
import com.aistudio.netgate.service.AdBlockFilterEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.room.Room

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdCustomRuleRuntimeInvalidationTest {

    private lateinit var context: Context
    private lateinit var database: NetGateDatabase
    private lateinit var preferences: FirewallPreferences
    private lateinit var repository: FirewallRepository

    @Before
    fun setUp() {
        runBlocking {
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
                vpnGuardProfileDao = database.vpnGuardProfileDao(),
                database = database
            )
            repository.applySmartProtectionProfile(SmartProtectionProfile.BALANCED)
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun snapshotForActiveProfile() =
        AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = repository.getCustomAdRules(
                repository.preferences.preferencesFlow.first().smartProtectionProfile.name
            ),
            activeProfileId = repository.preferences.preferencesFlow.first().smartProtectionProfile.name,
            domainBudget = 10_000
        )

    @Test
    fun `inserted app scoped block rule becomes effective`() = runTest {
        val created = repository.addCustomAdRule(
            ruleType = "BLOCK",
            domainRaw = "runtime-app.example.test",
            appPackageRaw = "com.example.app",
            profileId = "BALANCED"
        )
        assertTrue(created.isSuccess)

        val snapshot = snapshotForActiveProfile()
        assertTrue(snapshot.matchBlockedRule("runtime-app.example.test", "com.example.app").isBlocked)
        assertFalse(snapshot.matchBlockedRule("runtime-app.example.test", "com.other.app").isBlocked)
        assertFalse(snapshot.matchBlockedRule("runtime-app.example.test").isBlocked)
    }

    @Test
    fun `updated domain removes old match and applies new match`() = runTest {
        val created = repository.addCustomAdRule(
            ruleType = "BLOCK",
            domainRaw = "old-runtime.example.test",
            appPackageRaw = "com.example.app",
            profileId = "BALANCED"
        ).getOrThrow()

        val updated = created.copy(domain = "new-runtime.example.test")
        assertTrue(repository.updateCustomAdRule(updated).isSuccess)

        val snapshot = snapshotForActiveProfile()
        assertFalse(snapshot.matchBlockedRule("old-runtime.example.test", "com.example.app").isBlocked)
        assertTrue(snapshot.matchBlockedRule("new-runtime.example.test", "com.example.app").isBlocked)
    }

    @Test
    fun `changed block to allow updates the decision`() = runTest {
        val created = repository.addCustomAdRule(
            ruleType = "BLOCK",
            domainRaw = "toggle-runtime.example.test",
            appPackageRaw = "com.example.app",
            profileId = "BALANCED"
        ).getOrThrow()

        val updated = created.copy(ruleType = "ALLOW")
        assertTrue(repository.updateCustomAdRule(updated).isSuccess)

        val snapshot = snapshotForActiveProfile()
        assertFalse(snapshot.matchBlockedRule("toggle-runtime.example.test", "com.example.app").isBlocked)
    }

    @Test
    fun `deleted app scoped rule no longer applies`() = runTest {
        val created = repository.addCustomAdRule(
            ruleType = "BLOCK",
            domainRaw = "delete-runtime.example.test",
            appPackageRaw = "com.example.app",
            profileId = "BALANCED"
        ).getOrThrow()

        assertTrue(repository.deleteCustomAdRule(created.id).isSuccess)

        val snapshot = snapshotForActiveProfile()
        assertFalse(snapshot.matchBlockedRule("delete-runtime.example.test", "com.example.app").isBlocked)
    }

    @Test
    fun `profile switch prevents rule leakage and restores rules`() = runTest {
        repository.addCustomAdRule(
            ruleType = "BLOCK",
            domainRaw = "profile-runtime.example.test",
            appPackageRaw = "com.example.app",
            profileId = "BALANCED"
        )

        repository.applySmartProtectionProfile(SmartProtectionProfile.MAXIMUM_PROTECTION)
        val maximumRules = repository.getCustomAdRules("MAXIMUM_PROTECTION")
        assertTrue(maximumRules.isEmpty())
        val maximumSnapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = maximumRules,
            activeProfileId = "MAXIMUM_PROTECTION",
            domainBudget = 10_000
        )
        assertFalse(maximumSnapshot.matchBlockedRule("profile-runtime.example.test", "com.example.app").isBlocked)

        repository.applySmartProtectionProfile(SmartProtectionProfile.BALANCED)
        val balancedRules = repository.getCustomAdRules("BALANCED")
        assertEquals(1, balancedRules.size)
        val balancedSnapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = balancedRules,
            activeProfileId = "BALANCED",
            domainBudget = 10_000
        )
        assertTrue(balancedSnapshot.matchBlockedRule("profile-runtime.example.test", "com.example.app").isBlocked)
    }

    @Test
    fun `global custom rule remains global across app attribution`() = runTest {
        repository.addCustomAdRule(
            ruleType = "BLOCK",
            domainRaw = "global-runtime.example.test",
            profileId = "BALANCED"
        )

        val snapshot = snapshotForActiveProfile()
        assertTrue(snapshot.matchBlockedRule("global-runtime.example.test").isBlocked)
        assertTrue(snapshot.matchBlockedRule("global-runtime.example.test", "com.example.app").isBlocked)
        assertTrue(snapshot.matchBlockedRule("global-runtime.example.test", "com.other.app").isBlocked)
    }

    @Test
    fun `app scoped rule requires exact attribution package identity`() = runTest {
        repository.addCustomAdRule(
            ruleType = "BLOCK",
            domainRaw = "exact-runtime.example.test",
            appPackageRaw = "com.example.app",
            profileId = "BALANCED"
        )

        val snapshot = snapshotForActiveProfile()
        assertTrue(snapshot.matchBlockedRule("exact-runtime.example.test", "com.example.app").isBlocked)
        assertFalse(snapshot.matchBlockedRule("exact-runtime.example.test", "com.example.app.evil").isBlocked)
        assertFalse(snapshot.matchBlockedRule("exact-runtime.example.test").isBlocked)
    }
}
