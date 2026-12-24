package com.aistudio.netgate.service.policy

import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyPolicyOverrides
import com.aistudio.netgate.data.model.FamilyPolicyResolver
import com.aistudio.netgate.data.model.FamilyProviderCapability
import com.aistudio.netgate.data.model.FamilyProviderRegistry
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.ResolvedFamilyPolicy
import com.aistudio.netgate.data.model.SafeSearchMode
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.service.AdBlockMatcherSnapshot
import com.aistudio.netgate.service.DnsPacketFilter
import com.aistudio.netgate.service.policy.NetworkPolicyEngine.SafeRewriteEvaluation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilySafeRewriteResolverTest {

    private fun familySafe(
        overrides: FamilyPolicyOverrides = FamilyPolicyOverrides()
    ): ResolvedFamilyPolicy = FamilyPolicyResolver.resolveForProfile(
        profileId = SmartProtectionProfile.FAMILY_SAFE.name,
        storedPolicy = null,
        overrides = overrides
    ).getOrThrow()

    private fun balanced(
        overrides: FamilyPolicyOverrides = FamilyPolicyOverrides()
    ): ResolvedFamilyPolicy = FamilyPolicyResolver.resolveForProfile(
        profileId = SmartProtectionProfile.BALANCED.name,
        storedPolicy = null,
        overrides = overrides
    ).getOrThrow()

    private fun rewrite(host: String, policy: ResolvedFamilyPolicy): FamilyRewriteMatch {
        val result = FamilySafeRewriteResolver.resolve(host, policy)
        assertTrue("Expected rewrite for $host but was $result", result is FamilyRewriteResolution.Rewrite)
        return (result as FamilyRewriteResolution.Rewrite).match
    }

    @Test
    fun `verified safe search mappings rewrite only documented source hosts`() {
        val policy = familySafe()
        assertEquals(SafeSearchMode.STRICT, policy.safeSearchMode)

        val expected = mapOf(
            FamilyProviderRegistry.GOOGLE_SEARCH_ID to Pair(
                "forcesafesearch.google.com",
                listOf("google.com", "www.google.com")
            ),
            FamilyProviderRegistry.BING_ID to Pair(
                "strict.bing.com",
                listOf("bing.com", "www.bing.com", "edgeservices.bing.com")
            ),
            FamilyProviderRegistry.DUCKDUCKGO_ID to Pair(
                "safe.duckduckgo.com",
                listOf(
                    "duckduckgo.com",
                    "www.duckduckgo.com",
                    "start.duckduckgo.com",
                    "html.duckduckgo.com"
                )
            )
        )

        for ((providerId, target) in expected) {
            for (host in target.second) {
                val match = rewrite(host, policy)
                assertEquals(target.first, match.aliasDomain)
                assertEquals(providerId, match.providerId)
                assertEquals("Safe Search STRICT", match.selectedMode)
                assertEquals(host, match.sourceHostname)
                assertTrue(match.decisionReason.isNotBlank())
            }
        }

        // Regional Google, the alias itself, and non-mapped hosts never rewrite.
        assertTrue(FamilySafeRewriteResolver.resolve("www.google.co.uk", policy) is FamilyRewriteResolution.None)
        assertTrue(FamilySafeRewriteResolver.resolve("forcesafesearch.google.com", policy) is FamilyRewriteResolution.None)
        assertTrue(FamilySafeRewriteResolver.resolve("example.com", policy) is FamilyRewriteResolution.None)
    }

    @Test
    fun `youtube moderate and strict modes map documented hosts and avoid broad claims`() {
        val hosts = listOf(
            "youtube.com",
            "www.youtube.com",
            "m.youtube.com",
            "youtubei.googleapis.com",
            "youtube.googleapis.com",
            "youtube-nocookie.com",
            "www.youtube-nocookie.com"
        )

        val moderate = familySafe()
        assertEquals(YouTubeRestrictedMode.MODERATE, moderate.youtubeRestrictionMode)
        for (host in hosts) {
            val match = rewrite(host, moderate)
            assertEquals("restrictmoderate.youtube.com", match.aliasDomain)
            assertEquals(FamilyProviderRegistry.YOUTUBE_ID, match.providerId)
            assertEquals("YouTube Moderate", match.label)
            assertEquals("YouTube MODERATE", match.selectedMode)
        }

        val strict = familySafe(FamilyPolicyOverrides(youtubeRestrictionMode = YouTubeRestrictedMode.STRICT))
        for (host in hosts) {
            val match = rewrite(host, strict)
            assertEquals("restrict.youtube.com", match.aliasDomain)
            assertEquals("YouTube Strict (Kids Safe)", match.label)
            assertEquals("YouTube STRICT", match.selectedMode)
        }

        // Hosts outside the documented DNS list are not rewritten.
        for (host in listOf("s.ytimg.com", "youtu.be", "www.googleapis.com", "youtubeeducation.com")) {
            assertTrue(FamilySafeRewriteResolver.resolve(host, moderate) is FamilyRewriteResolution.None)
        }

        val off = familySafe(FamilyPolicyOverrides(youtubeRestrictionMode = YouTubeRestrictedMode.OFF))
        for (disabledPolicy in listOf(off, balanced())) {
            val resolution = FamilySafeRewriteResolver.resolve("youtube.com", disabledPolicy)
            assertTrue(resolution is FamilyRewriteResolution.NoRewrite)
            resolution as FamilyRewriteResolution.NoRewrite
            assertEquals("YouTube OFF", resolution.selectedMode)
            assertTrue(resolution.reason.contains("No active verified YouTube restriction mapping"))
        }
    }

    @Test
    fun `best effort unsupported excluded and unselected providers never rewrite`() {
        val withBestEffort = familySafe(
            FamilyPolicyOverrides(
                enabledProviderIds = FamilyProviderRegistry.DEFAULT_ENABLED_PROVIDER_IDS + setOf(
                    FamilyProviderRegistry.BRAVE_SEARCH_ID,
                    FamilyProviderRegistry.YANDEX_ID,
                    FamilyProviderRegistry.PIXABAY_ID
                )
            )
        )
        val bestEffortHosts = listOf(
            "search.brave.com" to FamilyProviderRegistry.BRAVE_SEARCH_ID,
            "yandex.com" to FamilyProviderRegistry.YANDEX_ID,
            "pixabay.com" to FamilyProviderRegistry.PIXABAY_ID
        )
        for ((host, providerId) in bestEffortHosts) {
            val resolution = FamilySafeRewriteResolver.resolve(host, withBestEffort)
            assertTrue(resolution is FamilyRewriteResolution.NoRewrite)
            resolution as FamilyRewriteResolution.NoRewrite
            assertEquals(providerId, resolution.providerId)
            assertEquals(FamilyRewriteDiagnosticState.PROVIDER_BEST_EFFORT_INACTIVE, resolution.state)
            assertTrue(resolution.reason.isNotBlank())
        }
        // The legacy facade also keeps best-effort mappings inactive.
        assertNull(DnsPacketFilter.resolveSafeSearchAlias("search.brave.com", true, YouTubeRestrictedMode.OFF))
        assertNull(DnsPacketFilter.resolveSafeSearchAlias("yandex.com", true, YouTubeRestrictedMode.OFF))
        assertNull(DnsPacketFilter.resolveSafeSearchAlias("pixabay.com", true, YouTubeRestrictedMode.OFF))

        val excluded = familySafe(
            FamilyPolicyOverrides(
                exceptions = FamilyPolicyExceptions(
                    excludedProviderIds = setOf(FamilyProviderRegistry.GOOGLE_SEARCH_ID)
                )
            )
        )
        val excludedResolution = FamilySafeRewriteResolver.resolve("google.com", excluded)
        assertTrue(excludedResolution is FamilyRewriteResolution.NoRewrite)
        excludedResolution as FamilyRewriteResolution.NoRewrite
        assertEquals(FamilyRewriteDiagnosticState.PROVIDER_EXCLUDED_OR_NOT_SELECTED, excludedResolution.state)
        assertNull(NetworkPolicyEngine.resolveSafeSearchRewrite(
            "google.com",
            PolicyContext.forFirewall(),
            NetworkPolicy(familyPolicy = excluded)
        ))

        val googleDisabled = familySafe(
            FamilyPolicyOverrides(
                enabledProviderIds = FamilyProviderRegistry.DEFAULT_ENABLED_PROVIDER_IDS -
                    FamilyProviderRegistry.GOOGLE_SEARCH_ID
            )
        )
        val disabledResolution = FamilySafeRewriteResolver.resolve("google.com", googleDisabled)
        assertTrue(disabledResolution is FamilyRewriteResolution.NoRewrite)
        disabledResolution as FamilyRewriteResolution.NoRewrite
        assertEquals(FamilyRewriteDiagnosticState.PROVIDER_EXCLUDED_OR_NOT_SELECTED, disabledResolution.state)

        // The unlisted video provider is marked UNSUPPORTED and has no rewrite hosts.
        val unsupported = FamilyProviderRegistry.find(FamilyProviderRegistry.UNLISTED_VIDEO_ID)
        assertEquals(FamilyProviderCapability.UNSUPPORTED, unsupported?.capability)
        assertTrue(unsupported?.sourceHosts?.isEmpty() == true)
        assertTrue(
            FamilySafeRewriteResolver.resolve("video.example.com", familySafe()) is
                FamilyRewriteResolution.None
        )
    }

    @Test
    fun `exceptions and profile switching change rewrite selection`() {
        val exceptionPolicy = familySafe(
            FamilyPolicyOverrides(
                exceptions = FamilyPolicyExceptions(allowedDomains = setOf("google.com"))
            )
        )
        for (host in listOf("google.com", "www.google.com")) {
            val resolution = FamilySafeRewriteResolver.resolve(host, exceptionPolicy)
            assertTrue(resolution is FamilyRewriteResolution.NoRewrite)
            resolution as FamilyRewriteResolution.NoRewrite
            assertEquals(FamilyRewriteDiagnosticState.EXCEPTION_ALLOWED, resolution.state)
        }
        // Other providers still rewrite under the same policy.
        assertEquals("strict.bing.com", rewrite("bing.com", exceptionPolicy).aliasDomain)

        val context = PolicyContext.forFirewall()
        val balancedEvaluation = NetworkPolicyEngine.evaluateSafeRewrite(
            "www.google.com",
            context,
            NetworkPolicy(familyPolicy = balanced())
        )
        assertTrue(balancedEvaluation is SafeRewriteEvaluation.Skipped)
        assertNull((balancedEvaluation as SafeRewriteEvaluation.Skipped).resolution.state)
        val familySelected = NetworkPolicyEngine.evaluateSafeRewrite(
            "www.google.com",
            context,
            NetworkPolicy(familyPolicy = familySafe())
        )
        assertTrue(familySelected is SafeRewriteEvaluation.Selected)
        assertEquals(
            "forcesafesearch.google.com",
            (familySelected as SafeRewriteEvaluation.Selected).result.aliasDomain
        )

        // The resolved policy flows through the standard NetworkPolicy factory.
        PreferencesAndPolicyHelper.assertResolvedPolicyDrivesTargetHost()
        val switched = NetworkPolicy.fromPreferencesAndRules(
            prefs = FirewallPreferencesState(
                isSafeSearchEnabled = false,
                youtubeRestrictedMode = YouTubeRestrictedMode.OFF
            ),
            websiteRules = emptyList(),
            adMatcher = AdBlockMatcherSnapshot.EMPTY,
            familyPolicy = balanced()
        )
        assertEquals("google.com", NetworkPolicyEngine.resolveTargetHost("google.com", context, switched))
        val switchedBack = switched.copy(familyPolicy = familySafe())
        assertEquals(
            "forcesafesearch.google.com",
            NetworkPolicyEngine.resolveTargetHost("google.com", context, switchedBack)
        )
    }

    @Test
    fun `website allow and essential passthrough take precedence over rewrites`() {
        val context = PolicyContext.forFirewall()
        val familyPolicy = familySafe()

        val allowedPolicy = NetworkPolicy(
            whitelistedDomains = setOf("google.com"),
            familyPolicy = familyPolicy
        )
        val allowedEvaluation = NetworkPolicyEngine.evaluateSafeRewrite(
            "www.google.com",
            context,
            allowedPolicy
        )
        assertTrue(allowedEvaluation is SafeRewriteEvaluation.Skipped)
        allowedEvaluation as SafeRewriteEvaluation.Skipped
        assertEquals(FamilyRewriteDiagnosticState.RULE_ALLOWED, allowedEvaluation.resolution.state)
        assertNull(NetworkPolicyEngine.resolveSafeSearchRewrite("www.google.com", context, allowedPolicy))
        assertEquals("www.google.com", NetworkPolicyEngine.resolveTargetHost("www.google.com", context, allowedPolicy))

        val passthroughEvaluation = NetworkPolicyEngine.evaluateSafeRewrite(
            rawHost = "www.google.com",
            context = context,
            policy = NetworkPolicy(familyPolicy = familyPolicy),
            isPassthrough = true
        )
        assertTrue(passthroughEvaluation is SafeRewriteEvaluation.Skipped)
        passthroughEvaluation as SafeRewriteEvaluation.Skipped
        assertEquals(FamilyRewriteDiagnosticState.ESSENTIAL_PASSTHROUGH, passthroughEvaluation.resolution.state)

        val directPassthrough = FamilySafeRewriteResolver.resolve(
            rawHost = "www.google.com",
            familyPolicy = familyPolicy,
            essentialPassthrough = true
        )
        assertTrue(directPassthrough is FamilyRewriteResolution.NoRewrite)
        directPassthrough as FamilyRewriteResolution.NoRewrite
        assertEquals(FamilyRewriteDiagnosticState.ESSENTIAL_PASSTHROUGH, directPassthrough.state)

        // A blocked website rule still wins before any rewrite is selected.
        val blockedPolicy = NetworkPolicy(
            websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
            blockedDomains = setOf("google.com"),
            familyPolicy = familyPolicy
        )
        val decision = NetworkPolicyEngine.evaluate("www.google.com", context, blockedPolicy)
        assertTrue(decision is PolicyDecision.Block)
    }

    @Test
    fun `proxy target host reuses verified family aliases and respects hotspot filter toggle`() {
        val context = PolicyContext.forFirewall(protocol = "HTTPS")
        val moderatePolicy = NetworkPolicy(familyPolicy = familySafe())
        assertEquals(
            "restrictmoderate.youtube.com",
            NetworkPolicyEngine.resolveTargetHost("m.youtube.com", context, moderatePolicy)
        )
        val strictPolicy = NetworkPolicy(
            familyPolicy = familySafe(
                FamilyPolicyOverrides(youtubeRestrictionMode = YouTubeRestrictedMode.STRICT)
            )
        )
        assertEquals(
            "restrict.youtube.com",
            NetworkPolicyEngine.resolveTargetHost("youtube.com", context, strictPolicy)
        )
        assertEquals(
            "strict.bing.com",
            NetworkPolicyEngine.resolveTargetHost("edgeservices.bing.com", context, moderatePolicy)
        )
        assertEquals(
            "example.com",
            NetworkPolicyEngine.resolveTargetHost("example.com", context, moderatePolicy)
        )

        val hotspotContext = PolicyContext.forHotspot(clientIp = "10.0.0.2")
        val filtered = NetworkPolicy(familyPolicy = familySafe(), hotspotApplyNetGateFilters = true)
        assertEquals(
            "forcesafesearch.google.com",
            NetworkPolicyEngine.resolveTargetHost("google.com", hotspotContext, filtered)
        )
        val unfiltered = filtered.copy(hotspotApplyNetGateFilters = false)
        assertEquals(
            "google.com",
            NetworkPolicyEngine.resolveTargetHost("google.com", hotspotContext, unfiltered)
        )
    }
}

private object PreferencesAndPolicyHelper {
    fun assertResolvedPolicyDrivesTargetHost() {
        val policy = NetworkPolicy.fromPreferencesAndRules(
            prefs = FirewallPreferencesState(
                isSafeSearchEnabled = false,
                youtubeRestrictedMode = YouTubeRestrictedMode.OFF
            ),
            websiteRules = emptyList(),
            adMatcher = AdBlockMatcherSnapshot.EMPTY,
            familyPolicy = FamilyPolicyResolver.resolveForProfile(
                SmartProtectionProfile.FAMILY_SAFE.name
            ).getOrThrow()
        )
        assertNotNull(policy.familyPolicy)
        assertEquals(
            "forcesafesearch.google.com",
            NetworkPolicyEngine.resolveTargetHost("google.com", PolicyContext.forFirewall(), policy)
        )
    }
}
