package com.aistudio.netgate.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceIntelligence
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceIntelligenceEngine
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceSnapshot
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceSnapshotBuilder
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceSummary
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceSummaryGenerator
import com.aistudio.netgate.diagnostics.DiagnosticExplainabilityAggregate
import com.aistudio.netgate.diagnostics.DiagnosticExplainabilityAggregator
import com.aistudio.netgate.diagnostics.DiagnosticRecommendationEngine
import com.aistudio.netgate.diagnostics.DiagnosticRecommendationReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

data class DiagnosticsEvidenceUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val snapshot: DiagnosticEvidenceSnapshot? = null,
    val intelligence: DiagnosticEvidenceIntelligence? = null,
    val summary: DiagnosticEvidenceSummary? = null,
    val recommendations: DiagnosticRecommendationReport? = null,
    val recommendationsUnavailable: Boolean = false,
    val error: String? = null
) {
    val hasData: Boolean
        get() = intelligence != null
}

class DiagnosticsEvidenceViewModel(
    private val snapshotBuilder: () -> DiagnosticEvidenceSnapshot = { DiagnosticEvidenceSnapshotBuilder.build() },
    private val intelligenceAnalyzer: (DiagnosticEvidenceSnapshot) -> DiagnosticEvidenceIntelligence =
        { snapshot -> DiagnosticEvidenceIntelligenceEngine.analyze(snapshot) },
    private val explainabilityAggregator: (
        DiagnosticEvidenceIntelligence,
        DiagnosticEvidenceSnapshot
    ) -> DiagnosticExplainabilityAggregate =
        { intelligence, snapshot ->
            DiagnosticExplainabilityAggregator.aggregate(intelligence, snapshot)
        },
    private val summaryGenerator: (
        DiagnosticEvidenceIntelligence,
        DiagnosticExplainabilityAggregate
    ) -> DiagnosticEvidenceSummary =
        { intelligence, explainability ->
            DiagnosticEvidenceSummaryGenerator.generate(intelligence, explainability)
        },
    private val recommendationGenerator: (
        DiagnosticEvidenceIntelligence,
        DiagnosticExplainabilityAggregate
    ) -> DiagnosticRecommendationReport =
        { intelligence, explainability ->
            DiagnosticRecommendationEngine.generate(intelligence, explainability)
        }
) : ViewModel() {

    private val _state = MutableStateFlow(DiagnosticsEvidenceUiState())
    val state: StateFlow<DiagnosticsEvidenceUiState> = _state.asStateFlow()

    private val refreshMutex = Mutex()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            if (!refreshMutex.tryLock()) {
                return@launch
            }
            try {
                val hadData = _state.value.hasData
                _state.update { current ->
                    current.copy(
                        isLoading = !hadData,
                        isRefreshing = hadData,
                        error = null
                    )
                }

                val snapshot = withContext(Dispatchers.IO) {
                    snapshotBuilder()
                }
                val intelligence = intelligenceAnalyzer(snapshot)
                val explainability = explainabilityAggregator(intelligence, snapshot)
                val summary = summaryGenerator(intelligence, explainability)
                val recommendations: DiagnosticRecommendationReport? = try {
                    recommendationGenerator(intelligence, explainability)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (throwable: Throwable) {
                    null
                }

                _state.value = DiagnosticsEvidenceUiState(
                    isLoading = false,
                    isRefreshing = false,
                    snapshot = snapshot,
                    intelligence = intelligence,
                    summary = summary,
                    recommendations = recommendations,
                    recommendationsUnavailable = recommendations == null,
                    error = null
                )
            } catch (cancellation: CancellationException) {
                _state.update { current ->
                    current.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = null
                    )
                }
                throw cancellation
            } catch (throwable: Throwable) {
                _state.update { current ->
                    current.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = SAFE_ERROR_MESSAGE
                    )
                }
            } finally {
                refreshMutex.unlock()
            }
        }
    }

    private companion object {
        const val SAFE_ERROR_MESSAGE = "Diagnostic evidence collection failed."
    }
}