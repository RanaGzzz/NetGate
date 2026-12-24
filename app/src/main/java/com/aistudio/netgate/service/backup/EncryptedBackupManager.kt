package com.aistudio.netgate.service.backup

import android.content.Context
import android.util.Base64
import com.aistudio.netgate.BuildConfig
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.local.AppNetworkRuleEntity
import com.aistudio.netgate.data.local.AppTimerEntity
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.FamilyPolicyMapper
import com.aistudio.netgate.data.repository.FamilyPolicyRepository
import androidx.room.withTransaction
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.local.VpnGuardProfileEntity
import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import com.aistudio.netgate.data.model.FamilyProtectionPolicy
import com.aistudio.netgate.data.model.VpnGuardProviderType
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import com.aistudio.netgate.service.AppTimerScheduler
import com.aistudio.netgate.service.NetGateVpnService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypted, password-protected backup of every user rule and setting NetGate keeps locally.
 *
 * The payload is a JSON document (settings + Room tables) encrypted with AES-256-GCM using a key
 * derived from the user password (PBKDF2-HMAC-SHA256, 120k iterations, random 16-byte salt and
 * 12-byte IV). The file is Base64 text tagged with a format magic so a wrong password or a
 * foreign file is rejected before anything is written.
 */
object EncryptedBackupManager {

    private const val MAGIC = "NETGATEBAK1"
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val MIN_MTU = 576
    private const val MAX_MTU = 65535

    private val VPN_PROVIDER_TYPES = VpnGuardProviderType.entries.map { it.name }.toSet()
    private val VPN_ROUTING_MODES = VpnGuardRoutingMode.entries.map { it.name }.toSet()

    @Volatile
    internal var forceTransactionFailureForTest: Boolean = false

    /** Test-only entry point for malformed payloads; uses the production encryption format. */
    internal fun encryptJsonForTest(json: String, password: CharArray): String =
        encrypt(json.toByteArray(Charsets.UTF_8), password)

    data class BackupSummary(
        val appRules: Int = 0,
        val websiteRules: Int = 0,
        val customRules: Int = 0,
        val timers: Int = 0,
        val filterLists: Int = 0,
        val vpnProfiles: Int = 0,
        val familyPolicies: Int = 0,
        val settings: Int = 0,
        val advancedSettings: Int = 0
    )

    private data class ParsedBackup(
        val settings: Map<String, String>?,
        val advancedSettings: Map<String, String>?,
        val appRules: List<AppNetworkRuleEntity>?,
        val websiteRules: List<WebsiteRuleEntity>?,
        val customRules: List<AdCustomRuleEntity>?,
        val timers: List<AppTimerEntity>?,
        val filterLists: List<AdFilterListEntity>?,
        val vpnProfiles: List<VpnGuardProfileEntity>?,
        val familyPolicies: List<FamilyProtectionPolicy>?
    )

    private fun parseBackup(root: JSONObject): ParsedBackup {
        val settings = root.requireObjectSection("settings")?.strictStringMap("settings")
        val advancedSettings =
            root.requireObjectSection("advancedSettings")?.strictStringMap("advancedSettings")

        val appRules = root.requireArraySection("appRules")?.let { array ->
            ArrayList<AppNetworkRuleEntity>(array.length()).apply {
                for (i in 0 until array.length()) {
                    val obj = array.requireObjectAt(i, "appRules")
                    add(
                        AppNetworkRuleEntity(
                            packageName = obj.requiredString("packageName", "appRules"),
                            blockWifi = obj.optionalBoolean("blockWifi", "appRules", false),
                            blockMobileData = obj.optionalBoolean("blockMobileData", "appRules", false),
                            updatedAt = obj.nonNegativeLong("updatedAt", "appRules", System.currentTimeMillis())
                        )
                    )
                }
            }
        }

        val websiteRules = root.requireArraySection("websiteRules")?.let { array ->
            ArrayList<WebsiteRuleEntity>(array.length()).apply {
                for (i in 0 until array.length()) {
                    val obj = array.requireObjectAt(i, "websiteRules")
                    val ruleType = obj.optionalString("ruleType", "websiteRules", WebsiteRuleType.BLOCK)
                    if (ruleType != WebsiteRuleType.BLOCK && ruleType != WebsiteRuleType.ALLOW) {
                        invalidEntry("websiteRules")
                    }
                    add(
                        WebsiteRuleEntity(
                            domain = obj.requiredString("domain", "websiteRules"),
                            ruleType = ruleType,
                            isEnabled = obj.optionalBoolean("isEnabled", "websiteRules", true),
                            createdAt = obj.nonNegativeLong("createdAt", "websiteRules", System.currentTimeMillis()),
                            expiresAtMillis = obj.nonNegativeLong("expiresAtMillis", "websiteRules", 0L)
                        )
                    )
                }
            }
        }

        val customRules = root.requireArraySection("customRules")?.let { array ->
            RulesBackupCodec.decodeCustomRulesArray(array)
        }

        val timers = root.requireArraySection("timers")?.let { array ->
            ArrayList<AppTimerEntity>(array.length()).apply {
                for (i in 0 until array.length()) {
                    val obj = array.requireObjectAt(i, "timers")
                    add(
                        AppTimerEntity(
                            packageName = obj.requiredString("packageName", "timers"),
                            blockWifiOnExpire = obj.optionalBoolean("blockWifiOnExpire", "timers", false),
                            blockMobileDataOnExpire = obj.optionalBoolean("blockMobileDataOnExpire", "timers", false),
                            durationMillis = obj.nonNegativeLong("durationMillis", "timers", 0L),
                            expiresAtMillis = obj.nonNegativeLong("expiresAtMillis", "timers", 0L),
                            createdAtMillis = obj.nonNegativeLong("createdAtMillis", "timers", System.currentTimeMillis())
                        )
                    )
                }
            }
        }

        val filterLists = root.requireArraySection("filterLists")?.let { array ->
            ArrayList<AdFilterListEntity>(array.length()).apply {
                for (i in 0 until array.length()) {
                    val obj = array.requireObjectAt(i, "filterLists")
                    val id = obj.requiredString("id", "filterLists")
                    add(
                        AdFilterListEntity(
                            id = id,
                            title = obj.optionalString("title", "filterLists", id),
                            description = obj.optionalString("description", "filterLists", ""),
                            sourceUrl = obj.optionalString("sourceUrl", "filterLists", ""),
                            category = obj.optionalString("category", "filterLists", "Custom"),
                            isEnabled = obj.optionalBoolean("isEnabled", "filterLists", true),
                            domainCount = obj.nonNegativeInt("domainCount", "filterLists", 0),
                            lastSyncedAt = obj.nonNegativeLong("lastSyncedAt", "filterLists", 0L)
                        )
                    )
                }
            }
        }

        val familyPolicies = root.requireArraySection("familyPolicies")?.let { array ->
            RulesBackupCodec.decodeFamilyPoliciesArray(array)
        }

        val vpnProfiles = root.requireArraySection("vpnProfiles")?.let { array ->
            ArrayList<VpnGuardProfileEntity>(array.length()).apply {
                for (i in 0 until array.length()) {
                    val obj = array.requireObjectAt(i, "vpnProfiles")
                    val id = obj.requiredString("id", "vpnProfiles")
                    add(
                        VpnGuardProfileEntity(
                            id = id,
                            name = obj.optionalString("name", "vpnProfiles", id),
                            providerType = obj.optionalEnumName(
                                "providerType",
                                "vpnProfiles",
                                VPN_PROVIDER_TYPES,
                                VpnGuardProviderType.CUSTOM_WIREGUARD.name
                            ),
                            rawConfig = obj.optionalString("rawConfig", "vpnProfiles", ""),
                            endpointHost = obj.optionalString("endpointHost", "vpnProfiles", ""),
                            interfaceAddresses = obj.optionalString("interfaceAddresses", "vpnProfiles", ""),
                            dnsServers = obj.optionalString("dnsServers", "vpnProfiles", "1.1.1.1"),
                            mtu = obj.mtuValue("vpnProfiles"),
                            routingMode = obj.optionalEnumName(
                                "routingMode",
                                "vpnProfiles",
                                VPN_ROUTING_MODES,
                                VpnGuardRoutingMode.WHOLE_SYSTEM.name
                            ),
                            targetPackagesCsv = obj.optionalString("targetPackagesCsv", "vpnProfiles", ""),
                            createdAt = obj.nonNegativeLong("createdAt", "vpnProfiles", System.currentTimeMillis()),
                            lastConnectedAt = obj.nonNegativeLong("lastConnectedAt", "vpnProfiles", 0L)
                        )
                    )
                }
            }
        }

        return ParsedBackup(
            settings = settings,
            advancedSettings = advancedSettings,
            appRules = appRules,
            websiteRules = websiteRules,
            customRules = customRules,
            timers = timers,
            filterLists = filterLists,
            vpnProfiles = vpnProfiles,
            familyPolicies = familyPolicies
        )
    }

    private fun JSONObject.requireArraySection(name: String): JSONArray? =
        if (!has(name)) null else optJSONArray(name) ?: invalidSection(name)

    private fun JSONObject.requireObjectSection(name: String): JSONObject? =
        if (!has(name)) null else optJSONObject(name) ?: invalidSection(name)

    private fun JSONArray.requireObjectAt(index: Int, section: String): JSONObject =
        optJSONObject(index) ?: invalidEntry(section)

    private fun invalidSection(name: String): Nothing =
        throw IllegalArgumentException("Invalid backup section: $name")

    private fun invalidEntry(section: String): Nothing =
        throw IllegalArgumentException("Invalid backup entry in $section")

    private inline fun <T> strictValue(section: String, block: () -> T): T =
        try {
            block()
        } catch (_: org.json.JSONException) {
            invalidEntry(section)
        }

    private fun JSONObject.strictString(field: String, section: String): String {
        val value = strictValue(section) { get(field) }
        if (value !is String) invalidEntry(section)
        return value
    }

    private fun JSONObject.strictBoolean(field: String, section: String): Boolean {
        val value = strictValue(section) { get(field) }
        if (value !is Boolean) invalidEntry(section)
        return value
    }

    private fun JSONObject.strictLong(field: String, section: String): Long {
        val value = strictValue(section) { get(field) }
        return when (value) {
            is Int -> value.toLong()
            is Long -> value
            is Double -> {
                if (!value.isFinite() || value % 1.0 != 0.0) invalidEntry(section)
                if (value < Long.MIN_VALUE.toDouble() || value > Long.MAX_VALUE.toDouble()) {
                    invalidEntry(section)
                }
                value.toLong()
            }
            else -> invalidEntry(section)
        }
    }

    private fun JSONObject.strictInt(field: String, section: String): Int {
        val value = strictLong(field, section)
        if (value < Int.MIN_VALUE || value > Int.MAX_VALUE) invalidEntry(section)
        return value.toInt()
    }

    private fun JSONObject.requiredString(field: String, section: String): String {
        val value = strictString(field, section).trim()
        if (value.isEmpty()) invalidEntry(section)
        return value
    }

    private fun JSONObject.optionalString(field: String, section: String, default: String): String =
        if (!has(field)) default else strictString(field, section)

    private fun JSONObject.optionalBoolean(field: String, section: String, default: Boolean): Boolean =
        if (!has(field)) default else strictBoolean(field, section)

    private fun JSONObject.optionalLong(field: String, section: String, default: Long): Long =
        if (!has(field)) default else strictLong(field, section)

    private fun JSONObject.optionalInt(field: String, section: String, default: Int): Int =
        if (!has(field)) default else strictInt(field, section)

    private fun JSONObject.optionalEnumName(
        field: String,
        section: String,
        allowed: Set<String>,
        default: String
    ): String {
        val value = optionalString(field, section, default)
        if (value !in allowed) invalidEntry(section)
        return value
    }

    private fun JSONObject.nonNegativeLong(field: String, section: String, default: Long): Long {
        val value = optionalLong(field, section, default)
        if (value < 0L) invalidEntry(section)
        return value
    }

    private fun JSONObject.nonNegativeInt(field: String, section: String, default: Int): Int {
        val value = optionalInt(field, section, default)
        if (value < 0) invalidEntry(section)
        return value
    }

    private fun JSONObject.mtuValue(section: String): Int {
        val value = optionalInt("mtu", section, 1280)
        if (value !in MIN_MTU..MAX_MTU) invalidEntry(section)
        return value
    }

    private fun JSONObject.strictStringMap(section: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        val iterator = keys()
        while (iterator.hasNext()) {
            val key = iterator.next()
            val value = strictString(key, section)
            if (key.isBlank()) invalidEntry(section)
            out[key] = value
        }
        return out
    }

    suspend fun export(context: Context, password: CharArray): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(password.size >= 8) { "Use a backup password with at least 8 characters" }
                val appContext = context.applicationContext
                val db = NetGateDatabase.getInstance(appContext)
                val firewallPrefs = FirewallPreferences(appContext)
                val advancedPrefs = AdvancedPreferences(appContext)

                val root = JSONObject()
                root.put("format", 1)
                root.put("createdAt", System.currentTimeMillis())
                root.put("appVersion", BuildConfig.VERSION_NAME)
                root.put("appVersionCode", BuildConfig.VERSION_CODE)
                root.put(
                    "settings",
                    JSONObject(firewallPrefs.exportRawSnapshot() as Map<*, *>)
                )
                root.put(
                    "advancedSettings",
                    JSONObject(advancedPrefs.exportRawSnapshot() as Map<*, *>)
                )

                root.put(
                    "appRules",
                    JSONArray().apply {
                        db.appNetworkRuleDao().getAllRulesOnce().forEach { rule ->
                            put(
                                JSONObject()
                                    .put("packageName", rule.packageName)
                                    .put("blockWifi", rule.blockWifi)
                                    .put("blockMobileData", rule.blockMobileData)
                                    .put("updatedAt", rule.updatedAt)
                            )
                        }
                    }
                )
                root.put(
                    "websiteRules",
                    JSONArray().apply {
                        db.websiteRuleDao().getAllRulesOnce().forEach { rule ->
                            put(
                                JSONObject()
                                    .put("domain", rule.domain)
                                    .put("ruleType", rule.ruleType)
                                    .put("isEnabled", rule.isEnabled)
                                    .put("createdAt", rule.createdAt)
                                    .put("expiresAtMillis", rule.expiresAtMillis)
                            )
                        }
                    }
                )
                root.put(
                    "customRules",
                    RulesBackupCodec.encodeCustomRulesArray(db.adCustomRuleDao().getAllRulesOnce())
                )
                root.put(
                    "familyPolicies",
                    RulesBackupCodec.encodeFamilyPoliciesArray(
                        db.familyPolicyDao().getAllPoliciesOnce().map { entity ->
                            FamilyPolicyMapper.fromEntity(entity).getOrThrow()
                        }
                    )
                )
                root.put(
                    "timers",
                    JSONArray().apply {
                        db.appTimerDao().getAllTimersOnce().forEach { timer ->
                            put(
                                JSONObject()
                                    .put("packageName", timer.packageName)
                                    .put("blockWifiOnExpire", timer.blockWifiOnExpire)
                                    .put("blockMobileDataOnExpire", timer.blockMobileDataOnExpire)
                                    .put("durationMillis", timer.durationMillis)
                                    .put("expiresAtMillis", timer.expiresAtMillis)
                                    .put("createdAtMillis", timer.createdAtMillis)
                            )
                        }
                    }
                )
                root.put(
                    "filterLists",
                    JSONArray().apply {
                        db.adFilterListDao().getAllFilterListsOnce().forEach { list ->
                            put(
                                JSONObject()
                                    .put("id", list.id)
                                    .put("title", list.title)
                                    .put("description", list.description)
                                    .put("sourceUrl", list.sourceUrl)
                                    .put("category", list.category)
                                    .put("isEnabled", list.isEnabled)
                                    .put("domainCount", list.domainCount)
                                    .put("lastSyncedAt", list.lastSyncedAt)
                            )
                        }
                    }
                )
                root.put(
                    "vpnProfiles",
                    JSONArray().apply {
                        db.vpnGuardProfileDao().getAllProfilesOnce().forEach { profile ->
                            put(
                                JSONObject()
                                    .put("id", profile.id)
                                    .put("name", profile.name)
                                    .put("providerType", profile.providerType)
                                    .put("rawConfig", profile.rawConfig)
                                    .put("endpointHost", profile.endpointHost)
                                    .put("interfaceAddresses", profile.interfaceAddresses)
                                    .put("dnsServers", profile.dnsServers)
                                    .put("mtu", profile.mtu)
                                    .put("routingMode", profile.routingMode)
                                    .put("targetPackagesCsv", profile.targetPackagesCsv)
                                    .put("createdAt", profile.createdAt)
                                    .put("lastConnectedAt", profile.lastConnectedAt)
                            )
                        }
                    }
                )

                encrypt(root.toString().toByteArray(Charsets.UTF_8), password)
            }
        }

    /**
     * Applies a backup behind the durable recovery guard.
     *
     * Decryption and parsing happen before any mutation. The guard persists a full pre-import
     * snapshot and activates the recovery marker before the first write, so a process death in
     * the middle of the import is repaired on the next start. A failed import is rolled back from
     * that snapshot; if the rollback fails the marker stays active and VPN startup stays blocked.
     */
    suspend fun import(context: Context, payload: String, password: CharArray): Result<BackupSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val appContext = context.applicationContext
                if (password.isEmpty()) throw IllegalArgumentException("Enter the backup password")
                val plain = decrypt(payload.trim(), password)
                val root = JSONObject(String(plain, Charsets.UTF_8))

                // Validate the whole payload before the guard writes anything.
                val parsed = parseBackup(root)

                SettingsRecoveryCoordinator.getInstance(appContext)
                    .runGuardedImport { applyBackup(appContext, parsed) }
                    .exceptionOrNull()
                    ?.let { throwable -> throw throwable }

                // The import changed persisted settings; make the running tunnel and timer alarms
                // use them instead of waiting for the next unrelated reload.
                runCatching { AppTimerScheduler.scheduleNextAlarm(appContext) }
                NetGateVpnService.flushDnsAndAutopilotCache(appContext)

                BackupSummary(
                    appRules = parsed.appRules?.size ?: 0,
                    websiteRules = parsed.websiteRules?.size ?: 0,
                    customRules = parsed.customRules?.size ?: 0,
                    timers = parsed.timers?.size ?: 0,
                    filterLists = parsed.filterLists?.size ?: 0,
                    vpnProfiles = parsed.vpnProfiles?.size ?: 0,
                    familyPolicies = parsed.familyPolicies?.size ?: 0,
                    settings = parsed.settings?.size ?: 0,
                    advancedSettings = parsed.advancedSettings?.size ?: 0
                )
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
            }
        }

    /** Writes the parsed backup and verifies every touched store before the guard can finalize. */
    private suspend fun applyBackup(appContext: Context, parsed: ParsedBackup) {
        val db = NetGateDatabase.getInstance(appContext)
        val firewallPrefs = FirewallPreferences(appContext)
        val advancedPrefs = AdvancedPreferences(appContext)

        parsed.settings?.let { settings -> firewallPrefs.importRawSnapshot(settings) }
        parsed.advancedSettings?.let { advanced -> advancedPrefs.importRawSnapshot(advanced) }

        db.withTransaction {
            if (forceTransactionFailureForTest) {
                throw IllegalStateException("forced transaction failure")
            }
            parsed.appRules?.let { rules ->
                db.appNetworkRuleDao().clearAllRules()
                if (rules.isNotEmpty()) {
                    db.appNetworkRuleDao().upsertRules(rules)
                }
            }
            parsed.websiteRules?.let { rules ->
                db.websiteRuleDao().clearAllRules()
                if (rules.isNotEmpty()) {
                    db.websiteRuleDao().upsertRules(rules)
                }
            }
            parsed.customRules?.let { rules ->
                db.adCustomRuleDao().clearAllRules()
                if (rules.isNotEmpty()) {
                    db.adCustomRuleDao().upsertRules(rules)
                }
            }
            parsed.familyPolicies?.let { policies ->
                db.familyPolicyDao().clearAllPolicies()
                policies.forEach { policy ->
                    FamilyPolicyRepository(db.familyPolicyDao()).savePolicy(policy)
                }
            }
            parsed.timers?.let { timers ->
                db.appTimerDao().clearAllTimers()
                if (timers.isNotEmpty()) {
                    db.appTimerDao().upsertTimers(timers)
                }
            }
            parsed.filterLists?.let { lists ->
                val existingFilterIds = db.adFilterListDao().getAllFilterListsOnce().map { it.id }
                if (existingFilterIds.isNotEmpty()) {
                    db.adFilterListDao().deleteFilterListsByIds(existingFilterIds)
                }
                if (lists.isNotEmpty()) {
                    db.adFilterListDao().upsertFilterLists(lists)
                }
            }
            parsed.vpnProfiles?.let { profiles ->
                db.vpnGuardProfileDao().getAllProfilesOnce().forEach { profile ->
                    db.vpnGuardProfileDao().deleteProfile(profile.id)
                }
                profiles.forEach { profile ->
                    db.vpnGuardProfileDao().upsertProfile(profile)
                }
            }
        }

        verifyBackupImport(db, firewallPrefs, advancedPrefs, parsed)
    }

    private suspend fun verifyBackupImport(
        db: NetGateDatabase,
        firewallPrefs: FirewallPreferences,
        advancedPrefs: AdvancedPreferences,
        parsed: ParsedBackup
    ) {
        parsed.settings?.let { expected ->
            val actual = firewallPrefs.exportRawSnapshot()
            for ((key, value) in expected) {
                require(actual[key] == value) { "Settings import verification failed for $key" }
            }
        }
        parsed.advancedSettings?.let { expected ->
            val actual = advancedPrefs.exportRawSnapshot()
            for ((key, value) in expected) {
                require(actual[key] == value) { "Advanced settings import verification failed for $key" }
            }
        }
        parsed.appRules?.let { expected ->
            val actual = db.appNetworkRuleDao().getAllRulesOnce().associateBy { it.packageName }
            require(actual == expected.associateBy { it.packageName }) {
                "App rule import verification failed"
            }
        }
        parsed.websiteRules?.let { expected ->
            val actual = db.websiteRuleDao().getAllRulesOnce().associateBy { it.domain }
            require(actual == expected.associateBy { it.domain }) {
                "Website rule import verification failed"
            }
        }
        parsed.customRules?.let { expected ->
            val actual = db.adCustomRuleDao().getAllRulesOnce().associateBy { it.id }
            require(actual == expected.associateBy { it.id }) {
                "Custom AdBlock rule import verification failed"
            }
        }
        parsed.timers?.let { expected ->
            val actual = db.appTimerDao().getAllTimersOnce().associateBy { it.packageName }
            require(actual == expected.associateBy { it.packageName }) {
                "App timer import verification failed"
            }
        }
        parsed.filterLists?.let { expected ->
            val actual = db.adFilterListDao().getAllFilterListsOnce().associateBy { it.id }
            for (list in expected) {
                require(actual[list.id] == list) {
                    "Ad filter import verification failed for ${list.id}"
                }
            }
        }
        parsed.vpnProfiles?.let { expected ->
            val actual = db.vpnGuardProfileDao().getAllProfilesOnce().associateBy { it.id }
            require(actual == expected.associateBy { it.id }) {
                "VPN profile import verification failed"
            }
        }
        parsed.familyPolicies?.let { expected ->
            val actual = db.familyPolicyDao().getAllPoliciesOnce().map { entity ->
                FamilyPolicyMapper.fromEntity(entity).getOrThrow()
            }.associateBy { it.profileId }
            require(actual == expected.associateBy { it.profileId }) {
                "Family protection policy import verification failed"
            }
        }
    }

    private fun encrypt(plain: ByteArray, password: CharArray): String {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val keyBytes = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plain)
        val combined = MAGIC.toByteArray(Charsets.US_ASCII) + salt + iv + ciphertext
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(payload: String, password: CharArray): ByteArray {
        val combined = runCatching { Base64.decode(payload, Base64.DEFAULT) }
            .getOrElse { throw IllegalArgumentException("This file is not a NetGate backup") }
        val magic = MAGIC.toByteArray(Charsets.US_ASCII)
        if (combined.size < magic.size + SALT_BYTES + IV_BYTES + 16) {
            throw IllegalArgumentException("This file is not a NetGate backup")
        }
        if (!combined.copyOfRange(0, magic.size).contentEquals(magic)) {
            throw IllegalArgumentException("This file is not a NetGate backup")
        }
        val saltStart = magic.size
        val ivStart = saltStart + SALT_BYTES
        val ctStart = ivStart + IV_BYTES
        val salt = combined.copyOfRange(saltStart, ivStart)
        val iv = combined.copyOfRange(ivStart, ctStart)
        val ciphertext = combined.copyOfRange(ctStart, combined.size)
        val keyBytes = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        return runCatching { cipher.doFinal(ciphertext) }.getOrElse {
            throw IllegalArgumentException("Wrong password, or the backup file is damaged")
        }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

}
