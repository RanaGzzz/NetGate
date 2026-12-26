package com.aistudio.netgate.ui

import com.aistudio.netgate.diagnostics.DiagnosticEvidenceAvailability
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceCompleteness
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceEvent
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceIntelligence
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceIntelligenceEngine
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceSnapshot
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceSource
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceSourceSnapshot
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceSummaryGenerator
import com.aistudio.netgate.diagnostics.DiagnosticDecision
import com.aistudio.netgate.diagnostics.DiagnosticEnforcementOutcome
import com.aistudio.netgate.diagnostics.DiagnosticExplainabilityAggregate
import com.aistudio.netgate.diagnostics.DiagnosticExplainabilityAggregator
import com.aistudio.netgate.diagnostics.DiagnosticRecommendationEngine
import com.aistudio.netgate.diagnostics.DiagnosticRecommendationId
import com.aistudio.netgate.diagnostics.DiagnosticRecommendationWithholdingReason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import android.os.Looper
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DiagnosticsEvidenceViewModelTest {

    private fun emptySnapshot(collectedAtMs: Long = 12345L): DiagnosticEvidenceSnapshot =
        DiagnosticEvidenceSnapshot(
            collectedAtMs = collectedAtMs,
            sourceSnapshots = listOf(
                DiagnosticEvidenceSourceSnapshot(
                    source = DiagnosticEvidenceSource.ADBLOCK,
                    availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
                    events = emptyList(),
                    status = null,
                    collectionTimestampMs = collectedAtMs,
                    collectionSucceeded = true
                )
            )
        )

    private fun partialSnapshot(): DiagnosticEvidenceSnapshot {
        val event = DiagnosticEvidenceEvent(
            id = 1L,
            timestampMs = 1000L,
            source = DiagnosticEvidenceSource.ADBLOCK,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            domain = "example.com",
            decision = DiagnosticDecision.BLOCKED,
            ruleListIdentity = "",
            provenance = com.aistudio.netgate.data.model.AdBlockProvenance(
                source = com.aistudio.netgate.data.model.AdRuleSource.UNKNOWN
            ),
            completeness = DiagnosticEvidenceCompleteness.PARTIAL,
            enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE
        )
        return DiagnosticEvidenceSnapshot(
            collectedAtMs = 12345L,
            sourceSnapshots = listOf(
                DiagnosticEvidenceSourceSnapshot(
                    source = DiagnosticEvidenceSource.ADBLOCK,
                    availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
                    events = listOf(event),
                    status = null,
                    collectionTimestampMs = 12345L,
                    collectionSucceeded = true
                )
            )
        )
    }

    private fun failedSnapshot(): DiagnosticEvidenceSnapshot =
        DiagnosticEvidenceSnapshot(
            collectedAtMs = 12345L,
            sourceSnapshots = listOf(
                DiagnosticEvidenceSourceSnapshot(
                    source = DiagnosticEvidenceSource.DNS,
                    availability = DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED,
                    events = emptyList(),
                    status = null,
                    collectionTimestampMs = 12345L,
                    collectionSucceeded = false
                )
            )
        )

    private fun statusOnlySnapshot(): DiagnosticEvidenceSnapshot =
        DiagnosticEvidenceSnapshot(
            collectedAtMs = 12345L,
            sourceSnapshots = listOf(
                DiagnosticEvidenceSourceSnapshot(
                    source = DiagnosticEvidenceSource.DNS,
                    availability = DiagnosticEvidenceAvailability.STATUS_ONLY,
                    events = emptyList(),
                    status = null,
                    collectionTimestampMs = 12345L,
                    collectionSucceeded = true
                )
            )
        )

    private fun missingTimestampSnapshot(): DiagnosticEvidenceSnapshot =
        emptySnapshot(collectedAtMs = 0L)

    private fun waitFor(timeoutMs: Long = 10_000L, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return true
            Thread.sleep(10)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        return condition()
    }

    @Test
    fun initialStateIsLoading() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = {
            started.countDown()
            assertTrue(release.await(10, TimeUnit.SECONDS))
            emptySnapshot()
        })
        try {
            assertTrue(started.await(10, TimeUnit.SECONDS))
            assertTrue(vm.state.value.isLoading)
            assertFalse(vm.state.value.hasData)
        } finally {
            release.countDown()
        }
        assertTrue(waitFor { vm.state.value.hasData })
    }

    @Test
    fun successfulCollectionProducesData() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = { emptySnapshot() })
        assertTrue(waitFor { vm.state.value.hasData })
        assertFalse(vm.state.value.isLoading)
        assertFalse(vm.state.value.isRefreshing)
        assertNotNull(vm.state.value.intelligence)
        assertNotNull(vm.state.value.summary)
        assertNull(vm.state.value.error)
    }

    @Test
    fun summaryUsesSnapshotBasedExplainabilityDetails() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = { emptySnapshot() })
        assertTrue(waitFor { vm.state.value.hasData })
        val details = vm.state.value.summary?.details?.joinToString(" ")
        assertNotNull(details)
        assertTrue(details!!.contains("Events with a recorded decision source"))
        assertFalse(details.contains("unavailable (aggregate explainability was not provided)"))
    }

    @Test
    fun refreshRetainsPreviousSummary() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = { emptySnapshot() })
        assertTrue(waitFor { vm.state.value.hasData })
        val firstSummary = vm.state.value.summary
        vm.refresh()
        assertTrue(waitFor { !vm.state.value.isRefreshing })
        assertNotNull(vm.state.value.summary)
        assertEquals(firstSummary?.headline, vm.state.value.summary?.headline)
    }

    @Test
    fun refreshRetainsPreviousDataWhileInFlight() {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var callCount = 0
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = {
            callCount++
            if (callCount == 1) {
                emptySnapshot(collectedAtMs = 111L)
            } else {
                runBlocking {
                    started.complete(Unit)
                    release.await()
                }
                emptySnapshot(collectedAtMs = 222L)
            }
        })
        assertTrue(waitFor { vm.state.value.hasData })
        val snapshotA = vm.state.value.snapshot
        val intelligenceA = vm.state.value.intelligence
        val summaryA = vm.state.value.summary
        assertNotNull(snapshotA)
        assertNotNull(intelligenceA)
        assertNotNull(summaryA)

        try {
            vm.refresh()
            assertTrue(waitFor { started.isCompleted && vm.state.value.isRefreshing })
            assertTrue(vm.state.value.snapshot === snapshotA)
            assertTrue(vm.state.value.intelligence === intelligenceA)
            assertTrue(vm.state.value.summary === summaryA)
            assertTrue(vm.state.value.isRefreshing)
            assertFalse(vm.state.value.isLoading)
            assertNull(vm.state.value.error)
        } finally {
            release.complete(Unit)
        }

        assertTrue(waitFor {
            !vm.state.value.isRefreshing && vm.state.value.snapshot?.collectedAtMs == 222L
        })
        assertTrue(vm.state.value.snapshot !== snapshotA)
    }

    @Test
    fun failedRefreshRetainsPreviousDataAndRecovers() {
        var callCount = 0
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = {
            callCount++
            when (callCount) {
                1 -> emptySnapshot(collectedAtMs = 111L)
                2 -> throw IllegalStateException("boom")
                else -> emptySnapshot(collectedAtMs = 222L)
            }
        })
        assertTrue(waitFor { vm.state.value.hasData })
        val snapshotA = vm.state.value.snapshot
        val intelligenceA = vm.state.value.intelligence
        val summaryA = vm.state.value.summary
        assertNotNull(snapshotA)
        assertNotNull(intelligenceA)
        assertNotNull(summaryA)

        vm.refresh()
        assertTrue(waitFor { vm.state.value.error != null && !vm.state.value.isRefreshing })
        assertTrue(vm.state.value.snapshot === snapshotA)
        assertTrue(vm.state.value.intelligence === intelligenceA)
        assertTrue(vm.state.value.summary === summaryA)
        assertFalse(vm.state.value.isRefreshing)
        assertFalse(vm.state.value.isLoading)
        assertTrue(vm.state.value.hasData)
        assertNotNull(vm.state.value.error)

        vm.refresh()
        assertTrue(waitFor {
            vm.state.value.error == null &&
                vm.state.value.snapshot?.collectedAtMs == 222L &&
                !vm.state.value.isRefreshing
        })
        assertTrue(vm.state.value.snapshot !== snapshotA)
        assertFalse(vm.state.value.isLoading)
        assertFalse(vm.state.value.isRefreshing)
        assertNull(vm.state.value.error)
    }

    @Test
    fun cancellationWithExistingDataRetainsPreviousData() {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var callCount = 0
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = {
            callCount++
            if (callCount == 1) {
                emptySnapshot(collectedAtMs = 111L)
            } else {
                runBlocking {
                    started.complete(Unit)
                    release.await()
                }
                emptySnapshot(collectedAtMs = 222L)
            }
        })

        try {
            assertTrue(waitFor { vm.state.value.hasData })
            val snapshotA = vm.state.value.snapshot
            val intelligenceA = vm.state.value.intelligence
            val summaryA = vm.state.value.summary
            assertNotNull(snapshotA)
            assertNotNull(intelligenceA)
            assertNotNull(summaryA)

            vm.refresh()
            assertTrue(waitFor { started.isCompleted && vm.state.value.isRefreshing })
            release.cancel()
            assertTrue(waitFor {
                release.isCancelled && !vm.state.value.isRefreshing && !vm.state.value.isLoading
            })
            assertTrue(vm.state.value.snapshot === snapshotA)
            assertTrue(vm.state.value.intelligence === intelligenceA)
            assertTrue(vm.state.value.summary === summaryA)
            assertFalse(vm.state.value.isLoading)
            assertFalse(vm.state.value.isRefreshing)
            assertNull(vm.state.value.error)
        } finally {
            if (!release.isCompleted) release.cancel()
        }
    }

    @Test
    fun emptyEvidenceIsReported() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = { emptySnapshot() })
        assertTrue(waitFor { vm.state.value.hasData })
        assertEquals(0, vm.state.value.intelligence?.totalEventInstances)
        assertTrue(vm.state.value.summary?.headline?.contains("No diagnostic events observed.") == true)
    }

    @Test
    fun partialEvidenceProducesLimitation() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = { partialSnapshot() })
        assertTrue(waitFor { vm.state.value.hasData })
        assertTrue(
            vm.state.value.summary?.limitations?.any { it.contains("Some evidence is incomplete") } == true
        )
    }

    @Test
    fun failedSourceProducesLimitation() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = { failedSnapshot() })
        assertTrue(waitFor { vm.state.value.hasData })
        assertTrue(
            vm.state.value.summary?.limitations?.any { it.contains("unavailable or incomplete") } == true
        )
    }

    @Test
    fun statusOnlySourceProducesLimitation() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = { statusOnlySnapshot() })
        assertTrue(waitFor { vm.state.value.hasData })
        assertTrue(
            vm.state.value.summary?.limitations?.any { it.contains("status-only") } == true
        )
    }

    @Test
    fun missingCollectionTimestampIsUnavailable() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = { missingTimestampSnapshot() })
        assertTrue(waitFor { vm.state.value.hasData })
        assertTrue(
            vm.state.value.summary?.freshness?.contains("unavailable") == true
        )
    }

    @Test
    fun refreshCanBeInvokedAgain() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = { emptySnapshot() })
        assertTrue(waitFor { vm.state.value.hasData })
        vm.refresh()
        assertTrue(waitFor { !vm.state.value.isRefreshing })
        assertTrue(vm.state.value.hasData)
    }

    @Test
    fun duplicateRefreshIsPrevented() {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var count = 0
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = {
            count++
            runBlocking {
                started.complete(Unit)
                release.await()
            }
            emptySnapshot()
        })
        // Init has already started one refresh.
        assertTrue(waitFor { started.isCompleted })
        vm.refresh()
        Thread.sleep(100)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, count)
        release.complete(Unit)
        assertTrue(waitFor { vm.state.value.hasData })
    }

    @Test
    fun builderFailureProducesSafeError() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = { throw IllegalStateException("boom") })
        assertTrue(waitFor { !vm.state.value.isLoading })
        assertFalse(vm.state.value.hasData)
        val error = vm.state.value.error
        assertNotNull(error)
        assertFalse(error!!.contains("boom"))
    }

    @Test
    fun cancellationPropagatesAndDoesNotLeaveLoadingActive() {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var callCount = 0
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = {
            callCount++
            if (callCount == 1) {
                runBlocking {
                    started.complete(Unit)
                    release.await()
                }
            }
            emptySnapshot()
        })
        assertTrue(waitFor { started.isCompleted })
        assertTrue(vm.state.value.isLoading)
        assertFalse(vm.state.value.hasData)
        assertNull(vm.state.value.error)

        release.cancel()
        assertTrue(waitFor { !vm.state.value.isLoading && !vm.state.value.isRefreshing })
        assertNull(vm.state.value.error)
        assertFalse(vm.state.value.hasData)

        // A subsequent refresh can run successfully while the ViewModel remains active.
        vm.refresh()
        assertTrue(waitFor { vm.state.value.hasData })
        assertFalse(vm.state.value.isLoading)
        assertFalse(vm.state.value.isRefreshing)
        assertNull(vm.state.value.error)
    }

    private fun completeSnapshot(collectedAtMs: Long = 12345L): DiagnosticEvidenceSnapshot {
        val event = DiagnosticEvidenceEvent(
            id = 1L,
            timestampMs = 1000L,
            source = DiagnosticEvidenceSource.ADBLOCK,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            domain = "example.com",
            decision = DiagnosticDecision.BLOCKED,
            decisionSource = "source",
            matchedRule = "rule.example",
            ruleListIdentity = "list-id",
            precedence = "first",
            provenance = com.aistudio.netgate.data.model.AdBlockProvenance(
                source = com.aistudio.netgate.data.model.AdRuleSource.FILTER_LIST,
                sourceListId = "list-id",
                sourceListTitle = "List",
                matchedRuleDomain = "rule.example",
                ruleIdentifier = "rule-id"
            ),
            completeness = DiagnosticEvidenceCompleteness.COMPLETE,
            enforcementOutcome = DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED,
            appAttribution = com.aistudio.netgate.service.AppAttribution(
                uid = 1,
                type = com.aistudio.netgate.service.AppAttributionType.EXACT,
                packages = listOf("com.example.app"),
                primaryPackage = "com.example.app",
                resolved = true
            )
        )
        return DiagnosticEvidenceSnapshot(
            collectedAtMs = collectedAtMs,
            sourceSnapshots = listOf(
                DiagnosticEvidenceSourceSnapshot(
                    source = DiagnosticEvidenceSource.ADBLOCK,
                    availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
                    events = listOf(event),
                    status = null,
                    collectionTimestampMs = collectedAtMs,
                    collectionSucceeded = true
                )
            )
        )
    }

    @Test
    fun successfulRecommendationGenerationStoresReport() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = { partialSnapshot() })
        assertTrue(waitFor { vm.state.value.recommendations != null })
        val report = vm.state.value.recommendations
        assertNotNull(report)
        assertFalse(vm.state.value.recommendationsUnavailable)
        assertTrue(
            report!!.recommendations.any {
                it.id == DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE
            }
        )
        assertTrue(report.recommendations.all { !it.actionable })
    }

    @Test
    fun recommendationsReuseExistingIntelligenceAndExplainabilityAggregates() {
        val snapshot = partialSnapshot()
        var summaryIntelligence: DiagnosticEvidenceIntelligence? = null
        var summaryExplainability: DiagnosticExplainabilityAggregate? = null
        var recommendationIntelligence: DiagnosticEvidenceIntelligence? = null
        var recommendationExplainability: DiagnosticExplainabilityAggregate? = null
        val vm = DiagnosticsEvidenceViewModel(
            snapshotBuilder = { snapshot },
            summaryGenerator = { intelligence, explainability ->
                summaryIntelligence = intelligence
                summaryExplainability = explainability
                DiagnosticEvidenceSummaryGenerator.generate(intelligence, explainability)
            },
            recommendationGenerator = { intelligence, explainability ->
                recommendationIntelligence = intelligence
                recommendationExplainability = explainability
                DiagnosticRecommendationEngine.generate(intelligence, explainability)
            }
        )
        assertTrue(waitFor { vm.state.value.recommendations != null && vm.state.value.summary != null })
        assertSame(vm.state.value.intelligence, summaryIntelligence)
        assertSame(summaryIntelligence, recommendationIntelligence)
        assertSame(summaryExplainability, recommendationExplainability)
        assertEquals(
            DiagnosticExplainabilityAggregator.aggregate(snapshot),
            recommendationExplainability
        )
    }

    @Test
    fun recommendationGenerationDoesNotCollectEvidenceAgain() {
        var snapshotCalls = 0
        var generatorCalls = 0
        val vm = DiagnosticsEvidenceViewModel(
            snapshotBuilder = {
                snapshotCalls++
                partialSnapshot()
            },
            recommendationGenerator = { intelligence, explainability ->
                generatorCalls++
                DiagnosticRecommendationEngine.generate(intelligence, explainability)
            }
        )
        assertTrue(waitFor { vm.state.value.recommendations != null })
        assertEquals(1, snapshotCalls)
        assertEquals(1, generatorCalls)
    }

    @Test
    fun emptyRecommendationReportIsStored() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = { completeSnapshot() })
        assertTrue(waitFor { vm.state.value.recommendations != null })
        val report = vm.state.value.recommendations
        assertNotNull(report)
        assertTrue(report!!.recommendations.isEmpty())
        assertFalse(report.isWithheld)
        assertNull(report.withholdingReason)
        assertFalse(vm.state.value.recommendationsUnavailable)
        assertTrue(report.limitations.isNotEmpty())
    }

    @Test
    fun invalidTimestampWithholdsRecommendationsWithLimitations() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = { missingTimestampSnapshot() })
        assertTrue(waitFor { vm.state.value.hasData && vm.state.value.recommendations != null })
        val report = vm.state.value.recommendations
        assertNotNull(report)
        assertTrue(report!!.recommendations.isEmpty())
        assertTrue(report.isWithheld)
        assertEquals(
            DiagnosticRecommendationWithholdingReason.INVALID_COLLECTION_TIMESTAMP,
            report.withholdingReason
        )
        assertTrue(
            report.limitations.any { it.contains("withheld", ignoreCase = true) }
        )
        assertFalse(vm.state.value.recommendationsUnavailable)
        assertNull(vm.state.value.error)
    }

    @Test
    fun recommendationGenerationFailureIsHandledWithoutCrash() {
        val vm = DiagnosticsEvidenceViewModel(
            snapshotBuilder = { partialSnapshot() },
            recommendationGenerator = { _, _ -> throw IllegalStateException("boom") }
        )
        assertTrue(waitFor {
            vm.state.value.hasData && !vm.state.value.isLoading && !vm.state.value.isRefreshing
        })
        assertNull(vm.state.value.recommendations)
        assertTrue(vm.state.value.recommendationsUnavailable)
        assertNotNull(vm.state.value.summary)
        assertNull(vm.state.value.error)
    }

    @Test
    fun failedRefreshPreservesExistingRecommendations() {
        var callCount = 0
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = {
            callCount++
            when (callCount) {
                1 -> partialSnapshot()
                else -> throw IllegalStateException("boom")
            }
        })
        assertTrue(waitFor { vm.state.value.recommendations != null })
        val reportA = vm.state.value.recommendations
        assertNotNull(reportA)

        vm.refresh()
        assertTrue(waitFor { vm.state.value.error != null && !vm.state.value.isRefreshing })
        assertSame(reportA, vm.state.value.recommendations)
        assertFalse(vm.state.value.recommendationsUnavailable)
        assertTrue(vm.state.value.hasData)
        assertFalse(vm.state.value.error!!.contains("boom"))
    }

    @Test
    fun candidateRecommendationUpdatedOnSuccessfulRefresh() {
        var callCount = 0
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = {
            callCount++
            if (callCount == 1) partialSnapshot() else completeSnapshot(collectedAtMs = 222L)
        })
        assertTrue(waitFor { vm.state.value.recommendations != null })
        val reportA = vm.state.value.recommendations
        assertTrue(reportA!!.recommendations.isNotEmpty())

        vm.refresh()
        assertTrue(waitFor {
            !vm.state.value.isRefreshing &&
                vm.state.value.snapshot?.collectedAtMs == 222L &&
                vm.state.value.recommendations !== reportA
        })
        assertTrue(vm.state.value.recommendations!!.recommendations.isEmpty())
    }

    @Test
    fun cancellationPreservesExistingRecommendations() {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var callCount = 0
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = {
            callCount++
            if (callCount == 1) {
                partialSnapshot()
            } else {
                runBlocking {
                    started.complete(Unit)
                    release.await()
                }
                completeSnapshot(collectedAtMs = 222L)
            }
        })

        try {
            assertTrue(waitFor { vm.state.value.recommendations != null })
            val reportA = vm.state.value.recommendations
            assertNotNull(reportA)

            vm.refresh()
            assertTrue(waitFor { started.isCompleted && vm.state.value.isRefreshing })
            assertSame(reportA, vm.state.value.recommendations)
            release.cancel()
            assertTrue(waitFor {
                release.isCancelled && !vm.state.value.isRefreshing && !vm.state.value.isLoading
            })
            assertSame(reportA, vm.state.value.recommendations)
            assertFalse(vm.state.value.recommendationsUnavailable)
            assertNull(vm.state.value.error)
        } finally {
            if (!release.isCompleted) release.cancel()
        }
    }

    @Test
    fun intelligenceAnalysisRunsOncePerRefreshAndExplainabilityIsReused() {
        var analyzeCalls = 0
        var aggregateCalls = 0
        var aggregateIntelligence: DiagnosticEvidenceIntelligence? = null
        val vm = DiagnosticsEvidenceViewModel(
            snapshotBuilder = { partialSnapshot() },
            intelligenceAnalyzer = { snapshot ->
                analyzeCalls++
                DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)
            },
            explainabilityAggregator = { intelligence, snapshot ->
                aggregateCalls++
                aggregateIntelligence = intelligence
                DiagnosticExplainabilityAggregator.aggregate(intelligence, snapshot)
            }
        )
        assertTrue(waitFor { vm.state.value.recommendations != null })
        assertEquals(1, analyzeCalls)
        assertEquals(1, aggregateCalls)
        assertSame(vm.state.value.intelligence, aggregateIntelligence)

        vm.refresh()
        assertTrue(waitFor {
            analyzeCalls == 2 && aggregateCalls == 2 && !vm.state.value.isRefreshing
        })
        assertEquals(1, aggregateCalls / analyzeCalls)
    }

    @Test
    fun intelligenceAnalysisFailureKeepsPreviousDataAndSafeError() {
        val sentinel = "SENTINEL_INTELLIGENCE_EXCEPTION"
        var analyzeCalls = 0
        val vm = DiagnosticsEvidenceViewModel(
            snapshotBuilder = { partialSnapshot() },
            intelligenceAnalyzer = { snapshot ->
                analyzeCalls++
                if (analyzeCalls > 1) throw IllegalStateException(sentinel)
                DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)
            }
        )
        assertTrue(waitFor { vm.state.value.recommendations != null })
        val snapshotA = vm.state.value.snapshot
        val intelligenceA = vm.state.value.intelligence
        val summaryA = vm.state.value.summary
        val reportA = vm.state.value.recommendations

        vm.refresh()
        assertTrue(waitFor { vm.state.value.error != null && !vm.state.value.isRefreshing })
        assertSame(snapshotA, vm.state.value.snapshot)
        assertSame(intelligenceA, vm.state.value.intelligence)
        assertSame(summaryA, vm.state.value.summary)
        assertSame(reportA, vm.state.value.recommendations)
        assertFalse(vm.state.value.recommendationsUnavailable)
        assertTrue(vm.state.value.hasData)
        assertFalse(vm.state.value.error!!.contains(sentinel))
    }

    @Test
    fun explainabilityFailureKeepsPreviousDataAndSafeError() {
        val sentinel = "SENTINEL_EXPLAINABILITY_EXCEPTION"
        var aggregateCalls = 0
        val vm = DiagnosticsEvidenceViewModel(
            snapshotBuilder = { partialSnapshot() },
            explainabilityAggregator = { intelligence, snapshot ->
                aggregateCalls++
                if (aggregateCalls > 1) throw IllegalStateException(sentinel)
                DiagnosticExplainabilityAggregator.aggregate(intelligence, snapshot)
            }
        )
        assertTrue(waitFor { vm.state.value.recommendations != null })
        val snapshotA = vm.state.value.snapshot
        val intelligenceA = vm.state.value.intelligence
        val summaryA = vm.state.value.summary
        val reportA = vm.state.value.recommendations

        vm.refresh()
        assertTrue(waitFor { vm.state.value.error != null && !vm.state.value.isRefreshing })
        assertSame(snapshotA, vm.state.value.snapshot)
        assertSame(intelligenceA, vm.state.value.intelligence)
        assertSame(summaryA, vm.state.value.summary)
        assertSame(reportA, vm.state.value.recommendations)
        assertFalse(vm.state.value.recommendationsUnavailable)
        assertTrue(vm.state.value.hasData)
        assertFalse(vm.state.value.error!!.contains(sentinel))
    }

    @Test
    fun cancellationDuringAnalysisPreservesPreviousData() {
        var aggregateCalls = 0
        val vm = DiagnosticsEvidenceViewModel(
            snapshotBuilder = { partialSnapshot() },
            explainabilityAggregator = { intelligence, snapshot ->
                aggregateCalls++
                if (aggregateCalls > 1) throw CancellationException("cancel-analysis")
                DiagnosticExplainabilityAggregator.aggregate(intelligence, snapshot)
            }
        )
        assertTrue(waitFor { vm.state.value.recommendations != null })
        val snapshotA = vm.state.value.snapshot
        val intelligenceA = vm.state.value.intelligence
        val summaryA = vm.state.value.summary
        val reportA = vm.state.value.recommendations

        vm.refresh()
        assertTrue(waitFor {
            aggregateCalls == 2 && !vm.state.value.isRefreshing && !vm.state.value.isLoading
        })
        assertSame(snapshotA, vm.state.value.snapshot)
        assertSame(intelligenceA, vm.state.value.intelligence)
        assertSame(summaryA, vm.state.value.summary)
        assertSame(reportA, vm.state.value.recommendations)
        assertFalse(vm.state.value.recommendationsUnavailable)
        assertNull(vm.state.value.error)
    }

    @Test
    fun cancellationDuringRecommendationGenerationPreservesPreviousData() {
        var generatorCalls = 0
        val vm = DiagnosticsEvidenceViewModel(
            snapshotBuilder = { partialSnapshot() },
            recommendationGenerator = { intelligence, explainability ->
                generatorCalls++
                if (generatorCalls > 1) throw CancellationException("cancel-recommendations")
                DiagnosticRecommendationEngine.generate(intelligence, explainability)
            }
        )
        assertTrue(waitFor { vm.state.value.recommendations != null })
        val snapshotA = vm.state.value.snapshot
        val intelligenceA = vm.state.value.intelligence
        val summaryA = vm.state.value.summary
        val reportA = vm.state.value.recommendations

        vm.refresh()
        assertTrue(waitFor {
            generatorCalls == 2 && !vm.state.value.isRefreshing && !vm.state.value.isLoading
        })
        assertSame(snapshotA, vm.state.value.snapshot)
        assertSame(intelligenceA, vm.state.value.intelligence)
        assertSame(summaryA, vm.state.value.summary)
        assertSame(reportA, vm.state.value.recommendations)
        assertFalse(vm.state.value.recommendationsUnavailable)
        assertNull(vm.state.value.error)
    }

    @Test
    fun cancellationDuringRecommendationOnInitialLoadClearsLoading() {
        var generatorCalls = 0
        val vm = DiagnosticsEvidenceViewModel(
            snapshotBuilder = { partialSnapshot() },
            recommendationGenerator = { _, _ ->
                generatorCalls++
                if (generatorCalls == 1) throw CancellationException("cancel-initial")
                throw AssertionError("unexpected call")
            }
        )
        assertTrue(waitFor { !vm.state.value.isLoading && !vm.state.value.isRefreshing })
        assertFalse(vm.state.value.hasData)
        assertFalse(vm.state.value.recommendationsUnavailable)
        assertNull(vm.state.value.error)
        assertNull(vm.state.value.recommendations)
    }

    @Test
    fun recommendationFailureAfterPreviousSuccessMarksOnlyRecommendationsUnavailable() {
        val sentinel = "SENTINEL_RECOMMENDER_EXCEPTION"
        var callCount = 0
        val vm = DiagnosticsEvidenceViewModel(
            snapshotBuilder = {
                callCount++
                if (callCount == 1) partialSnapshot() else completeSnapshot(collectedAtMs = 222L)
            },
            recommendationGenerator = { intelligence, explainability ->
                if (callCount > 1) throw IllegalStateException(sentinel)
                DiagnosticRecommendationEngine.generate(intelligence, explainability)
            }
        )
        assertTrue(waitFor { vm.state.value.recommendations != null })
        val oldReport = vm.state.value.recommendations
        assertNotNull(oldReport)

        vm.refresh()
        assertTrue(waitFor {
            !vm.state.value.isRefreshing &&
                vm.state.value.snapshot?.collectedAtMs == 222L
        })
        assertTrue(vm.state.value.hasData)
        assertEquals(222L, vm.state.value.snapshot?.collectedAtMs)
        assertNotNull(vm.state.value.intelligence)
        assertNotNull(vm.state.value.summary)
        assertNull(vm.state.value.recommendations)
        assertTrue(vm.state.value.recommendationsUnavailable)
        assertNull(vm.state.value.error)
        assertFalse(vm.state.value.summary!!.headline.contains(sentinel))
    }
}