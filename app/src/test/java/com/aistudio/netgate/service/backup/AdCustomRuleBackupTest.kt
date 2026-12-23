package com.aistudio.netgate.service.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleValidator
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.repository.FirewallRepository
import com.aistudio.netgate.service.AdBlockFilterEngine
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdCustomRuleBackupTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = NetGateDatabase.getInstance(context)
    private val prefs = FirewallPreferences(context)
    private val marker = RecoveryBlockStore.getInstance(context)
    private val snapshotStore = SettingsRecoverySnapshotStore(context)
    private val password = "testpassword".toCharArray()

    @Before
    fun setUp() = runBlocking {
        marker.clear()
        snapshotStore.clear()
        db.adCustomRuleDao().clearAllRules()
        db.websiteRuleDao().clearAllRules()
    }

    @After
    fun tearDown() = runBlocking {
        marker.clear()
        snapshotStore.clear()
        db.adCustomRuleDao().clearAllRules()
        db.websiteRuleDao().clearAllRules()
        EncryptedBackupManager.forceTransactionFailureForTest = false
    }

    @Test
    fun `plain json round trip keeps custom rule fields and legacy backup stays readable`() {
        val rules = listOf(
            rule("BLOCK", "tracker.example.com", "BALANCED", id = "rule-block"),
            rule("ALLOW", "safe.example.com", "MAXIMUM_PROTECTION", appPackage = "com.example.app", enabled = false, id = "rule-allow")
        )
        val json = RulesBackupCodec.encodeBackupJson(
            rules = emptyList(),
            filterLists = emptyList(),
            profile = SmartProtectionProfile.BALANCED,
            customRules = rules
        )
        val decoded = RulesBackupCodec.decodeBackupJson(json).getOrThrow()
        assertEquals(rules, decoded.customRules)

        val legacyRoot = JSONObject(json).apply { remove("customRules") }
        val legacy = RulesBackupCodec.decodeBackupJson(legacyRoot.toString()).getOrThrow()
        assertNull(legacy.customRules)

        val invalid = JSONObject(json)
        invalid.getJSONArray("customRules").getJSONObject(0).put("domain", "not a domain")
        assertTrue(RulesBackupCodec.decodeBackupJson(invalid.toString()).isFailure)

        val badProfile = JSONObject(json)
        badProfile.getJSONArray("customRules").getJSONObject(0).put("profileId", "UNKNOWN_PROFILE")
        assertTrue(RulesBackupCodec.decodeBackupJson(badProfile.toString()).isFailure)

        val duplicateId = JSONObject(json)
        duplicateId.getJSONArray("customRules").put(duplicateId.getJSONArray("customRules").getJSONObject(0).toString())
        assertTrue(RulesBackupCodec.decodeBackupJson(duplicateId.toString()).isFailure)
    }

    @Test
    fun `plain restore preserves legacy rules replaces custom rules and rejects invalid data atomically`() = runBlocking {
        val repository = repository()
        val existing = rule("BLOCK", "existing.example.com", "BALANCED", id = "existing")
        db.adCustomRuleDao().upsertRule(existing)

        val legacy = JSONObject(
            RulesBackupCodec.encodeBackupJson(
                rules = emptyList(),
                filterLists = emptyList(),
                profile = SmartProtectionProfile.BALANCED,
                customRules = listOf(existing)
            )
        ).apply { remove("customRules") }
        assertTrue(repository.restoreAdBlockBackupJson(legacy.toString()).isSuccess)
        assertEquals(listOf(existing), db.adCustomRuleDao().getAllRulesOnce())

        val imported = listOf(
            rule("BLOCK", "tracker.example.com", "BALANCED", id = "balanced-rule"),
            rule("ALLOW", "safe.example.com", "MAXIMUM_PROTECTION", appPackage = "com.example.app", id = "max-rule")
        )
        val backup = RulesBackupCodec.encodeBackupJson(
            rules = emptyList(),
            filterLists = emptyList(),
            profile = SmartProtectionProfile.BALANCED,
            customRules = imported
        )
        assertTrue(repository.restoreAdBlockBackupJson(backup).isSuccess)
        assertEquals(
            imported.map { it.id }.sorted(),
            db.adCustomRuleDao().getAllRulesOnce().map { it.id }.sorted()
        )
        assertEquals(listOf("balanced-rule"), repository.getCustomAdRules("BALANCED").map { it.id })
        assertEquals(listOf("max-rule"), repository.getCustomAdRules("MAXIMUM_PROTECTION").map { it.id })

        val invalid = JSONObject(backup)
        invalid.getJSONArray("customRules").getJSONObject(0).put("ruleType", "MAYBE")
        val failed = repository.restoreAdBlockBackupJson(invalid.toString())
        assertTrue(failed.isFailure)
        assertEquals(
            imported.map { it.id }.sorted(),
            db.adCustomRuleDao().getAllRulesOnce().map { it.id }.sorted()
        )
    }

    @Test
    fun `conflicting allow and block rules survive import and enforcement keeps allow precedence`() = runBlocking {
        val conflicting = listOf(
            rule("BLOCK", "conflict.example.com", "BALANCED", id = "rule-block"),
            rule("ALLOW", "conflict.example.com", "BALANCED", id = "rule-allow")
        )
        val payload = RulesBackupCodec.encodeBackupJson(
            rules = emptyList(),
            filterLists = emptyList(),
            profile = SmartProtectionProfile.BALANCED,
            customRules = conflicting
        )
        assertTrue(repository().restoreAdBlockBackupJson(payload).isSuccess)
        assertEquals(2, db.adCustomRuleDao().getAllRulesOnce().size)

        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = db.adCustomRuleDao().getAllRulesOnce(),
            activeProfileId = "BALANCED",
            domainBudget = 10_000
        )
        assertFalse(snapshot.matchBlockedRule("conflict.example.com").isBlocked)
    }

    @Test
    fun `encrypted backup round trips custom rules and rolls back on failure`() = runBlocking {
        val original = rule("BLOCK", "original.example.com", "BALANCED", id = "original-rule")
        db.adCustomRuleDao().upsertRule(original)
        val exported = EncryptedBackupManager.export(context, password).getOrThrow()

        db.adCustomRuleDao().clearAllRules()
        db.adCustomRuleDao().upsertRule(rule("ALLOW", "stale.example.com", "BALANCED", id = "stale-rule"))
        val imported = EncryptedBackupManager.import(context, exported, password)
        assertTrue(imported.isSuccess)
        assertEquals(1, imported.getOrThrow().customRules)
        assertEquals(original, db.adCustomRuleDao().getAllRulesOnce().single())

        val backupPayload = EncryptedBackupManager.export(context, password).getOrThrow()
        db.adCustomRuleDao().clearAllRules()
        db.adCustomRuleDao().upsertRule(rule("BLOCK", "keep.example.com", "BALANCED", id = "keep-rule"))
        EncryptedBackupManager.forceTransactionFailureForTest = true
        val failed = try {
            EncryptedBackupManager.import(context, backupPayload, password)
        } finally {
            EncryptedBackupManager.forceTransactionFailureForTest = false
        }
        assertTrue(failed.isFailure)
        assertEquals("keep-rule", db.adCustomRuleDao().getAllRulesOnce().single().id)
    }

    @Test
    fun `legacy encrypted backup without custom rules preserves existing custom rules`() = runBlocking {
        val existing = rule("BLOCK", "keep.example.com", "BALANCED", id = "keep-rule")
        db.adCustomRuleDao().upsertRule(existing)
        val root = JSONObject()
            .put("format", 1)
            .put("appRules", JSONArray())
            .put("websiteRules", JSONArray())

        val imported = EncryptedBackupManager.import(
            context,
            EncryptedBackupManager.encryptJsonForTest(root.toString(), password),
            password
        )
        assertTrue(imported.isSuccess)
        assertEquals(listOf(existing), db.adCustomRuleDao().getAllRulesOnce())
    }

    @Test
    fun `settings transfer includes custom rules and legacy transfer preserves them`() = runBlocking {
        val repository = repository()
        val imported = rule("BLOCK", "settings.example.com", "BALANCED", id = "settings-rule")
        db.adCustomRuleDao().upsertRule(imported)

        val raw = repository.exportSettingsJson()
        assertNotNull(JSONObject(raw).optJSONArray("customRules"))
        db.adCustomRuleDao().clearAllRules()
        val result = repository.importSettingsJson(raw)
        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrThrow().customRules)
        assertEquals(listOf(imported), db.adCustomRuleDao().getAllRulesOnce())

        val legacy = JSONObject(raw).apply {
            remove("customRules")
            remove("integrity")
        }
        val keep = rule("ALLOW", "keep-settings.example.com", "BALANCED", id = "keep-settings")
        db.adCustomRuleDao().clearAllRules()
        db.adCustomRuleDao().upsertRule(keep)
        assertTrue(repository.importSettingsJson(legacy.toString()).isSuccess)
        assertEquals(listOf(keep), db.adCustomRuleDao().getAllRulesOnce())
    }

    private fun repository(): FirewallRepository = FirewallRepository(
        context = context,
        ruleDao = db.appNetworkRuleDao(),
        trafficUsageDao = db.appTrafficUsageDao(),
        websiteRuleDao = db.websiteRuleDao(),
        appTimerDao = db.appTimerDao(),
        adFilterListDao = db.adFilterListDao(),
        connectionHistoryDao = db.connectionHistoryDao(),
        preferences = prefs,
        vpnGuardProfileDao = db.vpnGuardProfileDao(),
        database = db
    )

    private fun rule(
        type: String,
        domain: String,
        profile: String,
        appPackage: String? = null,
        enabled: Boolean = true,
        id: String
    ): AdCustomRuleEntity {
        val validated = AdCustomRuleValidator.validate(
            ruleType = type,
            domainRaw = domain,
            appPackageRaw = appPackage,
            profileId = profile,
            isEnabled = enabled
        ).getOrThrow()
        return validated.copy(id = id, createdAt = 123L, updatedAt = 456L)
    }
}
