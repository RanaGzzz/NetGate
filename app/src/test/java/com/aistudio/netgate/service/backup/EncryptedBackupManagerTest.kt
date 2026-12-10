package com.aistudio.netgate.service.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.local.AppNetworkRuleEntity
import com.aistudio.netgate.data.local.AppTimerEntity
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.local.VpnGuardProfileEntity
import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import com.aistudio.netgate.data.model.VpnGuardProviderType
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EncryptedBackupManagerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = NetGateDatabase.getInstance(context)
    private val password = "testpassword".toCharArray()
    private val firewallPrefs = FirewallPreferences(context)
    private val advancedPrefs = AdvancedPreferences(context)

    @After
    fun tearDown() {
        runBlocking {
            db.appNetworkRuleDao().clearAllRules()
            db.websiteRuleDao().clearAllRules()
            db.appTimerDao().clearAllTimers()
            val filterIds = db.adFilterListDao().getAllFilterListsOnce().map { it.id }
            if (filterIds.isNotEmpty()) {
                db.adFilterListDao().deleteFilterListsByIds(filterIds)
            }
            db.vpnGuardProfileDao().getAllProfilesOnce().forEach { profile ->
                db.vpnGuardProfileDao().deleteProfile(profile.id)
            }
        }
    }

    @Test
    fun importRemovesStaleRowsWhenSectionPresent() {
        runBlocking { db.appNetworkRuleDao().clearAllRules() }

        val exported = runBlocking { EncryptedBackupManager.export(context, password) }
        assertTrue(exported.isSuccess)

        runBlocking {
            db.appNetworkRuleDao().upsertRules(
                listOf(AppNetworkRuleEntity("stale.pkg", true, true, System.currentTimeMillis()))
            )
            assertEquals(1, db.appNetworkRuleDao().getAllRulesOnce().size)
        }

        val imported = runBlocking { EncryptedBackupManager.import(context, exported.getOrThrow(), password) }
        assertTrue(imported.isSuccess)
        runBlocking {
            assertEquals(0, db.appNetworkRuleDao().getAllRulesOnce().size)
        }
    }

    @Test
    fun wrongPasswordDoesNotChangeExistingData() {
        runBlocking {
            db.appNetworkRuleDao().clearAllRules()
            db.appNetworkRuleDao().upsertRules(
                listOf(AppNetworkRuleEntity("keep.pkg", true, true, System.currentTimeMillis()))
            )
        }

        val exported = runBlocking { EncryptedBackupManager.export(context, password) }
        assertTrue(exported.isSuccess)

        runBlocking {
            db.appNetworkRuleDao().clearAllRules()
            db.appNetworkRuleDao().upsertRules(
                listOf(AppNetworkRuleEntity("stale.pkg", true, true, System.currentTimeMillis()))
            )
        }

        val imported = runBlocking { EncryptedBackupManager.import(context, exported.getOrThrow(), "wrongpassword".toCharArray()) }
        assertTrue(imported.isFailure)

        runBlocking {
            val rules = db.appNetworkRuleDao().getAllRulesOnce()
            assertEquals(1, rules.size)
            assertEquals("stale.pkg", rules.first().packageName)
        }
    }

    @Test
    fun failedImportDoesNotReportSuccess() {
        runBlocking { db.appNetworkRuleDao().clearAllRules() }

        val exported = runBlocking { EncryptedBackupManager.export(context, password) }
        assertTrue(exported.isSuccess)

        runBlocking {
            db.appNetworkRuleDao().upsertRules(
                listOf(AppNetworkRuleEntity("stale.pkg", true, true, System.currentTimeMillis()))
            )
        }

        EncryptedBackupManager.forceTransactionFailureForTest = true
        val imported = try {
            runBlocking { EncryptedBackupManager.import(context, exported.getOrThrow(), password) }
        } finally {
            EncryptedBackupManager.forceTransactionFailureForTest = false
        }
        assertTrue(imported.isFailure)

        runBlocking {
            val rules = db.appNetworkRuleDao().getAllRulesOnce()
            assertEquals(1, rules.size)
            assertEquals("stale.pkg", rules.first().packageName)
        }
        assertFalse(EncryptedBackupManager.forceTransactionFailureForTest)
    }

    @Test
    fun failedImportRestoresBothPreferenceSnapshots() {
        runBlocking {
            db.appNetworkRuleDao().clearAllRules()
            db.appNetworkRuleDao().upsertRules(
                listOf(AppNetworkRuleEntity("original.pkg", true, false, 111L))
            )
            firewallPrefs.importRawSnapshot(
                mapOf(
                    "is_firewall_enabled" to "b:true",
                    "theme_mode" to "s:DARK"
                )
            )
            advancedPrefs.importRawSnapshot(
                mapOf(
                    "kill_switch_enabled" to "b:false",
                    "ota_manifest_url" to "s:https://original.example/manifest.json"
                )
            )
        }

        val originalFirewall = runBlocking { firewallPrefs.exportRawSnapshot() }
        val originalAdvanced = runBlocking { advancedPrefs.exportRawSnapshot() }

        val exported = runBlocking {
            db.appNetworkRuleDao().clearAllRules()
            db.appNetworkRuleDao().upsertRules(
                listOf(AppNetworkRuleEntity("backup.pkg", false, true, 222L))
            )
            firewallPrefs.importRawSnapshot(
                mapOf(
                    "is_firewall_enabled" to "b:false",
                    "theme_mode" to "s:LIGHT"
                )
            )
            advancedPrefs.importRawSnapshot(
                mapOf(
                    "kill_switch_enabled" to "b:true",
                    "ota_manifest_url" to "s:https://backup.example/manifest.json"
                )
            )
            EncryptedBackupManager.export(context, password)
        }
        assertTrue(exported.isSuccess)

        runBlocking {
            firewallPrefs.importRawSnapshot(originalFirewall)
            advancedPrefs.importRawSnapshot(originalAdvanced)
            db.appNetworkRuleDao().clearAllRules()
            db.appNetworkRuleDao().upsertRules(
                listOf(AppNetworkRuleEntity("original.pkg", true, false, 111L))
            )
        }

        EncryptedBackupManager.forceTransactionFailureForTest = true
        val imported = try {
            runBlocking { EncryptedBackupManager.import(context, exported.getOrThrow(), password) }
        } finally {
            EncryptedBackupManager.forceTransactionFailureForTest = false
        }

        assertTrue(imported.isFailure)
        assertEquals(originalFirewall, runBlocking { firewallPrefs.exportRawSnapshot() })
        assertEquals(originalAdvanced, runBlocking { advancedPrefs.exportRawSnapshot() })
        runBlocking {
            val rules = db.appNetworkRuleDao().getAllRulesOnce()
            assertEquals(1, rules.size)
            assertEquals("original.pkg", rules.first().packageName)
            assertEquals(true, rules.first().blockWifi)
            assertEquals(false, rules.first().blockMobileData)
            assertEquals(111L, rules.first().updatedAt)
        }
        assertFalse(EncryptedBackupManager.forceTransactionFailureForTest)
    }

    @Test
    fun invalidSectionTypesAreRejectedWithoutChanges() {
        seedOriginalState()

        val sections = listOf("appRules", "websiteRules", "timers", "filterLists", "vpnProfiles")
        for (section in sections) {
            val root = validRoot()
            root.put(section, JSONObject())
            assertRejectedWithoutChanges(root)
        }

        val invalidValues = listOf(JSONObject.NULL, "text", 42, true)
        for (value in invalidValues) {
            val root = validRoot()
            root.put("appRules", value)
            assertRejectedWithoutChanges(root)
        }
    }

    @Test
    fun malformedEntriesRejectWholeImportWithoutChanges() {
        seedOriginalState()

        val sections = listOf("appRules", "websiteRules", "timers", "filterLists", "vpnProfiles")
        for (section in sections) {
            val root = validRoot()
            root.put(section, JSONArray().put(JSONObject()))
            assertRejectedWithoutChanges(root)
        }

        val nonObject = validRoot()
        nonObject.put("appRules", JSONArray().put("not-an-object"))
        assertRejectedWithoutChanges(nonObject)

        val invalidValues = mapOf(
            "appRules" to JSONObject().put("packageName", "   "),
            "websiteRules" to JSONObject().put("domain", "   "),
            "timers" to JSONObject().put("packageName", "   "),
            "filterLists" to JSONObject().put("id", "   "),
            "vpnProfiles" to JSONObject().put("id", "   ")
        )
        for ((section, entry) in invalidValues) {
            val root = validRoot()
            root.put(section, JSONArray().put(entry))
            assertRejectedWithoutChanges(root, "$section blank identifier")
        }

        val invalidRuleType = validRoot()
        invalidRuleType.put(
            "websiteRules",
            JSONArray().put(
                JSONObject()
                    .put("domain", "invalid.example")
                    .put("ruleType", "OTHER")
            )
        )
        assertRejectedWithoutChanges(invalidRuleType, "invalid website rule type")
    }

    @Test
    fun invalidSettingsSectionsAreRejectedWithoutChanges() {
        seedOriginalState()

        val invalidSettings = listOf(
            "settings" to JSONArray(),
            "settings" to "text",
            "settings" to 42,
            "settings" to JSONObject.NULL,
            "settings" to JSONObject().put("theme_mode", 42),
            "advancedSettings" to JSONArray(),
            "advancedSettings" to "text",
            "advancedSettings" to JSONObject.NULL
        )

        for ((section, value) in invalidSettings) {
            val root = validRoot()
            root.put(section, value)
            assertRejectedWithoutChanges(root, "$section=$value")
        }
    }

    @Test
    fun missingSectionsPreserveExistingRecords() {
        seedOriginalState()

        val root = JSONObject().put("format", 1)
        val imported = runBlocking { EncryptedBackupManager.import(context, encrypt(root), password) }
        assertTrue(imported.isSuccess)

        assertOriginalDatabaseRecords()
    }

    @Test
    fun validArraysReplaceExistingRecords() {
        seedOriginalState()

        val root = validRoot()
        val imported = runBlocking { EncryptedBackupManager.import(context, encrypt(root), password) }
        assertTrue(imported.isSuccess)

        runBlocking {
            val appRules = db.appNetworkRuleDao().getAllRulesOnce()
            assertEquals(1, appRules.size)
            assertEquals("backup.pkg", appRules.first().packageName)

            val websiteRules = db.websiteRuleDao().getAllRulesOnce()
            assertEquals(1, websiteRules.size)
            assertEquals("backup.example", websiteRules.first().domain)
            assertEquals(WebsiteRuleType.BLOCK, websiteRules.first().ruleType)

            val timers = db.appTimerDao().getAllTimersOnce()
            assertEquals(1, timers.size)
            assertEquals("timer.pkg", timers.first().packageName)

            val filterLists = db.adFilterListDao().getAllFilterListsOnce()
            assertEquals(1, filterLists.size)
            assertEquals("filter1", filterLists.first().id)

            val vpnProfiles = db.vpnGuardProfileDao().getAllProfilesOnce()
            assertEquals(1, vpnProfiles.size)
            assertEquals("vpn1", vpnProfiles.first().id)
        }
    }

    @Test
    fun unknownVpnProviderRejectsWholeImportWithoutChanges() {
        seedOriginalState()

        val root = validRoot()
        root.put(
            "vpnProfiles",
            JSONArray().put(vpnEntry().put("providerType", "UNKNOWN_PROVIDER"))
        )
        assertRejectedWithoutChanges(root, "unknown provider")
    }

    @Test
    fun unknownVpnRoutingRejectsWholeImportWithoutChanges() {
        seedOriginalState()

        val root = validRoot()
        root.put(
            "vpnProfiles",
            JSONArray().put(vpnEntry().put("routingMode", "UNKNOWN_ROUTING"))
        )
        assertRejectedWithoutChanges(root, "unknown routing")
    }

    @Test
    fun invalidMtuRejectsWholeImportWithoutChanges() {
        seedOriginalState()

        for (mtu in listOf(-1, 0, 575, 65_536)) {
            val root = validRoot()
            root.put("vpnProfiles", JSONArray().put(vpnEntry(mtu = mtu)))
            assertRejectedWithoutChanges(root, "mtu=$mtu")
        }
    }

    @Test
    fun blankSettingsKeysRejectWholeImportWithoutChanges() {
        seedOriginalState()

        for (section in listOf("settings", "advancedSettings")) {
            val root = validRoot()
            root.put(section, JSONObject().put("", "s:value"))
            assertRejectedWithoutChanges(root, "blank $section key")
        }
    }

    @Test
    fun negativeTimestampsAndDurationsRejectWholeImportWithoutChanges() {
        seedOriginalState()

        val invalidAppRule = validRoot()
        invalidAppRule.put(
            "appRules",
            JSONArray().put(
                JSONObject()
                    .put("packageName", "negative.pkg")
                    .put("updatedAt", -1L)
            )
        )
        assertRejectedWithoutChanges(invalidAppRule, "negative app rule timestamp")

        val invalidTimer = validRoot()
        invalidTimer.put(
            "timers",
            JSONArray().put(
                JSONObject()
                    .put("packageName", "negative.timer")
                    .put("durationMillis", -1L)
            )
        )
        assertRejectedWithoutChanges(invalidTimer, "negative timer duration")
    }

    @Test
    fun validVpnProviderRoutingAndMtuValuesImport() {
        seedOriginalState()

        val providers = VpnGuardProviderType.entries
        val modes = VpnGuardRoutingMode.entries
        val mtus = listOf(576, 1280, 1420, 1500, 65_535)
        val profiles = JSONArray()
        providers.forEachIndexed { index, provider ->
            profiles.put(
                vpnEntry(
                    id = "vpn_$index",
                    providerType = provider.name,
                    routingMode = modes[index % modes.size].name,
                    mtu = mtus[index % mtus.size]
                )
            )
        }

        val root = validRoot()
        root.put("vpnProfiles", profiles)
        val imported = runBlocking { EncryptedBackupManager.import(context, encrypt(root), password) }
        assertTrue(imported.isSuccess)

        runBlocking {
            val stored = db.vpnGuardProfileDao().getAllProfilesOnce().associateBy { it.id }
            assertEquals(providers.size, stored.size)
            providers.forEachIndexed { index, provider ->
                val profile = stored["vpn_$index"]
                assertEquals(provider.name, profile?.providerType)
                assertEquals(modes[index % modes.size].name, profile?.routingMode)
                assertEquals(mtus[index % mtus.size], profile?.mtu)
            }
        }
    }

    @Test
    fun olderBackupWithoutOptionalSectionsRemainsCompatible() {
        seedOriginalState()

        val root = JSONObject()
            .put("format", 1)
            .put(
                "appRules",
                JSONArray().put(
                    JSONObject()
                        .put("packageName", "older.pkg")
                        .put("blockWifi", true)
                        .put("blockMobileData", false)
                )
            )

        val imported = runBlocking { EncryptedBackupManager.import(context, encrypt(root), password) }
        assertTrue(imported.isSuccess)

        runBlocking {
            val appRules = db.appNetworkRuleDao().getAllRulesOnce()
            assertEquals(1, appRules.size)
            assertEquals("older.pkg", appRules.first().packageName)

            // Sections absent from the older backup must not be cleared.
            assertEquals("original.example", db.websiteRuleDao().getAllRulesOnce().single().domain)
            assertEquals("original_filter", db.adFilterListDao().getAllFilterListsOnce().single().id)
            assertEquals("original_vpn", db.vpnGuardProfileDao().getAllProfilesOnce().single().id)
        }
    }

    private fun assertRejectedWithoutChanges(root: JSONObject, label: String = "") {
        val imported = runBlocking { EncryptedBackupManager.import(context, encrypt(root), password) }
        assertTrue("Import should fail for $label", imported.isFailure)
        assertOriginalPreferences()
        assertOriginalDatabaseRecords()
    }

    private fun encrypt(root: JSONObject): String =
        EncryptedBackupManager.encryptJsonForTest(root.toString(), password)

    private fun seedOriginalState() {
        runBlocking {
            db.appNetworkRuleDao().clearAllRules()
            db.websiteRuleDao().clearAllRules()
            db.appTimerDao().clearAllTimers()
            val filterIds = db.adFilterListDao().getAllFilterListsOnce().map { it.id }
            if (filterIds.isNotEmpty()) {
                db.adFilterListDao().deleteFilterListsByIds(filterIds)
            }
            db.vpnGuardProfileDao().getAllProfilesOnce().forEach { profile ->
                db.vpnGuardProfileDao().deleteProfile(profile.id)
            }

            db.appNetworkRuleDao().upsertRules(
                listOf(AppNetworkRuleEntity("original.pkg", true, false, 111L))
            )
            db.websiteRuleDao().upsertRules(
                listOf(WebsiteRuleEntity("original.example", WebsiteRuleType.BLOCK, true, 111L, 0L))
            )
            db.appTimerDao().upsertTimers(
                listOf(AppTimerEntity("timer.original", true, false, 60_000L, 999L, 111L))
            )
            db.adFilterListDao().upsertFilterLists(
                listOf(
                    AdFilterListEntity(
                        id = "original_filter",
                        title = "Original",
                        description = "",
                        sourceUrl = "https://original.example/list",
                        category = "Custom",
                        isEnabled = true,
                        domainCount = 1,
                        lastSyncedAt = 111L
                    )
                )
            )
            db.vpnGuardProfileDao().upsertProfile(
                VpnGuardProfileEntity(
                    id = "original_vpn",
                    name = "Original",
                    providerType = "CUSTOM_WIREGUARD",
                    rawConfig = "secret",
                    endpointHost = "vpn.original",
                    interfaceAddresses = "10.0.0.2/32",
                    dnsServers = "1.1.1.1",
                    mtu = 1280,
                    routingMode = "WHOLE_SYSTEM",
                    targetPackagesCsv = "",
                    createdAt = 111L,
                    lastConnectedAt = 111L
                )
            )

            firewallPrefs.importRawSnapshot(
                mapOf(
                    "is_firewall_enabled" to "b:true",
                    "theme_mode" to "s:DARK"
                )
            )
            advancedPrefs.importRawSnapshot(
                mapOf(
                    "kill_switch_enabled" to "b:false",
                    "ota_manifest_url" to "s:https://original.example/manifest.json"
                )
            )
        }
    }

    private fun assertOriginalPreferences() {
        runBlocking {
            val firewall = firewallPrefs.exportRawSnapshot()
            assertEquals("b:true", firewall["is_firewall_enabled"])
            assertEquals("s:DARK", firewall["theme_mode"])

            val advanced = advancedPrefs.exportRawSnapshot()
            assertEquals("b:false", advanced["kill_switch_enabled"])
            assertEquals("s:https://original.example/manifest.json", advanced["ota_manifest_url"])
        }
    }

    private fun assertOriginalDatabaseRecords() {
        runBlocking {
            assertEquals("original.pkg", db.appNetworkRuleDao().getAllRulesOnce().single().packageName)
            assertEquals("original.example", db.websiteRuleDao().getAllRulesOnce().single().domain)
            assertEquals("timer.original", db.appTimerDao().getAllTimersOnce().single().packageName)
            assertEquals("original_filter", db.adFilterListDao().getAllFilterListsOnce().single().id)
            assertEquals("original_vpn", db.vpnGuardProfileDao().getAllProfilesOnce().single().id)
        }
    }

    private fun validRoot(): JSONObject = JSONObject()
        .put("format", 1)
        .put(
            "settings",
            JSONObject()
                .put("is_firewall_enabled", "b:false")
                .put("theme_mode", "s:LIGHT")
        )
        .put(
            "advancedSettings",
            JSONObject()
                .put("kill_switch_enabled", "b:true")
                .put("ota_manifest_url", "s:https://backup.example/manifest.json")
        )
        .put(
            "appRules",
            JSONArray().put(
                JSONObject()
                    .put("packageName", "backup.pkg")
                    .put("blockWifi", true)
                    .put("blockMobileData", false)
                    .put("updatedAt", 222L)
            )
        )
        .put(
            "websiteRules",
            JSONArray().put(
                JSONObject()
                    .put("domain", "backup.example")
                    .put("ruleType", WebsiteRuleType.BLOCK)
                    .put("isEnabled", true)
                    .put("createdAt", 333L)
                    .put("expiresAtMillis", 0L)
            )
        )
        .put(
            "timers",
            JSONArray().put(
                JSONObject()
                    .put("packageName", "timer.pkg")
                    .put("blockWifiOnExpire", true)
                    .put("blockMobileDataOnExpire", false)
                    .put("durationMillis", 60_000L)
                    .put("expiresAtMillis", 999L)
                    .put("createdAtMillis", 444L)
            )
        )
        .put(
            "filterLists",
            JSONArray().put(
                JSONObject()
                    .put("id", "filter1")
                    .put("title", "Filter")
                    .put("description", "")
                    .put("sourceUrl", "https://backup.example/list")
                    .put("category", "Custom")
                    .put("isEnabled", true)
                    .put("domainCount", 10)
                    .put("lastSyncedAt", 555L)
            )
        )
        .put("vpnProfiles", JSONArray().put(vpnEntry()))

    private fun vpnEntry(
        id: String = "vpn1",
        providerType: String = VpnGuardProviderType.CUSTOM_WIREGUARD.name,
        routingMode: String = VpnGuardRoutingMode.WHOLE_SYSTEM.name,
        mtu: Int = 1280
    ): JSONObject = JSONObject()
        .put("id", id)
        .put("name", "Backup VPN")
        .put("providerType", providerType)
        .put("rawConfig", "secret")
        .put("endpointHost", "vpn.backup")
        .put("interfaceAddresses", "10.0.0.3/32")
        .put("dnsServers", "1.1.1.1")
        .put("mtu", mtu)
        .put("routingMode", routingMode)
        .put("targetPackagesCsv", "")
        .put("createdAt", 666L)
        .put("lastConnectedAt", 777L)
}
