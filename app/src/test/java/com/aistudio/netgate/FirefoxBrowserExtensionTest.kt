package com.aistudio.netgate

import com.aistudio.netgate.data.model.BrowserRuleType
import com.aistudio.netgate.data.model.SharedBrowserRule
import com.aistudio.netgate.data.model.SharedBrowserRuleSet
import com.aistudio.netgate.service.FirefoxBrowserAdapter
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirefoxBrowserExtensionTest {

    private fun ruleSet(version: String, rules: List<SharedBrowserRule>): SharedBrowserRuleSet =
        SharedBrowserRuleSet(version = version, rules = rules)

    @Test
    fun `exported rules json exposes rule property for extension`() {
        val adapter = FirefoxBrowserAdapter()
        val rule = SharedBrowserRule(id = "r1", type = BrowserRuleType.DOMAIN, host = "ads.example")
        val result = adapter.compile(ruleSet("v1", listOf(rule)))
        assertTrue(adapter.applyRuleSet(ruleSet("v1", listOf(rule)), result).success)
        val array = JSONArray(adapter.exportedRulesJson())
        org.junit.Assert.assertEquals(1, array.length())
        assertTrue(array.getJSONObject(0).has("rule"))
        org.junit.Assert.assertEquals("block|ads.example", array.getJSONObject(0).getString("rule"))
    }

    @Test
    fun `firefox manifest declares minimum version and permissions`() {
        val manifest = JSONObject(File("src/main/assets/firefox-extension/manifest.json").readText())
        val gecko = manifest.getJSONObject("browser_specific_settings").getJSONObject("gecko")
        org.junit.Assert.assertEquals("128.0", gecko.getString("strict_min_version"))

        val permissions = manifest.getJSONArray("permissions")
        fun contains(array: JSONArray, value: String): Boolean {
            for (i in 0 until array.length()) {
                if (array.getString(i) == value) return true
            }
            return false
        }
        assertTrue(contains(permissions, "webRequest"))
        assertTrue(contains(permissions, "webRequestBlocking"))
        assertTrue(contains(permissions, "storage"))

        val hosts = manifest.getJSONArray("host_permissions")
        assertTrue(contains(hosts, "<all_urls>"))
    }
}
