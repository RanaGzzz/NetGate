package com.aistudio.netgate.service.policy

import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.ResolvedFamilyPolicy

/**
 * Diagnostic states for family adult-content filtering.
 *
 * These states keep policy selection, matcher availability, rule matching, and actual enforcement
 * separate. They never change enforcement.
 */
enum class AdultFilterDiagnosticState {
    POLICY_ENABLED,
    MATCHER_AVAILABLE,
    RULE_MATCHED,
    BLOCK_ENFORCED,
    EXCEPTION_ALLOWED,
    MATCHER_UNAVAILABLE,
    LIST_EVIDENCE_UNAVAILABLE
}

data class AdultFilterPolicyState(
    val profileId: String? = null,
    val policyEnabled: Boolean = false,
    val mode: AdultContentFilterMode = AdultContentFilterMode.OFF,
    val selectedListIds: List<String> = emptyList()
)

/**
 * One bounded diagnostic event for adult-content filtering.
 *
 * Only normalized hostnames, list metadata, provenance, and outcome states are stored.
 * Full URLs, query strings, search terms, and page content are never recorded.
 */
data class AdultContentFilterDiagnosticEvent(
    val id: Long = 0L,
    val profileId: String = "",
    val policyEnabled: Boolean = true,
    val mode: AdultContentFilterMode = AdultContentFilterMode.FILTER,
    val selectedListIds: List<String> = emptyList(),
    val sourceHostname: String = "",
    val matchedRuleDomain: String = "",
    val sourceListId: String = "",
    val sourceListTitle: String = "",
    val provenanceSource: AdRuleSource? = null,
    val matcherAvailable: Boolean = false,
    val ruleMatched: Boolean = false,
    val blockEnforced: Boolean = false,
    val state: AdultFilterDiagnosticState,
    val reason: String,
    val path: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

object AdultContentFilterDiagnosticsHub {
    const val MAX_EVENTS = 200
    const val MAX_AGE_MS = 24L * 60L * 60L * 1000L

    @Volatile
    var enabled: Boolean = true

    private val idCounter = java.util.concurrent.atomic.AtomicLong(0L)
    private val lock = Any()
    private val events = ArrayDeque<AdultContentFilterDiagnosticEvent>(MAX_EVENTS)

    @Volatile
    private var policyState = AdultFilterPolicyState()

    fun updatePolicy(familyPolicy: ResolvedFamilyPolicy?) {
        val config = familyPolicy?.adultContentFiltering
        val next = AdultFilterPolicyState(
            profileId = familyPolicy?.profileId,
            policyEnabled = config?.mode == AdultContentFilterMode.FILTER && config.isEnabled,
            mode = config?.mode ?: AdultContentFilterMode.OFF,
            selectedListIds = config?.filterListIds?.sorted().orEmpty()
        )
        if (next != policyState) {
            policyState = next
        }
    }

    fun policyState(): AdultFilterPolicyState = policyState

    fun record(
        profileId: String,
        mode: AdultContentFilterMode,
        selectedListIds: List<String>,
        sourceHostname: String,
        state: AdultFilterDiagnosticState,
        reason: String,
        path: String = "",
        matchedRuleDomain: String = "",
        sourceListId: String = "",
        sourceListTitle: String = "",
        provenanceSource: AdRuleSource? = null,
        matcherAvailable: Boolean = false,
        ruleMatched: Boolean = false,
        blockEnforced: Boolean = false
    ): AdultContentFilterDiagnosticEvent {
        if (!enabled) {
            return AdultContentFilterDiagnosticEvent(
                state = state,
                reason = reason,
                sourceHostname = sourceHostname
            )
        }
        val event = AdultContentFilterDiagnosticEvent(
            id = idCounter.incrementAndGet(),
            profileId = profileId,
            policyEnabled = mode == AdultContentFilterMode.FILTER,
            mode = mode,
            selectedListIds = selectedListIds.toList(),
            sourceHostname = DomainNormalizer.normalizeHost(sourceHostname),
            matchedRuleDomain = DomainNormalizer.normalizeHost(matchedRuleDomain),
            sourceListId = sourceListId,
            sourceListTitle = sourceListTitle,
            provenanceSource = provenanceSource,
            matcherAvailable = matcherAvailable,
            ruleMatched = ruleMatched,
            blockEnforced = blockEnforced,
            state = state,
            reason = reason,
            path = path
        )
        val now = System.currentTimeMillis()
        synchronized(lock) {
            while (events.isNotEmpty() && now - events.first().timestampMs > MAX_AGE_MS) {
                events.removeFirst()
            }
            while (events.size >= MAX_EVENTS) {
                events.removeFirst()
            }
            events.addLast(event)
        }
        return event
    }

    fun snapshot(): List<AdultContentFilterDiagnosticEvent> {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            while (events.isNotEmpty() && now - events.first().timestampMs > MAX_AGE_MS) {
                events.removeFirst()
            }
            return events.toList()
        }
    }

    fun clear() {
        synchronized(lock) {
            events.clear()
        }
        policyState = AdultFilterPolicyState()
    }
}

enum class AdultFilterOutcome {
    DISABLED,
    EXCEPTION_ALLOWED,
    MATCHER_UNAVAILABLE,
    LIST_EVIDENCE_UNAVAILABLE,
    NO_RULE_MATCH,
    RULE_NOT_SELECTED,
    BLOCK
}

data class AdultContentFilterResult(
    val outcome: AdultFilterOutcome,
    val profileId: String = "",
    val selectedListIds: List<String> = emptyList(),
    val sourceHostname: String = "",
    val matcherAvailable: Boolean = false,
    val ruleMatched: Boolean = false,
    val matchedRuleDomain: String = "",
    val sourceListId: String = "",
    val sourceListTitle: String = "",
    val provenance: AdBlockProvenance = AdBlockProvenance.UNKNOWN,
    val blockReason: AdBlockReason = AdBlockReason.NONE,
    val filterListName: String = "",
    val reason: String = "",
    val blockDecision: PolicyDecision.Block? = null,
    val matchedExceptionDomain: String = ""
)

/**
 * Deterministic adult-content filtering on top of the existing filter-list matcher.
 *
 * Only explicitly selected filter-list IDs can block. A domain must already be blocked by one of
 * those lists in the existing matcher, with that list as the winning owner/provenance. There are
 * no hostname heuristics, passive-DNS checks, CNAME guesses, IP fallback checks, or AI guesses.
 * Missing mode, missing selected lists, exceptions, or missing matcher evidence fail open.
 */
object AdultContentFilterEvaluator {

    fun isActive(policy: NetworkPolicy): Boolean = isActive(policy.familyPolicy)

    fun isActive(familyPolicy: ResolvedFamilyPolicy?): Boolean {
        val config = familyPolicy?.adultContentFiltering ?: return false
        return config.mode == AdultContentFilterMode.FILTER &&
            config.isEnabled &&
            config.filterListIds.isNotEmpty()
    }

    fun evaluate(
        rawHost: String,
        context: PolicyContext,
        policy: NetworkPolicy
    ): AdultContentFilterResult {
        val host = DomainNormalizer.normalizeHost(rawHost)
        val familyPolicy = policy.familyPolicy
        val config = familyPolicy?.adultContentFiltering
        val profileId = familyPolicy?.profileId.orEmpty()
        val selectedListIds = config?.filterListIds?.sorted().orEmpty()
        if (host.isEmpty() || familyPolicy == null || config == null ||
            !isActive(familyPolicy)
        ) {
            return AdultContentFilterResult(
                outcome = AdultFilterOutcome.DISABLED,
                profileId = profileId,
                selectedListIds = selectedListIds,
                sourceHostname = host
            )
        }

        val matchedExceptionDomain = familyExceptionDomain(host, familyPolicy)
        if (matchedExceptionDomain != null) {
            return AdultContentFilterResult(
                outcome = AdultFilterOutcome.EXCEPTION_ALLOWED,
                profileId = profileId,
                selectedListIds = selectedListIds,
                sourceHostname = host,
                reason = "Allowed by family policy exception domain",
                matchedExceptionDomain = matchedExceptionDomain
            )
        }

        val snapshot = policy.adMatcherSnapshot
        val matcherAvailable = snapshot.totalBlockedCount > 0 || snapshot.adultBlockedDomains.isNotEmpty()
        if (!matcherAvailable) {
            return AdultContentFilterResult(
                outcome = AdultFilterOutcome.MATCHER_UNAVAILABLE,
                profileId = profileId,
                selectedListIds = selectedListIds,
                sourceHostname = host,
                matcherAvailable = false,
                reason = "Filter-list matcher has no loaded evidence; adult filtering fails open"
            )
        }

        val selectedSet = selectedListIds.toSet()
        if (!snapshot.hasAdultListEvidence(selectedSet)) {
            return AdultContentFilterResult(
                outcome = AdultFilterOutcome.LIST_EVIDENCE_UNAVAILABLE,
                profileId = profileId,
                selectedListIds = selectedListIds,
                sourceHostname = host,
                matcherAvailable = true,
                reason = "Selected adult filter lists are not loaded in the matcher; adult filtering fails open"
            )
        }

        val match = snapshot.matchAdultRule(host, context.appPackage)
        if (!match.isBlocked) {
            return AdultContentFilterResult(
                outcome = AdultFilterOutcome.NO_RULE_MATCH,
                profileId = profileId,
                selectedListIds = selectedListIds,
                sourceHostname = host,
                matcherAvailable = true
            )
        }

        val provenance = match.provenance
        val isSelectedFilterList = provenance.source == AdRuleSource.FILTER_LIST &&
            provenance.sourceListId in selectedSet
        if (!isSelectedFilterList) {
            return AdultContentFilterResult(
                outcome = AdultFilterOutcome.RULE_NOT_SELECTED,
                profileId = profileId,
                selectedListIds = selectedListIds,
                sourceHostname = host,
                matcherAvailable = true,
                matchedRuleDomain = match.matchedRuleDomain,
                sourceListId = provenance.sourceListId,
                sourceListTitle = provenance.sourceListTitle,
                provenance = provenance,
                reason = "Matched rule owner is not a selected adult filter list"
            )
        }

        val reason = if (context.isHotspot) "Hotspot Adult Content Filter" else "Adult Content Filter"
        val resolvedReason = if (match.blockReason != AdBlockReason.NONE) {
            match.blockReason
        } else {
            AdBlockReason.ADS
        }
        val listTitle = match.filterListTitle.ifBlank { provenance.sourceListTitle }
        val block = PolicyDecision.Block(
            reason = reason,
            isAdBlock = true,
            category = PolicyDecision.BlockCategory.ADULT_CONTENT,
            filterListName = listTitle,
            blockReason = resolvedReason,
            lookupLatencyMicros = match.latencyMicros,
            provenance = provenance
        )
        return AdultContentFilterResult(
            outcome = AdultFilterOutcome.BLOCK,
            profileId = profileId,
            selectedListIds = selectedListIds,
            sourceHostname = host,
            matcherAvailable = true,
            ruleMatched = true,
            matchedRuleDomain = match.matchedRuleDomain,
            sourceListId = provenance.sourceListId,
            sourceListTitle = listTitle,
            provenance = provenance,
            blockReason = resolvedReason,
            filterListName = listTitle,
            reason = "Matched selected adult filter list ${provenance.sourceListId}",
            blockDecision = block
        )
    }

    private fun familyExceptionDomain(host: String, familyPolicy: ResolvedFamilyPolicy): String? {
        val exceptions = familyPolicy.allowedExceptionDomains
        for (allowed in exceptions) {
            if (host == allowed || DomainNormalizer.matchesRule(host, allowed)) return allowed
        }
        return null
    }
}
