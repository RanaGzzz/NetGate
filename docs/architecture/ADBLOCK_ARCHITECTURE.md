# NetGate AdBlock Architecture

Status: IMPLEMENTED with PARTIALLY_SUPPORTED and DEVICE_VALIDATION_PENDING areas
Last verified commit: `fb2db573536c0be5fda8deb1d2ff5efaca50150d`
Last reviewed date: 2026-12-28

## Source References

- `app/src/main/java/com/aistudio/netgate/service/AdBlockFilterEngine.kt`
- `app/src/main/java/com/aistudio/netgate/service/NetGateVpnService.kt`
- `app/src/main/java/com/aistudio/netgate/service/dns/DnsEngine.kt`
- `app/src/main/java/com/aistudio/netgate/service/dns/DnsPacketParser.kt`
- `app/src/main/java/com/aistudio/netgate/service/dns/DnsPacketFilter.kt`
- `app/src/main/java/com/aistudio/netgate/service/TlsSniInspector.kt`
- `app/src/main/java/com/aistudio/netgate/service/LocalFilteringProxyServer.kt`
- `app/src/main/java/com/aistudio/netgate/service/DpiBypassEngine.kt`
- `app/src/main/java/com/aistudio/netgate/service/policy/NetworkPolicy.kt`
- `app/src/main/java/com/aistudio/netgate/testcenter/BenchmarkMeasurementModel.kt`

## A. Overview and Design Principles

NetGate uses two hostname-filtering layers:

1. DNS filtering.
2. TLS SNI filtering.

A third component, `DpiBypassEngine`, supports traffic segmentation.
It is not an AdBlock filtering engine.

Core principles:

- No TLS man-in-the-middle.
- No IP-based fallback blocking.
- Unsupported or incomplete traffic fails open.
- Essential passthrough takes precedence where configured.
- Custom website rules take precedence over generic ad matching.
- App-specific rules require exact attribution.
- Broad CDN or shared infrastructure blocking is avoided.

## B. Filter Engine

The filter engine manages filter lists, custom rules, website rules,
essential passthrough, and adult-content rules.

Important behaviors:

- Filter lists are parsed and matched through `AdBlockFilterEngine`.
- Website rules can allow or block a normalized domain.
- Essential passthrough can allow a domain when enabled.
- Adult-content rules are evaluated as part of policy matching.
- Custom rules can be global or app-specific.

## C. DNS Filtering

DNS filtering runs in `NetGateVpnService.runDnsProxyLoop`.

Path:

1. Read a packet from the TUN interface.
2. Parse it with `DnsPacketFilter.parseUdpDnsQuery`.
3. Dispatch it with `dispatchDnsQuery`.
4. Evaluate it with `DnsEngine.process`.
5. Write the response packet to the TUN interface.
6. Record logs, diagnostics, and enforcement outcome.

DNS policy evaluation considers:

- App attribution.
- Network policy.
- Filter-list matching.
- Custom rules.
- Website rules.
- Essential passthrough.
- Adult-content rules.

Enforcement outcome:

- `WRITE_ACCEPTED`: the DNS response write succeeded.
- `WRITE_FAILED`: the DNS response write failed.

A DNS response write is not proof that a remote connection was prevented.

## D. SNI Filtering

SNI filtering runs in the TUN packet loops in `NetGateVpnService`.

Path:

1. Read a TCP packet from the TUN interface.
2. Parse it with `TlsSniInspector.parseSniPacket`.
3. Complete inspection with `TlsSniInspector.completeInspection`.
4. Evaluate policy and matching.
5. If blocked, write a TCP reset to the TUN interface.
6. Record logs, diagnostics, and enforcement outcome.

Fail-open conditions include:

- Missing SNI.
- Incomplete TLS data.
- Unsupported protocol.
- IPv4 fragments.
- Non-TLS TCP traffic.

Flow state is stored in `TlsSniInspector` flow state maps.
It expires after 30 seconds and is bounded to 1024 entries.

A TCP reset write is not proof that remote delivery stopped.

## E. Per-App Protection

Per-app protection depends on OS attribution.

Rules:

- Exact attribution is required for app-specific custom rules.
- Missing attribution prevents app-specific enforcement.
- Global rules can still apply without exact attribution.
- `NetworkPolicy` supports global and app-specific rule resolution.

## F. Integration

NetGate AdBlock integrates with:

- VPN and TUN packet processing.
- DNS processing.
- Network policy.
- Firewall and website rules.
- Local filtering proxy.
- Diagnostics and evidence reporting.
- Analytics.
- Protection Test Center.

`DpiBypassEngine` is used for segmentation and circumvention support.
It does not block ads.

## G. Enforcement Truthfulness

The following states are distinct:

- `OBSERVED`: an engine saw traffic.
- `POLICY_DECIDED`: policy produced a decision.
- `WRITE_ACCEPTED`: a local packet write succeeded.
- `WRITE_FAILED`: a local packet write failed.
- `CONNECTION_PREVENTED_CONFIRMED`: independent evidence confirms prevention.
- `INCONCLUSIVE`: decision or write exists without independent evidence.
- `UNSUPPORTED`: the traffic or input is unsupported.

A blocked decision or accepted write alone is not confirmed prevention.

## H. IPv4 and IPv6 Behavior

- DNS supports IPv4 and IPv6 queries.
- SNI inspection supports IPv4 and IPv6 packets.
- IPv4 fragments are not inspected.
- Flow identity uses source and destination IP and port values.
- Shared or reused addresses can reduce correlation confidence.

## I. Lifecycle, State Retention and Cleanup

- TUN, proxy, DNS, and packet loops are owned by `NetGateVpnService`.
- Flow state is cleared on service stop and rebuild.
- Filter snapshots are refreshed when policy changes.
- DoH connections are closed on tunnel stop and network change.

## J. Tests and Coverage

Relevant tests include:

- `app/src/test/java/com/aistudio/netgate/testcenter/BenchmarkMeasurementModelTest.kt`
- `app/src/test/java/com/aistudio/netgate/testcenter/BenchmarkEvidenceReportContractTest.kt`
- `app/src/test/java/com/aistudio/netgate/testcenter/DnsSniCorrelationModelTest.kt`
- `app/src/androidTest/java/com/aistudio/netgate/testcenter/probe/AndroidDnsSniComponentBenchmarkTest.kt`

Component benchmarks are synthetic and loopback-bound.
They do not establish remote connection prevention.

## K. Extension Points and Future Opportunities

- Add DNS and SNI architecture documents as separate checkpoints.
- Add combined correlation reporting after review.
- Add more independent connection evidence for confirmed prevention.
- Keep all extensions fail-open for unsupported traffic.

## L. Analytics Presentation

- The AdBlock Analytics tab now uses `ProtectionInsightsDashboard.kt`.
- It reads session-only data from `AdBlockAnalyticsHub` and bounded diagnostic evidence from existing diagnostic hubs.
- Analytics are in-memory and reset when the VPN restarts. No persistent analytics database exists.
- Blocked decisions are not confirmed prevention. `WRITE_ACCEPTED` is not proof of remote delivery prevention.
- Diagnostic evidence stays separate from session analytics.
- Activity timelines use existing `requestTimestamps` and `blockedTimestamps` only.
- Domain provenance and rule scope come from captured `AdBlockProvenance` data only.
- Attribution confidence is not scored.
- Diagnostic details are restored behind progressive disclosure: separate Direct SNI source availability, individual SNI outcome counts (inspection activity, extracted hostnames, deterministic matches, blocked decisions, explicit allows, non-matches, fail-open, no-SNI, incomplete, unsupported, not-TLS), DNS allowed/blocked/observed counts, QUIC stripping events, recent SNI events, evidence category counts, cross-source correlation, retention disclosure (up to 200 events / 24 hours), and an explicit empty state.
- The activity timeline shows only the last 24 hours from session timestamps. No 7-day or 30-day history is stored.

## Known Gaps

- Component-level benchmarks do not collect remote receipts.
- Physical-device validation is still required for some network transitions.
- DPI is not an ad-blocking layer.
- No broad CDN or shared-hosting blocking is performed.
