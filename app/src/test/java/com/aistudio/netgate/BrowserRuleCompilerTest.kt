package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.BrowserResourceType
import com.aistudio.netgate.data.model.BrowserRuleAction
import com.aistudio.netgate.data.model.BrowserRuleType
import com.aistudio.netgate.data.model.BrowserTarget
import com.aistudio.netgate.data.model.SharedBrowserRule
import com.aistudio.netgate.service.BrowserRuleCompiler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserRuleCompilerTest {

    @Test
    fun `schema version and stable id are preserved`() {
        val rule = SharedBrowserRule(
            id = "",
            type = BrowserRuleType.DOMAIN,
            host = "Ads.Example.com.",
            sourceListId = "list_1"
        )
        val compiled = BrowserRuleCompiler.compile(listOf(rule), BrowserTarget.FIREFOX_ANDROID).rules.single()
        assertEquals(SharedBrowserRule.SCHEMA_VERSION, compiled.schemaVersion)
        assertEquals("DOMAIN|BLOCK|ads.example.com||list_1", compiled.id)
    }

    @Test
    fun `domain block converts without broadening`() {
        val rule = SharedBrowserRule(
            id = "rule-1",
            type = BrowserRuleType.DOMAIN,
            host = "ads.example.com"
        )
        val samsung = BrowserRuleCompiler.compile(listOf(rule), BrowserTarget.SAMSUNG_INTERNET).rules.single()
        val firefox = BrowserRuleCompiler.compile(listOf(rule), BrowserTarget.FIREFOX_ANDROID).rules.single()
        assertEquals("||ads.example.com^", samsung.rule)
        assertEquals("block|ads.example.com", firefox.rule)
        assertFalse(samsung.rule.contains("*"))
    }

    @Test
    fun `exception and essential rules remain allow rules`() {
        val exception = SharedBrowserRule(
            id = "ex",
            type = BrowserRuleType.DOMAIN_EXCEPTION,
            host = "allowed.example.com"
        )
        val essential = SharedBrowserRule(
            id = "ess",
            type = BrowserRuleType.ESSENTIAL_ALLOW,
            host = "payments.example.com",
            essential = true
        )
        val samsung = BrowserRuleCompiler.compile(listOf(exception, essential), BrowserTarget.SAMSUNG_INTERNET).rules
        assertTrue(samsung.all { it.rule.startsWith("@@||") })
    }

    @Test
    fun `provenance is preserved`() {
        val provenance = AdBlockProvenance(
            source = AdRuleSource.FILTER_LIST,
            sourceListId = "list_1",
            sourceListTitle = "List One",
            matchedRuleDomain = "ads.example.com"
        )
        val rule = SharedBrowserRule(
            id = "prov",
            type = BrowserRuleType.DOMAIN,
            host = "ads.example.com",
            provenance = provenance
        )
        val compiled = BrowserRuleCompiler.compile(listOf(rule), BrowserTarget.FIREFOX_ANDROID).rules.single()
        assertEquals(provenance, compiled.provenance)
    }

    @Test
    fun `samsung rejects url path rules explicitly`() {
        val rule = SharedBrowserRule(
            id = "path",
            type = BrowserRuleType.URL_PATH,
            host = "ads.example.com",
            urlPathFragment = "/ads.js"
        )
        val result = BrowserRuleCompiler.compile(listOf(rule), BrowserTarget.SAMSUNG_INTERNET)
        assertTrue(result.rules.isEmpty())
        assertEquals(1, result.unsupported.size)
        assertEquals("path", result.unsupported.single().ruleId)
    }

    @Test
    fun `firefox supports url path and resource type rules`() {
        val rule = SharedBrowserRule(
            id = "path",
            type = BrowserRuleType.URL_PATH,
            host = "ads.example.com",
            urlPathFragment = "/ads.js",
            resourceTypes = setOf(BrowserResourceType.SCRIPT)
        )
        val result = BrowserRuleCompiler.compile(listOf(rule), BrowserTarget.FIREFOX_ANDROID)
        assertEquals(1, result.rules.size)
        assertEquals("block|ads.example.com/ads.js:script", result.rules.single().rule)
    }

    @Test
    fun `allow action is preserved for exceptions`() {
        val rule = SharedBrowserRule(
            id = "allow",
            type = BrowserRuleType.DOMAIN,
            action = BrowserRuleAction.ALLOW,
            host = "allowed.example.com"
        )
        val firefox = BrowserRuleCompiler.compile(listOf(rule), BrowserTarget.FIREFOX_ANDROID).rules.single()
        assertTrue(firefox.rule.startsWith("allow|"))
    }

    @Test
    fun `compatibility capabilities differ by target`() {
        val samsung = BrowserRuleCompiler.capabilities(BrowserTarget.SAMSUNG_INTERNET)
        val firefox = BrowserRuleCompiler.capabilities(BrowserTarget.FIREFOX_ANDROID)
        assertFalse(samsung.supportsUrlPathRules)
        assertTrue(firefox.supportsUrlPathRules)
        assertFalse(samsung.supportsResourceTypeRules)
        assertTrue(firefox.supportsResourceTypeRules)
    }
}