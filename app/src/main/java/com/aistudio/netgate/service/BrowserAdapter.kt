package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.BrowserCapabilities
import com.aistudio.netgate.data.model.BrowserRuleCompilationResult
import com.aistudio.netgate.data.model.BrowserRuleUpdateResult
import com.aistudio.netgate.data.model.BrowserTarget
import com.aistudio.netgate.data.model.SharedBrowserRuleSet

/**
 * Small, versioned contract for optional browser integrations.
 *
 * Browser-specific code stays behind this interface. It does not change VPN
 * enforcement or policy precedence.
 */
interface BrowserAdapter {
    val target: BrowserTarget
    val interfaceVersion: Int

    fun capabilities(): BrowserCapabilities

    fun currentRuleSetVersion(): String?

    fun compile(rules: SharedBrowserRuleSet): BrowserRuleCompilationResult =
        BrowserRuleCompiler.compile(rules.rules, target)

    fun applyRuleSet(
        ruleSet: SharedBrowserRuleSet,
        result: BrowserRuleCompilationResult
    ): BrowserRuleUpdateResult

    fun rollback(previousVersion: String?): BrowserRuleUpdateResult

    fun reportUnsupported(result: BrowserRuleCompilationResult)
}