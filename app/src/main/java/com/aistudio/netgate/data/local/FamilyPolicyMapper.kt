package com.aistudio.netgate.data.local

import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyPolicyValidator
import com.aistudio.netgate.data.model.FamilyProtectionPolicy
import com.aistudio.netgate.data.model.SafeSearchMode
import com.aistudio.netgate.data.model.YouTubeRestrictedMode

object FamilyPolicyMapper {

    fun encodeSet(values: Set<String>): String =
        values.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
            .joinToString(",")

    fun decodeSet(raw: String?): Set<String> =
        raw.orEmpty()
            .split(',')
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSortedSet()

    fun toEntity(
        policy: FamilyProtectionPolicy,
        createdAt: Long = System.currentTimeMillis(),
        updatedAt: Long = createdAt
    ): FamilyPolicyEntity {
        return FamilyPolicyEntity(
            profileId = policy.profileId,
            schemaVersion = policy.schemaVersion,
            policyVersion = policy.policyVersion,
            safeSearchEnabled = policy.safeSearchEnabled,
            safeSearchMode = policy.safeSearchMode.name,
            youtubeRestrictionMode = policy.youtubeRestrictionMode.name,
            adultContentFilteringEnabled = policy.adultContentFiltering.isEnabled,
            adultContentFilteringMode = policy.adultContentFiltering.mode.name,
            adultContentFilterListIdsCsv = encodeSet(policy.adultContentFiltering.filterListIds),
            enabledProviderIdsCsv = encodeSet(policy.enabledProviderIds),
            excludedProviderIdsCsv = encodeSet(policy.exceptions.excludedProviderIds),
            exceptionDomainsCsv = encodeSet(policy.exceptions.allowedDomains),
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    fun fromEntity(entity: FamilyPolicyEntity): Result<FamilyProtectionPolicy> {
        return runCatching {
            val policy = FamilyProtectionPolicy(
                profileId = entity.profileId,
                schemaVersion = entity.schemaVersion,
                policyVersion = entity.policyVersion,
                safeSearchEnabled = entity.safeSearchEnabled,
                safeSearchMode = SafeSearchMode.valueOf(entity.safeSearchMode),
                youtubeRestrictionMode = YouTubeRestrictedMode.valueOf(entity.youtubeRestrictionMode),
                adultContentFiltering = AdultContentFilteringConfig(
                    isEnabled = entity.adultContentFilteringEnabled,
                    mode = AdultContentFilterMode.valueOf(entity.adultContentFilteringMode),
                    filterListIds = decodeSet(entity.adultContentFilterListIdsCsv)
                ),
                enabledProviderIds = decodeSet(entity.enabledProviderIdsCsv),
                exceptions = FamilyPolicyExceptions(
                    excludedProviderIds = decodeSet(entity.excludedProviderIdsCsv),
                    allowedDomains = decodeSet(entity.exceptionDomainsCsv)
                )
            )
            FamilyPolicyValidator.validate(policy).getOrThrow()
        }
    }
}
