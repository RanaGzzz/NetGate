package com.aistudio.netgate.service.backup

import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleValidator
import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import com.aistudio.netgate.data.model.AdFilterListItem
import com.aistudio.netgate.data.local.FamilyPolicyMapper
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyPolicyValidator
import com.aistudio.netgate.data.model.FamilyProtectionPolicy
import com.aistudio.netgate.data.model.SafeSearchMode
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.WebsiteRuleItem
import com.aistudio.netgate.service.DnsPacketFilter
import org.json.JSONArray
import org.json.JSONObject

data class AdBlockBackupPayload(
    val profile: SmartProtectionProfile,
    val rules: List<WebsiteRuleEntity>,
    val enabledFilterIds: Set<String>,
    /** Null means the legacy backup had no customRules section and existing rules must stay. */
    val customRules: List<AdCustomRuleEntity>? = null,
    /** Null means the legacy backup had no familyPolicies section and existing policies must stay. */
    val familyPolicies: List<FamilyProtectionPolicy>? = null
)

/**
 * Pure Kotlin codec for Import Rules, Export Rules, and Backup & Restore Rules
 * supporting Adblock (`||domain^`, `@@||domain^`), Hosts (`0.0.0.0 domain`),
 * plain domain lists, and structured JSON backups.
 */
object RulesBackupCodec {

    fun parseImportedRules(
        rawText: String,
        defaultIsWhitelist: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): List<WebsiteRuleEntity> {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return emptyList()

        // Allow importing JSON backup payload directly into Rules
        if (trimmed.startsWith("{")) {
            val decoded = decodeBackupJson(trimmed).getOrNull()
            if (decoded != null) {
                return decoded.rules
            }
        }

        val deduped = LinkedHashMap<String, WebsiteRuleEntity>()
        var currentDefaultWhitelist = defaultIsWhitelist

        for (rawLine in trimmed.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            if (line.startsWith("#") || line.startsWith("!")) {
                when {
                    line.contains("WHITELIST", ignoreCase = true) ||
                        line.contains("ALLOW", ignoreCase = true) -> currentDefaultWhitelist = true
                    line.contains("BLOCKLIST", ignoreCase = true) ||
                        line.contains("BLACKLIST", ignoreCase = true) ||
                        line.contains("BLOCK", ignoreCase = true) -> currentDefaultWhitelist = false
                }
                continue
            }

            var isAllow = currentDefaultWhitelist
            var candidate = line
            if (candidate.startsWith("@@")) {
                isAllow = true
                candidate = candidate.removePrefix("@@").trim()
            } else if (candidate.startsWith("ALLOW ", ignoreCase = true)) {
                isAllow = true
                candidate = candidate.substringAfter(' ').trim()
            } else if (candidate.startsWith("BLOCK ", ignoreCase = true)) {
                isAllow = false
                candidate = candidate.substringAfter(' ').trim()
            }

            if (candidate.startsWith("||")) {
                candidate = candidate.removePrefix("||")
                    .substringBefore('^')
                    .substringBefore('$')
            } else {
                val parts = candidate.split(Regex("\\s+"))
                if (parts.size >= 2 && (parts[0] == "0.0.0.0" || parts[0] == "127.0.0.1" || parts[0] == "::" || parts[0] == "::1")) {
                    candidate = parts[1]
                } else {
                    candidate = parts[0]
                }
            }

            candidate = candidate.removePrefix("*.").trim()
            val normalized = DnsPacketFilter.normalizeDomainInput(candidate) ?: continue
            deduped[normalized] = WebsiteRuleEntity(
                domain = normalized,
                ruleType = if (isAllow) WebsiteRuleType.ALLOW else WebsiteRuleType.BLOCK,
                isEnabled = true,
                createdAt = nowMillis,
                expiresAtMillis = 0L
            )
        }
        return deduped.values.toList()
    }

    fun exportRulesAsText(rules: List<WebsiteRuleItem>): String {
        val sb = StringBuilder()
        sb.appendLine("# NetGate Ad & Website Rules Export")
        sb.appendLine("# Whitelist")
        rules.filter { it.isWhitelist }.forEach { rule ->
            sb.appendLine("@@||${rule.domain}^")
        }
        sb.appendLine()
        sb.appendLine("# Blacklist")
        rules.filter { !it.isWhitelist }.forEach { rule ->
            sb.appendLine("||${rule.domain}^")
        }
        return sb.toString().trimEnd()
    }

    fun encodeBackupJson(
        rules: List<WebsiteRuleItem>,
        filterLists: List<AdFilterListItem>,
        profile: SmartProtectionProfile,
        customRules: List<AdCustomRuleEntity> = emptyList(),
        familyPolicies: List<FamilyProtectionPolicy> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject()
        root.put("format", "netgate_adblock_rules_v1")
        root.put("exportedAt", nowMillis)
        root.put("profile", profile.name)

        val rulesArr = JSONArray()
        for (rule in rules) {
            rulesArr.put(
                JSONObject()
                    .put("domain", rule.domain)
                    .put("ruleType", if (rule.isWhitelist) WebsiteRuleType.ALLOW else WebsiteRuleType.BLOCK)
                    .put("isEnabled", rule.isEnabled)
                    .put("createdAt", rule.createdAt)
                    .put("expiresAtMillis", rule.expiresAtMillis)
            )
        }
        root.put("rules", rulesArr)

        val enabledIds = JSONArray()
        for (list in filterLists) {
            if (list.isEnabled) enabledIds.put(list.id)
        }
        root.put("enabledFilterIds", enabledIds)
        root.put("customRules", encodeCustomRulesArray(customRules))
        root.put("familyPolicies", encodeFamilyPoliciesArray(familyPolicies))
        return root.toString(2)
    }

    fun encodeCustomRulesArray(rules: List<AdCustomRuleEntity>): JSONArray {
        val array = JSONArray()
        for (rule in rules) {
            array.put(
                JSONObject()
                    .put("id", rule.id)
                    .put("ruleType", rule.ruleType)
                    .put("domain", rule.domain ?: JSONObject.NULL)
                    .put("appPackage", rule.appPackage ?: JSONObject.NULL)
                    .put("isEnabled", rule.isEnabled)
                    .put("profileId", rule.profileId)
                    .put("createdAt", rule.createdAt)
                    .put("updatedAt", rule.updatedAt)
            )
        }
        return array
    }

    /**
     * Decodes and validates every custom rule through [AdCustomRuleValidator].
     * A missing legacy section is handled by the caller; this function expects the array.
     */
    fun decodeCustomRulesArray(array: JSONArray): List<AdCustomRuleEntity> {
        val byId = LinkedHashMap<String, AdCustomRuleEntity>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i)
                ?: throw IllegalArgumentException("Invalid custom rule entry")
            val rule = decodeCustomRule(obj)
            require(rule.id !in byId) { "Duplicate custom rule id: ${rule.id}" }
            byId[rule.id] = rule
        }
        return byId.values.toList()
    }

    private fun decodeCustomRule(obj: JSONObject): AdCustomRuleEntity {
        val ruleType = obj.requiredStringField("ruleType")
        val domain = obj.optionalStringField("domain")
        val appPackage = obj.optionalStringField("appPackage")
        val profile = obj.optionalStringField("profileId")
            ?: obj.optionalStringField("profile")
            ?: throw IllegalArgumentException("Custom rule is missing profileId")
        require(SmartProtectionProfile.entries.any { it.name == profile }) {
            "Unknown custom rule profile: $profile"
        }
        val isEnabled = if (obj.has("isEnabled")) {
            val value = obj.get("isEnabled")
            require(value is Boolean) { "Custom rule isEnabled must be a boolean" }
            value
        } else {
            true
        }
        val createdAt = obj.optionalNonNegativeLong("createdAt")
        val updatedAt = obj.optionalNonNegativeLong("updatedAt")
        val id = if (obj.has("id")) obj.requiredStringField("id") else null

        val validated = AdCustomRuleValidator.validate(
            ruleType = ruleType,
            domainRaw = domain,
            appPackageRaw = appPackage,
            profileId = profile,
            isEnabled = isEnabled
        ).getOrElse { error ->
            throw IllegalArgumentException(error.message ?: "Invalid custom rule")
        }
        val now = validated.createdAt
        return validated.copy(
            id = id ?: validated.id,
            createdAt = createdAt ?: now,
            updatedAt = updatedAt ?: createdAt ?: now
        )
    }

    private fun JSONObject.requiredStringField(name: String): String {
        val value = get(name)
        require(value is String) { "Custom rule $name must be a string" }
        val trimmed = value.trim()
        require(trimmed.isNotEmpty()) { "Custom rule $name is blank" }
        return trimmed
    }

    private fun JSONObject.optionalStringField(name: String): String? {
        if (!has(name) || isNull(name)) return null
        val value = get(name)
        require(value is String) { "Custom rule $name must be a string" }
        return value.trim()
    }

    private fun JSONObject.optionalNonNegativeLong(name: String): Long? {
        if (!has(name) || isNull(name)) return null
        val value = get(name)
        val asLong = when (value) {
            is Int -> value.toLong()
            is Long -> value
            else -> throw IllegalArgumentException("Custom rule $name must be an integer")
        }
        require(asLong >= 0L) { "Custom rule $name is negative" }
        return asLong
    }

    fun encodeFamilyPoliciesArray(policies: List<FamilyProtectionPolicy>): JSONArray {
        val array = JSONArray()
        for (policy in policies) {
            array.put(
                JSONObject()
                    .put("profileId", policy.profileId)
                    .put("schemaVersion", policy.schemaVersion)
                    .put("policyVersion", policy.policyVersion)
                    .put("safeSearchEnabled", policy.safeSearchEnabled)
                    .put("safeSearchMode", policy.safeSearchMode.name)
                    .put("youtubeRestrictionMode", policy.youtubeRestrictionMode.name)
                    .put("adultContentFilteringEnabled", policy.adultContentFiltering.isEnabled)
                    .put("adultContentFilteringMode", policy.adultContentFiltering.mode.name)
                    .put("adultContentFilterListIds", FamilyPolicyMapper.encodeSet(policy.adultContentFiltering.filterListIds))
                    .put("enabledProviderIds", FamilyPolicyMapper.encodeSet(policy.enabledProviderIds))
                    .put("excludedProviderIds", FamilyPolicyMapper.encodeSet(policy.exceptions.excludedProviderIds))
                    .put("exceptionDomains", FamilyPolicyMapper.encodeSet(policy.exceptions.allowedDomains))
            )
        }
        return array
    }

    fun decodeFamilyPoliciesArray(array: JSONArray): List<FamilyProtectionPolicy> {
        val byProfile = LinkedHashMap<String, FamilyProtectionPolicy>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i)
                ?: throw IllegalArgumentException("Invalid family policy entry")
            val profileId = obj.requiredStringField("profileId")
            require(SmartProtectionProfile.entries.any { it.name == profileId }) {
                "Unknown family policy profile: $profileId"
            }
            val policy = FamilyProtectionPolicy(
                profileId = profileId,
                schemaVersion = if (obj.has("schemaVersion")) obj.getInt("schemaVersion") else FamilyProtectionPolicy.CURRENT_SCHEMA_VERSION,
                policyVersion = if (obj.has("policyVersion")) obj.getInt("policyVersion") else 1,
                safeSearchEnabled = obj.optBoolean("safeSearchEnabled", false),
                safeSearchMode = SafeSearchMode.valueOf(obj.optString("safeSearchMode", "OFF")),
                youtubeRestrictionMode = YouTubeRestrictedMode.valueOf(obj.optString("youtubeRestrictionMode", "OFF")),
                adultContentFiltering = AdultContentFilteringConfig(
                    isEnabled = obj.optBoolean("adultContentFilteringEnabled", false),
                    mode = AdultContentFilterMode.valueOf(obj.optString("adultContentFilteringMode", "OFF")),
                    filterListIds = FamilyPolicyMapper.decodeSet(obj.optString("adultContentFilterListIds", ""))
                ),
                enabledProviderIds = FamilyPolicyMapper.decodeSet(obj.optString("enabledProviderIds", "")),
                exceptions = FamilyPolicyExceptions(
                    excludedProviderIds = FamilyPolicyMapper.decodeSet(obj.optString("excludedProviderIds", "")),
                    allowedDomains = FamilyPolicyMapper.decodeSet(obj.optString("exceptionDomains", ""))
                )
            )
            FamilyPolicyValidator.validate(policy).getOrThrow()
            require(profileId !in byProfile) { "Duplicate family policy profile: $profileId" }
            byProfile[profileId] = policy
        }
        return byProfile.values.toList()
    }

    fun decodeBackupJson(rawJson: String): Result<AdBlockBackupPayload> = runCatching {
        val root = JSONObject(rawJson.trim())
        val profileName = root.optString("profile", SmartProtectionProfile.BALANCED.name)
        val profile = SmartProtectionProfile.entries.firstOrNull { it.name == profileName }
            ?: SmartProtectionProfile.BALANCED

        val rulesArr = root.optJSONArray("rules") ?: JSONArray()
        val parsedRules = ArrayList<WebsiteRuleEntity>(rulesArr.length())
        for (i in 0 until rulesArr.length()) {
            val obj = rulesArr.optJSONObject(i) ?: continue
            val rawDomain = obj.optString("domain", "").trim()
            val normalized = DnsPacketFilter.normalizeDomainInput(rawDomain) ?: continue
            val ruleType = if (obj.optString("ruleType", WebsiteRuleType.BLOCK) == WebsiteRuleType.ALLOW) {
                WebsiteRuleType.ALLOW
            } else {
                WebsiteRuleType.BLOCK
            }
            parsedRules += WebsiteRuleEntity(
                domain = normalized,
                ruleType = ruleType,
                isEnabled = obj.optBoolean("isEnabled", true),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                expiresAtMillis = obj.optLong("expiresAtMillis", 0L)
            )
        }

        val enabledIdsArr = root.optJSONArray("enabledFilterIds") ?: JSONArray()
        val enabledIds = LinkedHashSet<String>()
        for (i in 0 until enabledIdsArr.length()) {
            val id = enabledIdsArr.optString(i, "").trim()
            if (id.isNotEmpty()) enabledIds.add(id)
        }

        val customRules = if (root.has("customRules")) {
            val customArr = root.optJSONArray("customRules")
                ?: throw IllegalArgumentException("Invalid customRules section")
            decodeCustomRulesArray(customArr)
        } else {
            null
        }

        val familyPolicies = if (root.has("familyPolicies")) {
            val familyArr = root.optJSONArray("familyPolicies")
                ?: throw IllegalArgumentException("Invalid familyPolicies section")
            decodeFamilyPoliciesArray(familyArr)
        } else {
            null
        }

        AdBlockBackupPayload(
            profile = profile,
            rules = parsedRules,
            enabledFilterIds = enabledIds,
            customRules = customRules,
            familyPolicies = familyPolicies
        )
    }
}
