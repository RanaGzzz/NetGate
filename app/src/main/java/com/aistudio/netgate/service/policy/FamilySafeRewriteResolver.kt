package com.aistudio.netgate.service.policy

import com.aistudio.netgate.data.model.FamilyProviderCapability
import com.aistudio.netgate.data.model.FamilyProviderDefinition
import com.aistudio.netgate.data.model.FamilyProviderRegistry
import com.aistudio.netgate.data.model.ResolvedFamilyPolicy
import com.aistudio.netgate.data.model.SafeSearchMode
import com.aistudio.netgate.data.model.YouTubeRestrictedMode

/**
 * Diagnostic states for the family Safe Search and YouTube rewrite path.
 *
 * POLICY_SELECTED is a pure policy result. REWRITE_ATTEMPTED means a caller started a rewrite.
 * REWRITE_CONFIRMED means the DNS alias answer was built. Proxy traffic can only report
 * REWRITE_ATTEMPTED because the proxy cannot confirm remote content behavior.
 */
enum class FamilyRewriteDiagnosticState {
    POLICY_SELECTED,
    REWRITE_ATTEMPTED,
    REWRITE_CONFIRMED,
    REWRITE_FAILED_FALLBACK,
    PROVIDER_UNSUPPORTED,
    PROVIDER_BEST_EFFORT_INACTIVE,
    PROVIDER_EXCLUDED_OR_NOT_SELECTED,
    EXCEPTION_ALLOWED,
    RULE_ALLOWED,
    ESSENTIAL_PASSTHROUGH
}

/**
 * Bounded, in-memory diagnostics for family Safe Search and YouTube rewrites.
 *
 * Only provider metadata, normalized source hostname, alias, mode, state, and reason are stored.
 * Search terms, full URLs, query strings, and page content are never stored.
 */
data class FamilyRewriteDiagnosticEvent(
    val id: Long = 0L,
    val providerId: String? = null,
    val providerName: String? = null,
    val selectedMode: String = "OFF",
    val sourceHostname: String = "",
    val aliasDomain: String? = null,
    val state: FamilyRewriteDiagnosticState,
    val reason: String,
    val path: String = "DNS",
    val timestampMs: Long = System.currentTimeMillis()
)

object FamilyRewriteDiagnosticsHub {
    const val MAX_EVENTS = 200
    const val MAX_AGE_MS = 24L * 60L * 60L * 1000L

    @Volatile
    var enabled: Boolean = true

    private val idCounter = java.util.concurrent.atomic.AtomicLong(0L)
    private val lock = Any()
    private val events = ArrayDeque<FamilyRewriteDiagnosticEvent>(MAX_EVENTS)

    fun record(
        providerId: String? = null,
        providerName: String? = null,
        selectedMode: String = "OFF",
        sourceHostname: String,
        aliasDomain: String? = null,
        state: FamilyRewriteDiagnosticState,
        reason: String,
        path: String = "DNS"
    ): FamilyRewriteDiagnosticEvent {
        if (!enabled) {
            return FamilyRewriteDiagnosticEvent(
                state = state,
                reason = reason,
                sourceHostname = sourceHostname,
                path = path
            )
        }
        val event = FamilyRewriteDiagnosticEvent(
            id = idCounter.incrementAndGet(),
            providerId = providerId,
            providerName = providerName,
            selectedMode = selectedMode,
            sourceHostname = DomainNormalizer.normalizeHost(sourceHostname),
            aliasDomain = aliasDomain,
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

    fun snapshot(): List<FamilyRewriteDiagnosticEvent> {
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
    }
}

data class FamilyRewriteMatch(
    val providerId: String,
    val providerName: String,
    val selectedMode: String,
    val sourceHostname: String,
    val aliasDomain: String,
    val label: String,
    val decisionReason: String
)

enum class FamilyRewriteMode(val label: String) {
    SAFE_SEARCH_STRICT("Safe Search STRICT"),
    SAFE_SEARCH_OFF("Safe Search OFF"),
    YOUTUBE_MODERATE("YouTube MODERATE"),
    YOUTUBE_STRICT("YouTube STRICT"),
    YOUTUBE_OFF("YouTube OFF")
}

sealed interface FamilyRewriteResolution {
    data class Rewrite(val match: FamilyRewriteMatch) : FamilyRewriteResolution
    data class NoRewrite(
        val providerId: String? = null,
        val providerName: String? = null,
        val selectedMode: String = "OFF",
        val sourceHostname: String = "",
        val state: FamilyRewriteDiagnosticState? = null,
        val reason: String
    ) : FamilyRewriteResolution
    data object None : FamilyRewriteResolution
}

/**
 * Maps explicit, documented provider hostnames to verified aliases from a resolved family policy.
 *
 * Only SUPPORTED providers with a verified mapping can rewrite. BEST_EFFORT, DETECTION_ONLY,
 * UNSUPPORTED, excluded, and not-selected providers never rewrite and return an explicit reason.
 * Site allow rules and essential-service passthrough keep precedence over rewrites.
 */
object FamilySafeRewriteResolver {

    private val VERIFIED_SEARCH_PROVIDER_IDS = listOf(
        FamilyProviderRegistry.GOOGLE_SEARCH_ID,
        FamilyProviderRegistry.BING_ID,
        FamilyProviderRegistry.DUCKDUCKGO_ID
    )

    fun resolve(
        rawHost: String,
        familyPolicy: ResolvedFamilyPolicy,
        isWhitelisted: Boolean = false,
        essentialPassthrough: Boolean = false
    ): FamilyRewriteResolution {
        val host = DomainNormalizer.normalizeHost(rawHost)
        if (host.isEmpty()) return FamilyRewriteResolution.None
        val definition = ownerDefinition(host) ?: return FamilyRewriteResolution.None
        val selectedMode = selectedModeFor(definition, familyPolicy)

        if (host in familyPolicy.allowedExceptionDomains ||
            familyPolicy.allowedExceptionDomains.any { DomainNormalizer.matchesRule(host, it) }
        ) {
            return FamilyRewriteResolution.NoRewrite(
                providerId = definition.id,
                providerName = definition.displayName,
                selectedMode = selectedMode,
                sourceHostname = host,
                state = FamilyRewriteDiagnosticState.EXCEPTION_ALLOWED,
                reason = "Allowed by family policy exception domain"
            )
        }
        if (isWhitelisted) {
            return FamilyRewriteResolution.NoRewrite(
                providerId = definition.id,
                providerName = definition.displayName,
                selectedMode = selectedMode,
                sourceHostname = host,
                state = FamilyRewriteDiagnosticState.RULE_ALLOWED,
                reason = "Allowed by website allow rule"
            )
        }
        if (essentialPassthrough) {
            return FamilyRewriteResolution.NoRewrite(
                providerId = definition.id,
                providerName = definition.displayName,
                selectedMode = selectedMode,
                sourceHostname = host,
                state = FamilyRewriteDiagnosticState.ESSENTIAL_PASSTHROUGH,
                reason = "Allowed by essential-service passthrough"
            )
        }
        if (definition.id in familyPolicy.excludedProviderIds) {
            return FamilyRewriteResolution.NoRewrite(
                providerId = definition.id,
                providerName = definition.displayName,
                selectedMode = selectedMode,
                sourceHostname = host,
                state = FamilyRewriteDiagnosticState.PROVIDER_EXCLUDED_OR_NOT_SELECTED,
                reason = "Provider is excluded by the active family policy"
            )
        }
        if (definition.capability == FamilyProviderCapability.DETECTION_ONLY ||
            definition.capability == FamilyProviderCapability.UNSUPPORTED
        ) {
            return FamilyRewriteResolution.NoRewrite(
                providerId = definition.id,
                providerName = definition.displayName,
                selectedMode = selectedMode,
                sourceHostname = host,
                state = FamilyRewriteDiagnosticState.PROVIDER_UNSUPPORTED,
                reason = "Provider is marked ${definition.capability.name} and cannot rewrite"
            )
        }
        if (definition.capability == FamilyProviderCapability.BEST_EFFORT) {
            return FamilyRewriteResolution.NoRewrite(
                providerId = definition.id,
                providerName = definition.displayName,
                selectedMode = selectedMode,
                sourceHostname = host,
                state = FamilyRewriteDiagnosticState.PROVIDER_BEST_EFFORT_INACTIVE,
                reason = "Best-effort mapping is inactive until independently verified"
            )
        }
        if (definition.id !in familyPolicy.activeProviderIds) {
            return FamilyRewriteResolution.NoRewrite(
                providerId = definition.id,
                providerName = definition.displayName,
                selectedMode = selectedMode,
                sourceHostname = host,
                state = FamilyRewriteDiagnosticState.PROVIDER_EXCLUDED_OR_NOT_SELECTED,
                reason = "Provider is not enabled by the active family policy"
            )
        }

        if (definition.id == FamilyProviderRegistry.YOUTUBE_ID) {
            val mode = familyPolicy.youtubeRestrictionMode
            val target = familyPolicy.youtubeTarget
            if (mode == YouTubeRestrictedMode.OFF || target == null ||
                target.providerId != definition.id || target.isBestEffort ||
                target.capability != FamilyProviderCapability.SUPPORTED
            ) {
                return FamilyRewriteResolution.NoRewrite(
                    providerId = definition.id,
                    providerName = definition.displayName,
                    selectedMode = selectedMode,
                    sourceHostname = host,
                    reason = "No active verified YouTube restriction mapping"
                )
            }
            val alias = definition.youtubeAliasFor(mode)
            if (alias == null || alias != target.alias) {
                return FamilyRewriteResolution.NoRewrite(
                    providerId = definition.id,
                    providerName = definition.displayName,
                    selectedMode = selectedMode,
                    sourceHostname = host,
                    state = FamilyRewriteDiagnosticState.PROVIDER_UNSUPPORTED,
                    reason = "YouTube alias is not a verified registry mapping"
                )
            }
            return FamilyRewriteResolution.Rewrite(
                FamilyRewriteMatch(
                    providerId = definition.id,
                    providerName = definition.displayName,
                    selectedMode = selectedMode,
                    sourceHostname = host,
                    aliasDomain = alias,
                    label = "YouTube ${mode.title}",
                    decisionReason = "Active profile selected verified YouTube ${mode.name} mapping"
                )
            )
        }

        if (definition.id !in VERIFIED_SEARCH_PROVIDER_IDS) {
            return FamilyRewriteResolution.NoRewrite(
                providerId = definition.id,
                providerName = definition.displayName,
                selectedMode = selectedMode,
                sourceHostname = host,
                state = FamilyRewriteDiagnosticState.PROVIDER_UNSUPPORTED,
                reason = "Provider has no verified Safe Search mapping"
            )
        }
        if (familyPolicy.safeSearchMode != SafeSearchMode.STRICT) {
            return FamilyRewriteResolution.NoRewrite(
                providerId = definition.id,
                providerName = definition.displayName,
                selectedMode = selectedMode,
                sourceHostname = host,
                reason = "Safe Search is off in the active family policy"
            )
        }
        val target = familyPolicy.safeSearchTargets.firstOrNull { it.providerId == definition.id }
        val alias = definition.searchAlias
        if (target == null || target.isBestEffort ||
            target.capability != FamilyProviderCapability.SUPPORTED ||
            alias == null || alias != target.alias
        ) {
            return FamilyRewriteResolution.NoRewrite(
                providerId = definition.id,
                providerName = definition.displayName,
                selectedMode = selectedMode,
                sourceHostname = host,
                state = FamilyRewriteDiagnosticState.PROVIDER_UNSUPPORTED,
                reason = "Safe Search mapping is not active and verified"
            )
        }
        val label = when (definition.id) {
            FamilyProviderRegistry.GOOGLE_SEARCH_ID -> "SafeSearch Google"
            FamilyProviderRegistry.BING_ID -> "SafeSearch Bing"
            FamilyProviderRegistry.DUCKDUCKGO_ID -> "SafeSearch DuckDuckGo"
            else -> "SafeSearch ${definition.displayName}"
        }
        return FamilyRewriteResolution.Rewrite(
            FamilyRewriteMatch(
                providerId = definition.id,
                providerName = definition.displayName,
                selectedMode = selectedMode,
                sourceHostname = host,
                aliasDomain = alias,
                label = label,
                decisionReason = "Active profile selected verified Safe Search mapping"
            )
        )
    }

    private fun ownerDefinition(host: String): FamilyProviderDefinition? =
        FamilyProviderRegistry.definitions.firstOrNull { host in it.sourceHosts }

    private fun selectedModeFor(
        definition: FamilyProviderDefinition,
        policy: ResolvedFamilyPolicy
    ): String {
        if (definition.id == FamilyProviderRegistry.YOUTUBE_ID) {
            return when (policy.youtubeRestrictionMode) {
                YouTubeRestrictedMode.MODERATE -> FamilyRewriteMode.YOUTUBE_MODERATE.label
                YouTubeRestrictedMode.STRICT -> FamilyRewriteMode.YOUTUBE_STRICT.label
                YouTubeRestrictedMode.OFF -> FamilyRewriteMode.YOUTUBE_OFF.label
            }
        }
        return when (policy.safeSearchMode) {
            SafeSearchMode.STRICT -> FamilyRewriteMode.SAFE_SEARCH_STRICT.label
            SafeSearchMode.OFF -> FamilyRewriteMode.SAFE_SEARCH_OFF.label
        }
    }
}
