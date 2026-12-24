package com.aistudio.netgate.data.model

import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.AdListCategory
import com.aistudio.netgate.service.policy.DomainNormalizer

/**
 * Validation helpers for family protection policy values and provider references.
 *
 * Validation is pure and deterministic. It does not change enforcement or precedence.
 */
object FamilyPolicyValidator {

    private val STABLE_PROFILE_IDS: Set<String> =
        SmartProtectionProfile.entries.map { it.name }.toSet()

    private val LABEL_REGEX = Regex("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$")
    private val LIST_ID_REGEX = Regex("^[a-z0-9][a-z0-9_-]{0,63}$")

    fun stableProfileIds(): Set<String> = STABLE_PROFILE_IDS

    fun isValidCanonicalHostname(raw: String): Boolean {
        if (raw.isBlank() || raw != raw.trim()) return false
        if (raw.length !in 3..253) return false
        if (!raw.contains('.')) return false
        if (raw != raw.lowercase()) return false
        if (raw.startsWith('.') || raw.endsWith('.')) return false
        if (raw.any { it == '_' || it == '*' || it == '/' || it == ':' || it == ' ' }) return false
        val labels = raw.split('.')
        return labels.size >= 2 && labels.all { LABEL_REGEX.matches(it) }
    }

    fun defaultPolicy(profileId: String): Result<FamilyProtectionPolicy> {
        return validate(defaultPolicyUnchecked(profileId))
    }

    private fun defaultPolicyUnchecked(profileId: String): FamilyProtectionPolicy {
        val profile = SmartProtectionProfile.entries.firstOrNull { it.name == profileId }
        val familySafe = profile == SmartProtectionProfile.FAMILY_SAFE
        return FamilyProtectionPolicy(
            profileId = profileId,
            schemaVersion = FamilyProtectionPolicy.CURRENT_SCHEMA_VERSION,
            policyVersion = 1,
            safeSearchEnabled = familySafe,
            safeSearchMode = if (familySafe) SafeSearchMode.STRICT else SafeSearchMode.OFF,
            youtubeRestrictionMode = if (familySafe) {
                YouTubeRestrictedMode.MODERATE
            } else {
                YouTubeRestrictedMode.OFF
            },
            adultContentFiltering = AdultContentFilteringConfig(),
            enabledProviderIds = FamilyProviderRegistry.DEFAULT_ENABLED_PROVIDER_IDS,
            exceptions = FamilyPolicyExceptions()
        )
    }

    fun validate(policy: FamilyProtectionPolicy): Result<FamilyProtectionPolicy> {
        if (policy.profileId !in STABLE_PROFILE_IDS) {
            return failure("Profile ID must be a stable built-in protection profile")
        }
        if (policy.schemaVersion != FamilyProtectionPolicy.CURRENT_SCHEMA_VERSION) {
            return failure("Unsupported family policy schema version")
        }
        if (policy.policyVersion < 1) {
            return failure("Policy version must be positive")
        }
        if (policy.safeSearchEnabled != (policy.safeSearchMode != SafeSearchMode.OFF)) {
            return failure("Safe Search enabled state must match its mode")
        }
        if (policy.adultContentFiltering.isEnabled !=
            (policy.adultContentFiltering.mode != AdultContentFilterMode.OFF)
        ) {
            return failure("Adult-content filter enabled state must match its mode")
        }
        if (policy.adultContentFiltering.isEnabled &&
            policy.adultContentFiltering.filterListIds.isEmpty()
        ) {
            return failure("Enabled adult-content filtering needs at least one filter list")
        }
        val invalidListId = policy.adultContentFiltering.filterListIds.firstOrNull {
            !LIST_ID_REGEX.matches(it)
        }
        if (invalidListId != null) {
            return failure("Invalid adult-content filter list ID: $invalidListId")
        }
        val nonAdultListId = policy.adultContentFiltering.filterListIds.firstOrNull {
            AdBlockFilterEngine.listCategoryFor(it) != AdListCategory.ADULT
        }
        if (nonAdultListId != null) {
            return failure("Adult-content filter list is not an Adult-category source: $nonAdultListId")
        }

        val selectable = FamilyProviderRegistry.selectableProviderIds()
        val invalidEnabled = policy.enabledProviderIds.firstOrNull {
            it !in selectable
        }
        if (invalidEnabled != null) {
            return failure("Unsupported or unknown enabled provider: $invalidEnabled")
        }
        val invalidExcluded = policy.exceptions.excludedProviderIds.firstOrNull {
            FamilyProviderRegistry.find(it) == null
        }
        if (invalidExcluded != null) {
            return failure("Unknown excluded provider: $invalidExcluded")
        }
        val overlap = policy.enabledProviderIds.intersect(policy.exceptions.excludedProviderIds)
        if (overlap.isNotEmpty()) {
            return failure("Provider cannot be both enabled and excluded: ${overlap.sorted().joinToString()}")
        }

        val normalizedDomains = LinkedHashSet<String>()
        for (domain in policy.exceptions.allowedDomains) {
            val normalized = DomainNormalizer.normalize(domain)
                ?: return failure("Invalid exception domain: $domain")
            normalizedDomains += normalized
        }

        return Result.success(
            policy.copy(
                enabledProviderIds = policy.enabledProviderIds.toSortedSet(),
                exceptions = policy.exceptions.copy(
                    excludedProviderIds = policy.exceptions.excludedProviderIds.toSortedSet(),
                    allowedDomains = normalizedDomains.toSortedSet()
                ),
                adultContentFiltering = policy.adultContentFiltering.copy(
                    filterListIds = policy.adultContentFiltering.filterListIds.toSortedSet()
                )
            )
        )
    }

    private fun failure(message: String): Result<FamilyProtectionPolicy> =
        Result.failure(IllegalArgumentException(message))
}
