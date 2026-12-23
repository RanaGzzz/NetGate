package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.BrowserCapabilities
import com.aistudio.netgate.data.model.BrowserResourceType
import com.aistudio.netgate.data.model.BrowserRuleAction
import com.aistudio.netgate.data.model.BrowserRuleCompilationIssue
import com.aistudio.netgate.data.model.BrowserRuleCompilationResult
import com.aistudio.netgate.data.model.BrowserRuleType
import com.aistudio.netgate.data.model.BrowserTarget
import com.aistudio.netgate.data.model.CompiledBrowserRule
import com.aistudio.netgate.data.model.SharedBrowserRule

/**
 * Converts NetGate's normalized rules into browser-specific formats.
 *
 * The compiler never changes VPN matching. Unsupported rules are reported
 * instead of being broadened or reinterpreted.
 */
object BrowserRuleCompiler {

    fun compile(
        rules: List<SharedBrowserRule>,
        target: BrowserTarget
    ): BrowserRuleCompilationResult {
        val capabilities = capabilities(target)
        val compiled = mutableListOf<CompiledBrowserRule>()
        val unsupported = mutableListOf<BrowserRuleCompilationIssue>()

        for (rule in rules) {
            val compiledRule = compileRule(rule, target, capabilities)
            if (compiledRule == null) {
                unsupported.add(
                    BrowserRuleCompilationIssue(
                        ruleId = stableId(rule),
                        target = target,
                        reason = unsupportedReason(rule, target, capabilities)
                    )
                )
            } else {
                compiled.add(compiledRule)
            }
        }

        return BrowserRuleCompilationResult(
            target = target,
            rules = compiled,
            unsupported = unsupported,
            limitations = limitations(target, capabilities)
        )
    }

    fun capabilities(target: BrowserTarget): BrowserCapabilities {
        return when (target) {
            BrowserTarget.SAMSUNG_INTERNET -> BrowserCapabilities(
                target = target,
                supportsDomainRules = true,
                supportsExceptionRules = true,
                supportsUrlPathRules = false,
                supportsResourceTypeRules = false,
                supportsCosmeticRules = false
            )

            BrowserTarget.FIREFOX_ANDROID -> BrowserCapabilities(
                target = target,
                supportsDomainRules = true,
                supportsExceptionRules = true,
                supportsUrlPathRules = true,
                supportsResourceTypeRules = true,
                supportsCosmeticRules = false
            )
        }
    }

    private fun compileRule(
        rule: SharedBrowserRule,
        target: BrowserTarget,
        capabilities: BrowserCapabilities
    ): CompiledBrowserRule? {
        val id = stableId(rule)
        val host = rule.host.trim().trimEnd('.').lowercase()
        val path = rule.urlPathFragment.trim()

        if (host.isEmpty() && rule.type != BrowserRuleType.URL_PATH && rule.type != BrowserRuleType.URL_PATH_EXCEPTION) {
            return null
        }

        if (rule.type == BrowserRuleType.URL_PATH || rule.type == BrowserRuleType.URL_PATH_EXCEPTION ||
            rule.type == BrowserRuleType.YOUTUBE_PATH
        ) {
            if (!capabilities.supportsUrlPathRules || path.isEmpty()) return null
            if (rule.resourceTypes.any { it != BrowserResourceType.ANY } && !capabilities.supportsResourceTypeRules) {
                return null
            }
        }

        if (rule.resourceTypes.any { it != BrowserResourceType.ANY } && !capabilities.supportsResourceTypeRules) {
            return null
        }

        return when (target) {
            BrowserTarget.SAMSUNG_INTERNET -> compileSamsung(rule, id, host)
            BrowserTarget.FIREFOX_ANDROID -> compileFirefox(rule, id, host, path)
        }
    }

    private fun compileSamsung(
        rule: SharedBrowserRule,
        id: String,
        host: String
    ): CompiledBrowserRule? {
        val ruleText = when (rule.type) {
            BrowserRuleType.DOMAIN,
            BrowserRuleType.YOUTUBE_DOMAIN -> if (rule.action == BrowserRuleAction.ALLOW || rule.essential) {
                "@@||$host^"
            } else {
                "||$host^"
            }

            BrowserRuleType.DOMAIN_EXCEPTION,
            BrowserRuleType.ESSENTIAL_ALLOW -> "@@||$host^"

            BrowserRuleType.URL_PATH,
            BrowserRuleType.URL_PATH_EXCEPTION,
            BrowserRuleType.YOUTUBE_PATH -> null
        }

        return ruleText?.let {
            CompiledBrowserRule(
                id = id,
                target = BrowserTarget.SAMSUNG_INTERNET,
                syntax = "adblock",
                rule = it,
                provenance = rule.provenance
            )
        }
    }

    private fun compileFirefox(
        rule: SharedBrowserRule,
        id: String,
        host: String,
        path: String
    ): CompiledBrowserRule {
        val action = when {
            rule.action == BrowserRuleAction.ALLOW -> "allow"
            rule.type == BrowserRuleType.DOMAIN_EXCEPTION ||
                rule.type == BrowserRuleType.URL_PATH_EXCEPTION ||
                rule.type == BrowserRuleType.ESSENTIAL_ALLOW -> "allow"
            else -> "block"
        }
        val urlFilter = when (rule.type) {
            BrowserRuleType.URL_PATH,
            BrowserRuleType.URL_PATH_EXCEPTION,
            BrowserRuleType.YOUTUBE_PATH -> if (host.isNotEmpty() && path.isNotEmpty()) {
                if (path.startsWith("/")) "$host$path" else "$host/$path"
            } else {
                path
            }
            else -> host
        }
        val resourceTypes = rule.resourceTypes
            .filter { it != BrowserResourceType.ANY }
            .map { it.name.lowercase() }
        val typeSuffix = if (resourceTypes.isEmpty()) "" else ":" + resourceTypes.joinToString(",")
        return CompiledBrowserRule(
            id = id,
            target = BrowserTarget.FIREFOX_ANDROID,
            syntax = "webrequest",
            rule = "$action|$urlFilter$typeSuffix",
            provenance = rule.provenance
        )
    }

    private fun stableId(rule: SharedBrowserRule): String {
        if (rule.id.isNotBlank()) return rule.id
        val host = rule.host.trim().trimEnd('.').lowercase()
        return listOf(
            rule.type.name,
            rule.action.name,
            host,
            rule.urlPathFragment.trim(),
            rule.sourceListId
        ).joinToString("|")
    }

    private fun unsupportedReason(
        rule: SharedBrowserRule,
        target: BrowserTarget,
        capabilities: BrowserCapabilities
    ): String {
        val host = rule.host.trim()
        return when {
            host.isEmpty() && rule.type != BrowserRuleType.URL_PATH && rule.type != BrowserRuleType.URL_PATH_EXCEPTION ->
                "Missing host."
            rule.type == BrowserRuleType.URL_PATH || rule.type == BrowserRuleType.URL_PATH_EXCEPTION ||
                rule.type == BrowserRuleType.YOUTUBE_PATH ->
                if (!capabilities.supportsUrlPathRules) {
                    "URL path rules are not supported by $target."
                } else if (rule.urlPathFragment.isBlank()) {
                    "Missing URL path fragment."
                } else {
                    "Unsupported by $target."
                }

            rule.resourceTypes.any { it != BrowserResourceType.ANY } && !capabilities.supportsResourceTypeRules ->
                "Resource-type conditions are not supported by $target."
            else -> "Unsupported rule type for $target."
        }
    }

    private fun limitations(target: BrowserTarget, capabilities: BrowserCapabilities): List<String> {
        val result = mutableListOf<String>()
        if (!capabilities.supportsUrlPathRules) {
            result.add("$target does not support URL path rules in this contract.")
        }
        if (!capabilities.supportsResourceTypeRules) {
            result.add("$target does not support resource-type conditions in this contract.")
        }
        if (!capabilities.supportsCosmeticRules) {
            result.add("$target does not support cosmetic rules in this contract.")
        }
        return result
    }
}