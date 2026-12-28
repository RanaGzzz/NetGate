package com.aistudio.netgate.testcenter

const val AD_TRACKER_SCENARIO_CATALOG_VERSION: Int = 1

enum class BenchmarkEvidenceRequirement {
    CLIENT_OBSERVATION,
    SERVER_RECEIPT,
    POLICY_DECISION,
    LOCAL_DELIVERY_OUTCOME,
    EXTERNAL_REQUEST_OUTCOME
}

data class AdTrackerBenchmarkScenario(
    val id: String,
    val category: String,
    val fixturePath: String,
    val fixtureId: String,
    val expectedPolicy: BenchmarkPolicyResult,
    val resourceKind: BenchmarkResourceKind,
    val protocol: String = "http",
    val inspectionCapability: BenchmarkInspectionCapability = BenchmarkInspectionCapability.PROXY,
    val catalogVersion: Int = AD_TRACKER_SCENARIO_CATALOG_VERSION,
    val requiredEvidence: Set<BenchmarkEvidenceRequirement> = setOf(
        BenchmarkEvidenceRequirement.CLIENT_OBSERVATION,
        BenchmarkEvidenceRequirement.SERVER_RECEIPT,
        BenchmarkEvidenceRequirement.POLICY_DECISION,
        BenchmarkEvidenceRequirement.LOCAL_DELIVERY_OUTCOME,
        BenchmarkEvidenceRequirement.EXTERNAL_REQUEST_OUTCOME
    ),
    val rationale: String
)

object AdTrackerBenchmarkScenarios {
    val all: List<AdTrackerBenchmarkScenario> = listOf(
        AdTrackerBenchmarkScenario("static-banner", "static", "/ads/banner.png", "ad-banner", BenchmarkPolicyResult.BLOCKED, BenchmarkResourceKind.TEST_RESOURCE, rationale = "Harmless banner image request."),
        AdTrackerBenchmarkScenario("static-script", "static", "/ads/script.js", "ad-script", BenchmarkPolicyResult.BLOCKED, BenchmarkResourceKind.TEST_RESOURCE, rationale = "Harmless advertising script request."),
        AdTrackerBenchmarkScenario("static-style", "static", "/ads/style.css", "ad-style", BenchmarkPolicyResult.BLOCKED, BenchmarkResourceKind.TEST_RESOURCE, rationale = "Harmless advertising stylesheet request."),
        AdTrackerBenchmarkScenario("static-tracker", "static", "/tracker/pixel.gif", "tracker-pixel", BenchmarkPolicyResult.BLOCKED, BenchmarkResourceKind.TEST_RESOURCE, rationale = "Harmless third-party tracker request."),
        AdTrackerBenchmarkScenario("first-party-resource", "compatibility", "/content/article.html", "first-party", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Legitimate first-party content request."),
        AdTrackerBenchmarkScenario("essential-resource", "compatibility", "/essential/app.js", "essential", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Essential application resource request."),
        AdTrackerBenchmarkScenario("shared-cdn-resource", "compatibility", "/cdn/shared.js", "shared-cdn", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Shared infrastructure compatibility request."),
        AdTrackerBenchmarkScenario("dynamic-inserted-ad", "dynamic", "/ads/dynamic.js", "dynamic-ad", BenchmarkPolicyResult.BLOCKED, BenchmarkResourceKind.TEST_RESOURCE, rationale = "Dynamically inserted advertising resource."),
        AdTrackerBenchmarkScenario("delayed-ad", "dynamic", "/ads/delayed.js", "delayed-ad", BenchmarkPolicyResult.BLOCKED, BenchmarkResourceKind.TEST_RESOURCE, rationale = "Delayed advertising resource request."),
        AdTrackerBenchmarkScenario("repeated-ad", "dynamic", "/ads/repeated.js", "repeated-ad", BenchmarkPolicyResult.BLOCKED, BenchmarkResourceKind.TEST_RESOURCE, rationale = "Repeated advertising resource request."),
        AdTrackerBenchmarkScenario("post-interaction-tracker", "dynamic", "/tracker/interaction.gif", "interaction-tracker", BenchmarkPolicyResult.BLOCKED, BenchmarkResourceKind.TEST_RESOURCE, rationale = "Tracker requested after simulated interaction."),
        AdTrackerBenchmarkScenario("dynamic-tracker", "dynamic", "/tracker/dynamic.js", "dynamic-tracker", BenchmarkPolicyResult.BLOCKED, BenchmarkResourceKind.TEST_RESOURCE, rationale = "Dynamically requested tracker resource.")
    )
}
