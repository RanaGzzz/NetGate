# NetGate Firewall Roadmap

**Updated:** 2026-12-22  
**Rule:** Finish and accept one major phase before starting the next.

## Current position

Groups 1–4 and Groups 5A–5C are recorded as completed. Groups 5A–5C were accepted and committed locally. Group 5D (Recovery Governor / Crash-Loop Protection) is the current firewall completion phase and its implementation is accepted.

See [FIREWALL_PROJECT_STATUS.md](FIREWALL_PROJECT_STATUS.md) for the detailed progress ledger, commit-location distinctions, validation evidence, and open gaps.

## Phase 1: Finish firewall reliability (current)

### Group 5D deliverables

Group 5D (Firewall Reliability) deliverables:

- Foreground-service lifecycle correction (PR #69 generation race fix is the base; no duplicate work).
- Persisted firewall-state synchronization and race-condition fix: the service is the sole owner of the persisted `is_firewall_enabled` flag; UI toggles no longer write it directly.
- Deterministic regression tests: `NetGateVpnServiceForegroundTest` is the focused suite.
- Lock-ordering and concurrency safety review: documented in `docs/FIREWALL_PROJECT.md`.
- Crash-Loop Protection implementation:
  - Gate 1: recovery data model and termination evidence.
  - Gate 2: v2 persistence, store load results, installation-state detection, migration, and restoration.
  - Gate 3: startup safety coordinator and focused tests.
- Documentation updates: this file and `docs/FIREWALL_PROJECT.md`.

### Group 5D completion checklist

- [x] Recovery Governor implementation accepted.
- [x] Persistence, attempt identity, interrupted-session, and clean-stop corrections implemented.
- [x] Focused recovery tests passed: 47 tests in `com.aistudio.netgate.service.recovery.*`.
- [x] Kotlin compilation passed: `:app:compileDebugKotlin`.
- [x] Recovery documentation and completion record updated with final evidence.
- [ ] Complete final service-integration trace for scheduled retries and all retry gates.
- [ ] Verify VPN Guard / VpnSessionCoordinator slot deferral and resume behavior.
- [ ] Verify concurrency, lock ordering, tunnel serialization, stale generations, and attempt identity.
- [ ] Record exact PASS / FAIL / NOT VERIFIED findings and required fixes.
- [ ] Obtain explicit user acceptance for the complete firewall reliability phase.
- [ ] Physical-device validation on OnePlus NE2213 / Android 16 remains deferred to final NetGate roadmap validation.

Do not close Group 5D solely on unit tests and build success while required service-integration checks remain unverified.

### Validation

- Focused regression tests: `:app:testDebugUnitTest --tests "com.aistudio.netgate.service.NetGateVpnServiceForegroundTest"`.
- Recovery tests: `:app:testDebugUnitTest --tests "com.aistudio.netgate.service.recovery.*"`.
- Full unit test suite: `:app:testDebugUnitTest`.
- Compile: `:app:compileDebugKotlin`.
- Build: `:app:assembleDebug`.

### Status

Group 5D implementation is accepted locally. Physical-device verification remains outstanding. Firewall is not claimed to be 100% verified. All changes remain local until Group 5 is complete and explicitly approved. Nothing has been pushed.

## Phase 2: AdBlock reliability and capability work

Start only after the firewall completion milestone is accepted. Candidate scope for a separate inventory and design:

- Reliability diagnostics and transparent blocking status.
- Filter-list integrity, refresh, parsing, and failure recovery.
- Community list support and list lifecycle.
- Allowlists, exceptions, and conflict handling.
- YouTube and Safe Search behavior, including planned migration/refinement of responsibilities from SNI-specific handling.
- Regression tests for DNS, HTTPS/SNI proxy interaction, and per-app policy enforcement.

This is planning, not a claim that each item is already implemented or approved. Agree scope and acceptance criteria before starting.

## Phase 3: VPN improvements

Start after AdBlock is completed and accepted. First inventory and design:

- VPN lifecycle and session coordination.
- Tunnel reliability and reconnect behavior.
- VPN Guard and external VPN coexistence.
- Diagnostics, observability, and recovery UX.

No VPN enhancement may weaken deterministic firewall enforcement or allow recovery/AI features to bypass policy.

## Later roadmap areas

These are not active Group 5D work:

- Parental profiles, schedules, and privacy dashboard.
- AI assistant / security analyst capabilities, built on structured observable state and without authority over core enforcement.
- Low-power, thermal, and CPU efficiency improvements.
- Broader networking capabilities only after stabilization priorities are satisfied.

## Phase gate

For every major phase:

1. Define agreed scope and acceptance criteria.
2. Implement only that phase.
3. Review actual changed files and behavior.
4. Run focused tests, full tests, compilation, and APK build as appropriate.
5. Record device checks, waivers, and limitations honestly.
6. Update project status and roadmap.
7. Obtain explicit user acceptance.
8. Only then begin the next major phase.

Local commit, push, PR, and merge are separate decisions. Never infer authorization for Git operations from phase acceptance. Automated test success alone does not make a feature fully verified; documented deferred device validation is explicitly allowed.