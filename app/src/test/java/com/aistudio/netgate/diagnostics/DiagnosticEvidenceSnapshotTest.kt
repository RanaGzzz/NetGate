package com.aistudio.netgate.diagnostics

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class DiagnosticEvidenceSnapshotTest {

    private fun event(
        source: DiagnosticEvidenceSource = DiagnosticEvidenceSource.ADBLOCK,
        id: Long = 42L
    ): DiagnosticEvidenceEvent =
        DiagnosticEvidenceEvent(
            id = id,
            timestampMs = 1000L,
            source = source,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            decision = DiagnosticDecision.BLOCKED,
            completeness = DiagnosticEvidenceCompleteness.COMPLETE,
            enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE
        )

    private fun status(
        source: DiagnosticEvidenceSource
    ): DiagnosticSourceStatus =
        DiagnosticSourceStatus(
            source = source,
            configured = true,
            active = true,
            operational = true,
            observing = true,
            enforcing = true
        )

    private class ControlledAdapter(
        private val sourceValue: DiagnosticEvidenceSource,
        private val collectBlock: () -> List<DiagnosticEvidenceEvent>,
        private val statusBlock: () -> DiagnosticSourceStatus
    ) : DiagnosticSourceAdapter {
        override val source: DiagnosticEvidenceSource = sourceValue
        override fun collect(): List<DiagnosticEvidenceEvent> = collectBlock()
        override fun status(): DiagnosticSourceStatus = statusBlock()
    }

    @Test
    fun snapshotPreservesAllReturnedEventInstances() {
        val first = event(id = 1L)
        val second = event(id = 2L)
        val sourceSnapshot = DiagnosticEvidenceSourceSnapshot(
            source = DiagnosticEvidenceSource.ADBLOCK,
            availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
            events = listOf(first, second),
            status = null,
            collectionTimestampMs = 123L,
            collectionSucceeded = true
        )
        val snapshot = DiagnosticEvidenceSnapshot(
            collectedAtMs = 123L,
            sourceSnapshots = listOf(sourceSnapshot)
        )

        assertEquals(2, snapshot.events.size)
        assertTrue(snapshot.events[0] === first)
        assertTrue(snapshot.events[1] === second)
    }

    @Test
    fun distinctEventInstancesSharingSourceAndIdRemainDistinct() {
        val first = event(id = 7L)
        val second = event(id = 7L)
        val sourceSnapshot = DiagnosticEvidenceSourceSnapshot(
            source = DiagnosticEvidenceSource.ADBLOCK,
            availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
            events = listOf(first, second),
            status = null,
            collectionTimestampMs = 123L,
            collectionSucceeded = true
        )

        assertEquals(2, sourceSnapshot.events.size)
        assertTrue(sourceSnapshot.events[0] !== sourceSnapshot.events[1])
    }

    @Test
    fun collectionOrderingIsPreserved() {
        val events = listOf(event(id = 3L), event(id = 1L), event(id = 2L))
        val sourceSnapshot = DiagnosticEvidenceSourceSnapshot(
            source = DiagnosticEvidenceSource.SNI,
            availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
            events = events,
            status = null,
            collectionTimestampMs = 123L,
            collectionSucceeded = true
        )

        assertEquals(listOf(3L, 1L, 2L), sourceSnapshot.events.map { it.id })
    }

    @Test
    fun dnsAndSniEvidenceRemainSeparate() {
        val dnsEvent = event(source = DiagnosticEvidenceSource.DNS, id = 1L)
        val sniEvent = event(source = DiagnosticEvidenceSource.SNI, id = 1L)
        val snapshot = DiagnosticEvidenceSnapshot(
            collectedAtMs = 123L,
            sourceSnapshots = listOf(
                DiagnosticEvidenceSourceSnapshot(
                    source = DiagnosticEvidenceSource.DNS,
                    availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
                    events = listOf(dnsEvent),
                    status = null,
                    collectionTimestampMs = 123L,
                    collectionSucceeded = true
                ),
                DiagnosticEvidenceSourceSnapshot(
                    source = DiagnosticEvidenceSource.SNI,
                    availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
                    events = listOf(sniEvent),
                    status = null,
                    collectionTimestampMs = 123L,
                    collectionSucceeded = true
                )
            )
        )

        assertEquals(1, snapshot.sourceSnapshots.first { it.source == DiagnosticEvidenceSource.DNS }.events.size)
        assertEquals(1, snapshot.sourceSnapshots.first { it.source == DiagnosticEvidenceSource.SNI }.events.size)
        assertEquals(2, snapshot.events.size)
    }

    @Test
    fun structuredSourceWithZeroEventsIsDistinguishable() {
        val sourceSnapshot = DiagnosticEvidenceSourceSnapshot(
            source = DiagnosticEvidenceSource.ADBLOCK,
            availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
            events = emptyList(),
            status = null,
            collectionTimestampMs = 123L,
            collectionSucceeded = true
        )

        assertEquals(DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE, sourceSnapshot.availability)
        assertTrue(sourceSnapshot.events.isEmpty())
    }

    @Test
    fun statusOnlySourceDoesNotFabricateZeroEventEvidence() {
        val sourceSnapshot = DiagnosticEvidenceSourceSnapshot(
            source = DiagnosticEvidenceSource.DNS,
            availability = DiagnosticEvidenceAvailability.STATUS_ONLY,
            events = emptyList(),
            status = null,
            collectionTimestampMs = 123L,
            collectionSucceeded = true
        )

        assertEquals(DiagnosticEvidenceAvailability.STATUS_ONLY, sourceSnapshot.availability)
        assertTrue(sourceSnapshot.events.isEmpty())
    }

    @Test
    fun unknownOrFailedStatusIsPreserved() {
        val sourceSnapshot = DiagnosticEvidenceSourceSnapshot(
            source = DiagnosticEvidenceSource.VPN,
            availability = DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED,
            events = emptyList(),
            status = null,
            collectionTimestampMs = 123L,
            collectionSucceeded = false
        )

        assertEquals(DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED, sourceSnapshot.availability)
        assertFalse(sourceSnapshot.collectionSucceeded)
    }

    @Test
    fun collectionTimestampIsRepresented() {
        val collectedAt = 987654321L
        val snapshot = DiagnosticEvidenceSnapshotBuilder.build(collectedAtMs = collectedAt)

        assertEquals(collectedAt, snapshot.collectedAtMs)
        assertTrue(snapshot.sourceSnapshots.all { it.collectionTimestampMs == collectedAt })
    }

    @Test
    fun sourceEventsAreNotMutatedBySnapshotConstruction() {
        val before = DiagnosticSourceAdapters.all().flatMap { it.collect() }
        val snapshot = DiagnosticEvidenceSnapshotBuilder.build(collectedAtMs = 123L)
        val after = DiagnosticSourceAdapters.all().flatMap { it.collect() }

        assertEquals(before.size, after.size)
        assertEquals(before.map { it.id }, after.map { it.id })
        assertEquals(before.size, snapshot.events.size)
    }

    @Test
    fun builderPreservesEventInstancesAndOrder() {
        val events = listOf(event(id = 3L), event(id = 1L), event(id = 2L))
        val adapter = ControlledAdapter(
            sourceValue = DiagnosticEvidenceSource.ADBLOCK,
            collectBlock = { events },
            statusBlock = { status(DiagnosticEvidenceSource.ADBLOCK) }
        )

        val snapshot = DiagnosticEvidenceSnapshotBuilder.build(listOf(adapter), 123L)

        assertEquals(3, snapshot.events.size)
        events.forEachIndexed { index, original ->
            assertTrue(snapshot.events[index] === original)
        }
        assertEquals(listOf(3L, 1L, 2L), snapshot.events.map { it.id })
    }

    @Test
    fun builderPreservesDistinctInstancesWithSameSourceAndId() {
        val first = event(id = 7L)
        val second = event(id = 7L)
        val events = listOf(first, second)
        val adapter = ControlledAdapter(
            sourceValue = DiagnosticEvidenceSource.ADBLOCK,
            collectBlock = { events },
            statusBlock = { status(DiagnosticEvidenceSource.ADBLOCK) }
        )

        val snapshot = DiagnosticEvidenceSnapshotBuilder.build(listOf(adapter), 123L)

        assertEquals(2, snapshot.events.size)
        assertTrue(snapshot.events[0] !== snapshot.events[1])
    }

    @Test
    fun collectionCancellationPropagatesFromCollect() {
        val adapter = ControlledAdapter(
            sourceValue = DiagnosticEvidenceSource.ADBLOCK,
            collectBlock = { throw CancellationException("collect cancelled") },
            statusBlock = { status(DiagnosticEvidenceSource.ADBLOCK) }
        )

        try {
            DiagnosticEvidenceSnapshotBuilder.build(listOf(adapter), 123L)
            fail("Expected CancellationException")
        } catch (e: CancellationException) {
            assertEquals("collect cancelled", e.message)
        }
    }

    @Test
    fun collectionCancellationPropagatesFromStatus() {
        val adapter = ControlledAdapter(
            sourceValue = DiagnosticEvidenceSource.ADBLOCK,
            collectBlock = { listOf(event()) },
            statusBlock = { throw CancellationException("status cancelled") }
        )

        try {
            DiagnosticEvidenceSnapshotBuilder.build(listOf(adapter), 123L)
            fail("Expected CancellationException")
        } catch (e: CancellationException) {
            assertEquals("status cancelled", e.message)
        }
    }

    @Test
    fun collectionErrorPropagates() {
        val adapter = ControlledAdapter(
            sourceValue = DiagnosticEvidenceSource.ADBLOCK,
            collectBlock = { throw AssertionError("boom") },
            statusBlock = { status(DiagnosticEvidenceSource.ADBLOCK) }
        )

        try {
            DiagnosticEvidenceSnapshotBuilder.build(listOf(adapter), 123L)
            fail("Expected AssertionError")
        } catch (e: AssertionError) {
            assertEquals("boom", e.message)
        }
    }

    @Test
    fun collectionSucceedsStatusFailsPreservesEvents() {
        val original = event(id = 5L)
        val adapter = ControlledAdapter(
            sourceValue = DiagnosticEvidenceSource.ADBLOCK,
            collectBlock = { listOf(original) },
            statusBlock = { throw IllegalStateException("status failed") }
        )

        val snapshot = DiagnosticEvidenceSnapshotBuilder.build(listOf(adapter), 123L)
        val sourceSnapshot = snapshot.sourceSnapshots.single()

        assertEquals(DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED, sourceSnapshot.availability)
        assertFalse(sourceSnapshot.collectionSucceeded)
        assertEquals(null, sourceSnapshot.status)
        assertEquals(1, sourceSnapshot.events.size)
        assertTrue(sourceSnapshot.events[0] === original)
    }

    @Test
    fun collectionFailsStatusSucceedsPreservesStatus() {
        val expectedStatus = status(DiagnosticEvidenceSource.ADBLOCK)
        val adapter = ControlledAdapter(
            sourceValue = DiagnosticEvidenceSource.ADBLOCK,
            collectBlock = { throw IllegalStateException("collect failed") },
            statusBlock = { expectedStatus }
        )

        val snapshot = DiagnosticEvidenceSnapshotBuilder.build(listOf(adapter), 123L)
        val sourceSnapshot = snapshot.sourceSnapshots.single()

        assertEquals(DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED, sourceSnapshot.availability)
        assertFalse(sourceSnapshot.collectionSucceeded)
        assertEquals(expectedStatus, sourceSnapshot.status)
        assertTrue(sourceSnapshot.events.isEmpty())
    }

    @Test
    fun successfulEmptyCollectionRemainsDistinctFromFailure() {
        val adapter = ControlledAdapter(
            sourceValue = DiagnosticEvidenceSource.ADBLOCK,
            collectBlock = { emptyList() },
            statusBlock = { status(DiagnosticEvidenceSource.ADBLOCK) }
        )

        val snapshot = DiagnosticEvidenceSnapshotBuilder.build(listOf(adapter), 123L)
        val sourceSnapshot = snapshot.sourceSnapshots.single()

        assertEquals(DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE, sourceSnapshot.availability)
        assertTrue(sourceSnapshot.collectionSucceeded)
        assertTrue(sourceSnapshot.events.isEmpty())
    }

    @Test
    fun builderClassifiesAllSevenSources() {
        val snapshot = DiagnosticEvidenceSnapshotBuilder.build(collectedAtMs = 123L)

        assertEquals(7, snapshot.sourceSnapshots.size)
        assertEquals(
            DiagnosticSourceAdapters.all().map { it.source },
            snapshot.sourceSnapshots.map { it.source }
        )
        assertEquals(2, snapshot.sourceSnapshots.count { it.availability == DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE })
        assertEquals(5, snapshot.sourceSnapshots.count { it.availability == DiagnosticEvidenceAvailability.STATUS_ONLY })
    }

    @Test
    fun structuredZeroEventSourceRemainsStructured() {
        val adapter = ControlledAdapter(
            sourceValue = DiagnosticEvidenceSource.SNI,
            collectBlock = { emptyList() },
            statusBlock = { status(DiagnosticEvidenceSource.SNI) }
        )

        val snapshot = DiagnosticEvidenceSnapshotBuilder.build(listOf(adapter), 123L)
        val sourceSnapshot = snapshot.sourceSnapshots.single()

        assertEquals(DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE, sourceSnapshot.availability)
        assertTrue(sourceSnapshot.collectionSucceeded)
        assertTrue(sourceSnapshot.events.isEmpty())
    }

    @Test
    fun statusOnlySourceRemainsStatusOnly() {
        val adapter = ControlledAdapter(
            sourceValue = DiagnosticEvidenceSource.DNS,
            collectBlock = { emptyList() },
            statusBlock = { status(DiagnosticEvidenceSource.DNS) }
        )

        val snapshot = DiagnosticEvidenceSnapshotBuilder.build(listOf(adapter), 123L)
        val sourceSnapshot = snapshot.sourceSnapshots.single()

        assertEquals(DiagnosticEvidenceAvailability.STATUS_ONLY, sourceSnapshot.availability)
        assertTrue(sourceSnapshot.collectionSucceeded)
        assertTrue(sourceSnapshot.events.isEmpty())
    }

    @Test
    fun statusFieldsArePreserved() {
        val expectedStatus = status(DiagnosticEvidenceSource.HOTSPOT)
        val adapter = ControlledAdapter(
            sourceValue = DiagnosticEvidenceSource.HOTSPOT,
            collectBlock = { emptyList() },
            statusBlock = { expectedStatus }
        )

        val snapshot = DiagnosticEvidenceSnapshotBuilder.build(listOf(adapter), 123L)

        assertEquals(expectedStatus, snapshot.sourceSnapshots.single().status)
    }

    @Test
    fun hasStructuredEvidenceAndHasStatusOnlySourcesAreCorrect() {
        val structuredAdapter = ControlledAdapter(
            sourceValue = DiagnosticEvidenceSource.ADBLOCK,
            collectBlock = { emptyList() },
            statusBlock = { status(DiagnosticEvidenceSource.ADBLOCK) }
        )
        val statusOnlyAdapter = ControlledAdapter(
            sourceValue = DiagnosticEvidenceSource.DNS,
            collectBlock = { emptyList() },
            statusBlock = { status(DiagnosticEvidenceSource.DNS) }
        )

        val structuredOnly = DiagnosticEvidenceSnapshotBuilder.build(listOf(structuredAdapter), 123L)
        assertEquals(true, structuredOnly.hasStructuredEvidence)
        assertEquals(false, structuredOnly.hasStatusOnlySources)

        val statusOnly = DiagnosticEvidenceSnapshotBuilder.build(listOf(statusOnlyAdapter), 123L)
        assertEquals(false, statusOnly.hasStructuredEvidence)
        assertEquals(true, statusOnly.hasStatusOnlySources)
    }

    @Test
    fun exposedCollectionsRejectMutableCastMutation() {
        val snapshot = DiagnosticEvidenceSnapshotBuilder.build(collectedAtMs = 123L)
        val sourceSnapshot = snapshot.sourceSnapshots.first()

        var sourceSnapshotsThrown = false
        try {
            (snapshot.sourceSnapshots as MutableList<DiagnosticEvidenceSourceSnapshot>).add(sourceSnapshot)
        } catch (e: Exception) {
            sourceSnapshotsThrown = true
        }
        assertTrue(sourceSnapshotsThrown)

        var eventsThrown = false
        try {
            (snapshot.events as MutableList<DiagnosticEvidenceEvent>).add(event())
        } catch (e: Exception) {
            eventsThrown = true
        }
        assertTrue(eventsThrown)

        var sourceEventsThrown = false
        try {
            (sourceSnapshot.events as MutableList<DiagnosticEvidenceEvent>).add(event())
        } catch (e: Exception) {
            sourceEventsThrown = true
        }
        assertTrue(sourceEventsThrown)
    }

    @Test
    fun flatEventListMatchesSourceSnapshots() {
        val first = event(id = 1L)
        val second = event(id = 2L)
        val adapter = ControlledAdapter(
            sourceValue = DiagnosticEvidenceSource.ADBLOCK,
            collectBlock = { listOf(first, second) },
            statusBlock = { status(DiagnosticEvidenceSource.ADBLOCK) }
        )

        val snapshot = DiagnosticEvidenceSnapshotBuilder.build(listOf(adapter), 123L)

        assertEquals(snapshot.sourceSnapshots.flatMap { it.events }, snapshot.events)
        assertTrue(snapshot.events[0] === first)
        assertTrue(snapshot.events[1] === second)
    }

    @Test
    fun repeatedReadsOfExposedCollectionsAreStable() {
        val snapshot = DiagnosticEvidenceSnapshotBuilder.build(collectedAtMs = 123L)
        val firstRead = snapshot.sourceSnapshots
        val secondRead = snapshot.sourceSnapshots

        assertEquals(firstRead, secondRead)
        assertTrue(firstRead === secondRead)
    }
}