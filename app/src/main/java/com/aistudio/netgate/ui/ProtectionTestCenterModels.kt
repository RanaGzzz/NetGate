package com.aistudio.netgate.ui

import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.data.model.SafeSearchMode
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.service.VpnRuntimeState

enum class ProtectionTestCapability {
    RUNNABLE_IN_APP,
    SAFE_SYNTHETIC_ONLY,
    REQUIRES_LIVE_TRAFFIC,
    REQUIRES_VPN_PERMISSION,
    REQUIRES_USER_APPROVAL,
    TEST_HARNESS_ONLY,
    UNSUPPORTED
}

enum class ProtectionTestResult {
    NOT_RUN,
    RUNNING,
    PASSED,
    FAILED,
    INCONCLUSIVE,
    UNSUPPORTED,
    BLOCKED_BY_PRECONDITION,
    CANCELLED,
    ERROR
}

/** What kind of evidence produced a test result. Distinct from [EnforcementOutcome]. */
enum class ProtectionTestEvidenceType {
    SYNTHETIC_DECISION,
    SYNTHETIC_PARSER,
    LOCAL_WRITE_ACCEPTED,
    LOCAL_WRITE_FAILED,
    LIVE_OBSERVATION,
    INDEPENDENT_CONFIRMATION,
    NOT_APPLICABLE
}

/**
 * Bounded, non-sensitive explanation of what a test observed.
 * Do not store real browsing history, package names, or sensitive domains here.
 */
data class ProtectionTestEvidence(
    val type: ProtectionTestEvidenceType = ProtectionTestEvidenceType.NOT_APPLICABLE,
    val enforcementOutcome: EnforcementOutcome = EnforcementOutcome.NOT_APPLICABLE,
    val tested: String = "",
    val collected: String = "",
    val canEstablish: String = "",
    val cannotEstablish: String = "",
    val explanation: String? = null,
    val independentConfirmationValidated: Boolean = false
) {
    val isSynthetic: Boolean
        get() = type == ProtectionTestEvidenceType.SYNTHETIC_DECISION ||
            type == ProtectionTestEvidenceType.SYNTHETIC_PARSER

    /**
     * True only for validated independent confirmation. Policy decisions and local
     * write outcomes never establish confirmed remote prevention.
     */
    val establishesConfirmedPrevention: Boolean
        get() = type == ProtectionTestEvidenceType.INDEPENDENT_CONFIRMATION &&
            independentConfirmationValidated &&
            collected.isNotBlank()

    val hasDetails: Boolean
        get() = type != ProtectionTestEvidenceType.NOT_APPLICABLE ||
            tested.isNotBlank() ||
            collected.isNotBlank()
}

fun protectionTestResultLabel(result: ProtectionTestResult): String = when (result) {
    ProtectionTestResult.NOT_RUN -> "Not run"
    ProtectionTestResult.RUNNING -> "Running"
    ProtectionTestResult.PASSED -> "Passed"
    ProtectionTestResult.FAILED -> "Failed"
    ProtectionTestResult.INCONCLUSIVE -> "Inconclusive"
    ProtectionTestResult.UNSUPPORTED -> "Unsupported"
    ProtectionTestResult.BLOCKED_BY_PRECONDITION -> "Blocked by precondition"
    ProtectionTestResult.CANCELLED -> "Cancelled"
    ProtectionTestResult.ERROR -> "Error"
}

fun protectionTestEvidenceLabel(type: ProtectionTestEvidenceType): String = when (type) {
    ProtectionTestEvidenceType.SYNTHETIC_DECISION -> "Synthetic decision"
    ProtectionTestEvidenceType.SYNTHETIC_PARSER -> "Synthetic parser"
    ProtectionTestEvidenceType.LOCAL_WRITE_ACCEPTED -> "Local write accepted"
    ProtectionTestEvidenceType.LOCAL_WRITE_FAILED -> "Local write failed"
    ProtectionTestEvidenceType.LIVE_OBSERVATION -> "Live observation"
    ProtectionTestEvidenceType.INDEPENDENT_CONFIRMATION -> "Independent confirmation"
    ProtectionTestEvidenceType.NOT_APPLICABLE -> "Not applicable"
}

fun protectionTestEvidenceNote(evidence: ProtectionTestEvidence): String = when (evidence.type) {
    ProtectionTestEvidenceType.SYNTHETIC_DECISION,
    ProtectionTestEvidenceType.SYNTHETIC_PARSER -> "Synthetic inputs only. This is not a live protection test."
    ProtectionTestEvidenceType.LOCAL_WRITE_ACCEPTED -> "Local write only. This does not prove remote prevention."
    ProtectionTestEvidenceType.LOCAL_WRITE_FAILED -> "The local write failed. Remote prevention is not confirmed."
    ProtectionTestEvidenceType.LIVE_OBSERVATION -> "Live observation only. This alone does not confirm prevention."
    ProtectionTestEvidenceType.INDEPENDENT_CONFIRMATION -> if (evidence.establishesConfirmedPrevention) {
        "Independently confirmed prevention."
    } else {
        "Independent confirmation was not validated."
    }
    ProtectionTestEvidenceType.NOT_APPLICABLE -> "No applicable evidence was collected."
}

data class ProtectionReadiness(
    val vpnRunning: Boolean = false,
    val adBlockConfigured: Boolean = false,
    val adBlockActive: Boolean = false,
    val filterListsAvailable: Int = 0,
    val filterListsEnabled: Int = 0,
    val familyProtectionConfigured: Boolean = false,
    val customRulesCount: Int = 0,
    val exactAttributionAvailable: Boolean = false
)

data class ProtectionTestScenario(
    val id: String,
    val category: String,
    val title: String,
    val description: String,
    val capability: ProtectionTestCapability,
    val expectedOutcome: String,
    val limitation: String,
    val executable: Boolean = false,
    val result: ProtectionTestResult = ProtectionTestResult.NOT_RUN,
    val actualObservation: String? = null,
    val reason: String? = null,
    val evidence: ProtectionTestEvidence = ProtectionTestEvidence()
)

data class ProtectionTestCenterUiState(
    val readiness: ProtectionReadiness = ProtectionReadiness(),
    val scenarios: List<ProtectionTestScenario> = emptyList(),
    val isRunning: Boolean = false,
    val runningScenarioId: String? = null,
    val progressLabel: String? = null
) {
    val hasRunnableScenarios: Boolean get() = scenarios.any { it.executable }
    val results: List<ProtectionTestScenario> get() = scenarios.filter { it.result != ProtectionTestResult.NOT_RUN }
}

fun buildProtectionTestCenterState(
    state: WebsiteBlockerUiState,
    isFirewallActive: Boolean,
    vpnRuntimeState: VpnRuntimeState?,
    familyProtectionState: FamilyProtectionUiState,
    customAdRules: List<AdCustomRuleEntity>
): ProtectionTestCenterUiState {
    val policy = familyProtectionState.resolvedPolicy?.effectivePolicy
    val familyConfigured = policy != null && (
        policy.safeSearchMode != SafeSearchMode.OFF ||
            policy.youtubeRestrictionMode != YouTubeRestrictedMode.OFF ||
            policy.adultContentFiltering.mode != AdultContentFilterMode.OFF ||
            policy.adultContentFiltering.isEnabled
        )
    val readiness = ProtectionReadiness(
        vpnRunning = vpnRuntimeState?.isServiceRunning == true || isFirewallActive,
        adBlockConfigured = state.isAdBlockerEnabled,
        adBlockActive = isFirewallActive && state.isAdBlockerEnabled,
        filterListsAvailable = state.adFilterLists.size,
        filterListsEnabled = state.adFilterLists.count { it.isEnabled },
        familyProtectionConfigured = familyConfigured,
        customRulesCount = customAdRules.size,
        exactAttributionAvailable = false
    )

    val scenarios = listOf(
        ProtectionTestScenario(
            id = "ad_tracker_policy",
            category = "Ad and tracker blocking",
            title = "Synthetic ad-block policy check",
            description = "Checks a reserved synthetic hostname against the local policy decision path.",
            capability = ProtectionTestCapability.TEST_HARNESS_ONLY,
            expectedOutcome = "A blocked policy decision for the synthetic fixture.",
            limitation = "The controlled scenario lives in test code only. No in-app runner exists yet."
        ),
        ProtectionTestScenario(
            id = "dns_filtering",
            category = "DNS protection",
            title = "Controlled DNS filtering check",
            description = "Compares a synthetic DNS fixture with the production parser and policy helper.",
            capability = ProtectionTestCapability.TEST_HARNESS_ONLY,
            expectedOutcome = "Observed DNS decision matches the synthetic fixture expectation.",
            limitation = "Requires the controlled test harness. Live traffic is not used."
        ),
        ProtectionTestScenario(
            id = "sni_filtering",
            category = "SNI protection",
            title = "Controlled TLS SNI check",
            description = "Uses a synthetic TLS ClientHello fixture and the production SNI parser.",
            capability = ProtectionTestCapability.TEST_HARNESS_ONLY,
            expectedOutcome = "Observed SNI decision matches the synthetic fixture expectation.",
            limitation = "No in-app packet fixture runner. No TLS interception."
        ),
        ProtectionTestScenario(
            id = "family_protection",
            category = "Family protection",
            title = "Family policy decision check",
            description = "Checks Safe Search, YouTube restriction, and Adult Content policy decisions with synthetic inputs.",
            capability = ProtectionTestCapability.TEST_HARNESS_ONLY,
            expectedOutcome = "Policy decision matches the configured family policy.",
            limitation = "Runtime runner is not available. Readiness is shown above from live configuration."
        ),
        ProtectionTestScenario(
            id = "per_app_attribution",
            category = "Per-app protection",
            title = "Exact attribution check",
            description = "Verifies that app-specific rules apply only when one exact originating app is known.",
            capability = ProtectionTestCapability.REQUIRES_LIVE_TRAFFIC,
            expectedOutcome = "App-specific decision only with exact attribution.",
            limitation = "Needs live traffic with unambiguous OS attribution. No live probe exists."
        ),
        ProtectionTestScenario(
            id = "custom_rules_filter_lists",
            category = "Custom rules and filter lists",
            title = "Custom rule and filter-list readiness",
            description = "Checks custom rule configuration and filter-list availability.",
            capability = ProtectionTestCapability.TEST_HARNESS_ONLY,
            expectedOutcome = "Configured rules and lists are present for the active profile.",
            limitation = "Readiness is shown above from live configuration. No in-app rule evaluation test runner exists yet."
        )
    )

    return ProtectionTestCenterUiState(
        readiness = readiness,
        scenarios = scenarios
    )
}
