package com.aistudio.netgate.service.backup

import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.FamilyPolicyEntity
import com.aistudio.netgate.data.local.FamilyPolicyMapper
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.local.AppNetworkRuleEntity
import com.aistudio.netgate.data.local.AppTimerEntity
import com.aistudio.netgate.data.local.VpnGuardProfileEntity
import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * A durable snapshot of the settings state that existed immediately before an import.
 *
 * The snapshot is stored only in app-private storage that is excluded from Android Auto Backup.
 * It is kept until recovery or an explicit successful import confirms that it is no longer needed.
 *
 * Schema 1 covers app rules, website rules, ad filter lists and [com.aistudio.netgate.data.local.FirewallPreferences].
 * Schema 2 adds app timers, VPN Guard profiles and [com.aistudio.netgate.data.local.AdvancedPreferences],
 * so a full encrypted backup import can be rolled back completely.
 * Schema 3 adds custom AdBlock rules.
 */
data class SettingsRecoverySnapshot(
    val schemaVersion: Int = SettingsRecoverySnapshotCodec.SCHEMA_VERSION,
    val createdAtMillis: Long,
    val appRules: List<AppNetworkRuleEntity>,
    val websiteRules: List<WebsiteRuleEntity>,
    val adFilterLists: List<AdFilterListEntity>,
    val preferences: Map<String, String>,
    val timers: List<AppTimerEntity> = emptyList(),
    val vpnProfiles: List<VpnGuardProfileEntity> = emptyList(),
    val advancedPreferences: Map<String, String>? = null,
    val customRules: List<AdCustomRuleEntity> = emptyList(),
    val familyPolicies: List<FamilyPolicyEntity> = emptyList()
) {
    /**
     * True when this snapshot describes every store a backup import can change.
     * Schema 1 snapshots do not, so recovery must leave the extra tables untouched.
     */
    val includesExtendedStores: Boolean
        get() = schemaVersion >= 2

    /** Schema 3 snapshots include custom AdBlock rules; older snapshots leave them untouched. */
    val includesCustomRules: Boolean
        get() = schemaVersion >= 3

    /** Schema 4 snapshots include Family Protection policies; older snapshots leave them untouched. */
    val includesFamilyPolicies: Boolean
        get() = schemaVersion >= 4
}

/**
 * Serializes and validates a [SettingsRecoverySnapshot].
 *
 * Validation rejects unknown schema versions, missing required fields, invalid row fields,
 * invalid preference entries, and snapshots larger than [MAX_SNAPSHOT_BYTES].
 */
object SettingsRecoverySnapshotCodec {

    const val FORMAT = "netgate_settings_recovery"
    const val SCHEMA_VERSION = 4
    const val MAX_SNAPSHOT_BYTES = 5 * 1024 * 1024

    fun encode(snapshot: SettingsRecoverySnapshot): String {
        require(snapshot.schemaVersion == SCHEMA_VERSION) {
            "Unsupported settings recovery snapshot version: ${snapshot.schemaVersion}"
        }
        require(snapshot.createdAtMillis >= 0L) { "Snapshot creation time is invalid" }

        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("createdAtMillis", snapshot.createdAtMillis)

        val seenAppPackages = HashSet<String>()
        val appArr = JSONArray()
        for (rule in snapshot.appRules) {
            require(rule.packageName.isNotBlank()) { "App rule package name is blank" }
            require(rule.packageName !in seenAppPackages) {
                "Duplicate app rule: ${rule.packageName}"
            }
            seenAppPackages += rule.packageName
            require(rule.updatedAt >= 0L) { "App rule update time is invalid: ${rule.packageName}" }
            appArr.put(
                JSONObject()
                    .put("packageName", rule.packageName)
                    .put("blockWifi", rule.blockWifi)
                    .put("blockMobileData", rule.blockMobileData)
                    .put("updatedAt", rule.updatedAt)
            )
        }
        root.put("appRules", appArr)

        val seenWebsiteDomains = HashSet<String>()
        val websiteArr = JSONArray()
        for (rule in snapshot.websiteRules) {
            require(rule.domain.isNotBlank()) { "Website rule domain is blank" }
            require(rule.domain !in seenWebsiteDomains) { "Duplicate website rule: ${rule.domain}" }
            seenWebsiteDomains += rule.domain
            require(rule.ruleType == WebsiteRuleType.BLOCK || rule.ruleType == WebsiteRuleType.ALLOW) {
                "Unsupported website rule type: ${rule.ruleType}"
            }
            require(rule.createdAt >= 0L) { "Website rule creation time is invalid: ${rule.domain}" }
            require(rule.expiresAtMillis >= 0L) { "Website rule expiry is invalid: ${rule.domain}" }
            websiteArr.put(
                JSONObject()
                    .put("domain", rule.domain)
                    .put("ruleType", rule.ruleType)
                    .put("isEnabled", rule.isEnabled)
                    .put("createdAt", rule.createdAt)
                    .put("expiresAtMillis", rule.expiresAtMillis)
            )
        }
        root.put("websiteRules", websiteArr)

        root.put("customRules", RulesBackupCodec.encodeCustomRulesArray(snapshot.customRules))
        root.put("familyPolicies", encodeFamilyPolicies(snapshot.familyPolicies))

        val seenFilterIds = HashSet<String>()
        val listArr = JSONArray()
        for (list in snapshot.adFilterLists) {
            require(list.id.isNotBlank()) { "Ad filter list id is blank" }
            require(list.id !in seenFilterIds) { "Duplicate ad filter list: ${list.id}" }
            seenFilterIds += list.id
            require(list.sourceUrl.isNotBlank()) { "Ad filter list source URL is blank" }
            require(list.domainCount >= 0) { "Ad filter list domain count is invalid: ${list.id}" }
            require(list.lastSyncedAt >= 0L) { "Ad filter list sync time is invalid: ${list.id}" }
            listArr.put(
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
        root.put("adFilterLists", listArr)

        val seenPreferenceNames = HashSet<String>()
        val prefsObj = JSONObject()
        for ((name, value) in snapshot.preferences) {
            require(name.isNotBlank()) { "Preference name is blank" }
            require(name !in seenPreferenceNames) { "Duplicate preference: $name" }
            seenPreferenceNames += name
            require(value.length >= 2) { "Preference value is too short: $name" }
            prefsObj.put(name, value)
        }
        root.put("preferences", prefsObj)

        val seenTimerPackages = HashSet<String>()
        val timerArr = JSONArray()
        for (timer in snapshot.timers) {
            require(timer.packageName.isNotBlank()) { "App timer package name is blank" }
            require(timer.packageName !in seenTimerPackages) {
                "Duplicate app timer: ${timer.packageName}"
            }
            seenTimerPackages += timer.packageName
            require(timer.durationMillis >= 0L) { "App timer duration is invalid: ${timer.packageName}" }
            require(timer.expiresAtMillis >= 0L) { "App timer expiry is invalid: ${timer.packageName}" }
            require(timer.createdAtMillis >= 0L) { "App timer creation time is invalid: ${timer.packageName}" }
            timerArr.put(
                JSONObject()
                    .put("packageName", timer.packageName)
                    .put("blockWifiOnExpire", timer.blockWifiOnExpire)
                    .put("blockMobileDataOnExpire", timer.blockMobileDataOnExpire)
                    .put("durationMillis", timer.durationMillis)
                    .put("expiresAtMillis", timer.expiresAtMillis)
                    .put("createdAtMillis", timer.createdAtMillis)
            )
        }
        root.put("timers", timerArr)

        val seenProfileIds = HashSet<String>()
        val profileArr = JSONArray()
        for (profile in snapshot.vpnProfiles) {
            require(profile.id.isNotBlank()) { "VPN profile id is blank" }
            require(profile.id !in seenProfileIds) { "Duplicate VPN profile: ${profile.id}" }
            seenProfileIds += profile.id
            require(profile.mtu >= 0) { "VPN profile MTU is invalid: ${profile.id}" }
            require(profile.createdAt >= 0L) { "VPN profile creation time is invalid: ${profile.id}" }
            require(profile.lastConnectedAt >= 0L) { "VPN profile last connection time is invalid: ${profile.id}" }
            profileArr.put(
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
        root.put("vpnProfiles", profileArr)

        val advanced = snapshot.advancedPreferences
        if (advanced == null) {
            root.put("advancedPreferences", JSONObject.NULL)
        } else {
            val seenAdvancedNames = HashSet<String>()
            val advancedObj = JSONObject()
            for ((name, value) in advanced) {
                require(name.isNotBlank()) { "Advanced preference name is blank" }
                require(name !in seenAdvancedNames) { "Duplicate advanced preference: $name" }
                seenAdvancedNames += name
                require(value.length >= 2) { "Advanced preference value is too short: $name" }
                advancedObj.put(name, value)
            }
            root.put("advancedPreferences", advancedObj)
        }

        val encoded = root.toString(2)
        require(encoded.toByteArray(Charsets.UTF_8).size <= MAX_SNAPSHOT_BYTES) {
            "Settings recovery snapshot is too large"
        }
        return encoded
    }

    fun decode(raw: String): Result<SettingsRecoverySnapshot> = runCatching {
        require(raw.isNotBlank()) { "Settings recovery snapshot is empty" }
        val trimmed = raw.trim()
        val bytes = trimmed.toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_SNAPSHOT_BYTES) { "Settings recovery snapshot is too large" }

        // org.json silently collapses duplicate object keys, so check the raw JSON first.
        requireNoDuplicatePreferenceKeys(trimmed)

        val root = JSONObject(trimmed)
        require(root.getString("format") == FORMAT) {
            "This is not a NetGate settings recovery snapshot"
        }
        val version = root.getInt("schemaVersion")
        require(version in 1..SCHEMA_VERSION) {
            "Unsupported settings recovery snapshot version: $version"
        }
        val createdAtMillis = root.getLong("createdAtMillis")
        require(createdAtMillis >= 0L) { "Snapshot creation time is invalid" }

        val appArr = root.getJSONArray("appRules")
        val websiteArr = root.getJSONArray("websiteRules")
        val listArr = root.getJSONArray("adFilterLists")
        val prefsObj = root.getJSONObject("preferences")

        val seenAppPackages = HashSet<String>()
        val appRules = ArrayList<AppNetworkRuleEntity>(appArr.length())
        for (i in 0 until appArr.length()) {
            val obj = appArr.getJSONObject(i)
            val packageName = obj.getString("packageName").trim()
            require(packageName.isNotBlank()) { "Snapshot app rule package name is blank" }
            require(packageName !in seenAppPackages) { "Duplicate app rule: $packageName" }
            seenAppPackages += packageName
            appRules += AppNetworkRuleEntity(
                packageName = packageName,
                blockWifi = obj.getBoolean("blockWifi"),
                blockMobileData = obj.getBoolean("blockMobileData"),
                updatedAt = obj.getLong("updatedAt")
            )
            require(appRules.last().updatedAt >= 0L) { "Snapshot app rule update time is invalid" }
        }

        val seenWebsiteDomains = HashSet<String>()
        val websiteRules = ArrayList<WebsiteRuleEntity>(websiteArr.length())
        for (i in 0 until websiteArr.length()) {
            val obj = websiteArr.getJSONObject(i)
            val domain = obj.getString("domain").trim()
            require(domain.isNotBlank()) { "Snapshot website rule domain is blank" }
            require(domain !in seenWebsiteDomains) { "Duplicate website rule: $domain" }
            seenWebsiteDomains += domain
            val ruleType = obj.getString("ruleType")
            require(ruleType == WebsiteRuleType.BLOCK || ruleType == WebsiteRuleType.ALLOW) {
                "Unsupported website rule type: $ruleType"
            }
            val createdAt = obj.getLong("createdAt")
            val expiresAtMillis = obj.getLong("expiresAtMillis")
            require(createdAt >= 0L) { "Snapshot website rule creation time is invalid" }
            require(expiresAtMillis >= 0L) { "Snapshot website rule expiry is invalid" }
            websiteRules += WebsiteRuleEntity(
                domain = domain,
                ruleType = ruleType,
                isEnabled = obj.getBoolean("isEnabled"),
                createdAt = createdAt,
                expiresAtMillis = expiresAtMillis
            )
        }

        val seenFilterIds = HashSet<String>()
        val adFilterLists = ArrayList<AdFilterListEntity>(listArr.length())
        for (i in 0 until listArr.length()) {
            val obj = listArr.getJSONObject(i)
            val id = obj.getString("id").trim()
            require(id.isNotBlank()) { "Snapshot ad filter list id is blank" }
            require(id !in seenFilterIds) { "Duplicate ad filter list: $id" }
            seenFilterIds += id
            val sourceUrl = obj.getString("sourceUrl").trim()
            require(sourceUrl.isNotBlank()) { "Snapshot ad filter list source URL is blank" }
            val domainCount = obj.getInt("domainCount")
            val lastSyncedAt = obj.getLong("lastSyncedAt")
            require(domainCount >= 0) { "Snapshot ad filter list domain count is invalid" }
            require(lastSyncedAt >= 0L) { "Snapshot ad filter list sync time is invalid" }
            adFilterLists += AdFilterListEntity(
                id = id,
                title = obj.getString("title").trim(),
                description = obj.getString("description").trim(),
                sourceUrl = sourceUrl,
                category = obj.getString("category").trim(),
                isEnabled = obj.getBoolean("isEnabled"),
                domainCount = domainCount,
                lastSyncedAt = lastSyncedAt
            )
        }

        val seenPreferenceNames = HashSet<String>()
        val preferences = LinkedHashMap<String, String>()
        for (name in prefsObj.keys()) {
            require(name.isNotBlank()) { "Snapshot preference name is blank" }
            require(name !in seenPreferenceNames) { "Duplicate preference: $name" }
            seenPreferenceNames += name
            val value = prefsObj.get(name)
            require(value is String) { "Snapshot preference value must be a string: $name" }
            require(value.length >= 2) { "Snapshot preference value is too short: $name" }
            preferences[name] = value
        }

        val timers = if (version >= 2) decodeTimers(root) else emptyList()
        val vpnProfiles = if (version >= 2) decodeVpnProfiles(root) else emptyList()
        val advancedPreferences = if (version >= 2) decodeAdvancedPreferences(root) else null
        val customRules = if (version >= 3) {
            val customArr = root.getJSONArray("customRules")
            RulesBackupCodec.decodeCustomRulesArray(customArr)
        } else {
            emptyList()
        }
        val familyPolicies = if (version >= 4) {
            decodeFamilyPolicies(root)
        } else {
            emptyList()
        }

        SettingsRecoverySnapshot(
            schemaVersion = version,
            createdAtMillis = createdAtMillis,
            appRules = appRules,
            websiteRules = websiteRules,
            adFilterLists = adFilterLists,
            preferences = preferences,
            timers = timers,
            vpnProfiles = vpnProfiles,
            advancedPreferences = advancedPreferences,
            customRules = customRules,
            familyPolicies = familyPolicies
        )
    }

    private fun encodeFamilyPolicies(policies: List<FamilyPolicyEntity>): JSONArray {
        val arr = JSONArray()
        val seen = HashSet<String>()
        for (policy in policies) {
            require(policy.profileId.isNotBlank()) { "Family policy profile id is blank" }
            require(policy.profileId !in seen) { "Duplicate family policy: ${policy.profileId}" }
            seen += policy.profileId
            arr.put(
                JSONObject()
                    .put("profileId", policy.profileId)
                    .put("schemaVersion", policy.schemaVersion)
                    .put("policyVersion", policy.policyVersion)
                    .put("safeSearchEnabled", policy.safeSearchEnabled)
                    .put("safeSearchMode", policy.safeSearchMode)
                    .put("youtubeRestrictionMode", policy.youtubeRestrictionMode)
                    .put("adultContentFilteringEnabled", policy.adultContentFilteringEnabled)
                    .put("adultContentFilteringMode", policy.adultContentFilteringMode)
                    .put("adultContentFilterListIdsCsv", policy.adultContentFilterListIdsCsv)
                    .put("enabledProviderIdsCsv", policy.enabledProviderIdsCsv)
                    .put("excludedProviderIdsCsv", policy.excludedProviderIdsCsv)
                    .put("exceptionDomainsCsv", policy.exceptionDomainsCsv)
                    .put("createdAt", policy.createdAt)
                    .put("updatedAt", policy.updatedAt)
            )
        }
        return arr
    }

    private fun decodeFamilyPolicies(root: JSONObject): List<FamilyPolicyEntity> {
        val arr = root.getJSONArray("familyPolicies")
        val seen = HashSet<String>()
        val policies = ArrayList<FamilyPolicyEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val profileId = obj.getString("profileId").trim()
            require(profileId.isNotBlank()) { "Family policy profile id is blank" }
            require(profileId !in seen) { "Duplicate family policy: $profileId" }
            seen += profileId
            val entity = FamilyPolicyEntity(
                profileId = profileId,
                schemaVersion = obj.getInt("schemaVersion"),
                policyVersion = obj.getInt("policyVersion"),
                safeSearchEnabled = obj.getBoolean("safeSearchEnabled"),
                safeSearchMode = obj.getString("safeSearchMode"),
                youtubeRestrictionMode = obj.getString("youtubeRestrictionMode"),
                adultContentFilteringEnabled = obj.getBoolean("adultContentFilteringEnabled"),
                adultContentFilteringMode = obj.getString("adultContentFilteringMode"),
                adultContentFilterListIdsCsv = obj.getString("adultContentFilterListIdsCsv"),
                enabledProviderIdsCsv = obj.getString("enabledProviderIdsCsv"),
                excludedProviderIdsCsv = obj.getString("excludedProviderIdsCsv"),
                exceptionDomainsCsv = obj.getString("exceptionDomainsCsv"),
                createdAt = obj.getLong("createdAt"),
                updatedAt = obj.getLong("updatedAt")
            )
            FamilyPolicyMapper.fromEntity(entity).getOrThrow()
            require(entity.createdAt >= 0L && entity.updatedAt >= 0L)
            policies += entity
        }
        return policies
    }

    private fun decodeTimers(root: JSONObject): List<AppTimerEntity> {
        val arr = root.getJSONArray("timers")
        val seen = HashSet<String>()
        val timers = ArrayList<AppTimerEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val packageName = obj.getString("packageName").trim()
            require(packageName.isNotBlank()) { "Snapshot app timer package name is blank" }
            require(packageName !in seen) { "Duplicate app timer: $packageName" }
            seen += packageName
            val durationMillis = obj.getLong("durationMillis")
            val expiresAtMillis = obj.getLong("expiresAtMillis")
            val createdAtMillis = obj.getLong("createdAtMillis")
            require(durationMillis >= 0L) { "Snapshot app timer duration is invalid" }
            require(expiresAtMillis >= 0L) { "Snapshot app timer expiry is invalid" }
            require(createdAtMillis >= 0L) { "Snapshot app timer creation time is invalid" }
            timers += AppTimerEntity(
                packageName = packageName,
                blockWifiOnExpire = obj.getBoolean("blockWifiOnExpire"),
                blockMobileDataOnExpire = obj.getBoolean("blockMobileDataOnExpire"),
                durationMillis = durationMillis,
                expiresAtMillis = expiresAtMillis,
                createdAtMillis = createdAtMillis
            )
        }
        return timers
    }

    private fun decodeVpnProfiles(root: JSONObject): List<VpnGuardProfileEntity> {
        val arr = root.getJSONArray("vpnProfiles")
        val seen = HashSet<String>()
        val profiles = ArrayList<VpnGuardProfileEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val id = obj.getString("id").trim()
            require(id.isNotBlank()) { "Snapshot VPN profile id is blank" }
            require(id !in seen) { "Duplicate VPN profile: $id" }
            seen += id
            val mtu = obj.getInt("mtu")
            val createdAt = obj.getLong("createdAt")
            val lastConnectedAt = obj.getLong("lastConnectedAt")
            require(mtu >= 0) { "Snapshot VPN profile MTU is invalid" }
            require(createdAt >= 0L) { "Snapshot VPN profile creation time is invalid" }
            require(lastConnectedAt >= 0L) { "Snapshot VPN profile last connection time is invalid" }
            profiles += VpnGuardProfileEntity(
                id = id,
                name = obj.getString("name"),
                providerType = obj.getString("providerType"),
                rawConfig = obj.getString("rawConfig"),
                endpointHost = obj.getString("endpointHost"),
                interfaceAddresses = obj.getString("interfaceAddresses"),
                dnsServers = obj.getString("dnsServers"),
                mtu = mtu,
                routingMode = obj.getString("routingMode"),
                targetPackagesCsv = obj.getString("targetPackagesCsv"),
                createdAt = createdAt,
                lastConnectedAt = lastConnectedAt
            )
        }
        return profiles
    }

    private fun decodeAdvancedPreferences(root: JSONObject): Map<String, String>? {
        if (!root.has("advancedPreferences") || root.isNull("advancedPreferences")) return null
        val obj = root.getJSONObject("advancedPreferences")
        val seen = HashSet<String>()
        val values = LinkedHashMap<String, String>()
        for (name in obj.keys()) {
            require(name.isNotBlank()) { "Snapshot advanced preference name is blank" }
            require(name !in seen) { "Duplicate advanced preference: $name" }
            seen += name
            val value = obj.get(name)
            require(value is String) { "Snapshot advanced preference value must be a string: $name" }
            require(value.length >= 2) { "Advanced preference value is too short: $name" }
            values[name] = value
        }
        return values
    }

    private fun requireNoDuplicatePreferenceKeys(raw: String) {
        val reader = android.util.JsonReader(raw.reader())
        reader.beginObject()
        while (reader.hasNext()) {
            val fieldName = reader.nextName()
            if (fieldName == "preferences" || fieldName == "advancedPreferences") {
                if (reader.peek() == android.util.JsonToken.NULL) {
                    reader.skipValue()
                    continue
                }
                reader.beginObject()
                val seen = HashSet<String>()
                while (reader.hasNext()) {
                    val key = reader.nextName()
                    require(key !in seen) { "Duplicate preference key: $key" }
                    seen += key
                    reader.skipValue()
                }
                reader.endObject()
            } else {
                reader.skipValue()
            }
        }
        reader.endObject()
        reader.close()
    }
}

/**
 * Stores a recovery snapshot and its marker in [Context.noBackupFilesDir].
 *
 * The snapshot is never deleted by reads. It is removed only by [clear], which represents
 * an explicit successful recovery or import confirmation.
 */
class SettingsRecoverySnapshotStore(
    private val context: android.content.Context,
    private val fileSync: (java.io.FileDescriptor) -> Unit = { descriptor -> descriptor.sync() },
    private val directorySync: (File) -> DirectorySyncOutcome = RecoveryFileDurability::syncDirectory
) {

    private val directory: File = context.noBackupFilesDir
    private val snapshotFile: File = File(directory, "netgate_settings_recovery_snapshot.json")
    private val markerFile: File = File(directory, "netgate_settings_recovery_marker")
    private val tempFile: File = File(directory, "netgate_settings_recovery_snapshot.json.tmp")

    fun hasPending(): Boolean =
        markerFile.exists() &&
            snapshotFile.exists() &&
            snapshotFile.length() in 1L..SettingsRecoverySnapshotCodec.MAX_SNAPSHOT_BYTES.toLong()

    fun readSnapshot(): Result<SettingsRecoverySnapshot?> = runCatching {
        if (!snapshotFile.exists()) return@runCatching null
        val length = snapshotFile.length()
        require(length in 1L..SettingsRecoverySnapshotCodec.MAX_SNAPSHOT_BYTES.toLong()) {
            "Settings recovery snapshot has an invalid size"
        }
        val raw = snapshotFile.readText(Charsets.UTF_8)
        SettingsRecoverySnapshotCodec.decode(raw).getOrThrow()
    }

    /**
     * Writes the snapshot durably, then the pending marker.
     *
     * The file content is flushed and synced before the atomic rename, so a power loss cannot
     * leave a renamed but empty snapshot behind. The parent directory is synced after the rename
     * and again after the marker write; see [RecoveryFileDurability] for the platform limitation
     * when the file system refuses directory synchronization. A failed snapshot write never writes
     * the marker.
     */
    fun writeSnapshot(snapshot: SettingsRecoverySnapshot): Result<Unit> = runCatching {
        val encoded = SettingsRecoverySnapshotCodec.encode(snapshot)
        val bytes = encoded.toByteArray(Charsets.UTF_8)
        require(bytes.size <= SettingsRecoverySnapshotCodec.MAX_SNAPSHOT_BYTES) {
            "Settings recovery snapshot is too large"
        }

        directory.mkdirs()
        tempFile.delete()

        FileOutputStream(tempFile).use { output ->
            output.write(bytes)
            output.flush()
            fileSync(output.fd)
        }

        if (!tempFile.renameTo(snapshotFile)) {
            // Some file systems refuse to replace an existing file with renameTo.
            // Copy the synced bytes over the old snapshot and keep the temp file until it is safe.
            FileOutputStream(snapshotFile).use { output ->
                output.write(bytes)
                output.flush()
                fileSync(output.fd)
            }
            if (snapshotFile.length() != bytes.size.toLong()) {
                tempFile.delete()
                throw java.io.IOException("Settings recovery snapshot replacement failed")
            }
        }
        tempFile.delete()

        val written = snapshotFile.length()
        require(written == bytes.size.toLong()) { "Settings recovery snapshot was truncated" }

        if (directorySync(directory) == DirectorySyncOutcome.FAILED) {
            throw java.io.IOException("Settings recovery snapshot directory synchronization failed")
        }

        markerFile.writeText("1", Charsets.UTF_8)
        if (directorySync(directory) == DirectorySyncOutcome.FAILED) {
            throw java.io.IOException("Settings recovery snapshot directory synchronization failed")
        }
    }

    fun clear() {
        runCatching { markerFile.delete() }
        runCatching { snapshotFile.delete() }
        runCatching { tempFile.delete() }
        runCatching { directorySync(directory) }
    }
}
