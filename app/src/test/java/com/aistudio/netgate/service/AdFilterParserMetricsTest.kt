package com.aistudio.netgate.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdFilterParserMetricsTest {

    @Test
    fun hostsEntriesAreAccepted() {
        val result = AdBlockFilterEngine.parseFilterList(
            listOf(
                "0.0.0.0 ads.example.com",
                "127.0.0.1 tracker.example.com",
                "::0 telemetry.example.com"
            )
        )
        assertEquals(3, result.metrics.acceptedRuleCount)
        assertEquals(3, result.metrics.uniqueDomainCount)
        assertEquals(0, result.metrics.duplicateRuleCount)
        assertEquals(0, result.metrics.unsupportedRuleCount)
        assertEquals(0, result.metrics.malformedRuleCount)
    }

    @Test
    fun adblockSyntaxIsAccepted() {
        val result = AdBlockFilterEngine.parseFilterList(
            listOf(
                "||doubleclick.net^",
                "||example.com^\$third-party",
                "@@||allowed.example.com^"
            )
        )
        assertEquals(3, result.metrics.acceptedRuleCount)
        assertEquals(3, result.metrics.uniqueDomainCount)
        assertEquals(1, result.rules.count { it.isException })
        assertTrue(result.rules.any { it.domain == "doubleclick.net" && !it.isException })
    }

    @Test
    fun duplicateDomainsAreCountedSeparately() {
        val result = AdBlockFilterEngine.parseFilterList(
            listOf(
                "0.0.0.0 ads.example.com",
                "0.0.0.0 ads.example.com",
                "||ads.example.com^",
                "0.0.0.0 other.example.com"
            )
        )
        assertEquals(4, result.metrics.acceptedRuleCount)
        assertEquals(2, result.metrics.duplicateRuleCount)
        assertEquals(2, result.metrics.uniqueDomainCount)
    }

    @Test
    fun unsupportedPathAndWildcardRulesAreNotAccepted() {
        val result = AdBlockFilterEngine.parseFilterList(
            listOf(
                "||example.com/ads.js",
                "||example.com/*",
                "example.com##.ad-banner",
                "example.com#@#.ad-banner"
            )
        )
        assertEquals(0, result.metrics.acceptedRuleCount)
        assertEquals(4, result.metrics.unsupportedRuleCount)
        assertEquals(0, result.metrics.malformedRuleCount)
        assertTrue(result.rules.isEmpty())
    }

    @Test
    fun malformedDomainsAreRejectedAndCounted() {
        val result = AdBlockFilterEngine.parseFilterList(
            listOf(
                "not a valid filter line",
                "0.0.0.0 bad_host",
                "_.bad.example",
                "0.0.0.0"
            )
        )
        assertEquals(0, result.metrics.acceptedRuleCount)
        assertEquals(0, result.metrics.unsupportedRuleCount)
        assertEquals(4, result.metrics.malformedRuleCount)
        assertTrue(result.rules.isEmpty())
    }

    @Test
    fun cosmeticRulesStayDistinctFromMalformedRules() {
        val cosmetic = AdBlockFilterEngine.parseFilterRulesDetailed("example.com##.ad-banner")
        assertEquals(1, cosmetic.unsupportedCount)
        assertEquals(0, cosmetic.malformedCount)
        assertTrue(cosmetic.rules.isEmpty())

        val malformed = AdBlockFilterEngine.parseFilterRulesDetailed("not a valid filter line")
        assertEquals(0, malformed.unsupportedCount)
        assertEquals(1, malformed.malformedCount)
        assertTrue(malformed.rules.isEmpty())
    }

    @Test
    fun emptyAndCommentLinesDoNotAddMetrics() {
        val result = AdBlockFilterEngine.parseFilterList(
            listOf(
                "",
                "   ",
                "# comment line",
                "! Adblock comment",
                "[Adblock Plus 2.0]"
            )
        )
        assertEquals(AdBlockFilterEngine.AdFilterParseMetrics(), result.metrics)
        assertTrue(result.rules.isEmpty())
    }

    @Test
    fun mixedValidAndInvalidListReportsAllCounts() {
        val result = AdBlockFilterEngine.parseFilterList(
            listOf(
                "0.0.0.0 ads.example.com",
                "0.0.0.0 ads.example.com",
                "||tracker.example.com^",
                "||example.com/ads.js",
                "example.com##.ad",
                "bad_host",
                "# comment"
            )
        )
        assertEquals(3, result.metrics.acceptedRuleCount)
        assertEquals(1, result.metrics.duplicateRuleCount)
        assertEquals(2, result.metrics.unsupportedRuleCount)
        assertEquals(1, result.metrics.malformedRuleCount)
        assertEquals(2, result.metrics.uniqueDomainCount)
    }

    @Test
    fun legacyParseFilterRulesKeepsBehaviorAndDropsUnsupportedSyntax() {
        val rules = AdBlockFilterEngine.parseFilterRules("0.0.0.0 a.example.com b.example.com localhost")
        assertEquals(listOf("a.example.com", "b.example.com"), rules.map { it.domain })
        assertFalse(rules.any { it.isException })

        assertTrue(AdBlockFilterEngine.parseFilterRules("||example.com/ads.js").isEmpty())
        assertTrue(AdBlockFilterEngine.parseFilterRules("example.com##.ad").isEmpty())
    }
}
