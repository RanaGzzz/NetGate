package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.FamilyPolicyDecisionCode
import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyPolicyOverrides
import com.aistudio.netgate.data.model.FamilyPolicyResolver
import com.aistudio.netgate.data.model.FamilyPolicyValidator
import com.aistudio.netgate.data.model.FamilyProtectionPolicy
import com.aistudio.netgate.data.model.FamilyProviderRegistry
import com.aistudio.netgate.data.model.ResolvedFamilyPolicy
import com.aistudio.netgate.data.model.SafeSearchMode
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyPolicyResolverTest {

    private fun codes(resolved: ResolvedFamilyPolicy) =
        resolved.decisions.map { it.code }

    @Test
    fun `missing policy resolves to deterministic profile defaults with reasons`() {
        val balanced = FamilyPolicyResolver
            .resolveForProfile(SmartProtectionProfile.BALANCED.name)
            .getOrThrow()
        assertEquals(SmartProtectionProfile.BALANCED.name, balanced.profileId)
        assertEquals(SafeSearchMode.OFF, balanced.safeSearchMode)
        assertEquals(YouTubeRestrictedMode.OFF, balanced.youtubeRestrictionMode)
        assertFalse(balanced.adultContentFiltering.isEnabled)
        assertEquals(FamilyProviderRegistry.DEFAULT_ENABLED_PROVIDER_IDS, balanced.activeProviderIds)
        assertTrue(balanced.safeSearchTargets.isEmpty())
        assertNull(balanced.youtubeTarget)
        assertTrue(balanced.excludedProviderIds.isEmpty())
        assertTrue(balanced.allowedExceptionDomains.isEmpty())
        assertTrue(FamilyPolicyDecisionCode.DEFAULT_POLICY_USED in codes(balanced))
        assertTrue(FamilyPolicyDecisionCode.SAFE_SEARCH_DISABLED in codes(balanced))
        assertTrue(FamilyPolicyDecisionCode.YOUTUBE_DISABLED in codes(balanced))

        val family = FamilyPolicyResolver
            .resolveForProfile(SmartProtectionProfile.FAMILY_SAFE.name)
            .getOrThrow()
        assertEquals(SafeSearchMode.STRICT, family.safeSearchMode)
        assertEquals(YouTubeRestrictedMode.MODERATE, family.youtubeRestrictionMode)
        assertEquals(
            "restrictmoderate.youtube.com",
            family.youtubeTarget?.alias
        )
        assertEquals(
            listOf(
                FamilyProviderRegistry.BING_ID,
                FamilyProviderRegistry.DUCKDUCKGO_ID,
                FamilyProviderRegistry.GOOGLE_SEARCH_ID
            ),
            family.safeSearchTargets.map { it.providerId }.sorted()
        )
        assertTrue(FamilyPolicyDecisionCode.SAFE_SEARCH_ACTIVE in codes(family))
        assertTrue(FamilyPolicyDecisionCode.YOUTUBE_RESTRICTED in codes(family))
    }

    @Test
    fun `stored policy and explicit overrides resolve modes providers and exceptions`() {
        val stored = FamilyPolicyValidator.validate(
            FamilyProtectionPolicy(
                profileId = SmartProtectionProfile.BALANCED.name,
                enabledProviderIds = setOf(FamilyProviderRegistry.GOOGLE_SEARCH_ID),
                exceptions = FamilyPolicyExceptions(
                    excludedProviderIds = setOf(FamilyProviderRegistry.PIXABAY_ID)
                )
            )
        ).getOrThrow()

        val overrides = FamilyPolicyOverrides(
            safeSearchMode = SafeSearchMode.STRICT,
            youtubeRestrictionMode = YouTubeRestrictedMode.STRICT,
            adultContentFiltering = AdultContentFilteringConfig(
                isEnabled = false,
                mode = AdultContentFilterMode.FILTER,
                filterListIds = setOf("netapi_adult_strict")
            ),
            enabledProviderIds = setOf(
                FamilyProviderRegistry.GOOGLE_SEARCH_ID,
                FamilyProviderRegistry.BING_ID,
                FamilyProviderRegistry.YOUTUBE_ID
            ),
            exceptions = FamilyPolicyExceptions(
                excludedProviderIds = setOf(FamilyProviderRegistry.DUCKDUCKGO_ID),
                allowedDomains = setOf(
                    "HTTPS://School.Example.org/path",
                    "not a domain"
                )
            )
        )

        val resolved = FamilyPolicyResolver
            .resolveForProfile(
                SmartProtectionProfile.BALANCED.name,
                stored,
                overrides
            )
            .getOrThrow()

        assertEquals(SafeSearchMode.STRICT, resolved.safeSearchMode)
        assertEquals(YouTubeRestrictedMode.STRICT, resolved.youtubeRestrictionMode)
        assertTrue(resolved.adultContentFiltering.isEnabled)
        assertEquals(AdultContentFilterMode.FILTER, resolved.adultContentFiltering.mode)
        assertEquals(
            setOf(
                FamilyProviderRegistry.BING_ID,
                FamilyProviderRegistry.GOOGLE_SEARCH_ID,
                FamilyProviderRegistry.YOUTUBE_ID
            ),
            resolved.activeProviderIds
        )
        assertEquals("restrict.youtube.com", resolved.youtubeTarget?.alias)
        assertEquals(
            listOf(FamilyProviderRegistry.BING_ID, FamilyProviderRegistry.GOOGLE_SEARCH_ID),
            resolved.safeSearchTargets.map { it.providerId }.sorted()
        )
        assertEquals(setOf("school.example.org"), resolved.allowedExceptionDomains)
        assertEquals(
            setOf(FamilyProviderRegistry.DUCKDUCKGO_ID),
            resolved.excludedProviderIds
        )
        val decisionCodes = codes(resolved)
        assertTrue(FamilyPolicyDecisionCode.STORED_POLICY_LOADED in decisionCodes)
        assertEquals(
            5,
            resolved.decisions.count {
                it.code == FamilyPolicyDecisionCode.USER_OVERRIDE_APPLIED
            }
        )
        assertTrue(FamilyPolicyDecisionCode.SAFE_SEARCH_ACTIVE in decisionCodes)
        assertTrue(FamilyPolicyDecisionCode.YOUTUBE_RESTRICTED in decisionCodes)
        assertTrue(FamilyPolicyDecisionCode.ADULT_FILTER_ENABLED in decisionCodes)
        assertTrue(FamilyPolicyDecisionCode.EXCEPTION_DOMAIN_NORMALIZED in decisionCodes)
        assertTrue(FamilyPolicyDecisionCode.INVALID_EXCEPTION_DOMAIN_DROPPED in decisionCodes)
        assertTrue(
            resolved.decisions.any {
                it.code == FamilyPolicyDecisionCode.EXCEPTION_DOMAIN_NORMALIZED &&
                    it.subject == "HTTPS://School.Example.org/path"
            }
        )
    }

    @Test
    fun `provider capability states are enforced and best effort stays explicit`() {
        val resolved = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            overrides = FamilyPolicyOverrides(
                safeSearchMode = SafeSearchMode.STRICT,
                youtubeRestrictionMode = YouTubeRestrictedMode.STRICT,
                enabledProviderIds = setOf(
                    FamilyProviderRegistry.GOOGLE_SEARCH_ID,
                    FamilyProviderRegistry.BRAVE_SEARCH_ID,
                    FamilyProviderRegistry.YANDEX_ID,
                    FamilyProviderRegistry.PIXABAY_ID,
                    FamilyProviderRegistry.UNLISTED_SEARCH_ID,
                    FamilyProviderRegistry.UNLISTED_VIDEO_ID,
                    "unknown_provider"
                )
            )
        ).getOrThrow()

        assertEquals(
            setOf(
                FamilyProviderRegistry.GOOGLE_SEARCH_ID,
                FamilyProviderRegistry.BRAVE_SEARCH_ID,
                FamilyProviderRegistry.YANDEX_ID,
                FamilyProviderRegistry.PIXABAY_ID
            ),
            resolved.activeProviderIds
        )
        assertEquals(
            setOf(
                FamilyProviderRegistry.BRAVE_SEARCH_ID,
                FamilyProviderRegistry.YANDEX_ID,
                FamilyProviderRegistry.PIXABAY_ID
            ),
            resolved.bestEffortProviderIds
        )
        assertTrue(resolved.safeSearchTargets.all { it.alias.isNotBlank() })
        assertEquals(
            emptyList<String>(),
            resolved.safeSearchTargets
                .filter {
                    it.providerId == FamilyProviderRegistry.UNLISTED_SEARCH_ID ||
                        it.providerId == FamilyProviderRegistry.UNLISTED_VIDEO_ID
                }
                .map { it.providerId }
        )
        assertEquals(
            listOf(
                FamilyProviderRegistry.BRAVE_SEARCH_ID,
                FamilyProviderRegistry.GOOGLE_SEARCH_ID,
                FamilyProviderRegistry.PIXABAY_ID,
                FamilyProviderRegistry.YANDEX_ID
            ),
            resolved.safeSearchTargets.map { it.providerId }
        )
        assertTrue(
            resolved.safeSearchTargets
                .first { it.providerId == FamilyProviderRegistry.BRAVE_SEARCH_ID }
                .isBestEffort
        )
        assertFalse(
            resolved.safeSearchTargets
                .first { it.providerId == FamilyProviderRegistry.GOOGLE_SEARCH_ID }
                .isBestEffort
        )
        assertNull(resolved.youtubeTarget)
        assertEquals(YouTubeRestrictedMode.OFF, resolved.youtubeRestrictionMode)

        val decisionCodes = codes(resolved)
        assertTrue(FamilyPolicyDecisionCode.DETECTION_ONLY_PROVIDER_DROPPED in decisionCodes)
        assertTrue(FamilyPolicyDecisionCode.UNSUPPORTED_PROVIDER_DROPPED in decisionCodes)
        assertTrue(FamilyPolicyDecisionCode.UNKNOWN_ENABLED_PROVIDER_DROPPED in decisionCodes)
        assertTrue(FamilyPolicyDecisionCode.BEST_EFFORT_PROVIDER_ACTIVE in decisionCodes)
        assertTrue(FamilyPolicyDecisionCode.YOUTUBE_NO_ACTIVE_PROVIDER in decisionCodes)
        assertEquals(
            3,
            resolved.decisions.count {
                it.code == FamilyPolicyDecisionCode.BEST_EFFORT_PROVIDER_ACTIVE
            }
        )
    }

    @Test
    fun `enabled and excluded conflicts resolve deterministically with exclusion winning`() {
        val resolved = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            overrides = FamilyPolicyOverrides(
                safeSearchMode = SafeSearchMode.STRICT,
                enabledProviderIds = setOf(
                    FamilyProviderRegistry.BING_ID,
                    FamilyProviderRegistry.GOOGLE_SEARCH_ID
                ),
                exceptions = FamilyPolicyExceptions(
                    excludedProviderIds = setOf(
                        FamilyProviderRegistry.BING_ID,
                        "unknown_excluded"
                    ),
                    allowedDomains = setOf(
                        "HTTPS://Safe.Example.com/path",
                        "safe.example.com",
                        "bad domain"
                    )
                )
            )
        ).getOrThrow()

        assertEquals(
            setOf(FamilyProviderRegistry.GOOGLE_SEARCH_ID),
            resolved.activeProviderIds
        )
        assertEquals(
            setOf(FamilyProviderRegistry.BING_ID),
            resolved.excludedProviderIds
        )
        assertEquals(listOf("safe.example.com"), resolved.allowedExceptionDomains.toList())
        assertEquals(
            listOf(FamilyProviderRegistry.GOOGLE_SEARCH_ID),
            resolved.safeSearchTargets.map { it.providerId }
        )
        val conflict = resolved.decisions.first {
            it.code == FamilyPolicyDecisionCode.CONFLICT_EXCLUSION_WINS
        }
        assertEquals(FamilyProviderRegistry.BING_ID, conflict.subject)
        assertTrue(FamilyPolicyDecisionCode.PROVIDER_EXCLUDED_BY_USER in codes(resolved))
        assertTrue(FamilyPolicyDecisionCode.UNKNOWN_EXCLUDED_PROVIDER_DROPPED in codes(resolved))
        assertTrue(FamilyPolicyDecisionCode.INVALID_EXCEPTION_DOMAIN_DROPPED in codes(resolved))
        assertTrue(FamilyPolicyDecisionCode.EXCEPTION_DOMAIN_NORMALIZED in codes(resolved))
    }

    @Test
    fun `adult filter without a filter list and safe search without a search provider stay off`() {
        val resolved = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            overrides = FamilyPolicyOverrides(
                safeSearchMode = SafeSearchMode.STRICT,
                youtubeRestrictionMode = YouTubeRestrictedMode.MODERATE,
                adultContentFiltering = AdultContentFilteringConfig(
                    isEnabled = true,
                    mode = AdultContentFilterMode.FILTER,
                    filterListIds = emptySet()
                ),
                enabledProviderIds = setOf(FamilyProviderRegistry.YOUTUBE_ID)
            )
        ).getOrThrow()

        assertFalse(resolved.adultContentFiltering.isEnabled)
        assertEquals(AdultContentFilterMode.OFF, resolved.adultContentFiltering.mode)
        assertEquals(SafeSearchMode.OFF, resolved.safeSearchMode)
        assertTrue(resolved.safeSearchTargets.isEmpty())
        assertEquals(YouTubeRestrictedMode.MODERATE, resolved.youtubeRestrictionMode)
        assertEquals("restrictmoderate.youtube.com", resolved.youtubeTarget?.alias)
        assertTrue(
            FamilyPolicyDecisionCode.ADULT_FILTER_DISABLED_MISSING_FILTER_LIST in
                codes(resolved)
        )
        assertTrue(FamilyPolicyDecisionCode.SAFE_SEARCH_NO_ACTIVE_PROVIDER in codes(resolved))
    }

    @Test
    fun `stored policy from another profile or an invalid stored policy cannot leak`() {
        val familyPolicy = FamilyPolicyValidator
            .defaultPolicy(SmartProtectionProfile.FAMILY_SAFE.name)
            .getOrThrow()
        val mismatched = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            storedPolicy = familyPolicy
        ).getOrThrow()
        assertEquals(SmartProtectionProfile.BALANCED.name, mismatched.profileId)
        assertEquals(SafeSearchMode.OFF, mismatched.safeSearchMode)
        assertEquals(YouTubeRestrictedMode.OFF, mismatched.youtubeRestrictionMode)
        assertTrue(
            FamilyPolicyDecisionCode.STORED_PROFILE_MISMATCH_IGNORED in codes(mismatched)
        )
        assertTrue(
            FamilyPolicyDecisionCode.STORED_POLICY_LOADED !in codes(mismatched)
        )

        val invalidStored = FamilyPolicyValidator
            .defaultPolicy(SmartProtectionProfile.BALANCED.name)
            .getOrThrow()
            .copy(safeSearchEnabled = true, safeSearchMode = SafeSearchMode.OFF)
        val defaulted = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            storedPolicy = invalidStored
        ).getOrThrow()
        assertEquals(SafeSearchMode.OFF, defaulted.safeSearchMode)
        assertTrue(
            FamilyPolicyDecisionCode.STORED_POLICY_INVALID_DEFAULTED in codes(defaulted)
        )
    }

    @Test
    fun `resolution is deterministic and rejects unknown profile IDs`() {
        val profileId = SmartProtectionProfile.FAMILY_SAFE.name
        val stored = FamilyPolicyValidator.defaultPolicy(profileId).getOrThrow()
        val overrides = FamilyPolicyOverrides(
            enabledProviderIds = setOf(
                FamilyProviderRegistry.GOOGLE_SEARCH_ID,
                FamilyProviderRegistry.BRAVE_SEARCH_ID
            ),
            exceptions = FamilyPolicyExceptions(
                allowedDomains = setOf("b.example.com", "a.example.com")
            )
        )
        val first = FamilyPolicyResolver.resolveForProfile(profileId, stored, overrides)
            .getOrThrow()
        val second = FamilyPolicyResolver.resolveForProfile(profileId, stored, overrides)
            .getOrThrow()
        assertEquals(first, second)
        assertEquals(first.decisions, second.decisions)

        val invalid = FamilyPolicyResolver.resolveForProfile("not_a_profile")
        assertTrue(invalid.isFailure)
    }
}
