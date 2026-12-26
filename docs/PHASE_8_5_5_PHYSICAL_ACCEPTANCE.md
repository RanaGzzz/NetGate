# NetGate Phase 8.5.5 — Physical-Device Acceptance Preparation

Status: Preparation only. Physical-device execution is pending. No device was available or tested.

## 1. Test Environment (target)

- Device: OnePlus NE2213
- OS: Android 16 (SDK 36)
- App: NetGate debug build from official `main` worktree (current HEAD)
- Configuration: AdBlock enabled, SNI inspection enabled, diagnostics enabled, VPN permission granted
- Required permissions: VPN, network access, notification (if used), battery optimization exemption recommended
- Baseline (VPN disabled): record normal browsing, YouTube playback, Play Store, sign-in, and connectivity checks before enabling VPN

## 2. Acceptance Scenarios

For each scenario: preconditions, actions, expected behavior, pass/fail criteria, evidence, recovery.

### S1. YouTube app playback, seeking, thumbnails, recommendations, authentication
- Preconditions: VPN enabled, AdBlock enabled.
- Actions: open YouTube app; play a video; seek; scroll recommendations; open thumbnails; sign in if prompted.
- Expected: playback starts and continues; no stalls from SNI blocking; essential Google/YouTube hosts pass through.
- Pass: no buffering caused by blocked essential hosts; no app crash.
- Evidence: screen recording, logcat, AdBlock diagnostic snapshot, VPN status.
- Recovery: if a false positive occurs, capture hostname, source list/rule, provenance, app attribution, diagnostic outcome before changing settings.

### S2. YouTube browser playback and authentication
- Preconditions: VPN enabled.
- Actions: open a browser; play a YouTube video; sign in to Google.
- Expected: playback and sign-in succeed.
- Pass: no blocked essential host.
- Evidence: screenshot, diagnostics.

### S3. Google Play, Google sign-in, FCM, connectivity checks
- Preconditions: VPN enabled.
- Actions: open Play Store; sign in; wait for push; run connectivity check.
- Expected: all succeed; FCM traffic passes.
- Pass: no service disruption.
- Evidence: screenshots, diagnostics.

### S4. Dedicated ad/tracker SNI blocking while ordinary HTTPS stays functional
- Preconditions: VPN enabled; filter lists enabled.
- Actions: browse sites with known ad/tracker domains; browse ordinary HTTPS sites.
- Expected: ad/tracker SNI hosts blocked (reset) where inspectable; ordinary HTTPS continues.
- Pass: blocking observed for dedicated ad/tracker hosts; no breakage of ordinary sites.
- Evidence: diagnostics with hostname, provenance, matched rule.

### S5. Custom ALLOW/BLOCK rules and filter-list exceptions
- Preconditions: VPN enabled; custom rules configured.
- Actions: test a custom BLOCK domain, a custom ALLOW over a blocked domain, and a filter-list exception.
- Expected: custom BLOCK enforced; custom ALLOW and exceptions override blocks.
- Pass: results match rule precedence.
- Evidence: diagnostics provenance (CUSTOM_RULE vs BUILTIN_CORE).

### S6. SNI diagnostic accuracy, provenance, attribution, confirmed reset behavior
- Preconditions: VPN enabled; diagnostics enabled.
- Actions: trigger blocked SNI; send ACK/FIN/retransmission; check diagnostics.
- Expected: one diagnostic event per meaningful outcome; confirmed blocked flow suppresses repeats; provenance and app attribution correct.
- Pass: no duplicate events for repeats; correct attribution.
- Evidence: diagnostic snapshot, flow-state count.

### S7. ECH and unavailable SNI fail-open
- Preconditions: VPN enabled.
- Actions: connect to a host using ECH or with unavailable SNI.
- Expected: traffic passes (fail open); no block.
- Pass: no false positive.
- Evidence: diagnostics status (NO_SNI/UNSUPPORTED).

### S8. QUIC/HTTP3 limitations and fallback
- Preconditions: VPN enabled.
- Actions: browse a QUIC-enabled site; observe fallback to TCP/TLS.
- Expected: QUIC not inspected (fail open); fallback works.
- Pass: no crash; connectivity maintained.
- Evidence: diagnostics (UNSUPPORTED for UDP).

### S9. Wi-Fi and mobile-data operation (separate)
- Preconditions: VPN enabled.
- Actions: repeat S1–S4 on Wi-Fi, then on mobile data.
- Expected: same behavior on both transports.
- Pass: no transport-specific failure.
- Evidence: per-transport notes.

### S10. Airplane-mode transitions, network switching, VPN recovery
- Preconditions: VPN enabled.
- Actions: toggle airplane mode; switch Wi-Fi/mobile; re-enable network.
- Expected: VPN recovers; no crash; flow state cleared/rebuilt as needed.
- Pass: connectivity restored.
- Evidence: logcat, VPN status.

### S11. AdBlock disable/re-enable
- Preconditions: VPN enabled.
- Actions: disable AdBlock; browse; re-enable AdBlock.
- Expected: when disabled, no SNI blocking; when re-enabled, blocking resumes.
- Pass: behavior toggles correctly.
- Evidence: diagnostics enabled flag effect.

### S12. 30–60 minute VPN stability and battery impact
- Preconditions: VPN enabled.
- Actions: leave VPN active 30–60 minutes with normal usage.
- Expected: no crash; bounded flow state (<=1024); no memory growth; acceptable battery impact.
- Pass: stable throughout.
- Evidence: memory/battery stats, flow-state count, logcat.

## 3. Evidence Collection

For each scenario capture: preconditions, exact actions, expected behavior, pass/fail criteria, evidence (screenshots/recordings/logcat/diagnostics), recovery steps for false positives (capture hostname, source list/rule, provenance, app attribution, diagnostic outcome before changing settings).

## 4. Validation Against Existing Implementation

- Automated validation already passed: Phase 8.2–8.5.4 unit tests (SNI integration, blocking, compatibility, fail-open, reset dedup, packet bookkeeping, per-app firewall, cost, boundary, diagnostic/flow-state volume). Compile and lint pass.
- Physical-only behavior awaiting device execution: S1–S12 above.
- Unsupported/platform limitations: QUIC/HTTP3 not inspected (fail open); ECH fails open; IPv4 fragments unsupported; IPv6 extension headers unsupported; no TLS MITM/decryption; no universal TLS visibility; YouTube ad removal not guaranteed.

## 5. Traceability Table

| Scenario | Existing Tests | Implementation Paths |
|---|---|---|
| S1–S3 YouTube/Google essential | Phase84CompatibilityTest, Phase83TargetedAcceptanceTest | TlsSniInspector.isBlockedHost/matchHost, essential passthrough |
| S4 ad/tracker blocking | Phase83SniBlockingTest, Phase84CompatibilityTest | TlsSniInspector.inspectPacket, completeInspection |
| S5 custom rules/exceptions | Phase84CompatibilityTest, AdCustomRuleEnforcementTest | AdBlockFilterEngine.buildMatcherSnapshot, matchHost |
| S6 diagnostics/attribution/resets | Phase84CompatibilityTest, VpnSniResetDeduplicationTest, Phase854DiagnosticFlowStateTest | AdBlockDiagnosticsHub, tryEmitSniDiagnostic/tryEmitDiagnostic, AppAttributionResolver |
| S7 ECH fail-open | Phase84CompatibilityTest | parseSniPacket (NO_SNI) |
| S8 QUIC fallback | Phase84CompatibilityTest | parseSniPacket (UNSUPPORTED for non-TCP) |
| S9–S10 network transitions | NetGateVpnPacketBookkeepingTest | NetGateVpnService drainPackets/runDnsProxyLoop |
| S11 disable/re-enable | StreamingDiagnosticsTest (pattern), AdBlockDiagnosticsHub.enabled | AdBlockDiagnosticsHub.enabled |
| S12 stability/battery | SniPacketEngineCostTest, Phase854DiagnosticFlowStateTest | flow-state bounded (MAX_FLOW_STATES=1024), expiry |

## 6. Explicit Statement

Physical-device acceptance remains pending. No physical device was available or tested in this preparation phase. No production code was changed.
