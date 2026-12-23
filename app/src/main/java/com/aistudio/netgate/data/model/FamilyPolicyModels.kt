package com.aistudio.netgate.data.model

enum class SafeSearchMode {
    OFF,
    STRICT
}

enum class AdultContentFilterMode {
    OFF,
    FILTER
}

data class AdultContentFilteringConfig(
    val isEnabled: Boolean = false,
    val mode: AdultContentFilterMode = AdultContentFilterMode.OFF,
    val filterListIds: Set<String> = emptySet()
)

data class FamilyPolicyExceptions(
    val excludedProviderIds: Set<String> = emptySet(),
    val allowedDomains: Set<String> = emptySet()
)

/**
 * Deterministic family protection policy for one stable protection profile.
 *
 * This is configuration data only. It does not enforce DNS, proxy, or AdBlock decisions.
 */
data class FamilyProtectionPolicy(
    val profileId: String = SmartProtectionProfile.BALANCED.name,
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val policyVersion: Int = 1,
    val safeSearchEnabled: Boolean = false,
    val safeSearchMode: SafeSearchMode = SafeSearchMode.OFF,
    val youtubeRestrictionMode: YouTubeRestrictedMode = YouTubeRestrictedMode.OFF,
    val adultContentFiltering: AdultContentFilteringConfig = AdultContentFilteringConfig(),
    val enabledProviderIds: Set<String> = FamilyProviderRegistry.DEFAULT_ENABLED_PROVIDER_IDS,
    val exceptions: FamilyPolicyExceptions = FamilyPolicyExceptions()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}
