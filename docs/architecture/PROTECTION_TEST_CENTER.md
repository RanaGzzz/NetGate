# NetGate Protection Test Center

Status: IMPLEMENTED with DEVICE_VALIDATION_PENDING areas
Last verified commit: `ba37cc3008947f6cd19c90c3755d87cdfdf49dcd`
Last reviewed date: 2026-12-28

## Source References

- `app/src/main/java/com/aistudio/netgate/testcenter/BenchmarkMeasurementModel.kt`
- `app/src/main/java/com/aistudio/netgate/testcenter/BenchmarkEvidenceReportContract.kt`
- `app/src/main/java/com/aistudio/netgate/testcenter/DnsSniCorrelationModel.kt`
- `app/src/androidTest/java/com/aistudio/netgate/testcenter/probe/AndroidDnsSniComponentBenchmarkTest.kt`
- `app/src/test/java/com/aistudio/netgate/testcenter/BenchmarkMeasurementModelTest.kt`
- `app/src/test/java/com/aistudio/netgate/testcenter/BenchmarkEvidenceReportContractTest.kt`
- `app/src/test/java/com/aistudio/netgate/testcenter/DnsSniCorrelationModelTest.kt`
- `app/src/test/java/com/aistudio/netgate/testcenter/EncryptedDnsCacheBenchmarkTest.kt`
- `app/src/test/java/com/aistudio/netgate/testcenter/DnsSniBenchmarkIntegrationTest.kt`
- `app/src/test/java/com/aistudio/netgate/testcenter/ControlledBenchmarkEnvironment.kt`

## Measurement Model

The Test Center uses controlled scenarios and synthetic evidence.

Classifications:

- `SUCCESSFUL_BLOCK`: confirmed prevented test resource.
- `MISSED_BLOCK`: expected block but request completed.
- `FALSE_POSITIVE`: legitimate request was prevented.
- `EXPECTED_ALLOW`: legitimate request completed as expected.
- `UNSUPPORTED`: scenario or capability is unsupported.
- `INCONCLUSIVE`: decision or write exists without enough evidence.

Confirmed prevention requires:

- A unique request identity.
- A server record.
- A baseline success.
- Client evidence.
- A matched correlation.
- No duplicate or ambiguous evidence.

## Controlled Fixtures

Tests use local and synthetic fixtures only.

- Loopback HTTP and HTTPS endpoints.
- Synthetic DNS queries.
- Synthetic TLS ClientHello packets.
- Harmless test domains.

No live malicious infrastructure is used.

## DNS and SNI Component Benchmarks

Component benchmarks test production parsers and policy helpers.

They measure:

- DNS query parsing.
- DNS policy results.
- SNI extraction.
- SNI policy results.
- Flow-state isolation.
- Evidence provenance.

They do not claim end-to-end prevention without independent evidence.

Synthetic IPv6 coverage is limited to component-level parser and policy observations.
It reuses existing IPv6 packet builders and production parsers.
IPv6 blocked observations remain `INCONCLUSIVE`.
No IPv6 loopback fixture or real IPv6 traversal is claimed.

## Encrypted DNS Endpoint Detection

Encrypted-DNS endpoint detection is based on hostname and port.
It is not proof of a completed DoH or DoT transaction.
A SNI or endpoint observation alone remains `INCONCLUSIVE`.
No DoH server or RFC 8484 fixture is used in these tests.

## DNS Receipt Semantics

DNS benchmark fixtures record resolver queries only.

- A DNS resolver-query receipt is not a destination-server receipt.
- DNS-only allowed scenarios without destination access are `INCONCLUSIVE`,
  not `EXPECTED_ALLOW`.
- DNS policy observation remains independent of destination evidence.
- A DNS query plus a successful destination HTTP/HTTPS request can be
  `EXPECTED_ALLOW` when the destination receipt is independently recorded.
- Blocked DNS without independent destination evidence remains
  `UNDETERMINED` / `INCONCLUSIVE`.
- Confirmed-prevention requirements are unchanged.
- Phase 10.9.9 physical-device validation is deferred.
- Fixture startup and cleanup limitations remain: a failed fixture start
  may skip cleanup in tests.

## DNS Response Cache Benchmarks

Tests exercise `DnsResponseCache` together with `ControlledDnsBenchmarkServer`.

- A cache miss reaches the resolver fixture, receives a response, and populates the cache.
- A cache hit returns the cached response without a new resolver query.
- Clearing the cache forces a genuine miss and a new resolver receipt.
- Resolver receipts are recorded by the fixture independently of cache state.

Limitations:

- The cache is not wired into a production resolver path in these tests; the
  test uses a cache-aware harness around the existing components.
- A cache hit is not proof of remote connectivity.
- A resolver receipt is not a destination-service receipt.
- No fabricated request IDs or receipts are used.

## Evidence Reporting and Aggregation

Evidence records are immutable.

Reporting preserves:

- Run identity.
- Scenario identity.
- Observation.
- Policy decision.
- Local delivery outcome.
- External result.
- Classification.
- Evidence fields.
- Trace identifiers.

Aggregation deduplicates exact duplicate observations only.
Distinct attempts remain distinct.

## DNS/SNI Correlation Model

The correlation model is reporting-only.

Confidence values:

- `EXACT`: requires a genuinely shared unique attempt or connection identity.
- `STRONG`: multiple matching signals without proven shared identity.
- `WEAK`: limited contextual similarity.
- `UNCORRELATED`: no defensible relationship.
- `AMBIGUOUS`: multiple plausible matches or conflicting evidence.

Rules:

- A run ID alone is not an exact per-attempt identity.
- Hostname equality alone cannot establish STRONG.
- Conflicting app attribution prevents strong correlation.
- Shared IP or CDN evidence cannot establish EXACT.
- Timestamp windows do not establish identity.
- Correlation does not prove connection prevention.

## Optional Run-Scoped Correlation Reporting

An optional reporting layer converts eligible benchmark evidence into
`DnsObservationReference` and `SniObservationReference` values.

The report contains:

- Source DNS observation IDs.
- Source SNI observation IDs.
- Correlation groups.
- Uncorrelated DNS observations.
- Uncorrelated SNI observations.
- Evidence that could not be evaluated.
- Explicit limitations.

The report is immutable and in-memory.
It does not replace `BenchmarkRunEvidenceReport`.
It does not modify `BenchmarkEvidenceAggregator`.

Evidence mapping rules:

- Preserve original evidence IDs.
- Use only explicitly available timestamps.
- Use only explicitly available app attribution.
- Use only explicitly available destination IP and IP family.
- Never infer missing fields.
- Never invent connection or attempt identities.
- Omit unsupported or incomplete evidence from correlation.

Confidence semantics remain:

- `EXACT`: shared unique attempt or connection identity.
- `STRONG`: multiple matching signals without proven shared identity.
- `WEAK`: limited contextual similarity.
- `UNCORRELATED`: no defensible relationship.
- `AMBIGUOUS`: multiple plausible matches or conflicting evidence.

Correlation does not prove connection prevention.
`COMBINED_BLOCKED_EVENTS` is not implemented in this checkpoint.

## Limitations

- Component tests do not collect remote receipts.
- DNS resolver receipts are not destination-server receipts.
- Physical-device validation is still required for some scenarios.
- Automated tests cannot prove all real-world network behavior.
- DNS and SNI observations can overlap without sharing one connection.
- The 10.9.10.1 Android emulator VPN-consent probe has a known limitation:
  `vpnConsentProbeClassifiesNullIntentAsAlreadyAvailable` can fail on a fresh
  emulator that requires consent because the test seam's Elvis fallback makes
  explicit null indistinguishable from no override.
- Synthetic IPv6 coverage is component-level parser and policy evidence only;
  no real IPv6 TUN traversal has been demonstrated.
- No live DoH or DoT transaction was completed and no production
  encrypted-DNS bypass was exercised.
- DNS cache tests demonstrate test-only cache operations and independent
  resolver receipts; they do not establish integration into a production
  resolver path.
- Parser decisions, resolver receipts, cache hits, and `WRITE_ACCEPTED`
  alone do not establish confirmed prevention.

## Phase 10.11.1 — Runtime Capability Audit and UI Foundation

Status: UI foundation implemented (automated validation). In-app test execution is not implemented yet.

Source references:
- `app/src/main/java/com/aistudio/netgate/ui/ProtectionTestCenterModels.kt`
- `app/src/main/java/com/aistudio/netgate/ui/ProtectionTestCenterContent.kt`
- `app/src/main/java/com/aistudio/netgate/ui/WebsiteBlockerScreen.kt` (Analytics tab entry)
- `app/src/test/java/com/aistudio/netgate/ProtectionTestCenterContentTest.kt`

The Protection Test Center is the fourth top-level AdBlock tab:
Dashboard, Advanced, Analytics, Protection Test Center. It reuses the existing
`ProtectionTestCenterContent` destination and does not create a second screen.
The Analytics CTA was removed because the tab is the single entry point.

Implemented UI foundation:
- Protection readiness summary from live configuration: VPN state, AdBlock engine state, filter-list availability, family protection configuration, custom rule count, and exact attribution status.
- Test catalog grouped by category with capability labels, expected outcomes, limitations, and disabled Run controls when no runner exists.
- Progress state, result labels (not run, running, passed, failed, inconclusive, unsupported), empty catalog state, empty results state, and safety disclosure.
- No persistent test history. Results are session-only and no history storage exists.

Runtime capability inventory:
- VPN readiness: RUNNABLE_IN_APP (readiness computed from `VpnRuntimeState` and firewall state).
- AdBlock and filter-list readiness: RUNNABLE_IN_APP (readiness computed from `WebsiteBlockerUiState`).
- Family protection readiness: RUNNABLE_IN_APP (readiness computed from resolved family policy).
- Ad and tracker blocking policy check: TEST_HARNESS_ONLY.
- DNS filtering check: TEST_HARNESS_ONLY.
- TLS SNI filtering check: TEST_HARNESS_ONLY.
- Family rewrite policy check: TEST_HARNESS_ONLY.
- Per-app exact attribution check: REQUIRES_LIVE_TRAFFIC.
- Custom rule and filter-list execution check: TEST_HARNESS_ONLY.
- Synthetic threat / malware / phishing detection: UNSUPPORTED.

No executable in-app test APIs exist in production code. The test harness,
fixtures, and scenarios remain in test sources. The UI does not invoke them.

## Phase 10.11.3.2 — Result and Evidence Model

Status: model implemented (automated validation). In-app test execution is not implemented yet.

Source references:
- `app/src/main/java/com/aistudio/netgate/ui/ProtectionTestCenterModels.kt`
- `app/src/main/java/com/aistudio/netgate/ui/ProtectionTestCenterContent.kt`
- `app/src/test/java/com/aistudio/netgate/ProtectionTestCenterModelsTest.kt`

Result classifications:
- `NOT_RUN`, `RUNNING`, `PASSED`, `FAILED`, `INCONCLUSIVE`, `UNSUPPORTED`.
- `BLOCKED_BY_PRECONDITION`, `CANCELLED`, `ERROR` for future runner states.

Evidence types:
- `SYNTHETIC_DECISION`, `SYNTHETIC_PARSER`.
- `LOCAL_WRITE_ACCEPTED`, `LOCAL_WRITE_FAILED`.
- `LIVE_OBSERVATION`, `INDEPENDENT_CONFIRMATION`, `NOT_APPLICABLE`.

Evidence metadata records what was tested, what was collected, what the evidence
can and cannot establish, and why a result is inconclusive or unsupported.
It must not contain browsing history, package names, or sensitive domains.

Prevention semantics:
- `EnforcementOutcome` remains separate from evidence type.
- A `BLOCKED` policy decision is not confirmed prevention.
- `WRITE_ACCEPTED` is not proof of remote prevention.
- Only validated `INDEPENDENT_CONFIRMATION` with real supporting evidence
  establishes confirmed prevention.
- Synthetic evidence is labeled as synthetic and is not a live protection test.

All existing catalog scenarios remain non-executable and Run controls stay disabled.

## Phase 10.11.3.3 — Synthetic AdBlock Policy Execution

Status: six synthetic AdBlock policy checks are executable in app (automated validation).
DNS, SNI, family-policy, and live-traffic checks remain non-executable.

Source references:
- `app/src/main/java/com/aistudio/netgate/testcenter/runtime/ProtectionTestExecutor.kt`
- `app/src/main/java/com/aistudio/netgate/ui/ProtectionTestCenterModels.kt`
- `app/src/main/java/com/aistudio/netgate/ui/ProtectionTestCenterContent.kt`
- `app/src/main/java/com/aistudio/netgate/ui/WebsiteBlockerScreen.kt`
- `app/src/test/java/com/aistudio/netgate/ProtectionTestExecutorTest.kt`

Stable executable test IDs and production paths:
- `synthetic_domain_block_match`: `NetworkPolicyEngine.evaluate` with a controlled website BLOCK rule from `NetworkPolicy.fromPreferencesAndRules`; expects `WEBSITE_BLOCKLIST` with `CUSTOM_RULE` / `GLOBAL` provenance.
- `synthetic_allow_block_precedence`: `NetworkPolicyEngine.evaluate` with conflicting synthetic ALLOW and BLOCK rules; expects a more-specific BLOCK to win and an exact same-domain ALLOW tie to win.
- `synthetic_essential_passthrough`: `NetworkPolicyEngine.evaluate` with a synthetic block snapshot containing an essential passthrough host; expects `ALLOWED` with `ESSENTIAL_PASSTHROUGH` evidence.
- `synthetic_filter_list_match`: `AdBlockMatcherSnapshot.matchBlockedRule` on a minimal controlled matcher snapshot; expects `BLOCKED` with the synthetic list ID, title, and `TRACKER` reason.
- `synthetic_global_custom_rule`: `NetworkPolicyEngine.evaluate` with a controlled global custom block rule in `AdBlockMatcherSnapshot.customBlockedDomains`; expects `CUSTOM_RULE` / `GLOBAL` provenance.
- `synthetic_app_attribution_failsafe`: `NetworkPolicyEngine.evaluate` with a synthetic app-scoped rule and `AppAttributionResolver` values; expects non-EXACT attribution (`SHARED_UID`, `UNKNOWN`, `UNRESOLVED`) to allow and synthetic EXACT attribution to block with `APP_SPECIFIC` scope. This does not verify live OS traffic attribution.

Execution boundary rules:
- Fixed allowlist of six test IDs. The UI cannot supply hostnames or package names.
- No shell, reflection, class-name execution, network access, or persistent writes.
- No production policy, filter-list, or enforcement changes.
- Results are session-only and a new run replaces the current result for that test.
- Running state is cleared on completion, cancellation, error, or screen exit.

Evidence and result semantics:
- Every check returns `SYNTHETIC_DECISION` evidence with `EnforcementOutcome.DECISION_ONLY`.
- Expected decision and actual decision are recorded with the fixed synthetic input.
- Matching expected behavior passes; unexpected policy decisions fail; missing or ambiguous evidence is inconclusive.
- Unknown test IDs return `UNSUPPORTED`.
- Cancellation returns `CANCELLED`; execution exceptions return `ERROR`.
- No result sets `independentConfirmationValidated` and no policy `BLOCKED` result is confirmed prevention.

The other catalog checks (DNS filtering, TLS SNI, family policy, and live per-app attribution) remain disabled with their existing capability labels.

## Planned / Unimplemented

The following capabilities are planned and are not implemented:

- Synthetic malware/phishing detection benchmark.
- In-app test execution runner and real result generation for Protection Test Center.
- Persistent test history storage.

Neither capability should be represented as current protection or production
functionality.

## Synthetic Threat Capability Assessment

Status: COMPLETE — ACCEPT WITH NOTES (test-only; no production
malware/phishing detection capability).

Phase 10.9.11 records a capability assessment. It is not a malware or
phishing protection benchmark.

Completed checkpoints:

- 10.9.11.1 — Capability documentation acceptance review.
- 10.9.11.2 — Test-only synthetic threat capability assessment.
- 10.9.11.3 — Threat assessment model hardening.
- 10.9.11.4 — Read-only completeness and integration readiness audit.
- 10.9.11.5 — Final documentation closure.

Relevant commits:

- 0e2b1e8f8cadd95eec78da56f7158247ab4d920b
- 3888eebdc4dd9078238696a0fe0d20d40b19cdd4
- 443d92560e9a3bf00471bea20e5bd7e36d01b347

Capability status:

- No antivirus or malware detection engine exists.
- No file scanning, executable analysis, or download inspection exists.
- No URL reputation, phishing-page, email, credential-harvesting, or
  redirect-chain detection exists.
- Configured hostname blocking is policy enforcement, not threat detection.
- Synthetic indicators must never be presented as genuine detections.

Result rules:

- Unsupported capabilities must report `UNSUPPORTED`.
- `NOT_DETECTED` requires an actual relevant detector to have been evaluated.
- `DETECTED` requires independent evidence from a genuine detection component.
- `INCONCLUSIVE` means evidence is insufficient.
- Threat assessment results must remain separate from AdBlock metrics.

Safety boundaries:

- Reserved `.test` domains and inert synthetic metadata only.
- No malicious infrastructure.
- No payload execution.
- No real credentials.
- No blocking, quarantine, or production policy changes.
- No production enforcement modifications.

## Related Documents

- [ADBLOCK_ARCHITECTURE.md](ADBLOCK_ARCHITECTURE.md)
- [SYSTEM_OVERVIEW.md](SYSTEM_OVERVIEW.md)
- [Architecture Baseline](../ARCHITECTURE_BASELINE.md)
