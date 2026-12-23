package com.aistudio.netgate

import com.aistudio.netgate.data.model.FamilyPolicyValidator
import com.aistudio.netgate.data.model.FamilyProviderCapability
import com.aistudio.netgate.data.model.FamilyProviderCategory
import com.aistudio.netgate.data.model.FamilyProviderRegistry
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyProviderRegistryTest {

    @Test
    fun `registry definitions are structurally valid`() {
        assertTrue(FamilyProviderRegistry.validationProblems().isEmpty())
        assertTrue(FamilyProviderRegistry.REGISTRY_VERSION >= 1)
        assertTrue(FamilyProviderRegistry.definitions.all { it.mappingVersion >= 1 })
        assertTrue(FamilyProviderRegistry.definitions.all {
            it.validation.sourceReference.isNotBlank() && it.validation.reviewedOn.isNotBlank()
        })
    }

    @Test
    fun `registry exposes all explicit capability states`() {
        val capabilities = FamilyProviderRegistry.definitions.map { it.capability }.toSet()
        assertEquals(FamilyProviderCapability.entries.toSet(), capabilities)
    }

    @Test
    fun `supported providers have documented safe aliases`() {
        val google = FamilyProviderRegistry.find(FamilyProviderRegistry.GOOGLE_SEARCH_ID)
        assertNotNull(google)
        assertEquals(FamilyProviderCapability.SUPPORTED, google?.capability)
        assertEquals("forcesafesearch.google.com", google?.searchAlias)
        assertTrue(google?.validation?.isDocumented == true)

        val bing = FamilyProviderRegistry.find(FamilyProviderRegistry.BING_ID)
        assertEquals("strict.bing.com", bing?.searchAlias)
        assertTrue(bing?.validation?.isDocumented == true)

        val ddg = FamilyProviderRegistry.find(FamilyProviderRegistry.DUCKDUCKGO_ID)
        assertEquals("safe.duckduckgo.com", ddg?.searchAlias)
        assertTrue(ddg?.sourceHosts?.contains("duckduckgo.com") == true)

        val youtube = FamilyProviderRegistry.find(FamilyProviderRegistry.YOUTUBE_ID)
        assertEquals(
            "restrictmoderate.youtube.com",
            youtube?.youtubeAliasFor(YouTubeRestrictedMode.MODERATE)
        )
        assertEquals(
            "restrict.youtube.com",
            youtube?.youtubeAliasFor(YouTubeRestrictedMode.STRICT)
        )
        assertNull(youtube?.youtubeAliasFor(YouTubeRestrictedMode.OFF))
        assertTrue(youtube?.sourceHosts?.contains("youtubei.googleapis.com") == true)
    }

    @Test
    fun `unverified mappings stay best effort`() {
        val bestEffortIds = setOf(
            FamilyProviderRegistry.BRAVE_SEARCH_ID,
            FamilyProviderRegistry.YANDEX_ID,
            FamilyProviderRegistry.PIXABAY_ID
        )
        for (id in bestEffortIds) {
            val definition = FamilyProviderRegistry.find(id)
            assertNotNull(definition)
            assertEquals(FamilyProviderCapability.BEST_EFFORT, definition?.capability)
            assertFalse(definition?.validation?.isDocumented == true)
            assertTrue(definition?.searchAlias != null)
        }
        assertEquals("safesearch.brave.com",
            FamilyProviderRegistry.find(FamilyProviderRegistry.BRAVE_SEARCH_ID)?.searchAlias)
        assertEquals("familysearch.yandex.com",
            FamilyProviderRegistry.find(FamilyProviderRegistry.YANDEX_ID)?.searchAlias)
        assertEquals("safesearch.pixabay.com",
            FamilyProviderRegistry.find(FamilyProviderRegistry.PIXABAY_ID)?.searchAlias)
    }

    @Test
    fun `detection only and unsupported definitions cannot be selected or rewrite hosts`() {
        val detectionOnly = FamilyProviderRegistry.find(FamilyProviderRegistry.UNLISTED_SEARCH_ID)
        val unsupported = FamilyProviderRegistry.find(FamilyProviderRegistry.UNLISTED_VIDEO_ID)
        assertEquals(FamilyProviderCapability.DETECTION_ONLY, detectionOnly?.capability)
        assertEquals(FamilyProviderCapability.UNSUPPORTED, unsupported?.capability)
        assertFalse(detectionOnly?.isSelectable == true)
        assertFalse(unsupported?.isSelectable == true)
        assertFalse(detectionOnly?.hasEnforcementMapping == true)
        assertFalse(unsupported?.hasEnforcementMapping == true)
        assertTrue(detectionOnly?.sourceHosts?.isEmpty() == true)
        assertTrue(unsupported?.sourceHosts?.isEmpty() == true)
        assertEquals(FamilyProviderCategory.DIAGNOSTIC, detectionOnly?.category)
        assertEquals(FamilyProviderCategory.UNSUPPORTED, unsupported?.category)
    }

    @Test
    fun `invalid hostnames and alias syntax are rejected`() {
        val invalidHosts = listOf(
            "",
            "localhost",
            "https://google.com",
            "google.com/path",
            "google.com:443",
            "*.google.com",
            "Google.com",
            "bad_label.google.com",
            "two..dots.com",
            "-bad.google.com",
            "bad-.google.com",
            "has space.com"
        )
        for (host in invalidHosts) {
            assertFalse("Expected invalid: $host", FamilyPolicyValidator.isValidCanonicalHostname(host))
        }
        assertTrue(FamilyPolicyValidator.isValidCanonicalHostname("forcesafesearch.google.com"))
        assertTrue(FamilyPolicyValidator.isValidCanonicalHostname("restrict.youtube.com"))
        assertTrue(FamilyPolicyValidator.isValidCanonicalHostname("safe.duckduckgo.com"))
    }
}
