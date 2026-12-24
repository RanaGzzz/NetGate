package com.aistudio.netgate

import com.aistudio.netgate.data.local.FamilyPolicyEntity
import com.aistudio.netgate.data.local.FamilyPolicyMapper
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyPolicyValidator
import com.aistudio.netgate.data.model.FamilyProtectionPolicy
import com.aistudio.netgate.data.model.FamilyProviderRegistry
import com.aistudio.netgate.data.model.SafeSearchMode
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyPolicyValidatorTest {

    @Test
    fun `default policies are valid for all stable profiles`() {
        for (profile in SmartProtectionProfile.entries) {
            val policy = FamilyPolicyValidator.defaultPolicy(profile.name).getOrThrow()
            assertEquals(profile.name, policy.profileId)
            assertEquals(FamilyProtectionPolicy.CURRENT_SCHEMA_VERSION, policy.schemaVersion)
            assertEquals(1, policy.policyVersion)
            assertEquals(FamilyProviderRegistry.DEFAULT_ENABLED_PROVIDER_IDS, policy.enabledProviderIds)
        }

        val balanced = FamilyPolicyValidator.defaultPolicy(SmartProtectionProfile.BALANCED.name).getOrThrow()
        assertFalse(balanced.safeSearchEnabled)
        assertEquals(SafeSearchMode.OFF, balanced.safeSearchMode)
        assertEquals(YouTubeRestrictedMode.OFF, balanced.youtubeRestrictionMode)
        assertFalse(balanced.adultContentFiltering.isEnabled)

        val family = FamilyPolicyValidator.defaultPolicy(SmartProtectionProfile.FAMILY_SAFE.name).getOrThrow()
        assertTrue(family.safeSearchEnabled)
        assertEquals(SafeSearchMode.STRICT, family.safeSearchMode)
        assertEquals(YouTubeRestrictedMode.MODERATE, family.youtubeRestrictionMode)
    }

    @Test
    fun `policy validation rejects malformed or unsupported configurations`() {
        val base = FamilyPolicyValidator.defaultPolicy(SmartProtectionProfile.BALANCED.name).getOrThrow()

        assertTrue(FamilyPolicyValidator.validate(base.copy(profileId = "custom")).isFailure)
        assertTrue(FamilyPolicyValidator.validate(base.copy(schemaVersion = 99)).isFailure)
        assertTrue(FamilyPolicyValidator.validate(base.copy(policyVersion = 0)).isFailure)
        assertTrue(FamilyPolicyValidator.validate(
            base.copy(safeSearchEnabled = true, safeSearchMode = SafeSearchMode.OFF)
        ).isFailure)
        assertTrue(FamilyPolicyValidator.validate(
            base.copy(safeSearchEnabled = false, safeSearchMode = SafeSearchMode.STRICT)
        ).isFailure)
        assertTrue(FamilyPolicyValidator.validate(
            base.copy(adultContentFiltering = AdultContentFilteringConfig(
                isEnabled = true,
                mode = AdultContentFilterMode.OFF,
                filterListIds = setOf("netapi_adult_strict")
            ))
        ).isFailure)
        assertTrue(FamilyPolicyValidator.validate(
            base.copy(adultContentFiltering = AdultContentFilteringConfig(
                isEnabled = true,
                mode = AdultContentFilterMode.FILTER,
                filterListIds = emptySet()
            ))
        ).isFailure)
        assertTrue(FamilyPolicyValidator.validate(
            base.copy(adultContentFiltering = AdultContentFilteringConfig(
                isEnabled = true,
                mode = AdultContentFilterMode.FILTER,
                filterListIds = setOf("Bad List!")
            ))
        ).isFailure)
        assertTrue(FamilyPolicyValidator.validate(
            base.copy(enabledProviderIds = setOf("unknown_provider"))
        ).isFailure)
        assertTrue(FamilyPolicyValidator.validate(
            base.copy(enabledProviderIds = setOf(FamilyProviderRegistry.UNLISTED_SEARCH_ID))
        ).isFailure)
        assertTrue(FamilyPolicyValidator.validate(
            base.copy(exceptions = FamilyPolicyExceptions(excludedProviderIds = setOf("unknown_provider")))
        ).isFailure)
        assertTrue(FamilyPolicyValidator.validate(
            base.copy(exceptions = FamilyPolicyExceptions(excludedProviderIds = setOf(FamilyProviderRegistry.BING_ID)))
        ).isFailure)
        assertTrue(FamilyPolicyValidator.validate(
            base.copy(exceptions = FamilyPolicyExceptions(allowedDomains = setOf("not a domain")))
        ).isFailure)
    }

    @Test
    fun `valid policy normalizes provider lists and exception domains`() {
        val policy = FamilyProtectionPolicy(
            profileId = SmartProtectionProfile.FAMILY_SAFE.name,
            safeSearchEnabled = true,
            safeSearchMode = SafeSearchMode.STRICT,
            youtubeRestrictionMode = YouTubeRestrictedMode.STRICT,
            adultContentFiltering = AdultContentFilteringConfig(
                isEnabled = true,
                mode = AdultContentFilterMode.FILTER,
                filterListIds = setOf("netapi_adult_strict")
            ),
            enabledProviderIds = setOf(
                FamilyProviderRegistry.BING_ID,
                FamilyProviderRegistry.GOOGLE_SEARCH_ID,
                FamilyProviderRegistry.BRAVE_SEARCH_ID
            ),
            exceptions = FamilyPolicyExceptions(
                excludedProviderIds = setOf(FamilyProviderRegistry.PIXABAY_ID),
                allowedDomains = setOf("HTTPS://Safe.Example.com/path", "school.example.org")
            )
        )
        val validated = FamilyPolicyValidator.validate(policy).getOrThrow()
        assertEquals(listOf("netapi_adult_strict"),
            validated.adultContentFiltering.filterListIds.toList())
        assertEquals(listOf("bing", "brave_search", "google_search"),
            validated.enabledProviderIds.toList())
        assertEquals(listOf("pixabay"),
            validated.exceptions.excludedProviderIds.toList())
        assertEquals(listOf("safe.example.com", "school.example.org"),
            validated.exceptions.allowedDomains.toList())
    }

    @Test
    fun `policy serialization round trips and rejects malformed rows`() {
        val policy = FamilyPolicyValidator.validate(
            FamilyProtectionPolicy(
                profileId = SmartProtectionProfile.FAMILY_SAFE.name,
                policyVersion = 3,
                safeSearchEnabled = true,
                safeSearchMode = SafeSearchMode.STRICT,
                youtubeRestrictionMode = YouTubeRestrictedMode.MODERATE,
                adultContentFiltering = AdultContentFilteringConfig(
                    isEnabled = true,
                    mode = AdultContentFilterMode.FILTER,
                    filterListIds = setOf("netapi_adult_strict")
                ),
                enabledProviderIds = setOf(
                    FamilyProviderRegistry.YOUTUBE_ID,
                    FamilyProviderRegistry.GOOGLE_SEARCH_ID
                ),
                exceptions = FamilyPolicyExceptions(
                    excludedProviderIds = setOf(FamilyProviderRegistry.BING_ID),
                    allowedDomains = setOf("safe.example.com")
                )
            )
        ).getOrThrow()

        val entity = FamilyPolicyMapper.toEntity(policy, createdAt = 100L, updatedAt = 200L)
        val restored = FamilyPolicyMapper.fromEntity(entity).getOrThrow()
        assertEquals(policy, restored)
        assertEquals("netapi_adult_strict", entity.adultContentFilterListIdsCsv)
        assertEquals("google_search,youtube", entity.enabledProviderIdsCsv)
        assertEquals("bing", entity.excludedProviderIdsCsv)
        assertEquals("safe.example.com", entity.exceptionDomainsCsv)
        assertEquals(100L, entity.createdAt)
        assertEquals(200L, entity.updatedAt)

        val badMode = FamilyPolicyEntity(
            profileId = SmartProtectionProfile.BALANCED.name,
            safeSearchMode = "MAYBE",
            enabledProviderIdsCsv = FamilyProviderRegistry.DEFAULT_ENABLED_PROVIDER_IDS.joinToString(",")
        )
        assertTrue(FamilyPolicyMapper.fromEntity(badMode).isFailure)

        val badRow = FamilyPolicyMapper.toEntity(policy).copy(
            safeSearchEnabled = false,
            safeSearchMode = SafeSearchMode.STRICT.name
        )
        assertTrue(FamilyPolicyMapper.fromEntity(badRow).isFailure)
    }
}
