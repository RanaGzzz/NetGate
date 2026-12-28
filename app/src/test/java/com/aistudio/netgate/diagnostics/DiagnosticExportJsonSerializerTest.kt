package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.service.AppAttribution
import com.aistudio.netgate.service.AppAttributionType
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)

class DiagnosticExportJsonSerializerTest {

    private fun event(
        domain: String? = "secret.example.test",
        matchedRule: String? = "tracker.example.test",
        ruleList: String? = "Secret List",
        app: String? = "com.secret.app",
        timestampMs: Long = 123456789L,
        id: Long = 42L,
        exceptions: List<DiagnosticExceptionEvidence> = emptyList(),
        exception: String? = "none"
    ): DiagnosticEvidenceEvent =
        DiagnosticEvidenceEvent(
            id = id,
            timestampMs = timestampMs,
            source = DiagnosticEvidenceSource.ADBLOCK,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            domain = domain,
            decision = DiagnosticDecision.BLOCKED,
            decisionSource = "FILTER_LIST",
            matchedRule = matchedRule,
            ruleListIdentity = ruleList,
            precedence = "first-match",
            exception = exception,
            appAttribution = if (app.isNullOrBlank()) null else AppAttribution(
                uid = 7,
                type = AppAttributionType.EXACT,
                primaryPackage = app
            ),
            provenance = com.aistudio.netgate.data.model.AdBlockProvenance(
                source = com.aistudio.netgate.data.model.AdRuleSource.FILTER_LIST,
                sourceListTitle = "Secret List Title"
            ),
            completeness = DiagnosticEvidenceCompleteness.COMPLETE,
            enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE,
            exceptions = exceptions
        )

    private fun batch(profile: DiagnosticExportPrivacyProfile): DiagnosticExportBatch {
        val first = event(id = 42L, domain = "first.example.test", timestampMs = 1000L)
        val second = event(id = 42L, domain = "second.example.test", timestampMs = 2000L).copy(id = 42L)
        val correlation = DiagnosticCorrelation(
            primaryEvent = first,
            relatedEvents = listOf(second),
            relationships = listOf(
                DiagnosticCorrelationRelationship(
                    fromSource = first.source,
                    fromEventId = first.id,
                    toSource = second.source,
                    toEventId = second.id,
                    kind = DiagnosticCorrelationKind.HEURISTIC,
                    rationale = "same domain",
                    timestampMs = second.timestampMs
                )
            ),
            chronologicalEvents = listOf(second, first)
        )
        val timeline = DiagnosticDecisionTimeline(
            event = first,
            steps = listOf(
                DiagnosticTimelineStep(
                    stage = DiagnosticTimelineStage.OBSERVED_EVENT,
                    available = true,
                    detail = "detail"
                )
            )
        )
        return DiagnosticExportRedactor.redactBatch(
            listOf(first, second),
            listOf(correlation),
            listOf(timeline),
            profile
        )
    }

    @Test
    fun producesValidJsonWithEnvelope() {
        val json = DiagnosticExportJsonSerializer.serialize(batch(DiagnosticExportPrivacyProfile.DEFAULT))
        val root = JSONObject(json)
        assertEquals(DiagnosticExportJsonSerializer.CURRENT_SCHEMA_VERSION, root.getInt("schemaVersion"))
        assertEquals("DEFAULT", root.getString("profile"))
        assertEquals(2, root.getJSONArray("events").length())
        assertEquals(1, root.getJSONArray("correlations").length())
        assertEquals(1, root.getJSONArray("timelines").length())
    }

    @Test
    fun detailedProfileIsSerialized() {
        val json = DiagnosticExportJsonSerializer.serialize(batch(DiagnosticExportPrivacyProfile.DETAILED), DiagnosticExportJsonSerializer.CURRENT_SCHEMA_VERSION)
        val root = JSONObject(json)
        assertEquals("DETAILED", root.getString("profile"))
    }

    @Test
    fun redactedAndUnavailableRemainDistinguishable() {
        val json = DiagnosticExportJsonSerializer.serialize(batch(DiagnosticExportPrivacyProfile.DEFAULT))
        val event = JSONObject(json).getJSONArray("events").getJSONObject(0)
        val domain = event.getJSONObject("domain")
        assertEquals("REDACTED", domain.getString("classification"))
        assertTrue(domain.isNull("value"))
        val unavailableEvent = DiagnosticExportRedactor.redactEvent(
            event(id = 7L, domain = null, matchedRule = null, ruleList = null, app = null),
            DiagnosticExportPrivacyProfile.DEFAULT,
            "e9"
        )
        val serialized = DiagnosticExportJsonSerializer.serialize(
            DiagnosticExportBatch(
                profile = DiagnosticExportPrivacyProfile.DEFAULT,
                events = listOf(unavailableEvent),
                correlations = emptyList(),
                timelines = emptyList(),
                idMap = emptyMap()
            )
        )
        val unavailable = JSONObject(serialized).getJSONArray("events").getJSONObject(0).getJSONObject("domain")
        assertEquals("UNAVAILABLE", unavailable.getString("classification"))
        assertTrue(unavailable.isNull("value"))
    }

    @Test
    fun nullOptionalValuesHandledConsistently() {
        val json = DiagnosticExportJsonSerializer.serialize(batch(DiagnosticExportPrivacyProfile.DEFAULT))
        val relationship = JSONObject(json).getJSONArray("correlations").getJSONObject(0)
            .getJSONArray("relationships").getJSONObject(0)
        assertTrue(relationship.has("timestampMs"))
        assertEquals(0L, relationship.getLong("timestampMs"))
    }

    @Test
    fun eventIdsAndReferencesRemainConsistent() {
        val json = DiagnosticExportJsonSerializer.serialize(batch(DiagnosticExportPrivacyProfile.DEFAULT))
        val root = JSONObject(json)
        val events = root.getJSONArray("events")
        assertEquals("e1", events.getJSONObject(0).getString("exportEventId"))
        assertEquals("e2", events.getJSONObject(1).getString("exportEventId"))
        val correlation = root.getJSONArray("correlations").getJSONObject(0)
        assertEquals("e1", correlation.getString("primaryExportEventId"))
        assertEquals("e2", correlation.getJSONArray("relatedExportEventIds").getString(0))
        assertEquals("e1", root.getJSONArray("timelines").getJSONObject(0).getString("exportEventId"))
    }

    @Test
    fun duplicateEventsRemainDistinctAfterSerialization() {
        val json = DiagnosticExportJsonSerializer.serialize(batch(DiagnosticExportPrivacyProfile.DEFAULT))
        val events = JSONObject(json).getJSONArray("events")
        assertEquals(2, events.length())
        val ids = setOf(events.getJSONObject(0).getString("exportEventId"), events.getJSONObject(1).getString("exportEventId"))
        assertEquals(setOf("e1", "e2"), ids)
    }

    @Test
    fun serializationIsDeterministic() {
        val first = DiagnosticExportJsonSerializer.serialize(batch(DiagnosticExportPrivacyProfile.DEFAULT))
        val second = DiagnosticExportJsonSerializer.serialize(batch(DiagnosticExportPrivacyProfile.DEFAULT))
        assertEquals(first, second)
    }

    @Test
    fun orderingIsPreserved() {
        val json = DiagnosticExportJsonSerializer.serialize(batch(DiagnosticExportPrivacyProfile.DEFAULT))
        val root = JSONObject(json)
        val chronological = root.getJSONArray("correlations").getJSONObject(0).getJSONArray("chronologicalExportEventIds")
        assertEquals("e2", chronological.getString(0))
        assertEquals("e1", chronological.getString(1))
    }

    @Test
    fun unsupportedSchemaVersionFailsExplicitly() {
        try {
            DiagnosticExportJsonSerializer.serialize(batch(DiagnosticExportPrivacyProfile.DEFAULT), 99)
            throw AssertionError("Expected exception")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("Unsupported"))
        }
    }

    @Test
    fun unsupportedSchemaVersionParsingFailsExplicitly() {
        val json = DiagnosticExportJsonSerializer.serialize(batch(DiagnosticExportPrivacyProfile.DEFAULT))
            .replace("\"schemaVersion\":1", "\"schemaVersion\":99")
        try {
            DiagnosticExportJsonSerializer.parse(json)
            throw AssertionError("Expected exception")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("Unsupported"))
        }
    }

    @Test
    fun forbiddenFieldsCannotAppear() {
        val json = DiagnosticExportJsonSerializer.serialize(batch(DiagnosticExportPrivacyProfile.DEFAULT))
        val forbidden = listOf("url", "ipAddress", "token", "cookie", "header", "body", "rawLog", "idMap")
        forbidden.forEach { field ->
            assertTrue("Forbidden field $field appeared", !json.contains("\"$field\""))
        }
    }

    @Test
    fun serializerAcceptsOnlyRedactedModel() {
        val method = DiagnosticExportJsonSerializer::class.java.getMethod("serialize", DiagnosticExportBatch::class.java)
        assertEquals(String::class.java, method.returnType)
    }

    private fun structuredExceptions() = listOf(
        DiagnosticExceptionEvidence(
            com.aistudio.netgate.service.policy.PolicyExceptionKind.AD_FILTER_EXCEPTION,
            "SENTINEL_STRUCTURED_DOMAIN"
        ),
        DiagnosticExceptionEvidence(
            com.aistudio.netgate.service.policy.PolicyExceptionKind.CUSTOM_ALLOW_RULE,
            null
        )
    )

    private fun singleEventBatch(
        profile: DiagnosticExportPrivacyProfile,
        exceptions: List<DiagnosticExceptionEvidence>
    ): DiagnosticExportBatch {
        val exported = DiagnosticExportRedactor.redactEvent(
            event(exceptions = exceptions),
            profile,
            "e1"
        )
        return DiagnosticExportBatch(
            profile = profile,
            events = listOf(exported),
            correlations = emptyList(),
            timelines = emptyList(),
            idMap = emptyMap()
        )
    }

    @Test
    fun structuredExceptionsRoundTripPreserveOrderAndPrivacyStates() {
        val defaultBatch = singleEventBatch(
            DiagnosticExportPrivacyProfile.DEFAULT,
            structuredExceptions()
        )
        val defaultJson = DiagnosticExportJsonSerializer.serialize(defaultBatch)
        val defaultParsed = DiagnosticExportJsonSerializer.parse(defaultJson)
        assertEquals(defaultBatch.events, defaultParsed.events)
        assertEquals(2, defaultParsed.events[0].exceptions.size)
        assertEquals(DiagnosticExportFieldClassification.REDACTED, defaultParsed.events[0].exceptions[0].kind.classification)
        assertEquals(DiagnosticExportFieldClassification.REDACTED, defaultParsed.events[0].exceptions[0].matchedRuleDomain.classification)
        assertTrue(!defaultJson.contains("SENTINEL_STRUCTURED_DOMAIN"))
        assertTrue(!defaultJson.contains("AD_FILTER_EXCEPTION"))

        val detailedBatch = singleEventBatch(
            DiagnosticExportPrivacyProfile.DETAILED,
            structuredExceptions()
        )
        val detailedJson = DiagnosticExportJsonSerializer.serialize(detailedBatch)
        val detailedParsed = DiagnosticExportJsonSerializer.parse(detailedJson)
        assertEquals(detailedBatch.events, detailedParsed.events)
        assertEquals("AD_FILTER_EXCEPTION", detailedParsed.events[0].exceptions[0].kind.value)
        assertEquals("CUSTOM_ALLOW_RULE", detailedParsed.events[0].exceptions[1].kind.value)
        assertEquals("SENTINEL_STRUCTURED_DOMAIN", detailedParsed.events[0].exceptions[0].matchedRuleDomain.value)
        assertEquals(DiagnosticExportFieldClassification.UNAVAILABLE, detailedParsed.events[0].exceptions[1].matchedRuleDomain.classification)
    }

    @Test
    fun structuredExceptionsSerializationIsDeterministic() {
        val batch = singleEventBatch(
            DiagnosticExportPrivacyProfile.DEFAULT,
            structuredExceptions()
        )
        val first = DiagnosticExportJsonSerializer.serialize(batch)
        val second = DiagnosticExportJsonSerializer.serialize(batch)
        assertEquals(first, second)
    }

    @Test
    fun defaultJsonDoesNotExposeLegacyExceptionSentinel() {
        val sentinel = "SENTINEL_LEGACY_EXCEPTION"
        val exported = DiagnosticExportRedactor.redactEvent(
            event(exception = sentinel),
            DiagnosticExportPrivacyProfile.DEFAULT,
            "e1"
        )
        val batch = DiagnosticExportBatch(
            profile = DiagnosticExportPrivacyProfile.DEFAULT,
            events = listOf(exported),
            correlations = emptyList(),
            timelines = emptyList(),
            idMap = emptyMap()
        )
        val json = DiagnosticExportJsonSerializer.serialize(batch)
        assertTrue(!json.contains(sentinel))
        val exceptionField = JSONObject(json)
            .getJSONArray("events")
            .getJSONObject(0)
            .getJSONObject("exception")
        assertEquals("REDACTED", exceptionField.getString("classification"))
        assertTrue(exceptionField.isNull("value"))
    }

    @Test
    fun oldJsonWithoutExceptionsParsesAsEmptyList() {
        val json = DiagnosticExportJsonSerializer.serialize(
            singleEventBatch(DiagnosticExportPrivacyProfile.DEFAULT, structuredExceptions())
        )
        val root = JSONObject(json)
        val events = root.getJSONArray("events")
        for (i in 0 until events.length()) {
            events.getJSONObject(i).remove("exceptions")
        }
        val parsed = DiagnosticExportJsonSerializer.parse(root.toString())
        assertEquals(1, parsed.events.size)
        assertTrue(parsed.events[0].exceptions.isEmpty())
        assertTrue(parsed.events[0].exception.classification == DiagnosticExportFieldClassification.REDACTED)
    }

    @Test
    fun roundTripPreservesStates() {
        val original = batch(DiagnosticExportPrivacyProfile.DEFAULT)
        val json = DiagnosticExportJsonSerializer.serialize(original)
        val parsed = DiagnosticExportJsonSerializer.parse(json)
        assertEquals(original.profile, parsed.profile)
        assertEquals(original.events.size, parsed.events.size)
        assertEquals(original.events.map { it.exportEventId }, parsed.events.map { it.exportEventId })
        assertEquals(original.events.map { it.domain.classification }, parsed.events.map { it.domain.classification })
    }
}