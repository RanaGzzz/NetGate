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
        AdTrackerBenchmarkScenario("dynamic-tracker", "dynamic", "/tracker/dynamic.js", "dynamic-tracker", BenchmarkPolicyResult.BLOCKED, BenchmarkResourceKind.TEST_RESOURCE, rationale = "Dynamically requested tracker resource."),
        AdTrackerBenchmarkScenario("compat-first-party-page", "compatibility-first-party", "/first-party/page.html", "first-party-page", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Legitimate first-party page resource."),
        AdTrackerBenchmarkScenario("compat-first-party-script", "compatibility-first-party", "/first-party/app.js", "first-party-script", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Legitimate first-party script."),
        AdTrackerBenchmarkScenario("compat-first-party-style", "compatibility-first-party", "/first-party/site.css", "first-party-style", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Legitimate first-party stylesheet."),
        AdTrackerBenchmarkScenario("compat-first-party-image", "compatibility-first-party", "/first-party/logo.png", "first-party-image", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Legitimate first-party image/content resource."),
        AdTrackerBenchmarkScenario("compat-essential-bootstrap", "compatibility-essential", "/essential/bootstrap.js", "essential-bootstrap", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Essential page/bootstrap resource."),
        AdTrackerBenchmarkScenario("compat-essential-function", "compatibility-essential", "/essential/function.js", "essential-function", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Essential application functionality resource."),
        AdTrackerBenchmarkScenario("compat-essential-with-ad-blocked", "compatibility-essential", "/essential/protected.js", "essential-protected", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Legitimate resource that must stay available while unrelated ad/tracker requests are blocked."),
        AdTrackerBenchmarkScenario("compat-third-party-content", "compatibility-third-party", "/third-party/content.html", "third-party-content", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Legitimate third-party content resource."),
        AdTrackerBenchmarkScenario("compat-third-party-dependency", "compatibility-third-party", "/third-party/dependency.js", "third-party-dependency", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Legitimate external-style dependency represented by a controlled local fixture."),
        AdTrackerBenchmarkScenario("compat-shared-cdn-first", "compatibility-shared", "/shared/cdn/first.js", "shared-cdn-first", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Synthetic shared-CDN resource."),
        AdTrackerBenchmarkScenario("compat-shared-cdn-second", "compatibility-shared", "/shared/cdn/second.js", "shared-cdn-second", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Second logically different resource through the same synthetic shared CDN."),
        AdTrackerBenchmarkScenario("compat-shared-host-first", "compatibility-shared", "/shared/host/first.html", "shared-host-first", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Synthetic shared-hosting resource."),
        AdTrackerBenchmarkScenario("compat-shared-host-second", "compatibility-shared", "/shared/host/second.html", "shared-host-second", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Second logically different resource through the same synthetic shared host."),
        AdTrackerBenchmarkScenario("false-positive-legitimate-with-ad", "false-positive", "/compat/legitimate-with-ad.html", "legitimate-with-ad", BenchmarkPolicyResult.ALLOWED, BenchmarkResourceKind.LEGITIMATE_CONTROL, rationale = "Legitimate resource alongside an ad/tracker scenario.")
    )
}
