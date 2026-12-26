package com.aistudio.netgate.data.model

import com.aistudio.netgate.service.policy.DomainNormalizer

enum class FamilyPolicyDecisionCode {
    STORED_POLICY_LOADED,
    DEFAULT_POLICY_USED,
    STORED_PROFILE_MISMATCH_IGNORED,
    STORED_POLICY_INVALID_DEFAULTED,
    USER_OVERRIDE_APPLIED,
    SAFE_SEARCH_ACTIVE,
    SAFE_SEARCH_DISABLED,
    SAFE_SEARCH_NO_ACTIVE_PROVIDER,
    YOUTUBE_RESTRICTED,
    YOUTUBE_DISABLED,
    YOUTUBE_NO_ACTIVE_PROVIDER,
    ADULT_FILTER_ENABLED,
    ADULT_FILTER_DISABLED,
    ADULT_FILTER_DISABLED_MISSING_FILTER_LIST,
    SUPPORTED_PROVIDER_ACTIVE,
    BEST_EFFORT_PROVIDER_ACTIVE,
    PROVIDER_EXCLUDED_BY_USER,
    CONFLICT_EXCLUSION_WINS,
    UNKNOWN_ENABLED_PROVIDER_DROPPED,
    UNKNOWN_EXCLUDED_PROVIDER_DROPPED,
    DETECTION_ONLY_PROVIDER_DROPPED,
    UNSUPPORTED_PROVIDER_DROPPED,
    PROVIDER_MISSING_MAPPING_DROPPED,
    EXCEPTION_DOMAIN_NORMALIZED,
    INVALID_EXCEPTION_DOMAIN_DROPPED
}

/**
 * One deterministic explanation for a resolved family policy value.
 * Decisions are metadata only. They never change enforcement.
 */
data class FamilyPolicyDecision(
    val code: FamilyPolicyDecisionCode,
    val subject: String? = null,
    val detail: String
)

/**
 * Explicit user overrides applied on top of a persisted policy during resolution.
 * A null field leaves the stored value unchanged.
 */
data class FamilyPolicyOverrides(
    val safeSearchMode: SafeSearchMode? = null,
    val youtubeRestrictionMode: YouTubeRestrictedMode? = null,
    val adultContentFiltering: AdultContentFilteringConfig? = null,
    val enabledProviderIds: Set<String>? = null,
    val exceptions: FamilyPolicyExceptions? = null
)

/**
 * One active rewrite target derived from a selected provider and the validated registry.
 */
data class ResolvedRewriteTarget(
    val providerId: String,
    val alias: String,
    val capability: FamilyProviderCapability,
    val isBestEffort: Boolean
)

/**
 * Immutable resolved view of one profile's family protection policy.
 *
 * [effectivePolicy] is the normalized policy after overrides and conflict cleanup. The mode
 * fields above it describe what is actually active after provider capability checks.
 * No field in this object changes DNS, proxy, matcher, precedence, or provenance behavior.
 */
data class ResolvedFamilyPolicy(
    val profileId: String,
    val effectivePolicy: FamilyProtectionPolicy,
    val safeSearchMode: SafeSearchMode,
    val youtubeRestrictionMode: YouTubeRestrictedMode,
    val adultContentFiltering: AdultContentFilteringConfig,
    val safeSearchTargets: List<ResolvedRewriteTarget>,
    val youtubeTarget: ResolvedRewriteTarget?,
    val activeProviderIds: Set<String>,
    val bestEffortProviderIds: Set<String>,
    val excludedProviderIds: Set<String>,
    val allowedExceptionDomains: Set<String>,
    val decisions: List<FamilyPolicyDecision>
)

/**
 * Deterministic family policy resolver.
 *
 * Resolution order is fixed:
 * 1. Use the stored row only when its profile ID matches the active stable profile ID.
 * 2. Fall back to the established profile default for a missing or unusable row.
 * 3. Apply explicit user overrides.
 * 4. Resolve provider, mode, and exception conflicts deterministically.
 * 5. Derive rewrite targets only from registry-supported or best-effort providers.
 */
object FamilyPolicyResolver {

    fun resolveForProfile(
        profileId: String,
        storedPolicy: FamilyProtectionPolicy? = null,
        overrides: FamilyPolicyOverrides = FamilyPolicyOverrides()
    ): Result<ResolvedFamilyPolicy> {
        if (profileId !in FamilyPolicyValidator.stableProfileIds()) {
            return Result.failure(
                IllegalArgumentException("Profile ID must be a stable built-in protection profile")
            )
        }

        val decisions = mutableListOf<FamilyPolicyDecision>()
        val base = resolveBasePolicy(profileId, storedPolicy, decisions)
            .getOrElse { return Result.failure(it) }

        val safeSearchMode = if (overrides.safeSearchMode != null) {
            decisions += decision(
                FamilyPolicyDecisionCode.USER_OVERRIDE_APPLIED,
                "safe_search_mode",
                "User override sets Safe Search mode to ${overrides.safeSearchMode.name}"
            )
            overrides.safeSearchMode
        } else {
            base.safeSearchMode
        }

        val requestedYoutubeMode = if (overrides.youtubeRestrictionMode != null) {
            decisions += decision(
                FamilyPolicyDecisionCode.USER_OVERRIDE_APPLIED,
                "youtube_restriction_mode",
                "User override sets YouTube restriction mode to ${overrides.youtubeRestrictionMode.name}"
            )
            overrides.youtubeRestrictionMode
        } else {
            base.youtubeRestrictionMode
        }

        var adultFiltering = if (overrides.adultContentFiltering != null) {
            decisions += decision(
                FamilyPolicyDecisionCode.USER_OVERRIDE_APPLIED,
                "adult_content_filtering",
                "User override sets adult-content filtering to ${overrides.adultContentFiltering.mode.name}"
            )
            overrides.adultContentFiltering.copy(
                isEnabled = overrides.adultContentFiltering.mode != AdultContentFilterMode.OFF
            )
        } else {
            base.adultContentFiltering
        }

        if (adultFiltering.mode == AdultContentFilterMode.FILTER &&
            adultFiltering.filterListIds.isEmpty()
        ) {
            decisions += decision(
                FamilyPolicyDecisionCode.ADULT_FILTER_DISABLED_MISSING_FILTER_LIST,
                "adult_content_filtering",
                "Adult-content filtering stays off because no filter list is selected"
            )
            adultFiltering = adultFiltering.copy(
                isEnabled = false,
                mode = AdultContentFilterMode.OFF
            )
        } else if (adultFiltering.mode == AdultContentFilterMode.FILTER) {
            decisions += decision(
                FamilyPolicyDecisionCode.ADULT_FILTER_ENABLED,
                "adult_content_filtering",
                "Adult-content filtering is active for ${adultFiltering.filterListIds.size} filter list(s)"
            )
        } else {
            decisions += decision(
                FamilyPolicyDecisionCode.ADULT_FILTER_DISABLED,
                "adult_content_filtering",
                "Adult-content filtering is off"
            )
            adultFiltering = adultFiltering.copy(isEnabled = false)
        }

        val requestedExcluded = if (overrides.exceptions != null) {
            decisions += decision(
                FamilyPolicyDecisionCode.USER_OVERRIDE_APPLIED,
                "exceptions",
                "User override replaces provider exclusions and allowed domains"
            )
            overrides.exceptions.excludedProviderIds
        } else {
            base.exceptions.excludedProviderIds
        }
        val excludedIds = sortedSetOf<String>()
        for (id in requestedExcluded.sorted()) {
            if (FamilyProviderRegistry.find(id) == null) {
                decisions += decision(
                    FamilyPolicyDecisionCode.UNKNOWN_EXCLUDED_PROVIDER_DROPPED,
                    id,
                    "Unknown excluded provider was dropped"
                )
                continue
            }
            excludedIds += id
            decisions += decision(
                FamilyPolicyDecisionCode.PROVIDER_EXCLUDED_BY_USER,
                id,
                "Provider is excluded by the user"
            )
        }

        val requestedEnabled = if (overrides.enabledProviderIds != null) {
            decisions += decision(
                FamilyPolicyDecisionCode.USER_OVERRIDE_APPLIED,
                "enabled_provider_ids",
                "User override replaces the enabled provider set"
            )
            overrides.enabledProviderIds
        } else {
            base.enabledProviderIds
        }
        val activeIds = sortedSetOf<String>()
        val bestEffortIds = sortedSetOf<String>()
        for (id in requestedEnabled.sorted()) {
            if (id in excludedIds) {
                decisions += decision(
                    FamilyPolicyDecisionCode.CONFLICT_EXCLUSION_WINS,
                    id,
                    "Provider is both enabled and excluded; the exclusion wins"
                )
                continue
            }
            val definition = FamilyProviderRegistry.find(id)
            if (definition == null) {
                decisions += decision(
                    FamilyPolicyDecisionCode.UNKNOWN_ENABLED_PROVIDER_DROPPED,
                    id,
                    "Unknown provider cannot become an active rewrite target"
                )
                continue
            }
            when (definition.capability) {
                FamilyProviderCapability.DETECTION_ONLY -> {
                    decisions += decision(
                        FamilyPolicyDecisionCode.DETECTION_ONLY_PROVIDER_DROPPED,
                        id,
                        "Detection-only provider cannot become an active rewrite target"
                    )
                    continue
                }
                FamilyProviderCapability.UNSUPPORTED -> {
                    decisions += decision(
                        FamilyPolicyDecisionCode.UNSUPPORTED_PROVIDER_DROPPED,
                        id,
                        "Unsupported provider cannot become an active rewrite target"
                    )
                    continue
                }
                FamilyProviderCapability.SUPPORTED,
                FamilyProviderCapability.BEST_EFFORT -> Unit
            }
            if (!definition.hasEnforcementMapping) {
                decisions += decision(
                    FamilyPolicyDecisionCode.PROVIDER_MISSING_MAPPING_DROPPED,
                    id,
                    "Provider has no validated rewrite mapping"
                )
                continue
            }
            activeIds += id
            if (definition.capability == FamilyProviderCapability.BEST_EFFORT) {
                bestEffortIds += id
                decisions += decision(
                    FamilyPolicyDecisionCode.BEST_EFFORT_PROVIDER_ACTIVE,
                    id,
                    "Best-effort provider is active and explicitly marked"
                )
            } else {
                decisions += decision(
                    FamilyPolicyDecisionCode.SUPPORTED_PROVIDER_ACTIVE,
                    id,
                    "Supported provider is active"
                )
            }
        }

        val requestedDomains = if (overrides.exceptions != null) {
            overrides.exceptions.allowedDomains
        } else {
            base.exceptions.allowedDomains
        }
        val allowedDomains = sortedSetOf<String>()
        for (rawDomain in requestedDomains.sorted()) {
            val normalized = DomainNormalizer.normalize(rawDomain)
            if (normalized == null) {
                decisions += decision(
                    FamilyPolicyDecisionCode.INVALID_EXCEPTION_DOMAIN_DROPPED,
                    rawDomain,
                    "Invalid exception domain was dropped"
                )
                continue
            }
            if (normalized != rawDomain) {
                decisions += decision(
                    FamilyPolicyDecisionCode.EXCEPTION_DOMAIN_NORMALIZED,
                    rawDomain,
                    "Exception domain normalized to $normalized"
                )
            }
            allowedDomains += normalized
        }

        val searchTargets = if (safeSearchMode == SafeSearchMode.OFF) {
            decisions += decision(
                FamilyPolicyDecisionCode.SAFE_SEARCH_DISABLED,
                "safe_search",
                "Safe Search is off"
            )
            emptyList()
        } else {
            val targets = activeIds.mapNotNull { id ->
                val definition = FamilyProviderRegistry.find(id) ?: return@mapNotNull null
                if (definition.category != FamilyProviderCategory.SEARCH) return@mapNotNull null
                val alias = definition.searchAlias ?: return@mapNotNull null
                ResolvedRewriteTarget(
                    providerId = definition.id,
                    alias = alias,
                    capability = definition.capability,
                    isBestEffort = definition.capability == FamilyProviderCapability.BEST_EFFORT
                )
            }
            if (targets.isEmpty()) {
                decisions += decision(
                    FamilyPolicyDecisionCode.SAFE_SEARCH_NO_ACTIVE_PROVIDER,
                    "safe_search",
                    "Safe Search has no active search provider; the effective mode is off"
                )
            } else {
                decisions += decision(
                    FamilyPolicyDecisionCode.SAFE_SEARCH_ACTIVE,
                    "safe_search",
                    "Safe Search uses ${targets.size} active search provider(s)"
                )
            }
            targets
        }
        val effectiveSafeSearchMode =
            if (safeSearchMode != SafeSearchMode.OFF && searchTargets.isNotEmpty()) {
                safeSearchMode
            } else {
                SafeSearchMode.OFF
            }

        val youtubeDefinition = FamilyProviderRegistry.find(FamilyProviderRegistry.YOUTUBE_ID)
        val youtubeTarget = if (requestedYoutubeMode != YouTubeRestrictedMode.OFF &&
            FamilyProviderRegistry.YOUTUBE_ID in activeIds &&
            youtubeDefinition != null
        ) {
            val alias = youtubeDefinition.youtubeAliasFor(requestedYoutubeMode)
            if (alias == null) null else {
                ResolvedRewriteTarget(
                    providerId = youtubeDefinition.id,
                    alias = alias,
                    capability = youtubeDefinition.capability,
                    isBestEffort = youtubeDefinition.capability == FamilyProviderCapability.BEST_EFFORT
                )
            }
        } else {
            null
        }
        if (requestedYoutubeMode == YouTubeRestrictedMode.OFF) {
            decisions += decision(
                FamilyPolicyDecisionCode.YOUTUBE_DISABLED,
                "youtube",
                "YouTube restriction is off"
            )
        } else if (youtubeTarget == null) {
            decisions += decision(
                FamilyPolicyDecisionCode.YOUTUBE_NO_ACTIVE_PROVIDER,
                "youtube",
                "YouTube restriction has no active provider mapping; the effective mode is off"
            )
        } else {
            decisions += decision(
                FamilyPolicyDecisionCode.YOUTUBE_RESTRICTED,
                "youtube",
                "YouTube restriction uses ${youtubeTarget.alias}"
            )
        }
        val effectiveYoutubeMode =
            if (requestedYoutubeMode != YouTubeRestrictedMode.OFF && youtubeTarget != null) {
                requestedYoutubeMode
            } else {
                YouTubeRestrictedMode.OFF
            }

        val effectivePolicy = base.copy(
            safeSearchEnabled = safeSearchMode != SafeSearchMode.OFF,
            safeSearchMode = safeSearchMode,
            youtubeRestrictionMode = requestedYoutubeMode,
            adultContentFiltering = adultFiltering.copy(
                filterListIds = adultFiltering.filterListIds.toSortedSet()
            ),
            enabledProviderIds = activeIds.toSortedSet(),
            exceptions = FamilyPolicyExceptions(
                excludedProviderIds = excludedIds.toSortedSet(),
                allowedDomains = allowedDomains.toSortedSet()
            )
        )
        val validated = FamilyPolicyValidator.validate(effectivePolicy)
            .getOrElse { return Result.failure(it) }

        return Result.success(
            ResolvedFamilyPolicy(
                profileId = profileId,
                effectivePolicy = validated,
                safeSearchMode = effectiveSafeSearchMode,
                youtubeRestrictionMode = effectiveYoutubeMode,
                adultContentFiltering = adultFiltering.copy(
                    filterListIds = adultFiltering.filterListIds.toSortedSet()
                ),
                safeSearchTargets = searchTargets.toList(),
                youtubeTarget = youtubeTarget,
                activeProviderIds = activeIds.toSortedSet(),
                bestEffortProviderIds = bestEffortIds.toSortedSet(),
                excludedProviderIds = excludedIds.toSortedSet(),
                allowedExceptionDomains = allowedDomains.toSortedSet(),
                decisions = decisions.toList()
            )
        )
    }

    private fun resolveBasePolicy(
        profileId: String,
        storedPolicy: FamilyProtectionPolicy?,
        decisions: MutableList<FamilyPolicyDecision>
    ): Result<FamilyProtectionPolicy> {
        if (storedPolicy == null) {
            decisions += decision(
                FamilyPolicyDecisionCode.DEFAULT_POLICY_USED,
                profileId,
                "No stored policy row; using the established profile default"
            )
            return FamilyPolicyValidator.defaultPolicy(profileId)
        }
        if (storedPolicy.profileId != profileId) {
            decisions += decision(
                FamilyPolicyDecisionCode.STORED_PROFILE_MISMATCH_IGNORED,
                storedPolicy.profileId,
                "Stored policy belongs to another profile and was ignored"
            )
            return FamilyPolicyValidator.defaultPolicy(profileId)
        }
        return FamilyPolicyValidator.validate(storedPolicy).fold(
            onSuccess = { validated ->
                decisions += decision(
                    FamilyPolicyDecisionCode.STORED_POLICY_LOADED,
                    profileId,
                    "Using the stored policy for the active profile"
                )
                Result.success(validated)
            },
            onFailure = {
                decisions += decision(
                    FamilyPolicyDecisionCode.STORED_POLICY_INVALID_DEFAULTED,
                    profileId,
                    "Stored policy failed validation; using the established profile default"
                )
                FamilyPolicyValidator.defaultPolicy(profileId)
            }
        )
    }

    private fun decision(
        code: FamilyPolicyDecisionCode,
        subject: String?,
        detail: String
    ): FamilyPolicyDecision = FamilyPolicyDecision(code = code, subject = subject, detail = detail)
}
