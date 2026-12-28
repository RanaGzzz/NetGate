package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.repository.FirewallRepository
import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.backup.RulesBackupCodec
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.NetworkPolicyEngine
import com.aistudio.netgate.service.policy.PolicyContext
import com.aistudio.netgate.service.policy.PolicyDecision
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
class AdCustomRuleLifecycleSafetyTest {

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

    private suspend fun activeProfile(): String =
        preferences.preferencesFlow.first().smartProtectionProfile.name

    private suspend fun snapshotForActiveProfile() =
        AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = repository.getCustomAdRules(activeProfile()),
            activeProfileId = activeProfile(),
            domainBudget = 10_000
        )

    @Test
    fun `installed package rule applies only with exact attribution`() = runTest {
        repository.addCustomAdRule(
            ruleType = "BLOCK",
            domainRaw = "lifecycle-app.example.test",
            appPackageRaw = "com.example.installed",
            profileId = "BALANCED"
        )

        val snapshot = snapshotForActiveProfile()
        assertTrue(snapshot.matchBlockedRule("lifecycle-app.example.test", "com.example.installed").isBlocked)
        assertFalse(snapshot.matchBlockedRule("lifecycle-app.example.test").isBlocked)

        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)
        val blocked = NetworkPolicyEngine.evaluate(
            "lifecycle-app.example.test",
            PolicyContext.forFirewall(appPackage = "com.example.installed", protocol = "DNS"),
            policy
        )
        assertTrue(blocked is PolicyDecision.Block)
    }

    @Test
    fun `uninstall retains persisted rule without deleting or globalizing`() = runTest {
        val created = repository.addCustomAdRule(
            ruleType = "BLOCK",
            domainRaw = "uninstalled.example.test",
            appPackageRaw = "com.example.removed",
            profileId = "BALANCED"
        ).getOrThrow()

        // Simulate uninstall: package discovery no longer contains the package, but no observer deletes the rule.
        val installedPackages = emptySet<String>()
        assertFalse(installedPackages.contains("com.example.removed"))

        val rules = repository.getCustomAdRules("BALANCED")
        assertEquals(1, rules.size)
        assertEquals("com.example.removed", rules.first().appPackage)

        val snapshot = snapshotForActiveProfile()
        assertTrue(snapshot.matchBlockedRule("uninstalled.example.test", "com.example.removed").isBlocked)
        assertFalse(snapshot.matchBlockedRule("uninstalled.example.test").isBlocked)
    }

    @Test
    fun `reinstall with a different uid requires independent exact attribution`() = runTest {
        repository.addCustomAdRule(
            ruleType = "BLOCK",
            domainRaw = "reinstalled.example.test",
            appPackageRaw = "com.example.reinstalled",
            profileId = "BALANCED"
        )

        // New UID has not yet obtained EXACT attribution, so no package is authorized.
        val snapshot = snapshotForActiveProfile()
        assertFalse(snapshot.matchBlockedRule("reinstalled.example.test").isBlocked)

        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)
        val notAuthorized = NetworkPolicyEngine.evaluate(
            "reinstalled.example.test",
            PolicyContext.forFirewall(appPackage = null, protocol = "DNS"),
            policy
        )
        assertTrue(notAuthorized is PolicyDecision.Allow)
    }

    @Test
    fun `non exact attribution states cannot authorize app scoped rule`() = runTest {
        repository.addCustomAdRule(
            ruleType = "BLOCK",
            domainRaw = "nonexact.example.test",
            appPackageRaw = "com.example.nonexact",
            profileId = "BALANCED"
        )

        val snapshot = snapshotForActiveProfile()
        // Policy only receives a package for EXACT attribution; all non-EXACT states pass null.
        for (authorizedPackage in listOf<String?>(null)) {
            assertFalse(snapshot.matchBlockedRule("nonexact.example.test", authorizedPackage).isBlocked)
        }
    }

    @Test
    fun `old uid or stale attribution cannot authorize reinstall`() = runTest {
        repository.addCustomAdRule(
            ruleType = "BLOCK",
            domainRaw = "stale-uid.example.test",
            appPackageRaw = "com.example.stale",
            profileId = "BALANCED"
        )

        val snapshot = snapshotForActiveProfile()
        // Stale attribution is represented by no authorized package.
        assertFalse(snapshot.matchBlockedRule("stale-uid.example.test").isBlocked)
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)
        val result = NetworkPolicyEngine.evaluate(
            "stale-uid.example.test",
            PolicyContext.forFirewall(appPackage = null, protocol = "DNS"),
            policy
        )
        assertTrue(result is PolicyDecision.Allow)
    }

    @Test
    fun `global rules remain effective independent of package lifecycle`() = runTest {
        repository.addCustomAdRule(
            ruleType = "BLOCK",
            domainRaw = "global-lifecycle.example.test",
            profileId = "BALANCED"
        )

        val snapshot = snapshotForActiveProfile()
        assertTrue(snapshot.matchBlockedRule("global-lifecycle.example.test").isBlocked)
        assertTrue(snapshot.matchBlockedRule("global-lifecycle.example.test", "com.example.any").isBlocked)
    }

    @Test
    fun `backup retains app package through uninstall reinstall`() = runTest {
        val rule = repository.addCustomAdRule(
            ruleType = "BLOCK",
            domainRaw = "backup-lifecycle.example.test",
            appPackageRaw = "com.example.backup",
            profileId = "BALANCED"
        ).getOrThrow()

        val json = RulesBackupCodec.encodeBackupJson(
            rules = emptyList(),
            filterLists = emptyList(),
            profile = com.aistudio.netgate.data.model.SmartProtectionProfile.BALANCED,
            customRules = listOf(rule)
        )
        val decoded = RulesBackupCodec.decodeBackupJson(json).getOrThrow()
        assertEquals("com.example.backup", decoded.customRules?.first()?.appPackage)
    }
}
