package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyPolicyOverrides
import com.aistudio.netgate.data.model.FamilyPolicyResolver
import com.aistudio.netgate.data.model.FamilyPolicyValidator
import com.aistudio.netgate.data.model.FamilyProtectionPolicy
import com.aistudio.netgate.data.model.FamilyProviderRegistry
import com.aistudio.netgate.data.model.ResolvedFamilyPolicy
import com.aistudio.netgate.data.model.SafeSearchMode
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor
import com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor.classifyFamilyAdultContentFiltering
import com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor.classifyFamilyPolicyValidation
import com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor.classifyFamilyReadiness
import com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor.classifyFamilySafeSearchResolution
import com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor.classifyFamilyYoutubeRestriction
import com.aistudio.netgate.testcenter.runtime.runProtectionTestScenario
import com.aistudio.netgate.ui.FamilyProtectionUiState
import com.aistudio.netgate.ui.ProtectionTestEvidenceType
import com.aistudio.netgate.ui.ProtectionTestResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtectionTestFamilyExecutorTest {

    private fun resolvedState(
        profile: SmartProtectionProfile = SmartProtectionProfile.FAMILY_SAFE,
        overrides: FamilyPolicyOverrides = FamilyPolicyOverrides(),
        isLoading: Boolean = false,
        errorMessage: String? = null,
        draft: FamilyProtectionPolicy? = null
    ): FamilyProtectionUiState = FamilyProtectionUiState(
        activeProfileId = profile.name,
        resolvedPolicy = FamilyPolicyResolver.resolveForProfile(profile.name, null, overrides).getOrThrow(),
        draftPolicy = draft,
        isLoading = isLoading,
        errorMessage = errorMessage
    )

    private fun validFamilyPolicy(): FamilyProtectionPolicy = FamilyProtectionPolicy(
        profileId = SmartProtectionProfile.FAMILY_SAFE.name,
        safeSearchEnabled = true,
        safeSearchMode = SafeSearchMode.STRICT,
        youtubeRestrictionMode = YouTubeRestrictedMode.MODERATE,
        enabledProviderIds = FamilyProviderRegistry.DEFAULT_ENABLED_PROVIDER_IDS
    )

    @Test
    fun `family policy validation accepts valid input and rejects invalid configurations`() {
        val state = ProtectionTestExecutor.execute(ProtectionTestExecutor.FAMILY_POLICY_VALIDATION)
        assertEquals(ProtectionTestResult.PASSED, state.result)
        val observed = state.actualObservation.orEmpty()
        assertTrue(observed.contains("valid=accepted"))
        assertTrue(observed.contains("validProfile=FAMILY_SAFE"))
        assertTrue(observed.contains("validSafeSearch=STRICT"))
        assertTrue(observed.contains("validYoutube=MODERATE"))
        assertTrue(observed.contains("invalidRejected=11/11"))
        assertTrue(observed.contains("storedInvalid=STORED_POLICY_INVALID_DEFAULTED"))
        assertTrue(observed.contains("storedProfile=BALANCED"))
        assertTrue(observed.contains("storedSafeSearch=OFF"))
        assertTrue(observed.contains("invalidProfile=rejected"))

        val valid = FamilyPolicyValidator.validate(validFamilyPolicy())
        val storedResolved = FamilyPolicyResolver.resolveForProfile(SmartProtectionProfile.BALANCED.name)
        val failedResolved = Result.failure<ResolvedFamilyPolicy>(IllegalArgumentException("synthetic failure"))
        val failedValid = Result.failure<FamilyProtectionPolicy>(IllegalArgumentException("synthetic failure"))

        // An invalid configuration that was accepted must fail the check.
        val acceptedInvalid = classifyFamilyPolicyValidation(
            valid = valid,
            invalid = listOf("acceptedInvalid" to valid),
            storedInvalidResolved = storedResolved,
            invalidProfileResolved = failedResolved
        )
        assertEquals(ProtectionTestResult.FAILED, acceptedInvalid.result)
        assertTrue(acceptedInvalid.reason.orEmpty().contains("acceptedInvalid"))

        // A valid policy that was rejected must fail the check.
        val rejectedValid = classifyFamilyPolicyValidation(
            valid = failedValid,
            invalid = listOf("profile" to failedValid),
            storedInvalidResolved = storedResolved,
            invalidProfileResolved = failedResolved
        )
        assertEquals(ProtectionTestResult.FAILED, rejectedValid.result)

        // Missing default fallback must fail the check.
        val missingFallback = classifyFamilyPolicyValidation(
            valid = valid,
            invalid = listOf("profile" to failedValid),
            storedInvalidResolved = failedResolved,
            invalidProfileResolved = failedResolved
        )
        assertEquals(ProtectionTestResult.FAILED, missingFallback.result)

        // An unknown profile that resolves must fail the check.
        val acceptedProfile = classifyFamilyPolicyValidation(
            valid = valid,
            invalid = listOf("profile" to failedValid),
            storedInvalidResolved = storedResolved,
            invalidProfileResolved = storedResolved
        )
        assertEquals(ProtectionTestResult.FAILED, acceptedProfile.result)
    }

    @Test
    fun `safe search resolution selects verified aliases and keeps conflicts fail open`() {
        val state = ProtectionTestExecutor.execute(ProtectionTestExecutor.FAMILY_SAFE_SEARCH)
        assertEquals(ProtectionTestResult.PASSED, state.result)
        val observed = state.actualObservation.orEmpty()
        assertTrue(observed.contains("active.mode=STRICT"))
        assertTrue(observed.contains("active.providers=bing,duckduckgo,google_search"))
        assertTrue(observed.contains("active.google=SELECTED(alias=forcesafesearch.google.com,provider=google_search"))
        assertTrue(observed.contains("active.bing=SELECTED(alias=strict.bing.com,provider=bing"))
        assertTrue(observed.contains("active.duckduckgo=SELECTED(alias=safe.duckduckgo.com,provider=duckduckgo"))
        assertTrue(observed.contains("conflict.active=bing"))
        assertTrue(observed.contains("conflict.google=SKIPPED(state=PROVIDER_EXCLUDED_OR_NOT_SELECTED"))
        assertTrue(observed.contains("conflict.bing=SELECTED(alias=strict.bing.com"))
        assertTrue(observed.contains("noProvider.mode=OFF"))
        assertTrue(observed.contains("noProvider.targets=0"))
        assertTrue(observed.contains("noProvider.decision=SAFE_SEARCH_NO_ACTIVE_PROVIDER"))
        assertTrue(observed.contains("noProvider.google=SKIPPED"))

        val resolved = FamilyPolicyResolver.resolveForProfile(SmartProtectionProfile.FAMILY_SAFE.name)
        val failed = Result.failure<ResolvedFamilyPolicy>(IllegalArgumentException("synthetic failure"))
        val failureState = classifyFamilySafeSearchResolution(failed, resolved, resolved)
        assertEquals(ProtectionTestResult.FAILED, failureState.result)
    }

    @Test
    fun `youtube restriction resolves moderate strict off and excluded cases`() {
        val state = ProtectionTestExecutor.execute(ProtectionTestExecutor.FAMILY_YOUTUBE)
        assertEquals(ProtectionTestResult.PASSED, state.result)
        val observed = state.actualObservation.orEmpty()
        assertTrue(observed.contains("familySafe.mode=MODERATE"))
        assertTrue(observed.contains("familySafe.alias=restrictmoderate.youtube.com"))
        assertTrue(observed.contains("familySafe.rewrite=SELECTED(alias=restrictmoderate.youtube.com,provider=youtube,label=YouTube Moderate"))
        assertTrue(observed.contains("strict.mode=STRICT"))
        assertTrue(observed.contains("strict.alias=restrict.youtube.com"))
        assertTrue(observed.contains("strict.rewrite=SELECTED(alias=restrict.youtube.com,provider=youtube,label=YouTube Strict (Kids Safe)"))
        assertTrue(observed.contains("off.mode=OFF"))
        assertTrue(observed.contains("off.target=-"))
        assertTrue(observed.contains("off.rewrite=SKIPPED(state=-"))
        assertTrue(observed.contains("excluded.mode=OFF"))
        assertTrue(observed.contains("excluded.active=google_search"))
        assertTrue(observed.contains("excluded.rewrite=SKIPPED(state=PROVIDER_EXCLUDED_OR_NOT_SELECTED"))

        val resolved = FamilyPolicyResolver.resolveForProfile(SmartProtectionProfile.BALANCED.name)
        val failed = Result.failure<ResolvedFamilyPolicy>(IllegalArgumentException("synthetic failure"))
        val failureState = classifyFamilyYoutubeRestriction(failed, resolved, resolved, resolved)
        assertEquals(ProtectionTestResult.FAILED, failureState.result)
    }

    @Test
    fun `adult content filtering blocks selected list allows family exception and fails open for missing evidence`() {
        val state = ProtectionTestExecutor.execute(ProtectionTestExecutor.FAMILY_ADULT_CONTENT)
        assertEquals(ProtectionTestResult.PASSED, state.result)
        val observed = state.actualObservation.orEmpty()
        assertTrue(observed.contains("blocked=BLOCK category=ADULT_CONTENT source=FILTER_LIST listId=netapi_adult_strict matchedRule=adult.synthetic-family.test"))
        assertTrue(observed.contains("excepted=EXCEPTION_ALLOWED exceptionDomain=allowed.synthetic-family.test"))
        assertTrue(observed.contains("unselected=RULE_NOT_SELECTED"))
        assertTrue(observed.contains("matcherMissing=MATCHER_UNAVAILABLE"))
        assertTrue(observed.contains("listMissing=LIST_EVIDENCE_UNAVAILABLE"))
        assertTrue(observed.contains("incompleteLoad=LIST_EVIDENCE_UNAVAILABLE"))
        assertTrue(observed.contains("noMatch=NO_RULE_MATCH"))
        assertTrue(observed.contains("emptyConfig=ADULT_FILTER_DISABLED_MISSING_FILTER_LIST"))
        assertTrue(observed.contains("disabledEval=DISABLED"))
        assertTrue(observed.contains("nonAdultListRejected=true"))

        val active = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            overrides = FamilyPolicyOverrides(
                adultContentFiltering = AdultContentFilteringConfig(
                    isEnabled = true,
                    mode = AdultContentFilterMode.FILTER,
                    filterListIds = setOf("netapi_adult_strict")
                ),
                exceptions = FamilyPolicyExceptions(
                    allowedDomains = setOf("allowed.synthetic-family.test")
                )
            )
        )
        val empty = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            overrides = FamilyPolicyOverrides(
                adultContentFiltering = AdultContentFilteringConfig(
                    isEnabled = true,
                    mode = AdultContentFilterMode.FILTER,
                    filterListIds = emptySet()
                )
            )
        )
        val failed = Result.failure<ResolvedFamilyPolicy>(IllegalArgumentException("synthetic failure"))
        val acceptedNonAdult = classifyFamilyAdultContentFiltering(
            active,
            empty,
            FamilyPolicyValidator.validate(validFamilyPolicy())
        )
        assertEquals(ProtectionTestResult.FAILED, acceptedNonAdult.result)
        assertTrue(acceptedNonAdult.reason.orEmpty().contains("non-adult"))
        val nonAdultFailure = classifyFamilyAdultContentFiltering(active, failed, acceptedNonAdult.let { Result.failure(IllegalArgumentException("x")) })
        assertEquals(ProtectionTestResult.FAILED, nonAdultFailure.result)
        val resolutionFailure = classifyFamilyAdultContentFiltering(failed, empty, Result.failure(IllegalArgumentException("x")))
        assertEquals(ProtectionTestResult.FAILED, resolutionFailure.result)
    }

    @Test
    fun `current family policy readiness uses resolved runtime state and does not pass unknown states`() {
        val passed = ProtectionTestExecutor.execute(
            ProtectionTestExecutor.FAMILY_READINESS,
            resolvedState(SmartProtectionProfile.FAMILY_SAFE)
        )
        assertEquals(ProtectionTestResult.PASSED, passed.result)
        val observed = passed.actualObservation.orEmpty()
        assertTrue(observed.contains("state=loaded"))
        assertTrue(observed.contains("activeProfile=FAMILY_SAFE"))
        assertTrue(observed.contains("profile=FAMILY_SAFE"))
        assertTrue(observed.contains("safeSearch=STRICT"))
        assertTrue(observed.contains("youtube=MODERATE"))
        assertTrue(observed.contains("adult=OFF"))
        assertTrue(observed.contains("draft=none"))
        assertTrue(observed.contains("error=none"))
        assertEquals(ProtectionTestEvidenceType.CONFIGURATION_READINESS, passed.evidence.type)
        assertEquals(EnforcementOutcome.NOT_APPLICABLE, passed.evidence.enforcementOutcome)
        assertFalse(passed.evidence.isSynthetic)
        assertFalse(passed.evidence.independentConfirmationValidated)
        assertFalse(passed.evidence.establishesConfirmedPrevention)
        assertTrue(passed.evidence.cannotEstablish.contains("does not prove"))
        assertTrue(passed.evidence.explanation.orEmpty().contains("does not send traffic"))

        // Missing, loading, and errored state must stay inconclusive.
        for (state in listOf(
            classifyFamilyReadiness(null),
            classifyFamilyReadiness(resolvedState(isLoading = true)),
            classifyFamilyReadiness(resolvedState(errorMessage = "synthetic error"))
        )) {
            assertEquals(ProtectionTestResult.INCONCLUSIVE, state.result)
            assertEquals(ProtectionTestEvidenceType.CONFIGURATION_READINESS, state.evidence.type)
            assertEquals(EnforcementOutcome.NOT_APPLICABLE, state.evidence.enforcementOutcome)
            assertFalse(state.evidence.establishesConfirmedPrevention)
        }

        // A pending draft does not change the current resolved readiness result.
        val withDraft = classifyFamilyReadiness(
            resolvedState(
                profile = SmartProtectionProfile.FAMILY_SAFE,
                draft = validFamilyPolicy().copy(profileId = SmartProtectionProfile.FAMILY_SAFE.name)
            )
        )
        assertEquals(ProtectionTestResult.PASSED, withDraft.result)
        assertTrue(withDraft.actualObservation.orEmpty().contains("draft=pending"))

        // Resolved policy for another profile must fail.
        val mismatch = FamilyProtectionUiState(
            activeProfileId = SmartProtectionProfile.BALANCED.name,
            resolvedPolicy = FamilyPolicyResolver
                .resolveForProfile(SmartProtectionProfile.FAMILY_SAFE.name)
                .getOrThrow(),
            isLoading = false
        )
        assertEquals(ProtectionTestResult.FAILED, classifyFamilyReadiness(mismatch).result)

        // An invalid effective policy must fail.
        val invalidPolicy = resolvedState(SmartProtectionProfile.BALANCED)
        val invalidResolved = invalidPolicy.resolvedPolicy!!
        val broken = invalidPolicy.copy(
            resolvedPolicy = invalidResolved.copy(
                effectivePolicy = invalidResolved.effectivePolicy.copy(
                    safeSearchEnabled = true,
                    safeSearchMode = SafeSearchMode.OFF
                )
            )
        )
        assertEquals(ProtectionTestResult.FAILED, classifyFamilyReadiness(broken).result)

        // A mode without matching targets must fail.
        val inconsistent = invalidPolicy.copy(
            resolvedPolicy = invalidResolved.copy(
                safeSearchMode = SafeSearchMode.STRICT,
                safeSearchTargets = emptyList()
            )
        )
        assertEquals(ProtectionTestResult.FAILED, classifyFamilyReadiness(inconsistent).result)

        // The default runner passes the current family state through.
        val viaRunner = runBlocking {
            runProtectionTestScenario(
                ProtectionTestExecutor.FAMILY_READINESS,
                resolvedState(SmartProtectionProfile.FAMILY_SAFE)
            )
        }
        assertEquals(ProtectionTestResult.PASSED, viaRunner.result)
    }

    @Test
    fun `family checks carry accurate evidence and repeat deterministically`() {
        val syntheticIds = listOf(
            ProtectionTestExecutor.FAMILY_POLICY_VALIDATION,
            ProtectionTestExecutor.FAMILY_SAFE_SEARCH,
            ProtectionTestExecutor.FAMILY_YOUTUBE,
            ProtectionTestExecutor.FAMILY_ADULT_CONTENT
        )
        for (id in syntheticIds) {
            val first = ProtectionTestExecutor.execute(id)
            val second = ProtectionTestExecutor.execute(id)
            assertEquals(first.result, second.result)
            assertEquals(first.actualObservation, second.actualObservation)
            assertEquals(first.evidence, second.evidence)
            assertEquals(ProtectionTestResult.PASSED, first.result)
            assertEquals(ProtectionTestEvidenceType.SYNTHETIC_DECISION, first.evidence.type)
            assertTrue(first.evidence.isSynthetic)
            assertEquals(EnforcementOutcome.DECISION_ONLY, first.evidence.enforcementOutcome)
            assertFalse(first.evidence.independentConfirmationValidated)
            assertFalse(first.evidence.establishesConfirmedPrevention)
            assertTrue(first.evidence.cannotEstablish.contains("does not prove"))
            assertTrue(first.evidence.explanation.orEmpty().contains("Synthetic"))
            assertTrue(first.evidence.collected.startsWith("Observed "))
        }
        val readinessInput = resolvedState(SmartProtectionProfile.BALANCED)
        val first = ProtectionTestExecutor.execute(ProtectionTestExecutor.FAMILY_READINESS, readinessInput)
        val second = ProtectionTestExecutor.execute(ProtectionTestExecutor.FAMILY_READINESS, readinessInput)
        assertEquals(first.result, second.result)
        assertEquals(first.actualObservation, second.actualObservation)
        assertEquals(first.evidence, second.evidence)
        assertEquals(ProtectionTestResult.PASSED, first.result)
        assertEquals(ProtectionTestEvidenceType.CONFIGURATION_READINESS, first.evidence.type)
    }

    @Test
    fun `old placeholder family id and live per-app attribution remain unsupported`() {
        for (id in listOf("family_protection", "per_app_attribution")) {
            assertFalse(id, ProtectionTestExecutor.isExecutable(id))
            val state = ProtectionTestExecutor.execute(id)
            assertEquals(ProtectionTestResult.UNSUPPORTED, state.result)
            assertNull(state.actualObservation)
        }
    }

    @Test
    fun `adult content filter mode changes are driven by production resolver decisions`() {
        val resolved = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.FAMILY_SAFE.name,
            overrides = FamilyPolicyOverrides(
                adultContentFiltering = AdultContentFilteringConfig(
                    isEnabled = true,
                    mode = AdultContentFilterMode.FILTER,
                    filterListIds = setOf("netapi_adult_strict")
                ),
                exceptions = FamilyPolicyExceptions(excludedProviderIds = setOf(FamilyProviderRegistry.BING_ID))
            )
        ).getOrThrow()
        assertEquals(AdultContentFilterMode.FILTER, resolved.adultContentFiltering.mode)
        assertTrue(resolved.adultContentFiltering.isEnabled)
        assertEquals(setOf("netapi_adult_strict"), resolved.adultContentFiltering.filterListIds)
        assertEquals(setOf(FamilyProviderRegistry.BING_ID), resolved.excludedProviderIds)
        assertEquals(
            "restrictmoderate.youtube.com",
            resolved.youtubeTarget?.alias
        )
        assertEquals(YouTubeRestrictedMode.MODERATE, resolved.youtubeRestrictionMode)
    }
}
