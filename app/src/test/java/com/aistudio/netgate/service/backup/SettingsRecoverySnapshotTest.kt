package com.aistudio.netgate.service.backup

import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.local.AppNetworkRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import androidx.test.core.app.ApplicationProvider

@RunWith(RobolectricTestRunner::class)
class SettingsRecoverySnapshotTest {

    private val appRules = listOf(
        AppNetworkRuleEntity("com.example.blocked", blockWifi = true, blockMobileData = true, updatedAt = 111L)
    )
    private val websiteRules = listOf(
        WebsiteRuleEntity("ads.example.com", WebsiteRuleType.BLOCK, isEnabled = true, createdAt = 10L)
    )
    private val filterLists = listOf(
        AdFilterListEntity(
            id = "custom-1",
            title = "My list",
            description = "Custom subscription",
            sourceUrl = "https://example.com/list.txt",
            category = "Custom",
            isEnabled = true
        )
    )
    private val preferences = mapOf(
        "is_ad_blocker_enabled" to "b:true",
        "https_proxy_port" to "i:8899"
    )

    private fun snapshot() = SettingsRecoverySnapshot(
        createdAtMillis = 42L,
        appRules = appRules,
        websiteRules = websiteRules,
        adFilterLists = filterLists,
        preferences = preferences
    )

    @Test
    fun `snapshot round trips through codec`() {
        val encoded = SettingsRecoverySnapshotCodec.encode(snapshot())
        val decoded = SettingsRecoverySnapshotCodec.decode(encoded).getOrThrow()

        assertEquals(SettingsRecoverySnapshotCodec.SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(42L, decoded.createdAtMillis)
        assertEquals(appRules, decoded.appRules)
        assertEquals(websiteRules, decoded.websiteRules)
        assertEquals(filterLists, decoded.adFilterLists)
        assertEquals(preferences, decoded.preferences)
    }

    @Test
    fun `codec rejects missing required fields`() {
        val encoded = SettingsRecoverySnapshotCodec.encode(snapshot())
        val root = org.json.JSONObject(encoded)
        root.remove("preferences")
        assertTrue(SettingsRecoverySnapshotCodec.decode(root.toString()).isFailure)

        val root2 = org.json.JSONObject(encoded)
        root2.remove("createdAtMillis")
        assertTrue(SettingsRecoverySnapshotCodec.decode(root2.toString()).isFailure)

        val root3 = org.json.JSONObject(encoded)
        root3.remove("appRules")
        assertTrue(SettingsRecoverySnapshotCodec.decode(root3.toString()).isFailure)
    }

    @Test
    fun `codec rejects malformed entries`() {
        val encoded = SettingsRecoverySnapshotCodec.encode(snapshot())
        val root = org.json.JSONObject(encoded)
        val badApps = org.json.JSONArray()
        badApps.put(org.json.JSONObject().put("packageName", ""))
        root.put("appRules", badApps)
        assertTrue(SettingsRecoverySnapshotCodec.decode(root.toString()).isFailure)

        val root2 = org.json.JSONObject(encoded)
        val badPrefs = org.json.JSONObject()
        badPrefs.put("x", "y")
        root2.put("preferences", badPrefs)
        assertTrue(SettingsRecoverySnapshotCodec.decode(root2.toString()).isFailure)
    }

    @Test
    fun `codec rejects oversized snapshot`() {
        val hugePrefs = LinkedHashMap<String, String>()
        val big = "x".repeat(SettingsRecoverySnapshotCodec.MAX_SNAPSHOT_BYTES)
        hugePrefs["k"] = "s:$big"
        val hugeSnapshot = SettingsRecoverySnapshot(
            createdAtMillis = 1L,
            appRules = emptyList(),
            websiteRules = emptyList(),
            adFilterLists = emptyList(),
            preferences = hugePrefs
        )
        val result = runCatching { SettingsRecoverySnapshotCodec.encode(hugeSnapshot) }
        assertTrue(result.isFailure)
    }

    @Test
    fun `codec rejects invalid schema and format`() {
        val encoded = SettingsRecoverySnapshotCodec.encode(snapshot())
        val root = org.json.JSONObject(encoded)
        root.put("schemaVersion", 99)
        assertTrue(SettingsRecoverySnapshotCodec.decode(root.toString()).isFailure)

        val root2 = org.json.JSONObject(encoded)
        root2.put("format", "other")
        assertTrue(SettingsRecoverySnapshotCodec.decode(root2.toString()).isFailure)
    }

    @Test
    fun `codec rejects duplicate app rules`() {
        val encoded = SettingsRecoverySnapshotCodec.encode(snapshot())
        val root = org.json.JSONObject(encoded)
        val apps = root.getJSONArray("appRules")
        apps.put(org.json.JSONObject(apps.getJSONObject(0).toString()))
        assertTrue(SettingsRecoverySnapshotCodec.decode(root.toString()).isFailure)
    }

    @Test
    fun `codec rejects duplicate website rules`() {
        val encoded = SettingsRecoverySnapshotCodec.encode(snapshot())
        val root = org.json.JSONObject(encoded)
        val websites = root.getJSONArray("websiteRules")
        websites.put(org.json.JSONObject(websites.getJSONObject(0).toString()))
        assertTrue(SettingsRecoverySnapshotCodec.decode(root.toString()).isFailure)
    }

    @Test
    fun `codec rejects duplicate ad filter lists`() {
        val encoded = SettingsRecoverySnapshotCodec.encode(snapshot())
        val root = org.json.JSONObject(encoded)
        val lists = root.getJSONArray("adFilterLists")
        lists.put(org.json.JSONObject(lists.getJSONObject(0).toString()))
        assertTrue(SettingsRecoverySnapshotCodec.decode(root.toString()).isFailure)
    }

    @Test
    fun `codec rejects unsupported website rule type`() {
        val encoded = SettingsRecoverySnapshotCodec.encode(snapshot())
        val root = org.json.JSONObject(encoded)
        root.getJSONArray("websiteRules").getJSONObject(0).put("ruleType", "NOT_A_TYPE")
        assertTrue(SettingsRecoverySnapshotCodec.decode(root.toString()).isFailure)
    }

    @Test
    fun `codec rejects non string preference value`() {
        val encoded = SettingsRecoverySnapshotCodec.encode(snapshot())
        val root = org.json.JSONObject(encoded)
        root.getJSONObject("preferences").put("https_proxy_port", 8080)
        assertTrue(SettingsRecoverySnapshotCodec.decode(root.toString()).isFailure)
    }

    @Test
    fun `codec rejects duplicate preference keys in raw json`() {
        val raw = """
            {
              "format": "netgate_settings_recovery",
              "schemaVersion": 1,
              "createdAtMillis": 1,
              "appRules": [],
              "websiteRules": [],
              "adFilterLists": [],
              "preferences": {"https_proxy_port":"i:8080","https_proxy_port":"i:9000"}
            }
        """.trimIndent()
        assertTrue(SettingsRecoverySnapshotCodec.decode(raw).isFailure)
    }

    @Test
    fun `codec rejects malformed or out of range numeric fields`() {
        val encoded = SettingsRecoverySnapshotCodec.encode(snapshot())

        val missing = org.json.JSONObject(encoded)
        missing.getJSONArray("appRules").getJSONObject(0).remove("updatedAt")
        assertTrue(SettingsRecoverySnapshotCodec.decode(missing.toString()).isFailure)

        val negativeTime = org.json.JSONObject(encoded)
        negativeTime.put("createdAtMillis", -1)
        assertTrue(SettingsRecoverySnapshotCodec.decode(negativeTime.toString()).isFailure)

        val badCount = org.json.JSONObject(encoded)
        badCount.getJSONArray("adFilterLists").getJSONObject(0).put("domainCount", "bad")
        assertTrue(SettingsRecoverySnapshotCodec.decode(badCount.toString()).isFailure)

        val badSync = org.json.JSONObject(encoded)
        badSync.getJSONArray("adFilterLists").getJSONObject(0).put("lastSyncedAt", -1)
        assertTrue(SettingsRecoverySnapshotCodec.decode(badSync.toString()).isFailure)
    }

    @Test
    fun `store reports no pending when files are missing`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = SettingsRecoverySnapshotStore(context)
        store.clear()
        assertFalse(store.hasPending())
        assertTrue(store.readSnapshot().getOrThrow() == null)
    }

    @Test
    fun `store writes reads and keeps snapshot until cleared`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = SettingsRecoverySnapshotStore(context)
        store.clear()

        assertTrue(store.writeSnapshot(snapshot()).isSuccess)
        assertTrue(store.hasPending())
        val read = store.readSnapshot().getOrThrow()
        assertEquals(snapshot().appRules, read!!.appRules)
        assertEquals(snapshot().preferences, read.preferences)

        // Reading again does not delete the snapshot.
        assertTrue(store.hasPending())
        assertTrue(store.readSnapshot().getOrThrow() != null)

        store.clear()
        assertFalse(store.hasPending())
        assertTrue(store.readSnapshot().getOrThrow() == null)
    }

    @Test
    fun `store handles malformed snapshot safely`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = SettingsRecoverySnapshotStore(context)
        store.clear()

        val dir = context.noBackupFilesDir
        dir.mkdirs()
        java.io.File(dir, "netgate_settings_recovery_snapshot.json").writeText("{not json", Charsets.UTF_8)
        java.io.File(dir, "netgate_settings_recovery_marker").writeText("1", Charsets.UTF_8)

        assertTrue(store.hasPending())
        assertTrue(store.readSnapshot().isFailure)

        // Malformed file is left in place; it is not deleted automatically.
        assertTrue(java.io.File(dir, "netgate_settings_recovery_snapshot.json").exists())

        store.clear()
    }

    @Test
    fun `extended stores round trip and schema 1 snapshots stay readable`() {
        val extended = snapshot().copy(
            timers = listOf(
                com.aistudio.netgate.data.local.AppTimerEntity(
                    packageName = "com.example.timed",
                    blockWifiOnExpire = true,
                    blockMobileDataOnExpire = false,
                    durationMillis = 60_000L,
                    expiresAtMillis = 1_000L,
                    createdAtMillis = 500L
                )
            ),
            vpnProfiles = listOf(
                com.aistudio.netgate.data.local.VpnGuardProfileEntity(
                    id = "profile-1",
                    name = "Home",
                    providerType = "CUSTOM_WIREGUARD",
                    rawConfig = "[Interface]\nPrivateKey = test",
                    endpointHost = "vpn.example.com:51820",
                    interfaceAddresses = "10.0.0.2/32",
                    dnsServers = "1.1.1.1",
                    mtu = 1420,
                    routingMode = "WHOLE_SYSTEM",
                    targetPackagesCsv = "",
                    createdAt = 1L,
                    lastConnectedAt = 2L
                )
            ),
            advancedPreferences = mapOf("kill_switch_enabled" to "b:true")
        )

        val decoded = SettingsRecoverySnapshotCodec.decode(
            SettingsRecoverySnapshotCodec.encode(extended)
        ).getOrThrow()

        assertEquals(extended.timers, decoded.timers)
        assertEquals(extended.vpnProfiles, decoded.vpnProfiles)
        assertEquals(extended.advancedPreferences, decoded.advancedPreferences)
        assertEquals(extended.preferences, decoded.preferences)

        val legacy = org.json.JSONObject(SettingsRecoverySnapshotCodec.encode(snapshot())).apply {
            put("schemaVersion", 1)
            remove("timers")
            remove("vpnProfiles")
            remove("advancedPreferences")
        }
        val legacyDecoded = SettingsRecoverySnapshotCodec.decode(legacy.toString()).getOrThrow()
        assertEquals(1, legacyDecoded.schemaVersion)
        assertTrue(legacyDecoded.timers.isEmpty())
        assertTrue(legacyDecoded.vpnProfiles.isEmpty())
        assertEquals(null, legacyDecoded.advancedPreferences)
        assertFalse(legacyDecoded.includesExtendedStores)
    }
}
