# NetGate AdBlock Roadmap

**Updated:** 2026-12-24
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

Scope:
- Advanced protection policies that remain deterministic.
- Any future SNI enhancements stay deferred until the AdBlock roadmap is complete.
- No TLS MITM.
- No broad shared-CDN blocking.

Acceptance criteria:
- Enforcement remains deterministic and explainable.
- No unsafe blocking from passive DNS evidence alone.
- Focused tests, compile, and lint pass.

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