package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.BrowserDiagnosticEvent
import com.aistudio.netgate.data.model.BrowserDiagnosticEventType
import com.aistudio.netgate.data.model.BrowserResourceType
import com.aistudio.netgate.data.model.BrowserRuleType
import com.aistudio.netgate.data.model.BrowserTarget
import com.aistudio.netgate.data.model.SharedBrowserRule
import com.aistudio.netgate.data.model.SharedBrowserRuleSet
import com.aistudio.netgate.service.BrowserDiagnostics
import com.aistudio.netgate.service.BrowserDiagnosticsHub
import com.aistudio.netgate.service.SamsungBrowserAdapter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SamsungBrowserAdapterTest {

    @After
    fun tearDown() {
        BrowserDiagnostics.enabled = false
        BrowserDiagnosticsHub.clear()
    }

    private fun ruleSet(version: String, rules: List<SharedBrowserRule>): SharedBrowserRuleSet =
        SharedBrowserRuleSet(version = version, rules = rules)

    @Test
    fun `samsung domain conversion preserves host`() {
        val adapter = SamsungBrowserAdapter()
        val rule = SharedBrowserRule(
            id = "r1",
            type = BrowserRuleType.DOMAIN,
            host = "Ads.Example.com."
        )
        val result = adapter.compile(ruleSet("v1", listOf(rule)))
        assertEquals(1, result.rules.size)
        assertEquals("||ads.example.com^", result.rules.single().rule)
        val applied = adapter.applyRuleSet(ruleSet("v1", listOf(rule)), result)
        assertTrue(applied.success)
        assertEquals("||ads.example.com^", adapter.exportedFilterText())
    }

    @Test
    fun `allow and essential rules are allow rules`() {
        val adapter = SamsungBrowserAdapter()
        val rules = listOf(
            SharedBrowserRule(id = "ex", type = BrowserRuleType.DOMAIN_EXCEPTION, host = "allowed.example"),
            SharedBrowserRule(id = "ess", type = BrowserRuleType.ESSENTIAL_ALLOW, host = "pay.example", essential = true)
        )
        val result = adapter.compile(ruleSet("v1", rules))
        assertTrue(result.rules.all { it.rule.startsWith("@@||") })
    }

    @Test
    fun `unsupported resource and cosmetic rules are reported`() {
        val adapter = SamsungBrowserAdapter()
        val rules = listOf(
            SharedBrowserRule(
                id = "resource",
                type = BrowserRuleType.DOMAIN,
                host = "ads.example",
                resourceTypes = setOf(BrowserResourceType.SCRIPT)
            ),
            SharedBrowserRule(id = "path", type = BrowserRuleType.URL_PATH, host = "ads.example", urlPathFragment = "/a.js")
        )
        val result = adapter.compile(ruleSet("v1", rules))
        assertTrue(result.rules.isEmpty())
        assertEquals(2, result.unsupported.size)
    }

    @Test
    fun `provenance and stable id survive compilation`() {
        val provenance = AdBlockProvenance(
            source = AdRuleSource.FILTER_LIST,
            sourceListId = "list_1",
            sourceListTitle = "List One",
            matchedRuleDomain = "ads.example"
        )
        val rule = SharedBrowserRule(id = "", type = BrowserRuleType.DOMAIN, host = "ads.example", sourceListId = "list_1", provenance = provenance)
        val adapter = SamsungBrowserAdapter()
        val result = adapter.compile(ruleSet("v1", listOf(rule)))
        val compiled = result.rules.single()
        assertEquals("DOMAIN|BLOCK|ads.example||list_1", compiled.id)
        assertEquals(provenance, compiled.provenance)
    }

    @Test
    fun `invalid output is rejected and last known good preserved`() {
        val adapter = SamsungBrowserAdapter()
        val goodRule = SharedBrowserRule(id = "good", type = BrowserRuleType.DOMAIN, host = "good.example")
        val goodResult = adapter.compile(ruleSet("v1", listOf(goodRule)))
        assertTrue(adapter.applyRuleSet(ruleSet("v1", listOf(goodRule)), goodResult).success)
        val badResult = goodResult.copy(rules = goodResult.rules.map { it.copy(rule = "||*.example^") })
        val failed = adapter.applyRuleSet(ruleSet("v2", listOf(goodRule)), badResult)
        assertFalse(failed.success)
        assertEquals("v1", adapter.currentRuleSetVersion())
        assertEquals("||good.example^", adapter.exportedFilterText())
    }

    @Test
    fun `update failure preserves last known good`() {
        val adapter = SamsungBrowserAdapter()
        val goodRule = SharedBrowserRule(id = "good", type = BrowserRuleType.DOMAIN, host = "good.example")
        val goodResult = adapter.compile(ruleSet("v1", listOf(goodRule)))
        adapter.applyRuleSet(ruleSet("v1", listOf(goodRule)), goodResult)
        val invalidResult = goodResult.copy(rules = emptyList(), unsupported = goodResult.unsupported)
        // Force invalid by malformed rule
        val malformed = goodResult.copy(rules = listOf(goodResult.rules.single().copy(rule = " ")))
        val failed = adapter.applyRuleSet(ruleSet("v2", listOf(goodRule)), malformed)
        assertFalse(failed.success)
        assertEquals("v1", adapter.currentRuleSetVersion())
        assertEquals("||good.example^", adapter.exportedFilterText())
    }

    @Test
    fun `rollback restores previous version`() {
        val adapter = SamsungBrowserAdapter()
        val rule1 = SharedBrowserRule(id = "r1", type = BrowserRuleType.DOMAIN, host = "one.example")
        val rule2 = SharedBrowserRule(id = "r2", type = BrowserRuleType.DOMAIN, host = "two.example")
        val result1 = adapter.compile(ruleSet("v1", listOf(rule1)))
        val result2 = adapter.compile(ruleSet("v2", listOf(rule2)))
        adapter.applyRuleSet(ruleSet("v1", listOf(rule1)), result1)
        adapter.applyRuleSet(ruleSet("v2", listOf(rule2)), result2)
        val rolled = adapter.rollback("v1")
        assertTrue(rolled.success)
        assertEquals("v1", adapter.currentRuleSetVersion())
        assertEquals("||one.example^", adapter.exportedFilterText())
    }

    @Test
    fun `diagnostics record unsupported and blocked semantics`() {
        BrowserDiagnostics.enabled = true
        val adapter = SamsungBrowserAdapter()
        val rules = listOf(SharedBrowserRule(id = "r1", type = BrowserRuleType.DOMAIN, host = "ads.example"))
        val result = adapter.compile(ruleSet("v1", rules))
        adapter.applyRuleSet(ruleSet("v1", rules), result)
        val events = BrowserDiagnosticsHub.snapshot()
        assertTrue(events.any { it.type == BrowserDiagnosticEventType.BLOCKED })
        assertEquals(BrowserTarget.SAMSUNG_INTERNET, events.first().browser)
        assertEquals(1, events.first().adapterVersion)
    }

    @Test
    fun `no broadening occurs`() {
        val adapter = SamsungBrowserAdapter()
        val rule = SharedBrowserRule(id = "r1", type = BrowserRuleType.DOMAIN, host = "ads.example")
        val result = adapter.compile(ruleSet("v1", listOf(rule)))
        assertFalse(result.rules.single().rule.contains("*"))
    }
}