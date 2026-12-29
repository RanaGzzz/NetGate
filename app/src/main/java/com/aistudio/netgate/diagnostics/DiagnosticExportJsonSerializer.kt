package com.aistudio.netgate.diagnostics

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.LinkedHashMap

/**
 * Versioned JSON serializer for already-redacted diagnostic export batches.
 *
 * This serializer consumes only [DiagnosticExportBatch]. It never accepts raw
 * evidence events or source data.
 */
object DiagnosticExportJsonSerializer {
    const val CURRENT_SCHEMA_VERSION: Int = 1
    val SUPPORTED_SCHEMA_VERSIONS: Set<Int> = setOf(CURRENT_SCHEMA_VERSION)

    fun serialize(batch: DiagnosticExportBatch): String =
        serialize(batch, CURRENT_SCHEMA_VERSION)

    fun serialize(batch: DiagnosticExportBatch, schemaVersion: Int): String {
        requireSupportedSchemaVersion(schemaVersion)
        return toJson(batch, schemaVersion)
    }

    fun toJson(batch: DiagnosticExportBatch): String =
        toJson(batch, CURRENT_SCHEMA_VERSION)

    fun toJson(batch: DiagnosticExportBatch, schemaVersion: Int): String {
        requireSupportedSchemaVersion(schemaVersion)
        val root = JSONObject()
        root.put("schemaVersion", schemaVersion)
        root.put("profile", batch.profile.name)
        root.put("events", eventsJson(batch.events))
        root.put("correlations", correlationsJson(batch.correlations))
        root.put("timelines", timelinesJson(batch.timelines))
        return root.toString()
    }

    fun deserialize(json: String): DiagnosticExportBatch =
        fromJson(json)

    fun fromJson(json: String): DiagnosticExportBatch =
        parse(json)

    fun parse(json: String): DiagnosticExportBatch {
        val root = try {
            JSONObject(json)
        } catch (e: JSONException) {
            throw IllegalArgumentException("Invalid diagnostic export JSON", e)
        }
        val schemaVersion = root.optInt("schemaVersion", Int.MIN_VALUE)
        if (schemaVersion == Int.MIN_VALUE && !root.has("schemaVersion")) {
            throw IllegalArgumentException("Missing schemaVersion")
        }
        requireSupportedSchemaVersion(schemaVersion)
        val profile = enumValue<DiagnosticExportPrivacyProfile>(root, "profile")
        val events = parseEvents(root.optJSONArray("events") ?: JSONArray())
        val correlations = parseCorrelations(root.optJSONArray("correlations") ?: JSONArray())
        val timelines = parseTimelines(root.optJSONArray("timelines") ?: JSONArray())
        val idMap = emptyMap<Pair<DiagnosticEvidenceSource, Long>, String>()
        return DiagnosticExportBatch(
            profile = profile,
            events = events,
            correlations = correlations,
            timelines = timelines,
            idMap = idMap
        )
    }

    fun requireSupportedSchemaVersion(schemaVersion: Int) {
        if (schemaVersion !in SUPPORTED_SCHEMA_VERSIONS) {
            throw IllegalArgumentException("Unsupported diagnostic export schema version: $schemaVersion")
        }
    }

    fun validateSchemaVersion(schemaVersion: Int) =
        requireSupportedSchemaVersion(schemaVersion)

    private fun eventsJson(events: List<DiagnosticExportEvent>): JSONArray {
        val array = JSONArray()
        events.forEach { event ->
            val obj = JSONObject()
            obj.put("exportEventId", event.exportEventId)
            obj.put("timestampMs", event.timestampMs)
            obj.put("timestampClassification", event.timestampClassification.name)
            obj.put("source", event.source.name)
            obj.put("decision", event.decision.name)
            obj.put("completeness", event.completeness.name)
            obj.put("enforcementOutcome", event.enforcementOutcome.name)
            obj.put("decisionSource", valueJson(event.decisionSource))
            obj.put("domain", valueJson(event.domain))
            obj.put("matchedRule", valueJson(event.matchedRule))
            obj.put("ruleSupplier", valueJson(event.ruleSupplier))
            obj.put("exception", valueJson(event.exception))
            obj.put("precedence", valueJson(event.precedence))
            obj.put("attributedApp", valueJson(event.attributedApp))
            obj.put("provenanceSource", valueJson(event.provenanceSource))
            obj.put("provenanceDetail", valueJson(event.provenanceDetail))
            obj.put("exceptions", exceptionsJson(event.exceptions))
            val details = JSONObject()
            event.sourceDetails.forEach { (key, value) ->
                details.put(key, valueJson(value))
            }
            obj.put("sourceDetails", details)
            array.put(obj)
        }
        return array
    }

    private fun exceptionsJson(exceptions: List<DiagnosticExportException>): JSONArray {
        val array = JSONArray()
        exceptions.forEach { exception ->
            val obj = JSONObject()
            obj.put("kind", valueJson(exception.kind))
            obj.put("matchedRuleDomain", valueJson(exception.matchedRuleDomain))
            array.put(obj)
        }
        return array
    }

    private fun correlationsJson(correlations: List<DiagnosticExportCorrelation>): JSONArray {
        val array = JSONArray()
        correlations.forEach { correlation ->
            val obj = JSONObject()
            obj.put("primaryExportEventId", correlation.primaryExportEventId)
            obj.put("relatedExportEventIds", stringArray(correlation.relatedExportEventIds))
            obj.put("relationships", relationshipsJson(correlation.relationships))
            obj.put("chronologicalExportEventIds", stringArray(correlation.chronologicalExportEventIds))
            obj.put("unavailableSources", stringArray(correlation.unavailableSources.map { it.name }))
            array.put(obj)
        }
        return array
    }

    private fun relationshipsJson(relationships: List<DiagnosticExportCorrelationRelationship>): JSONArray {
        val array = JSONArray()
        relationships.forEach { relationship ->
            val obj = JSONObject()
            obj.put("fromExportEventId", relationship.fromExportEventId)
            obj.put("toExportEventId", relationship.toExportEventId)
            obj.put("kind", relationship.kind.name)
            obj.put("rationale", valueJson(relationship.rationale))
            if (relationship.timestampMs == null) {
                obj.put("timestampMs", JSONObject.NULL)
            } else {
                obj.put("timestampMs", relationship.timestampMs)
            }
            array.put(obj)
        }
        return array
    }

    private fun timelinesJson(timelines: List<DiagnosticExportTimeline>): JSONArray {
        val array = JSONArray()
        timelines.forEach { timeline ->
            val obj = JSONObject()
            obj.put("exportEventId", timeline.exportEventId)
            val steps = JSONArray()
            timeline.steps.forEach { step ->
                val stepObj = JSONObject()
                stepObj.put("stage", step.stage.name)
                stepObj.put("available", step.available)
                stepObj.put("detail", valueJson(step.detail))
                steps.put(stepObj)
            }
            obj.put("steps", steps)
            array.put(obj)
        }
        return array
    }

    private fun valueJson(value: DiagnosticExportValue<String>): JSONObject {
        val obj = JSONObject()
        obj.put("classification", value.classification.name)
        if (value.value == null) {
            obj.put("value", JSONObject.NULL)
        } else {
            obj.put("value", value.value)
        }
        return obj
    }

    private fun stringArray(values: List<String>): JSONArray {
        val array = JSONArray()
        values.forEach { array.put(it) }
        return array
    }

    private fun parseEvents(array: JSONArray): List<DiagnosticExportEvent> {
        val result = mutableListOf<DiagnosticExportEvent>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            result.add(
                DiagnosticExportEvent(
                    exportEventId = obj.getString("exportEventId"),
                    timestampMs = obj.getLong("timestampMs"),
                    timestampClassification = enumValue<DiagnosticExportFieldClassification>(obj, "timestampClassification"),
                    source = enumValue<DiagnosticEvidenceSource>(obj, "source"),
                    decision = enumValue<DiagnosticDecision>(obj, "decision"),
                    completeness = enumValue<DiagnosticEvidenceCompleteness>(obj, "completeness"),
                    enforcementOutcome = enumValue<DiagnosticEnforcementOutcome>(obj, "enforcementOutcome"),
                    decisionSource = parseValue(obj.getJSONObject("decisionSource")),
                    domain = parseValue(obj.getJSONObject("domain")),
                    matchedRule = parseValue(obj.getJSONObject("matchedRule")),
                    ruleSupplier = parseValue(obj.getJSONObject("ruleSupplier")),
                    exception = parseValue(obj.getJSONObject("exception")),
                    precedence = parseValue(obj.getJSONObject("precedence")),
                    attributedApp = parseValue(obj.getJSONObject("attributedApp")),
                    provenanceSource = parseValue(obj.getJSONObject("provenanceSource")),
                    provenanceDetail = parseValue(obj.getJSONObject("provenanceDetail")),
                    sourceDetails = parseSourceDetails(obj.optJSONObject("sourceDetails")),
                    exceptions = parseExceptions(obj.optJSONArray("exceptions"))
                )
            )
        }
        return result
    }

    private fun parseExceptions(array: JSONArray?): List<DiagnosticExportException> {
        if (array == null) return emptyList()
        val result = mutableListOf<DiagnosticExportException>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            result.add(
                DiagnosticExportException(
                    kind = parseValue(obj.getJSONObject("kind")),
                    matchedRuleDomain = parseValue(obj.getJSONObject("matchedRuleDomain"))
                )
            )
        }
        return result
    }

    private fun parseSourceDetails(obj: JSONObject?): Map<String, DiagnosticExportValue<String>> {
        if (obj == null) return emptyMap()
        val result = LinkedHashMap<String, DiagnosticExportValue<String>>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            result[key] = parseValue(obj.getJSONObject(key))
        }
        return result
    }

    private fun parseCorrelations(array: JSONArray): List<DiagnosticExportCorrelation> {
        val result = mutableListOf<DiagnosticExportCorrelation>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val relationshipsArray = obj.optJSONArray("relationships") ?: JSONArray()
            val relationships = mutableListOf<DiagnosticExportCorrelationRelationship>()
            for (j in 0 until relationshipsArray.length()) {
                val rel = relationshipsArray.getJSONObject(j)
                relationships.add(
                    DiagnosticExportCorrelationRelationship(
                        fromExportEventId = rel.getString("fromExportEventId"),
                        toExportEventId = rel.getString("toExportEventId"),
                        kind = enumValue<DiagnosticCorrelationKind>(rel, "kind"),
                        rationale = parseValue(rel.getJSONObject("rationale")),
                        timestampMs = if (rel.isNull("timestampMs")) null else rel.getLong("timestampMs")
                    )
                )
            }
            result.add(
                DiagnosticExportCorrelation(
                    primaryExportEventId = obj.getString("primaryExportEventId"),
                    relatedExportEventIds = parseStringList(obj.optJSONArray("relatedExportEventIds")),
                    relationships = relationships,
                    chronologicalExportEventIds = parseStringList(obj.optJSONArray("chronologicalExportEventIds")),
                    unavailableSources = parseEnumList<DiagnosticEvidenceSource>(obj.optJSONArray("unavailableSources"))
                )
            )
        }
        return result
    }

    private fun parseTimelines(array: JSONArray): List<DiagnosticExportTimeline> {
        val result = mutableListOf<DiagnosticExportTimeline>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val stepsArray = obj.optJSONArray("steps") ?: JSONArray()
            val steps = mutableListOf<DiagnosticExportTimelineStep>()
            for (j in 0 until stepsArray.length()) {
                val step = stepsArray.getJSONObject(j)
                steps.add(
                    DiagnosticExportTimelineStep(
                        stage = enumValue<DiagnosticTimelineStage>(step, "stage"),
                        available = step.getBoolean("available"),
                        detail = parseValue(step.getJSONObject("detail"))
                    )
                )
            }
            result.add(
                DiagnosticExportTimeline(
                    exportEventId = obj.getString("exportEventId"),
                    steps = steps
                )
            )
        }
        return result
    }

    private fun parseValue(obj: JSONObject): DiagnosticExportValue<String> {
        val classification = enumValue<DiagnosticExportFieldClassification>(obj, "classification")
        val value = if (obj.isNull("value")) null else obj.optString("value", null)
        return DiagnosticExportValue(classification, value)
    }

    private fun parseStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val result = mutableListOf<String>()
        for (i in 0 until array.length()) {
            result.add(array.getString(i))
        }
        return result
    }

    private inline fun <reified T : Enum<T>> parseEnumList(array: JSONArray?): List<T> {
        if (array == null) return emptyList()
        val result = mutableListOf<T>()
        for (i in 0 until array.length()) {
            result.add(enumValue<T>(array, i))
        }
        return result
    }

    private inline fun <reified T : Enum<T>> enumValue(obj: JSONObject, key: String): T {
        val raw = obj.getString(key)
        return enumValueOf<T>(raw)
    }

    private inline fun <reified T : Enum<T>> enumValue(array: JSONArray, index: Int): T {
        val raw = array.getString(index)
        return enumValueOf<T>(raw)
    }
}