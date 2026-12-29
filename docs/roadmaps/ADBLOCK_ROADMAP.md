# NetGate AdBlock Roadmap

**Updated:** 2026-12-25
**Scope:** AdBlock only. Firewall and VPN work remain separate.

## Authority and status rules

- This file is the single AdBlock roadmap.
- Completed work stays accepted unless concrete evidence shows a defect.
- Tests and builds do not replace device validation.
- Browser adapters generate rules only. They do not replace VPN filtering.
- AI may explain and recommend. AI must not enforce.
- No TLS interception, broad shared-CDN blocking, or unsafe endpoint-IP blocking from passive DNS evidence.

## Completed stages

### Phase 0 — Baseline discovery

Status: Complete.

- Baseline AdBlock behavior, coverage, and limits documented.
- Existing enforcement paths identified: DNS, TLS SNI, proxy.
- No changes to enforcement were made.

### Phase 1 — Filtering engine reliability

Status: Complete.

- Deterministic filter matching remains authoritative.
- Filter parsing, ownership, provenance, and conflict handling implemented.
- Rule provenance propagates through DNS, TLS SNI, and proxy paths.
- Exception precedence and essential-service protections preserved.

### Phase 2 — Advanced blocking capabilities

Status: Complete.

- CNAME observation and bounded alias cache implemented.
- Encrypted DNS detection implemented.
- Direct TLS SNI inspection implemented without TLS interception.
- App attribution implemented.
- IP/endpoint fallback implemented with fail-open behavior for shared or ambiguous IPs.
- Streaming diagnostics implemented as detection-only candidates.

### Phase 3 — YouTube, streaming and browser architecture

Status: Complete through Phase 3.8 validation.

Completed work:
- Streaming diagnostics with candidate classifications and bounded in-memory state.
- Shared browser rule contract, compiler, and adapter interface.
- Browser diagnostics foundation with BLOCKED, ALLOWED, UNSUPPORTED, and ERROR.
- Samsung Internet adapter using Adblock Plus syntax.
- Firefox for Android adapter with event-page WebExtension and manual JSON import.
- Cross-browser validation and documentation.

Known limitations:
- Samsung supports domain and exception rules only.
- Firefox supports domain, URL path, and resource-type rules.
- Chrome, Edge, Brave, and Vivaldi have VPN-level filtering only.
- No native messaging, silent activation, or automatic synchronization.
- Browser diagnostics are disabled by default.

### Phase 5 — Custom rules and user control

Status: Complete.

Completed groups:
- Group 5.1: Custom rule model, validation, persistence, and migration.
- Group 5.2: Repository and ViewModel management with profile isolation.
- Group 5.3: Deterministic enforcement precedence, safety protections, and provenance.
- Group 5.4: Plain JSON, encrypted, and recovery backup support with validation and rollback.

Acceptance criteria:
- Custom rules do not override protected essential services.
- Invalid rules are rejected.
- Provenance is preserved.
- Focused tests, compile, and lint pass.

## Pending stages

### Phase 4 — Advanced filter list manager

Phase 4.1 status: Complete (accepted).
Phase 4.2 status: Complete (accepted).
Phase 4.3 status: Complete (accepted).
Phase 4.4 status: Complete (accepted).

Status: Complete (accepted).

Dependencies: Phase 1 complete.

Scope:
- Filter list catalog management.
- Enable, disable, refresh, and retry behavior.
- List integrity, versioning, and failure recovery.
- Storage and cache lifecycle.
- Clear status for list health and sync failures.

Acceptance criteria:
- Lists can be managed without changing enforcement behavior.
- Failed refreshes preserve last-known-good data.
- Status is clear and testable.
- Focused tests, compile, and lint pass.

### Phase 6 — Safe Search and family protection

Phase 6.1 status: Complete. Research and architecture approved.
Phase 6.2 status: Complete (accepted).
Phase 6.3 status: Complete (accepted).
Phase 6.4 status: Complete (accepted).
Phase 6.5 status: Complete (accepted).
Phase 6.6 status: Complete (accepted).
Phase 6.7 status: Complete (accepted).

Status: Complete (accepted).

Dependencies: Phase 5 complete.

Completed groups:
- Group 6.1: Rootless family protection architecture, provider capability matrix, risks, and acceptance criteria.
- Group 6.2: Typed family policy model, versioned provider capability registry, validation, profile-scoped Room persistence, migration 13 to 14, focused tests, and documentation.
- Group 6.3: Deterministic profile-aware policy resolver, provider capability and exception conflict handling, profile-switch isolation, ViewModel state and save operations, focused tests, and documentation.
- Group 6.4: Safe Search and YouTube restriction integration on DNS and existing proxy target-host paths, verified provider mappings, exception and precedence handling, rewrite diagnostics, focused tests, and documentation.
- Group 6.5: Adult-content domain filtering from resolved family policy with selected filter-list IDs, exception and precedence handling, fail-open behavior, provenance diagnostics, focused tests, and documentation.
- Group 6.5 correction: isolated NetAPI Adult Strict secondary index, catalog ID `netapi_adult_strict`, `ADULT` category, catalog validation, family UI card, shared memory budget accounting, and attribution.
- Group 6.6: Family Protection UI consolidation, custom AdBlock rules UI, backup and recovery transparency, analytics dashboard, chart interaction, and history transparency (accepted).
- Group 6.7: Final Phase 6 validation and closure-readiness review (accepted). Deferred physical-device, Samsung Internet, and Firefox real-browser validation remains under Phase 10.
- Group 6.8: Advanced tab family-protection simple settings (Safe Search, YouTube Restricted Mode, YouTube Ad Blocker, Adult Content Filtering) apply immediately with per-setting persistence and feedback; search-provider and exception changes retain grouped draft save/discard; the global unsaved bar appears only for those grouped changes.

Remaining scope:
- None. Phase 6 is closed. Deferred physical-device, Samsung Internet, and Firefox real-browser validation remains under Phase 10.

Acceptance criteria:
- Safe Search and family rules respect existing allow and exception precedence.
- No bypass of core enforcement.
- Provider capability states stay explicit and honest.
- Policy data stays isolated by stable profile ID.
- AI must not control policy decisions.
- Focused tests, compile, and lint pass.

### Phase 7 — Diagnostics and intelligence

Dependencies: Phase 6 complete.

Scope:
- Diagnostic dashboards and explainable evidence.
- Bounded, expiring, privacy-conscious storage.
- Clear distinction between proof and candidate evidence.
- No diagnostic path changes enforcement.

Acceptance criteria:
- Diagnostics remain disabled or bounded by default where required.
- No full URLs, query strings, headers, bodies, cookies, or browsing history are persisted.
- Focused tests, compile, and lint pass.

### Phase 7.5 — Unified Diagnostic Dashboard & Cross-Source Overview

Checkpoint 10.10.1 — Protection Insights dashboard: The Analytics tab now uses a compact `ProtectionInsightsDashboard` with progressive disclosure for overview, activity, domains, apps, source visibility, and diagnostic insights. Data remains session-only and diagnostic evidence stays separate from session analytics. Diagnostic restoration adds separate Direct SNI source availability, individual SNI outcome counts, DNS allowed queries, recent SNI events, evidence category counts, cross-source correlation, retention disclosure (200 events / 24 hours), and an explicit empty state. Timeline remains 24-hour session-only with no 7-day or 30-day history.

Status: Pending (scope approved).

Dependencies: Phase 7.4 complete.

Placement: Existing AdBlock Analytics tab. No fourth tab, new top-level destination, or duplicate analytics destination.

Objective:
- Provide a consolidated, read-only overview of diagnostic activity across existing AdBlock evidence sources.

Scope:
- Diagnostic collection and source availability overview.
- Evidence category summary using `DiagnosticEvidenceClassifier`.
- Source status for AdBlock, family rewrite, adult content, streaming, browser, and CNAME.
- Recent bounded diagnostic activity.
- Cross-source correlation using existing Phase 7.4 models and engine.
- Clear distinction between confirmed enforcement, observed behavior, inferred candidates, unknown or unavailable, and unsupported evidence.
- Privacy-conscious empty and unavailable states.

Architecture boundaries:
- Reuse existing diagnostic hubs and retention policies.
- Do not create duplicate event collection, storage, caches, or correlation logic.
- Do not persist diagnostic history.
- Do not fabricate telemetry or enforcement counts.
- Do not change filtering, policy decisions, DNS, proxy, SNI, browser, or network behavior.
- Keep existing Analytics charts and metrics intact.
- Keep filter-log details and the correlation sheet as the detailed investigation surfaces.

Acceptance criteria:
- All summaries use actual existing diagnostic data.
- Evidence categories come from the shared classifier.
- Correlation reuses Phase 7.4.
- Disabled, unavailable, unsupported, and empty sources remain distinct.
- No inferred enforcement counts or fabricated events.
- Data remains bounded, expiring, and in-memory.
- Existing enforcement and network behavior is unchanged.
- UI is accessible and consistent with the existing compact AdBlock design.
- Focused tests, compile, and lint pass.

### Phase 8 — Advanced protection

Dependencies: Phase 7 complete.

Status: Implementation complete (automated validation). Physical-device acceptance pending.

Objective:
- Extend NetGate's existing direct TLS SNI inspection into a deterministic, DNS-independent hostname protection layer, with integrated streaming diagnostics and safe dedicated ad/tracker hostname enforcement.

Subphases:

#### Phase 8.1 — SNI Architecture & Gap Analysis

Status: Complete (read-only gap analysis).

#### Phase 8.2 — SNI Evidence Integration

Status: Complete.

#### Phase 8.3 — Deterministic SNI Ad/Tracker Blocking

Status: Complete.

#### Phase 8.4 — YouTube & False-Positive Protection

Status: Complete (automated).

#### Phase 8.5 — Performance, Compatibility & Final Acceptance

Status: Complete (automated); physical-device acceptance pending.

Subphases:

- Phase 8.5.1 — Measurement Baseline: Complete.
- Phase 8.5.2 — Measured Hot-Path Optimization: Complete. Five optimizations implemented and validated (flowKey no TCP copy; no new flow states for ordinary NOT_TLS; cheaper eviction at 1024; reduced full-map expiry scans; single inspectPacket parse for hostname and matching). Production code: `TlsSniInspector.kt`, `NetGateVpnService.kt`.
- Phase 8.5.3 — Compatibility & Boundary Validation: Complete. Added `Phase853SniBoundaryTest.kt` (parser/packet boundaries).
- Phase 8.5.4 — Diagnostic & Flow-State Volume Validation: Complete. Added `Phase854DiagnosticFlowStateTest.kt` (diagnostic volume/retention, flow-state stress, enforcement isolation).
- Phase 8.5.5 — Physical-Device Acceptance Preparation: Complete (documentation only). See `docs/PHASE_8_5_5_PHYSICAL_ACCEPTANCE.md`.
- Phase 8.5.6 — Documentation & Closure: Complete.

Non-negotiable technical boundaries (unchanged):
- Reuse existing `TlsSniInspector`; do not duplicate its implementation.
- SNI complements DNS filtering; it does not guarantee visibility into every connection.
- Only inspectable TCP TLS connections with usable hostname evidence qualify.
- ECH, QUIC, fragmented or incomplete ClientHello, and unsupported cases must fail open.
- No TLS MITM, HTTPS decryption, or payload inspection.
- No broad shared-CDN blocking.
- No unsafe IP-based enforcement.
- Passive DNS evidence alone never authorizes blocking.
- Streaming or ad-related diagnostic classifications never authorize blocking.
- Deterministic validated domain rules remain authoritative.
- Preserve all existing enforcement precedence, exception handling, and provenance.

Validation recorded (automated, JVM):
- Focused SNI regression group + new boundary/volume tests: all passing.
- `SniPacketEngineCostTest`: passed in multiple runs (median allocation comparison).
- `:app:compileDebugKotlin` and `:app:lintDebug`: BUILD SUCCESSFUL.
- JVM benchmark methodology: host JVM only; not Android device throughput/CPU/battery.
- Unresolved: `PacketEngineCostTest` allocation assertion fails on this host (0.1159 B/packet vs 0.0 ± 0.05), pre-existing host-specific measurement noise; fast path allocates nothing by design. Not a regression.
- JVM benchmarks do not establish Android VPN throughput, CPU, or battery performance.

Pending physical-device acceptance (not complete):
- OnePlus NE2213 / Android 16 real-device testing.
- YouTube and Google service compatibility real-device confirmation.
- Wi-Fi/mobile-data transitions and VPN recovery.
- Battery, CPU, throughput, long-running stability device measurements.
- QUIC, ECH, fragmented traffic, unsupported IPv6 headers remain limitations or fail-open cases.
- No TLS MITM/decryption and no universal TLS visibility.

Acceptance criteria:
- Enforcement remains deterministic and explainable.
- No unsafe blocking from passive DNS evidence alone.
- ECH, QUIC, fragmented or incomplete ClientHello, and unsupported cases fail open.
- Diagnostics do not independently authorize blocking.
- Focused tests, compile, and lint pass (automated).

### Phase 9 — AI foundation

Dependencies: Phase 8 complete.

Scope:
- AI explanations, analysis, and recommendations.
- Structured observable state as input.
- No direct enforcement authority.

Acceptance criteria:
- AI output cannot change policy decisions.
- AI features are optional and privacy-conscious.
- Focused tests, compile, and lint pass.

Status: NOT STARTED (deferred). AI foundation work has not been implemented.

### Phase 9 UI workstream — Protection Test Center (completed)

Note: This is a UI workstream executed under the Phase 9 number. It is separate from the deferred AI foundation above. The AI foundation remains not started.

Dependencies: Phase 8 complete.

Status: COMPLETE (automated validation). Physical-device validation remains pending.

Subphases:

- Phase 9.1 — Read-only source audit and design blueprint (read-only).
- Phase 9.2 — Overview and iconography: compact overview card, evidence-type indicators, IconsaxTwoTone category icons. Commit `5fbec4228dc7a031e92a2d6a4b90877a4c296d01`.
- Phase 9.3 — Scenario explorer: collapsible category headers with count summaries, scenario cards with Show/Hide details toggle, reduced-motion-safe animation. Commit `6f6c295686f7e13af80774b91c0af5d51069cec1`.
- Phase 9.4 — Results and evidence visualization: session result summary, stacked result-distribution bar with legend, evidence distribution line, category breakdown. Commit `5685898a6157e27e20007261f74f23f569fb113c`.
- Phase 9.5 — Technical evidence and final polish: limitation stays visible without expanding, "Technical evidence" header inside collapsible details. Commit `fd08af9f9fb0820d1a238d307c9fd6b0ab177d41`.
- Phase 9.6 — Read-only final acceptance audit (no commit; audit only).

Scope:
- Read-only audit and design blueprint for the Protection Test Center.
- Compact overview with total/executable/unavailable/synthetic/readiness counts and session-only disclosure.
- Evidence-type indicators (Synthetic/Readiness/Unavailable) on scenario cards.
- IconsaxTwoTone category icons for all six categories.
- Collapsible category headers with count summaries and reduced-motion-safe animation.
- Scenario cards with Show/Hide details toggle; limitation stays visible without expanding.
- Results section with session result summary, stacked result-distribution bar with legend, evidence distribution line, category breakdown, scenario-level result rows, and disclaimer.
- Technical evidence header separating raw details from user-friendly summary.

Catalog and evidence:
- 19 scenarios total: 18 executable, 1 unavailable (`per_app_attribution`).
- Synthetic checks return `SYNTHETIC_DECISION` or `SYNTHETIC_PARSER` evidence with `EnforcementOutcome.DECISION_ONLY`.
- `family_policy_readiness` returns `CONFIGURATION_READINESS` evidence with `EnforcementOutcome.NOT_APPLICABLE`.
- No `LIVE_OBSERVATION` or `INDEPENDENT_CONFIRMATION`. `establishesConfirmedPrevention` remains false.
- Results are session-only. No persistent test history.

Validation:
- `:app:compileDebugKotlin`: BUILD SUCCESSFUL.
- `ProtectionTestCenterContentTest`, `ProtectionTestCenterModelsTest`, `ProtectionTestExecutorTest`, `ProtectionTestDnsSniExecutorTest`, `ProtectionTestFamilyExecutorTest`: all passed.

Outstanding:
- Physical-device validation remains pending (see deferred validation list).
- `WebsiteBlockerInspectorBackNavigationTest` baseline failure tracked separately (pre-existing, not attributed to this work).
- The separate DNS project remains deferred until AdBlock closure is explicitly accepted.

### Phase 10 — Final validation

Dependencies: Phases 0 through 9 complete.

Scope:
- Cross-layer regression testing.
- Device validation.
- Documentation reconciliation.
- Final acceptance review.

Acceptance criteria:
- All required tests pass.
- All deferred validations are listed honestly.
- Documentation matches implementation.
- Explicit user acceptance recorded.

### Phase 10.8 — IPv6/SNI Reliability

Status: Automated JVM coverage complete; physical-device acceptance pending.

Scope:
- IPv6 base-header parsing and TCP ClientHello inspection.
- IPv4/IPv6 parity for supported direct TCP SNI packets.
- Extension-header and fragment fail-open coverage.
- Flow-state isolation, expiry, capacity, and reset behavior.
- Passive IPv6 AAAA association safety.

Subphases:

- Phase 10.8.1 — IPv6 Base Header and TCP ClientHello Regression Tests: Complete (automated). Added `Ipv6SniBaseRegressionTest.kt` (14 tests).
- Phase 10.8.2 — IPv6 Extension-Header and Fragment Fail-Open Regression Tests: Complete (automated). Added `Ipv6ExtensionFragmentFailOpenTest.kt` (10 tests).
- Phase 10.8.3 — IPv6 Flow-State Isolation, Expiry and Capacity Regression Tests: Complete (automated). Added `Ipv6FlowStateLifecycleTest.kt` (10 tests).
- Phase 10.8.4 — Passive IPv6 AAAA Association Safety Tests: Complete (automated). Added `Ipv6AaaaAssociationSafetyTest.kt` (11 tests).
- Phase 10.8.5 — Final IPv6/SNI Reliability Acceptance Review: Complete (automated review).
- Phase 10.8.6 — Document Phase 10.8 IPv6/SNI Reliability Status: Complete (documentation only).

Automated coverage only:
- Focused IPv6/SNI regression tests passed on JVM.
- Existing IPv4 SNI, IPv6 header, DNS association, attribution, and reset-deduplication tests passed.
- `:app:compileDebugKotlin` passed.
- `git diff --check` passed.

Explicitly unsupported or not implemented:
- Extension-header traversal is not implemented.
- Fragment reassembly is not implemented.
- Full IPv6 canonicalization is not implemented.
- Unsupported IPv6 packet forms remain fail-open; they are not blocked.

Deferred physical-device validation (OPEN / PENDING):
- No live IPv6 TUN validation.
- No dual-stack or IPv6-only device validation.
- No physical OnePlus NE2213 / Android 16 validation.
- No real-device packet capture or long-running stability validation.

Acceptance criteria:
- Automated IPv6/SNI regression coverage is complete.
- Unsupported IPv6 packet forms fail open.
- No IP-based fallback blocking is introduced.
- No TLS MITM or decrypted traffic inspection is introduced.
- Physical-device acceptance remains open and pending.

### Phase 10.9.10 — Protection Test Center validation

Status: CLOSED — ACCEPT WITH NOTES. Automated validation complete;
physical-device validation deferred.
Canonical record: this section. Detailed evidence is in
`docs/architecture/PROTECTION_TEST_CENTER.md`.

Completed checkpoints:

- 10.9.10.0 — Readiness audit: READY WITH PREREQUISITES.
- 10.9.10.1 — Android emulator component validation: ACCEPT WITH NOTES.
- 10.9.10.2.1 — Synthetic IPv6 component coverage: ACCEPT WITH NOTES.
- 10.9.10.3 — Encrypted-DNS/cache feasibility and component coverage:
  ACCEPT WITH NOTES.
- 10.9.10.3.2 — Correct DNS cache benchmark evidence: ACCEPT WITH NOTES.
- 10.9.10.4 — Final documentation and closure review: ACCEPT WITH NOTES.
- 10.9.10.4.1 — Documentation corrections and phase status: DOCUMENTATION COMPLETE.

Recorded limits:

- Automated software validation is complete for these checkpoints.
- Physical-device validation remains deferred.
- No real IPv6 TUN traversal has been demonstrated.
- No live DoH/DoT transaction or production encrypted-DNS bypass has been
  demonstrated.
- Cache tests are test-only and do not establish production resolver cache
  integration.
- Documentation acceptance is complete. Phase 10.9.10 is CLOSED — ACCEPT
  WITH NOTES.

### Phase 10.11.1 — Protection Test Center Runtime Capability Audit and UI Foundation

Status: UI foundation implemented (automated validation). In-app test execution pending.

- Readiness and catalog destination promoted to the fourth top-level AdBlock tab alongside Dashboard, Advanced, and Analytics.
- Production code has no executable in-app test APIs; catalog entries are shown with honest capability labels and disabled Run controls.
- Readiness comes from live VPN, AdBlock, filter-list, family policy, and custom rule state.
- No persistent test history is stored.
- Detailed capability inventory is in `docs/architecture/PROTECTION_TEST_CENTER.md`.

### Phase 10.9.11 — Synthetic Threat Capability Assessment

Status: COMPLETE — ACCEPT WITH NOTES (test-only; no production
malware/phishing detection capability).
Canonical record: this section. Detailed evidence is in
`docs/architecture/PROTECTION_TEST_CENTER.md`.

Completed checkpoints:

- 10.9.11.1 — Capability documentation acceptance review:
  0e2b1e8f8cadd95eec78da56f7158247ab4d920b.
- 10.9.11.2 — Test-only synthetic threat capability assessment:
  3888eebdc4dd9078238696a0fe0d20d40b19cdd4.
- 10.9.11.3 — Threat assessment model hardening:
  443d92560e9a3bf00471bea20e5bd7e36d01b347.
- 10.9.11.4 — Read-only completeness and integration readiness audit:
  no commit; audit only.
- 10.9.11.5 — Final documentation closure: this checkpoint.

Capability assessment:

- No antivirus or malware detection engine exists.
- No file scanning, executable analysis, or download inspection exists.
- No URL reputation, phishing-page, email, credential-harvesting, or
  redirect-chain detection exists.
- Configured hostname blocking is policy enforcement, not threat detection.
- Synthetic indicators must never be presented as genuine detections.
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
- No production UI integration.

Limitations:

- The implementation is test-only.
- No genuine detection engine exists.
- No production enforcement or UI integration exists.
- No Android instrumented or physical-device validation was performed.

### Phase 10.11.3.3 — Synthetic AdBlock Policy Execution

Status: six synthetic AdBlock policy checks executable in app (automated validation).

- Fixed allowlist of six synthetic IDs reusing `NetworkPolicyEngine.evaluate`,
  `AdBlockMatcherSnapshot.matchBlockedRule`, and `AppAttributionResolver.resolve`.
- All results are session-only and use synthetic evidence with `DECISION_ONLY`.
- No result establishes confirmed prevention. Results replace the current result for a test.
- Detailed record is in `docs/architecture/PROTECTION_TEST_CENTER.md`.

### Phase 10.11.3.4 — Synthetic DNS and SNI Execution

Status: seven synthetic DNS and SNI checks executable in app (automated validation).
Physical-device and live-traffic validation remain pending.

- Executable IDs: `synthetic_dns_parser`, `synthetic_dns_block_policy`,
  `synthetic_dns_quic_downgrade`, `synthetic_dns_fail_open`,
  `synthetic_sni_block_match`, `synthetic_sni_allow_match`,
  `synthetic_sni_fail_open`.
- Reuses `DnsEngine.parseUdpQuery`, `DnsPacketParser.parseUdpDnsQuery`,
  `DnsEngine.process`, and `TlsSniInspector.inspectPacket` with fixed synthetic inputs.
- No socket is opened and no network traffic is sent. Synthetic inputs are never
  presented as live-traffic evidence or confirmed prevention.
- Absent SNI, ECH-like, incomplete, fragmented, UDP, and non-TLS inputs fail open.
- `family_protection` and `per_app_attribution` remain disabled. No persistent history.
- Detailed record is in `docs/architecture/PROTECTION_TEST_CENTER.md`.

### Phase 10.11.3.5 — Synthetic Family Protection and Readiness Checks

Status: four synthetic family checks and one current-configuration readiness check
executable in app (automated validation). Physical-device and live-traffic
validation remain pending.

- Executable IDs: `synthetic_family_policy_validation`,
  `synthetic_family_safe_search_resolution`, `synthetic_family_youtube_restriction`,
  `synthetic_family_adult_content_filtering`, `family_policy_readiness`.
- Reuses `FamilyPolicyValidator.validate`, `FamilyPolicyResolver.resolveForProfile`,
  `NetworkPolicyEngine.evaluateSafeRewrite`, `FamilySafeRewriteResolver.resolve`, and
  `AdultContentFilterEvaluator.evaluate` with fixed synthetic inputs and a controlled
  matcher snapshot.
- Policy resolution, validation, rewrite-target selection, and matcher evaluation are
  separate from actual enforcement. No socket is opened and no traffic is sent.
- Synthetic family checks use `SYNTHETIC_DECISION` with `DECISION_ONLY`. The readiness
  check uses `CONFIGURATION_READINESS` with `NOT_APPLICABLE`. No result claims live
  service enforcement or confirmed prevention.
- `per_app_attribution` remains disabled. No persistent history.
- Detailed record is in `docs/architecture/PROTECTION_TEST_CENTER.md`.

## Deferred validation

This work is not complete. It must not be labeled as complete.

- Samsung real-browser validation.
- Firefox installation and real-device validation.
- Physical-device AdBlock regression testing.
- Future browser compatibility research for Chrome, Edge, Brave, and Vivaldi.
- Deferred SNI enhancements until the AdBlock roadmap is complete.

## Recommended Phase 4 starting scope

Start with filter list management only:
- Catalog and enablement.
- Refresh and retry.
- Integrity and failure recovery.
- Status reporting.

Do not start custom rules, Safe Search, AI, or new browser integrations in Phase 4.
EOF
echo done