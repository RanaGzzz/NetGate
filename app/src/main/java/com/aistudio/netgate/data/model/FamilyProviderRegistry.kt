package com.aistudio.netgate.data.model

enum class FamilyProviderCapability {
    SUPPORTED,
    BEST_EFFORT,
    DETECTION_ONLY,
    UNSUPPORTED
}

enum class FamilyProviderCategory {
    SEARCH,
    VIDEO,
    DIAGNOSTIC,
    UNSUPPORTED
}

data class FamilyProviderValidationMetadata(
    val sourceReference: String,
    val reviewedOn: String,
    val isDocumented: Boolean,
    val notes: String
)

data class FamilyProviderDefinition(
    val id: String,
    val displayName: String,
    val category: FamilyProviderCategory,
    val capability: FamilyProviderCapability,
    val sourceHosts: List<String>,
    val searchAlias: String? = null,
    val youtubeAliases: Map<YouTubeRestrictedMode, String> = emptyMap(),
    val mappingVersion: Int = 1,
    val validation: FamilyProviderValidationMetadata
) {
    val isSelectable: Boolean
        get() = capability == FamilyProviderCapability.SUPPORTED ||
            capability == FamilyProviderCapability.BEST_EFFORT

    val hasEnforcementMapping: Boolean
        get() = searchAlias != null || youtubeAliases.isNotEmpty()

    fun youtubeAliasFor(mode: YouTubeRestrictedMode): String? {
        if (mode == YouTubeRestrictedMode.OFF) return null
        return youtubeAliases[mode]
    }
}

object FamilyProviderRegistry {

    const val REGISTRY_VERSION = 1
    const val GOOGLE_SEARCH_ID = "google_search"
    const val BING_ID = "bing"
    const val DUCKDUCKGO_ID = "duckduckgo"
    const val YOUTUBE_ID = "youtube"
    const val BRAVE_SEARCH_ID = "brave_search"
    const val YANDEX_ID = "yandex"
    const val PIXABAY_ID = "pixabay"
    const val UNLISTED_SEARCH_ID = "unlisted_search_engines"
    const val UNLISTED_VIDEO_ID = "unlisted_video_services"

    val DEFAULT_ENABLED_PROVIDER_IDS: Set<String> = setOf(
        GOOGLE_SEARCH_ID,
        BING_ID,
        DUCKDUCKGO_ID,
        YOUTUBE_ID
    )

    private val REVIEW_DATE = "2026-12-24"

    val definitions: List<FamilyProviderDefinition> = listOf(
        FamilyProviderDefinition(
            id = GOOGLE_SEARCH_ID,
            displayName = "Google Search",
            category = FamilyProviderCategory.SEARCH,
            capability = FamilyProviderCapability.SUPPORTED,
            sourceHosts = listOf("google.com", "www.google.com"),
            searchAlias = "forcesafesearch.google.com",
            mappingVersion = 1,
            validation = FamilyProviderValidationMetadata(
                sourceReference = "https://support.google.com/websearch/answer/186669",
                reviewedOn = REVIEW_DATE,
                isDocumented = true,
                notes = "Google documents mapping google.com and country domains to " +
                    "forcesafesearch.google.com. Phase 6.4 rewrites only the explicitly enumerated " +
                    "hosts google.com and www.google.com."
            )
        ),
        FamilyProviderDefinition(
            id = BING_ID,
            displayName = "Bing",
            category = FamilyProviderCategory.SEARCH,
            capability = FamilyProviderCapability.SUPPORTED,
            sourceHosts = listOf("bing.com", "www.bing.com", "edgeservices.bing.com"),
            searchAlias = "strict.bing.com",
            mappingVersion = 1,
            validation = FamilyProviderValidationMetadata(
                sourceReference = "https://support.microsoft.com/en-us/bing/blocking-explicit-content-with-safesearch",
                reviewedOn = REVIEW_DATE,
                isDocumented = true,
                notes = "Microsoft documents mapping bing.com and edgeservices.bing.com to " +
                    "strict.bing.com for strict network SafeSearch. www.bing.com is kept from the " +
                    "existing NetGate host list."
            )
        ),
        FamilyProviderDefinition(
            id = DUCKDUCKGO_ID,
            displayName = "DuckDuckGo",
            category = FamilyProviderCategory.SEARCH,
            capability = FamilyProviderCapability.SUPPORTED,
            sourceHosts = listOf(
                "duckduckgo.com",
                "www.duckduckgo.com",
                "start.duckduckgo.com",
                "html.duckduckgo.com"
            ),
            searchAlias = "safe.duckduckgo.com",
            mappingVersion = 1,
            validation = FamilyProviderValidationMetadata(
                sourceReference = "https://duckduckgo.com/duckduckgo-help-pages/features/safe-search",
                reviewedOn = REVIEW_DATE,
                isDocumented = true,
                notes = "DuckDuckGo documents mapping duckduckgo.com to safe.duckduckgo.com. " +
                    "The explicit source host list keeps the existing NetGate search hosts."
            )
        ),
        FamilyProviderDefinition(
            id = YOUTUBE_ID,
            displayName = "YouTube",
            category = FamilyProviderCategory.VIDEO,
            capability = FamilyProviderCapability.SUPPORTED,
            sourceHosts = listOf(
                "youtube.com",
                "www.youtube.com",
                "m.youtube.com",
                "youtubei.googleapis.com",
                "youtube.googleapis.com",
                "youtube-nocookie.com",
                "www.youtube-nocookie.com"
            ),
            youtubeAliases = mapOf(
                YouTubeRestrictedMode.MODERATE to "restrictmoderate.youtube.com",
                YouTubeRestrictedMode.STRICT to "restrict.youtube.com"
            ),
            mappingVersion = 1,
            validation = FamilyProviderValidationMetadata(
                sourceReference = "https://support.google.com/a/answer/6214622",
                reviewedOn = REVIEW_DATE,
                isDocumented = true,
                notes = "Google documents DNS CNAME restrictions for youtube.com, m.youtube.com, " +
                    "youtubei.googleapis.com, youtube.googleapis.com, and youtube-nocookie.com. " +
                    "www.youtube.com and www.youtube-nocookie.com stay in the explicit NetGate host list. " +
                    "Coverage depends on the DNS path and is not universal."
            )
        ),
        FamilyProviderDefinition(
            id = BRAVE_SEARCH_ID,
            displayName = "Brave Search",
            category = FamilyProviderCategory.SEARCH,
            capability = FamilyProviderCapability.BEST_EFFORT,
            sourceHosts = listOf("search.brave.com"),
            searchAlias = "safesearch.brave.com",
            mappingVersion = 1,
            validation = FamilyProviderValidationMetadata(
                sourceReference = "https://search.brave.com/help/safesearch",
                reviewedOn = REVIEW_DATE,
                isDocumented = false,
                notes = "Existing NetGate alias is kept as best-effort. " +
                    "Brave provider guidance has changed over time. Validate before enforcement."
            )
        ),
        FamilyProviderDefinition(
            id = YANDEX_ID,
            displayName = "Yandex",
            category = FamilyProviderCategory.SEARCH,
            capability = FamilyProviderCapability.BEST_EFFORT,
            sourceHosts = listOf(
                "yandex.com",
                "www.yandex.com",
                "yandex.ru",
                "www.yandex.ru"
            ),
            searchAlias = "familysearch.yandex.com",
            mappingVersion = 1,
            validation = FamilyProviderValidationMetadata(
                sourceReference = "existing_netgate_mapping",
                reviewedOn = REVIEW_DATE,
                isDocumented = false,
                notes = "Existing NetGate alias is kept as best-effort. " +
                    "No stable official network guarantee is recorded."
            )
        ),
        FamilyProviderDefinition(
            id = PIXABAY_ID,
            displayName = "Pixabay",
            category = FamilyProviderCategory.SEARCH,
            capability = FamilyProviderCapability.BEST_EFFORT,
            sourceHosts = listOf("pixabay.com", "www.pixabay.com"),
            searchAlias = "safesearch.pixabay.com",
            mappingVersion = 1,
            validation = FamilyProviderValidationMetadata(
                sourceReference = "existing_netgate_mapping",
                reviewedOn = REVIEW_DATE,
                isDocumented = false,
                notes = "Existing NetGate alias is kept as best-effort. " +
                    "No stable official network guarantee is recorded."
            )
        ),
        FamilyProviderDefinition(
            id = UNLISTED_SEARCH_ID,
            displayName = "Unlisted search engines",
            category = FamilyProviderCategory.DIAGNOSTIC,
            capability = FamilyProviderCapability.DETECTION_ONLY,
            sourceHosts = emptyList(),
            mappingVersion = 1,
            validation = FamilyProviderValidationMetadata(
                sourceReference = "phase_6_1_capability_matrix",
                reviewedOn = REVIEW_DATE,
                isDocumented = false,
                notes = "No documented search alias is defined. Observation is diagnostic only."
            )
        ),
        FamilyProviderDefinition(
            id = UNLISTED_VIDEO_ID,
            displayName = "Unlisted video services",
            category = FamilyProviderCategory.UNSUPPORTED,
            capability = FamilyProviderCapability.UNSUPPORTED,
            sourceHosts = emptyList(),
            mappingVersion = 1,
            validation = FamilyProviderValidationMetadata(
                sourceReference = "phase_6_1_capability_matrix",
                reviewedOn = REVIEW_DATE,
                isDocumented = false,
                notes = "No documented rootless DNS restriction is defined. Do not rewrite hosts."
            )
        )
    )

    private val definitionsById: Map<String, FamilyProviderDefinition> =
        definitions.associateBy { it.id }

    fun find(id: String): FamilyProviderDefinition? = definitionsById[id]

    fun get(id: String): FamilyProviderDefinition? = find(id)

    fun selectableProviderIds(): Set<String> =
        definitions.filter { it.isSelectable && it.hasEnforcementMapping }.map { it.id }.toSet()

    /**
     * Structural validation for the registry itself. This keeps bad aliases out of the registry
     * without changing runtime enforcement.
     */
    fun validationProblems(): List<String> {
        val problems = mutableListOf<String>()
        if (definitionsById.size != definitions.size) {
            problems += "Provider IDs must be unique"
        }
        if (REGISTRY_VERSION < 1) {
            problems += "Registry version must be positive"
        }
        for (definition in definitions) {
            if (definition.id.isBlank()) problems += "Provider ID must not be blank"
            if (definition.mappingVersion < 1) {
                problems += "${definition.id}: mapping version must be positive"
            }
            if (definition.validation.sourceReference.isBlank()) {
                problems += "${definition.id}: validation source is required"
            }
            if (definition.validation.reviewedOn.isBlank()) {
                problems += "${definition.id}: review date is required"
            }
            if (definition.sourceHosts.distinct().size != definition.sourceHosts.size) {
                problems += "${definition.id}: source hosts must be unique"
            }
            for (host in definition.sourceHosts) {
                if (!FamilyPolicyValidator.isValidCanonicalHostname(host)) {
                    problems += "${definition.id}: invalid source host $host"
                }
            }
            definition.searchAlias?.let { alias ->
                if (!FamilyPolicyValidator.isValidCanonicalHostname(alias)) {
                    problems += "${definition.id}: invalid search alias $alias"
                }
            }
            for ((mode, alias) in definition.youtubeAliases) {
                if (mode == YouTubeRestrictedMode.OFF) {
                    problems += "${definition.id}: OFF must not have a YouTube alias"
                }
                if (!FamilyPolicyValidator.isValidCanonicalHostname(alias)) {
                    problems += "${definition.id}: invalid YouTube alias $alias"
                }
            }
            when (definition.capability) {
                FamilyProviderCapability.SUPPORTED,
                FamilyProviderCapability.BEST_EFFORT -> {
                    if (definition.sourceHosts.isEmpty()) {
                        problems += "${definition.id}: selectable provider needs source hosts"
                    }
                    if (!definition.hasEnforcementMapping) {
                        problems += "${definition.id}: selectable provider needs a safe alias"
                    }
                }
                FamilyProviderCapability.DETECTION_ONLY,
                FamilyProviderCapability.UNSUPPORTED -> {
                    if (definition.hasEnforcementMapping) {
                        problems += "${definition.id}: non-enforcing provider must not define aliases"
                    }
                }
            }
        }
        return problems
    }
}
