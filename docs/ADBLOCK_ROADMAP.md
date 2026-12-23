# NetGate AdBlock Roadmap

**Updated:** 2026-12-23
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

## Pending stages

### Phase 4 — Advanced filter list manager

Phase 4.1 status: Implemented and awaiting acceptance.
Phase 4.2 status: Implemented and awaiting acceptance.
Phase 4.3 status: Implemented and awaiting acceptance.
Phase 4.4 status: Implemented and awaiting acceptance.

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

### Phase 5 — Custom rules and user control

Dependencies: Phase 4 complete.

Phase 5.1 status: Implemented and awaiting acceptance.
Phase 5.2 status: Implemented and awaiting acceptance.
Phase 5.3 status: Implemented and awaiting acceptance.
Phase 5.4 status: Implemented and awaiting acceptance.

Scope:
- User-defined allow and block rules.
- Per-app and per-domain controls.
- Exception and essential-service precedence preserved.
- Conflict handling and clear rule ownership.
- Safe import and export of custom rules.

Acceptance criteria:
- Custom rules do not override protected essential services.
- Invalid rules are rejected.
- Provenance is preserved.
- Focused tests, compile, and lint pass.

### Phase 6 — Safe Search and family protection

Dependencies: Phase 5 complete.

Scope:
- Safe Search enforcement.
- Family protection profiles and schedules.
- Clear policy precedence with existing firewall and AdBlock rules.
- Privacy-conscious reporting.

Acceptance criteria:
- Safe Search and family rules respect existing allow and exception precedence.
- No bypass of core enforcement.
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