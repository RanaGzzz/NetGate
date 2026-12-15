package com.aistudio.netgate.service.backup

import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.local.AppNetworkRuleEntity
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
 */
data class SettingsRecoverySnapshot(
    val schemaVersion: Int = SettingsRecoverySnapshotCodec.SCHEMA_VERSION,
    val createdAtMillis: Long,
    val appRules: List<AppNetworkRuleEntity>,
    val websiteRules: List<WebsiteRuleEntity>,
    val adFilterLists: List<AdFilterListEntity>,
    val preferences: Map<String, String>
)

/**
 * Serializes and validates a [SettingsRecoverySnapshot].
 *
 * Validation rejects unknown schema versions, missing required fields, invalid row fields,
 * invalid preference entries, and snapshots larger than [MAX_SNAPSHOT_BYTES].
 */
object SettingsRecoverySnapshotCodec {

    const val FORMAT = "netgate_settings_recovery"
    const val SCHEMA_VERSION = 1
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

        SettingsRecoverySnapshot(
            schemaVersion = version,
            createdAtMillis = createdAtMillis,
            appRules = appRules,
            websiteRules = websiteRules,
            adFilterLists = adFilterLists,
            preferences = preferences
        )
    }

    private fun requireNoDuplicatePreferenceKeys(raw: String) {
        val reader = android.util.JsonReader(raw.reader())
        reader.beginObject()
        while (reader.hasNext()) {
            val fieldName = reader.nextName()
            if (fieldName == "preferences") {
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
