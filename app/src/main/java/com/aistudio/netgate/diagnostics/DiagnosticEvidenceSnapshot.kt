package com.aistudio.netgate.diagnostics

import kotlinx.coroutines.CancellationException
import java.util.Collections

/**
 * Availability of evidence for one diagnostic source.
 *
 * A status-only source is not the same as a structured source with zero events.
 */
enum class DiagnosticEvidenceAvailability {
    /** The source can provide structured [DiagnosticEvidenceEvent] values. */
    STRUCTURED_AVAILABLE,

    /** The source reports status only and does not provide structured events. */
    STATUS_ONLY,

    /** Collection or status lookup failed, or availability is unknown. */
    UNKNOWN_OR_FAILED
}

/**
 * Immutable snapshot of one source's evidence at a single collection time.
 *
 * The events list is defensively wrapped so callers cannot mutate it through a
 * [MutableList] cast. The [DiagnosticEvidenceEvent] objects themselves are
 * shared by reference and are not copied or reconstructed by this model.
 */
data class DiagnosticEvidenceSourceSnapshot private constructor(
    val source: DiagnosticEvidenceSource,
    val availability: DiagnosticEvidenceAvailability,
    val events: List<DiagnosticEvidenceEvent>,
    val status: DiagnosticSourceStatus?,
    val collectionTimestampMs: Long,
    val collectionSucceeded: Boolean,
) {
    companion object {
        operator fun invoke(
            source: DiagnosticEvidenceSource,
            availability: DiagnosticEvidenceAvailability,
            events: List<DiagnosticEvidenceEvent>,
            status: DiagnosticSourceStatus?,
            collectionTimestampMs: Long,
            collectionSucceeded: Boolean
        ): DiagnosticEvidenceSourceSnapshot =
            DiagnosticEvidenceSourceSnapshot(
                source = source,
                availability = availability,
                events = Collections.unmodifiableList(events.toList()),
                status = status,
                collectionTimestampMs = collectionTimestampMs,
                collectionSucceeded = collectionSucceeded,
            )
    }
}

/**
 * Immutable, read-only snapshot of all diagnostic evidence collected at one time.
 *
 * This model preserves every event instance returned by the adapters. It does not
 * deduplicate, merge, correlate, or mutate events.
 *
 * The collection properties are defensively wrapped. The event objects are shared
 * by reference; this model guarantees collection immutability, not deep object
 * immutability.
 */
data class DiagnosticEvidenceSnapshot private constructor(
    val collectedAtMs: Long,
    val sourceSnapshots: List<DiagnosticEvidenceSourceSnapshot>,
) {
    companion object {
        operator fun invoke(
            collectedAtMs: Long,
            sourceSnapshots: List<DiagnosticEvidenceSourceSnapshot>
        ): DiagnosticEvidenceSnapshot =
            DiagnosticEvidenceSnapshot(
                collectedAtMs = collectedAtMs,
                sourceSnapshots = Collections.unmodifiableList(sourceSnapshots.toList()),
            )
    }

    /**
     * All events in source order. Events are not deduplicated.
     */
    val events: List<DiagnosticEvidenceEvent> =
        Collections.unmodifiableList(sourceSnapshots.flatMap { it.events })

    /**
     * True when at least one structured source is available.
     */
    val hasStructuredEvidence: Boolean =
        sourceSnapshots.any { it.availability == DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE }

    /**
     * True when at least one status-only source is present.
     */
    val hasStatusOnlySources: Boolean =
        sourceSnapshots.any { it.availability == DiagnosticEvidenceAvailability.STATUS_ONLY }
}

/**
 * Read-only builder for [DiagnosticEvidenceSnapshot].
 *
 * It reuses existing adapters and does not create a new collector, persistent
 * store, telemetry stream, or packet-path dependency.
 */
object DiagnosticEvidenceSnapshotBuilder {

    private val structuredSources: Set<DiagnosticEvidenceSource> =
        setOf(DiagnosticEvidenceSource.ADBLOCK, DiagnosticEvidenceSource.SNI)

    /**
     * Collects one immutable snapshot from the existing diagnostic adapters.
     */
    fun build(
        adapters: List<DiagnosticSourceAdapter> = DiagnosticSourceAdapters.all(),
        collectedAtMs: Long = System.currentTimeMillis()
    ): DiagnosticEvidenceSnapshot {
        val sourceSnapshots = adapters.map { adapter ->
            val eventsResult = collectEvents(adapter)
            val statusResult = collectStatus(adapter)

            val collectionSucceeded =
                eventsResult.isSuccess && statusResult.isSuccess

            val availability = if (!collectionSucceeded) {
                DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED
            } else if (adapter.source in structuredSources) {
                DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE
            } else {
                DiagnosticEvidenceAvailability.STATUS_ONLY
            }

            DiagnosticEvidenceSourceSnapshot(
                source = adapter.source,
                availability = availability,
                events = eventsResult.getOrNull() ?: emptyList(),
                status = statusResult.getOrNull(),
                collectionTimestampMs = collectedAtMs,
                collectionSucceeded = collectionSucceeded
            )
        }

        return DiagnosticEvidenceSnapshot(
            collectedAtMs = collectedAtMs,
            sourceSnapshots = sourceSnapshots
        )
    }

    private fun collectEvents(adapter: DiagnosticSourceAdapter): Result<List<DiagnosticEvidenceEvent>> =
        try {
            Result.success(adapter.collect())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    private fun collectStatus(adapter: DiagnosticSourceAdapter): Result<DiagnosticSourceStatus> =
        try {
            Result.success(adapter.status())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
}