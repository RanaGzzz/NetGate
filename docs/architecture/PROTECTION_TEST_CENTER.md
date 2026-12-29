# NetGate Protection Test Center

Status: IMPLEMENTED with DEVICE_VALIDATION_PENDING areas
Last verified commit: `fd08af9f9fb0820d1a238d307c9fd6b0ab177d41`
Last reviewed date: 2026-12-29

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

## Phase 10.11.3.4 — Synthetic DNS and SNI Execution

Status: seven additional executable synthetic checks are in app (automated validation).
Family-policy and live-traffic checks remain non-executable. Physical-device and
live-traffic validation remain pending.

Source references:
- `app/src/main/java/com/aistudio/netgate/testcenter/runtime/ProtectionTestExecutor.kt`
- `app/src/main/java/com/aistudio/netgate/testcenter/runtime/SyntheticPacketFixtures.kt`
- `app/src/main/java/com/aistudio/netgate/ui/ProtectionTestCenterModels.kt`
- `app/src/main/java/com/aistudio/netgate/ui/ProtectionTestCenterContent.kt`
- `app/src/main/java/com/aistudio/netgate/ui/WebsiteBlockerScreen.kt`
- `app/src/test/java/com/aistudio/netgate/ProtectionTestDnsSniExecutorTest.kt`
- `app/src/test/java/com/aistudio/netgate/ProtectionTestExecutorTest.kt`
- `app/src/test/java/com/aistudio/netgate/ProtectionTestCenterModelsTest.kt`
- `app/src/test/java/com/aistudio/netgate/ProtectionTestCenterContentTest.kt`

The two placeholder catalog IDs (`dns_filtering`, `sni_filtering`) were replaced by
seven executable synthetic IDs. The catalog now has 15 scenarios: 13 executable
synthetic checks and 2 disabled checks (`family_protection`,
`per_app_attribution`).

Stable executable DNS test IDs and production paths:
- `synthetic_dns_parser`: `DnsEngine.parseUdpQuery` → `DnsPacketParser.parseUdpDnsQuery`
  and `DnsPacketParser.extractQueryType` on fixed synthetic IPv4 and IPv6 UDP/53
  query packets. Expects the production parser fields for domain, query type,
  address family, and destination port.
- `synthetic_dns_block_policy`: `DnsEngine.parseUdpQuery` → `DnsEngine.process`
  with a controlled website BLOCK rule from `NetworkPolicy.fromPreferencesAndRules`.
  Expects `DnsOutcome.Blocked` with `WEBSITE_BLOCKLIST` category and `CUSTOM_RULE` /
  `GLOBAL` provenance, and a production-built NXDOMAIN response packet.
- `synthetic_dns_quic_downgrade`: `DnsEngine.parseUdpQuery` → `DnsEngine.process`
  on a synthetic SVCB/HTTPS query with QUIC downgrade enabled. Expects
  `DnsOutcome.QuicDowngraded` and a production-built NODATA response packet.
- `synthetic_dns_fail_open`: `DnsEngine.parseUdpQuery` → `DnsPacketParser.parseUdpDnsQuery`
  on malformed, truncated, non-UDP, DNS-response, compressed-question, and
  wrong-port synthetic packets. Expects every packet to return null (fail-open).

Stable executable SNI test IDs and production paths:
- `synthetic_sni_block_match`: synthetic IPv4 TCP TLS ClientHello for
  `tracker.synthetic-sni.test` inspected by `TlsSniInspector.inspectPacket` with a
  controlled `AdBlockMatcherSnapshot` carrying filter-list metadata. Expects the
  extracted host and `BLOCKED` with `FILTER_LIST` provenance, list ID, list title,
  and `TRACKER` reason.
- `synthetic_sni_allow_match`: the same synthetic ClientHello with both a synthetic
  block and filter exception. Expects `ALLOWED` with the `Filter exception` reason.
- `synthetic_sni_fail_open`: fixed synthetic absent-SNI, ECH-like (ECH extension and
  no server_name), incomplete ClientHello, fragmented IPv4, UDP, and non-TLS TCP
  payloads inspected by `TlsSniInspector.inspectPacket` with a blocking snapshot.
  Expects `NO_SNI`, `NO_SNI`, `INCOMPLETE`, `UNSUPPORTED`, `UNSUPPORTED`, and
  `NOT_TLS`; no case may return `BLOCKED` or `ALLOWED`.

Execution boundary rules:
- Fixed allowlist of 13 test IDs. The UI cannot supply hostnames, package names,
  or packet bytes.
- Synthetic DNS and TLS packet bytes are built by `SyntheticPacketFixtures` and
  never sent. No socket is opened. The DNS block and QUIC paths return before
  transport resolution. The SNI inspector is called directly without VPN flow
  state or TUN writes.
- No persistent history. Results remain session-only and a new run replaces the
  current result for that test.
- The existing Run control, result cards, and four-tab navigation are unchanged.
  The progress label now states that synthetic checks use no live traffic.

Evidence and result semantics:
- Parser and fail-open checks return `SYNTHETIC_PARSER` evidence.
- DNS block, QUIC downgrade, and SNI decision checks return `SYNTHETIC_DECISION`
  evidence.
- Every check uses `EnforcementOutcome.DECISION_ONLY` and leaves
  `independentConfirmationValidated` false.
- Observations are derived from actual returned production parser, pipeline, and
  inspector outputs. Unexpected outputs fail; missing or ambiguous evidence is
  inconclusive; unknown test IDs return `UNSUPPORTED`.
- No synthetic DNS or SNI result proves live traffic prevention, remote delivery
  prevention, real-device coverage, or live OS network behavior.
- Fail-open behavior is verified by the production code; production safety
  behavior was not changed.

Known limitations of this phase:
- `FamilyProtection` and live per-app attribution checks remain disabled.
- Synthetic DNS results do not show that the VPN TUN loop, upstream resolver,
  cache, or remote DNS server behaves the same way on a real device.
- Synthetic SNI results do not show that a real TCP/TLS flow is reset on a real
  device or that remote delivery stopped.
- The matcher snapshot lookup path still records in-memory lookup metrics
  (existing production behavior).
- Physical-device and live-traffic validation remain explicitly pending.

## Phase 10.11.3.5 — Synthetic Family Protection and Readiness Checks

Status: four synthetic family checks and one current-configuration readiness check
are executable in app (automated validation). Live per-app attribution remains
disabled. Physical-device and live-traffic validation remain pending.

Source references:
- `app/src/main/java/com/aistudio/netgate/testcenter/runtime/ProtectionTestExecutor.kt`
- `app/src/main/java/com/aistudio/netgate/ui/ProtectionTestCenterModels.kt`
- `app/src/main/java/com/aistudio/netgate/ui/ProtectionTestCenterContent.kt`
- `app/src/main/java/com/aistudio/netgate/ui/WebsiteBlockerScreen.kt`
- `app/src/main/java/com/aistudio/netgate/data/model/FamilyPolicyResolver.kt`
- `app/src/main/java/com/aistudio/netgate/data/model/FamilyPolicyValidator.kt`
- `app/src/main/java/com/aistudio/netgate/data/model/FamilyProviderRegistry.kt`
- `app/src/main/java/com/aistudio/netgate/service/policy/FamilySafeRewriteResolver.kt`
- `app/src/main/java/com/aistudio/netgate/service/policy/AdultContentFilterEvaluator.kt`
- `app/src/test/java/com/aistudio/netgate/ProtectionTestFamilyExecutorTest.kt`
- `app/src/test/java/com/aistudio/netgate/ProtectionTestExecutorTest.kt`
- `app/src/test/java/com/aistudio/netgate/ProtectionTestCenterModelsTest.kt`
- `app/src/test/java/com/aistudio/netgate/ProtectionTestCenterContentTest.kt`

The disabled `family_protection` placeholder was replaced by five executable
scenarios. The catalog now has 19 scenarios: 18 executable checks
(17 synthetic checks and one current-configuration readiness check) and 1
disabled check (`per_app_attribution`).

Stable executable Family Protection test IDs and production paths:
- `synthetic_family_policy_validation`: `FamilyPolicyValidator.validate` and
  `FamilyPolicyResolver.resolveForProfile` on fixed synthetic policies. Expects the
  valid policy to be accepted, invalid, incomplete, and contradictory configurations
  to be rejected, an invalid stored policy to fall back to profile defaults with
  `STORED_POLICY_INVALID_DEFAULTED`, and an unknown profile ID to fail.
- `synthetic_family_safe_search_resolution`: `FamilyPolicyResolver.resolveForProfile`
  and `NetworkPolicyEngine.evaluateSafeRewrite`. Expects verified search providers
  (Google, Bing, DuckDuckGo) to resolve to their documented aliases; enabled/excluded
  conflicts, unknown and detection-only providers, and a missing search provider to
  keep Safe Search off with the documented decision codes.
- `synthetic_family_youtube_restriction`: `FamilyPolicyResolver.resolveForProfile`
  and `NetworkPolicyEngine.evaluateSafeRewrite`. Expects the family-safe default to
  use `restrictmoderate.youtube.com`, strict mode to use `restrict.youtube.com`, and
  off or excluded YouTube providers to select no rewrite target.
- `synthetic_family_adult_content_filtering`: `FamilyPolicyResolver.resolveForProfile`,
  `FamilyPolicyValidator.validate`, and `AdultContentFilterEvaluator.evaluate` with
  a controlled `AdBlockMatcherSnapshot`. Expects a selected adult list to return
  `BLOCK` with `ADULT_CONTENT` category and `FILTER_LIST` provenance, family
  exception domains to return `EXCEPTION_ALLOWED`, unselected-list, missing matcher,
  missing list evidence, incomplete adult load, and no-match cases to fail open, and
  an empty or non-adult configuration to be rejected or disabled.
- `family_policy_readiness`: reads the current `FamilyProtectionUiState` for the
  active profile. Expects a loaded, error-free resolved policy whose profile matches
  the active profile, passes `FamilyPolicyValidator.validate`, and has internally
  consistent Safe Search, YouTube, adult-content, and provider values. Missing,
  loading, or errored state is `INCONCLUSIVE`; mismatch or invalid state is `FAILED`.
  It reports only the current resolved configuration and never changes policy.

Evidence and result semantics:
- The four synthetic family checks return `SYNTHETIC_DECISION` evidence with
  `EnforcementOutcome.DECISION_ONLY` and `independentConfirmationValidated = false`.
- `family_policy_readiness` returns `CONFIGURATION_READINESS` evidence with
  `EnforcementOutcome.NOT_APPLICABLE` and `independentConfirmationValidated = false`.
  It is not synthetic and not live-traffic evidence.
- No family result claims live service enforcement or network traffic prevention.
- Policy resolution, validation, rewrite target selection, and matcher evaluation
  are separate from actual DNS, proxy, TUN, or remote enforcement.
- Unexpected production outputs fail; missing or ambiguous evidence is inconclusive;
  old or unknown IDs return `UNSUPPORTED`.
- Results remain session-only and a new run replaces the current result for that test.

Known limitations of this phase:
- Safe Search and YouTube results are policy and rewrite-target selections only. They
  do not show that the live DNS rewrite path returned an alias answer to a real client
  or changed remote content.
- Adult-content results use a controlled matcher snapshot. They do not prove that real
  adult filter lists are loaded or that live requests were blocked.
- The readiness check reads the already-resolved state. It does not perform a new
  persistence read or verify the VPN or DNS path is running.
- `per_app_attribution` remains disabled with `REQUIRES_LIVE_TRAFFIC`.
- Physical-device and live-traffic validation remain explicitly pending.

## Planned / Unimplemented

The following capabilities are planned and are not implemented:

- Synthetic malware/phishing detection benchmark.
- Live per-app attribution checks in the Protection Test Center.
- Live-traffic evidence collection for Protection Test Center checks.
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

## Phase 9 Protection Test Center UI Workstream (Phases 9.1–9.6)

Status: IMPLEMENTED (automated validation). Physical-device validation remains pending.

Source reference:
- `app/src/main/java/com/aistudio/netgate/ui/ProtectionTestCenterContent.kt`
- `app/src/main/java/com/aistudio/netgate/ui/ProtectionTestCenterModels.kt`
- `app/src/main/java/com/aistudio/netgate/ui/AdBlockTestCenterTab.kt`
- `app/src/main/java/com/aistudio/netgate/testcenter/runtime/ProtectionTestExecutor.kt`

### Catalog and availability

- The catalog contains 19 scenarios.
- 18 scenarios are executable in app.
- 1 scenario is unavailable: `per_app_attribution` (capability `REQUIRES_LIVE_TRAFFIC`, `executable=false`, `exactAttributionAvailable=false`).
- No new scenarios were added during Phase 9. The catalog and executor were not changed.

### Evidence semantics

- Executable synthetic checks return `SYNTHETIC_DECISION` or `SYNTHETIC_PARSER` evidence with `EnforcementOutcome.DECISION_ONLY`.
- `family_policy_readiness` returns `CONFIGURATION_READINESS` evidence with `EnforcementOutcome.NOT_APPLICABLE`.
- No scenario returns `LIVE_OBSERVATION` or `INDEPENDENT_CONFIRMATION`.
- `establishesConfirmedPrevention` remains false for all test-center results.
- A `BLOCKED` policy decision is not confirmed prevention. `WRITE_ACCEPTED` is not proof of remote prevention.
- Synthetic evidence is labeled as synthetic and is not a live protection test.
- Readiness evidence is labeled as configuration readiness and is not live enforcement.

### UI changes (Phase 9.1–9.5)

- 9.1: Read-only source audit and design blueprint.
- 9.2: Compact overview card with total/executable/unavailable/synthetic/readiness counts and session-only disclosure. Evidence-type indicators (Synthetic/Readiness/Unavailable) on scenario cards. IconsaxTwoTone category icons.
- 9.3: Collapsible category headers with count summaries and reduced-motion-safe animation. Scenario cards gained a Show/Hide details toggle; detailed evidence moved behind progressive disclosure (expanded by default). Limitation remains visible without expanding.
- 9.4: Results section renamed to "Results and evidence". Added session result summary, compact horizontal stacked result-distribution bar with legend, evidence distribution line, and category breakdown lines. Preserved scenario-level result rows and disclaimer.
- 9.5: Limitation moved out of the collapsible block. Added a "Technical evidence" header inside the collapsible details. Reduced-motion and accessibility preserved.

### Session-only semantics

- Results are session-only. No persistent test history is stored.
- A new run replaces the current result for that test.
- Running state is cleared on completion, cancellation, error, or screen exit.

### Phase 9 implementation commits

- `5fbec4228dc7a031e92a2d6a4b90877a4c296d01` — feat(adblock): improve test center overview
- `6f6c295686f7e13af80774b91c0af5d51069cec1` — feat(adblock): improve test scenario explorer
- `5685898a6157e27e20007261f74f23f569fb113c` — feat(adblock): visualize test center results
- `fd08af9f9fb0820d1a238d307c9fd6b0ab177d41` — feat(adblock): polish test center evidence details

### Validation

- `:app:compileDebugKotlin`: BUILD SUCCESSFUL.
- `ProtectionTestCenterContentTest`: passed.
- `ProtectionTestCenterModelsTest`: passed.
- `ProtectionTestExecutorTest`: passed.
- `ProtectionTestDnsSniExecutorTest`: passed.
- `ProtectionTestFamilyExecutorTest`: passed.

### Known limitations

- No live traffic observation or independent confirmation exists in the test center.
- No persistent test history.
- No cancellation button wired in the UI (executor supports cancellation).
- Physical-device validation remains pending.

### Deferred physical-device validation

- OnePlus NE2213 / Android 16 real-device testing.
- Wi-Fi/mobile-data transitions and VPN recovery.
- Battery, CPU, throughput, long-running stability measurements.
- QUIC, ECH, fragmented traffic, unsupported IPv6 headers remain limitations or fail-open cases.
- Dual-stack / IPv6 TUN validation.
- Samsung Internet and Firefox real-browser validation.

### Pre-existing test issue tracked separately

- `WebsiteBlockerInspectorBackNavigationTest` fails at `ad_analytics_dashboard_card` scroll lookup on original and refactored code. This is a pre-existing baseline failure and is not attributed to the UI work.
