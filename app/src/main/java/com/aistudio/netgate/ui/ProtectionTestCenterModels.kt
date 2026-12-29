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
    CONFIGURATION_READINESS,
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

/** Session-only outcome of one test run. Never persisted. */
data class ProtectionTestRunState(
    val result: ProtectionTestResult = ProtectionTestResult.NOT_RUN,
    val actualObservation: String? = null,
    val reason: String? = null,
    val evidence: ProtectionTestEvidence = ProtectionTestEvidence()
)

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
    ProtectionTestEvidenceType.CONFIGURATION_READINESS -> "Configuration readiness"
    ProtectionTestEvidenceType.LOCAL_WRITE_ACCEPTED -> "Local write accepted"
    ProtectionTestEvidenceType.LOCAL_WRITE_FAILED -> "Local write failed"
    ProtectionTestEvidenceType.LIVE_OBSERVATION -> "Live observation"
    ProtectionTestEvidenceType.INDEPENDENT_CONFIRMATION -> "Independent confirmation"
    ProtectionTestEvidenceType.NOT_APPLICABLE -> "Not applicable"
}

fun protectionTestEvidenceNote(evidence: ProtectionTestEvidence): String = when (evidence.type) {
    ProtectionTestEvidenceType.SYNTHETIC_DECISION,
    ProtectionTestEvidenceType.SYNTHETIC_PARSER -> "Synthetic inputs only. This is not a live protection test."
    ProtectionTestEvidenceType.CONFIGURATION_READINESS -> "Current configuration only. This does not prove live service enforcement or network prevention."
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

private const val SYNTHETIC_POLICY_LIMITATION =
    "Synthetic policy check only. No network traffic is sent. A BLOCKED decision is not confirmed prevention."

private val protectionTestCatalog: List<ProtectionTestScenario> = listOf(
    ProtectionTestScenario(
        id = "synthetic_domain_block_match",
        category = "Ad and tracker blocking",
        title = "Synthetic domain block matching",
        description = "Evaluates a fixed reserved synthetic hostname against a controlled production policy snapshot.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "The policy engine returns BLOCKED from the synthetic website block rule.",
        limitation = SYNTHETIC_POLICY_LIMITATION,
        executable = true
    ),
    ProtectionTestScenario(
        id = "synthetic_allow_block_precedence",
        category = "Ad and tracker blocking",
        title = "Synthetic allow and block precedence",
        description = "Evaluates conflicting allow and block rules for synthetic domains through the production policy engine.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "A more-specific block rule wins; on an exact same-domain tie, allow wins.",
        limitation = SYNTHETIC_POLICY_LIMITATION,
        executable = true
    ),
    ProtectionTestScenario(
        id = "synthetic_essential_passthrough",
        category = "Ad and tracker blocking",
        title = "Synthetic essential passthrough",
        description = "Evaluates an essential passthrough host against a synthetic block snapshot using the production policy engine.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "Essential passthrough returns ALLOWED even when the host is in the synthetic block set.",
        limitation = SYNTHETIC_POLICY_LIMITATION,
        executable = true
    ),
    ProtectionTestScenario(
        id = "synthetic_filter_list_match",
        category = "Custom rules and filter lists",
        title = "Synthetic filter-list matching",
        description = "Matches a reserved synthetic hostname against a minimal controlled filter-list matcher snapshot.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "The production matcher returns BLOCKED with the synthetic list provenance.",
        limitation = "Synthetic matcher check only. Real filter lists are not read, changed, or downloaded.",
        executable = true
    ),
    ProtectionTestScenario(
        id = "synthetic_global_custom_rule",
        category = "Custom rules and filter lists",
        title = "Synthetic global custom rule",
        description = "Evaluates a controlled global custom block rule through the production policy engine.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "The policy engine returns BLOCKED with GLOBAL custom-rule provenance.",
        limitation = SYNTHETIC_POLICY_LIMITATION,
        executable = true
    ),
    ProtectionTestScenario(
        id = "synthetic_app_attribution_failsafe",
        category = "Per-app protection",
        title = "Synthetic app attribution fail-safe",
        description = "Checks that a synthetic app-scoped rule applies only with EXACT synthetic attribution.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "Non-EXACT attribution does not apply the app rule; synthetic EXACT attribution does.",
        limitation = "Synthetic attribution only. This does not verify live OS traffic attribution.",
        executable = true
    ),
    ProtectionTestScenario(
        id = "synthetic_dns_parser",
        category = "DNS protection",
        title = "Synthetic DNS query parsing",
        description = "Parses fixed synthetic IPv4 and IPv6 UDP/53 query packets with the production DNS parser.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "The production parser extracts the expected domain, query type, address family, and port fields.",
        limitation = "Synthetic packet bytes only. No DNS query is sent. This is not a live protection test.",
        executable = true
    ),
    ProtectionTestScenario(
        id = "synthetic_dns_block_policy",
        category = "DNS protection",
        title = "Synthetic DNS block decision",
        description = "Runs a fixed synthetic DNS query through the production DNS pipeline with a controlled website block rule.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "The DNS pipeline returns BLOCKED and builds an NXDOMAIN response.",
        limitation = "Synthetic packet bytes only. No query is sent upstream. A BLOCKED decision is not confirmed prevention.",
        executable = true
    ),
    ProtectionTestScenario(
        id = "synthetic_dns_quic_downgrade",
        category = "DNS protection",
        title = "Synthetic DNS QUIC downgrade",
        description = "Runs a fixed synthetic SVCB/HTTPS DNS query through the production DNS pipeline with QUIC downgrade enabled.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "The DNS pipeline returns a QUIC downgrade outcome and builds a NODATA response.",
        limitation = "Synthetic packet bytes only. A local response decision is not proof of live QUIC behavior.",
        executable = true
    ),
    ProtectionTestScenario(
        id = "synthetic_dns_fail_open",
        category = "DNS protection",
        title = "Synthetic malformed DNS fail-open",
        description = "Passes fixed malformed DNS packets to the production parser to check that unsupported input is rejected.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "The production parser rejects every malformed packet and returns null so the packet is left alone.",
        limitation = "Synthetic malformed bytes only. Rejection shows parser fail-open behavior, not live-traffic evidence.",
        executable = true
    ),
    ProtectionTestScenario(
        id = "synthetic_sni_block_match",
        category = "SNI protection",
        title = "Synthetic TLS SNI block match",
        description = "Inspects a fixed synthetic TLS ClientHello with the production SNI inspector and a controlled blocking snapshot.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "The SNI inspector extracts the synthetic host and returns BLOCKED with filter-list provenance.",
        limitation = "Synthetic ClientHello bytes only. No connection is opened. A BLOCKED decision is not confirmed prevention.",
        executable = true
    ),
    ProtectionTestScenario(
        id = "synthetic_sni_allow_match",
        category = "SNI protection",
        title = "Synthetic TLS SNI exception allow",
        description = "Inspects a fixed synthetic TLS ClientHello with both a synthetic block and filter exception in the production SNI inspector.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "The SNI inspector extracts the synthetic host and the exception allows it.",
        limitation = "Synthetic ClientHello bytes only. No connection is opened. This is not a live protection test.",
        executable = true
    ),
    ProtectionTestScenario(
        id = "synthetic_sni_fail_open",
        category = "SNI protection",
        title = "Synthetic SNI fail-open cases",
        description = "Inspects fixed synthetic absent-SNI, ECH-like, incomplete, fragmented, UDP, and non-TLS inputs with the production SNI inspector.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "The SNI inspector fails open for every unsupported or incomplete input and never blocks it.",
        limitation = "Synthetic packet bytes only. Fail-open decisions are not live-traffic evidence. No TLS interception.",
        executable = true
    ),
    ProtectionTestScenario(
        id = "synthetic_family_policy_validation",
        category = "Family protection",
        title = "Synthetic family policy validation",
        description = "Validates fixed synthetic family policies with the production validator and checks invalid stored-policy fallback with the production resolver.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "The valid policy is accepted, invalid or contradictory configurations are rejected, and an invalid stored policy falls back to profile defaults.",
        limitation = SYNTHETIC_POLICY_LIMITATION,
        executable = true
    ),
    ProtectionTestScenario(
        id = "synthetic_family_safe_search_resolution",
        category = "Family protection",
        title = "Synthetic Safe Search resolution",
        description = "Resolves fixed synthetic Safe Search policies with the production resolver and checks rewrite target selection with the production policy engine.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "Verified search providers resolve to their documented aliases; exclusions, unknown providers, and missing search providers stay off.",
        limitation = "Synthetic policy check only. No DNS query is sent. A rewrite target decision is not live enforcement.",
        executable = true
    ),
    ProtectionTestScenario(
        id = "synthetic_family_youtube_restriction",
        category = "Family protection",
        title = "Synthetic YouTube restriction resolution",
        description = "Resolves fixed synthetic YouTube restriction policies and checks rewrite target selection with the production policy engine.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "Moderate and strict modes resolve to their documented aliases; off and excluded providers select no rewrite.",
        limitation = "Synthetic policy check only. No DNS query is sent. Coverage depends on the live DNS path and is not proven here.",
        executable = true
    ),
    ProtectionTestScenario(
        id = "synthetic_family_adult_content_filtering",
        category = "Family protection",
        title = "Synthetic adult-content filtering",
        description = "Runs fixed synthetic adult-content cases through the production evaluator with a controlled matcher snapshot.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "A selected adult list blocks with provenance, exceptions and incomplete evidence fail open, and empty or non-adult configuration is rejected.",
        limitation = "Synthetic matcher snapshot only. No live traffic is inspected. A policy decision is not confirmed prevention.",
        executable = true
    ),
    ProtectionTestScenario(
        id = "family_policy_readiness",
        category = "Family protection",
        title = "Current family policy readiness",
        description = "Checks the current resolved family protection policy for the active profile against the production validator and resolver invariants.",
        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
        expectedOutcome = "The active profile has a resolved, valid, internally consistent family policy.",
        limitation = "Reads current configuration only. This does not change policy and does not prove live service enforcement or network prevention.",
        executable = true
    ),
    ProtectionTestScenario(
        id = "per_app_attribution",
        category = "Per-app protection",
        title = "Exact attribution check",
        description = "Verifies that app-specific rules apply only when one exact originating app is known.",
        capability = ProtectionTestCapability.REQUIRES_LIVE_TRAFFIC,
        expectedOutcome = "App-specific decision only with exact attribution.",
        limitation = "Needs live traffic with unambiguous OS attribution. No live probe exists."
    )
)

fun buildProtectionTestCenterState(
    state: WebsiteBlockerUiState,
    isFirewallActive: Boolean,
    vpnRuntimeState: VpnRuntimeState?,
    familyProtectionState: FamilyProtectionUiState,
    customAdRules: List<AdCustomRuleEntity>,
    runStates: Map<String, ProtectionTestRunState> = emptyMap(),
    isRunning: Boolean = false,
    runningScenarioId: String? = null,
    progressLabel: String? = null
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

    val scenarios = protectionTestCatalog.map { scenario ->
        val runState = runStates[scenario.id]
        when {
            isRunning && runningScenarioId == scenario.id -> scenario.copy(
                result = ProtectionTestResult.RUNNING,
                actualObservation = null,
                reason = null,
                evidence = ProtectionTestEvidence()
            )
            runState != null -> scenario.copy(
                result = runState.result,
                actualObservation = runState.actualObservation,
                reason = runState.reason,
                evidence = runState.evidence
            )
            else -> scenario
        }
    }

    return ProtectionTestCenterUiState(
        readiness = readiness,
        scenarios = scenarios,
        isRunning = isRunning,
        runningScenarioId = runningScenarioId,
        progressLabel = progressLabel
    )
}
