# AdBlock Coverage

This document describes the AdBlock sources, blocking coverage, and limits.

## Filter-list catalog

`AdBlockFilterEngine.DEFAULT_AD_FILTER_LISTS` defines 22 HTTPS filter sources. The balanced default enables 8 of them:

| Enabled by default | Source |
| :--- | :--- |
| `oisd_big` | `https://big.oisd.nl/domainswild` |
| `adguard_dns` | `https://adguardteam.github.io/AdGuardSDNSFilter/Filters/filter.txt` |
| `hagezi_normal` | `https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/adblock/multi.txt` |
| `hagezi_tif` | `https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/adblock/tif.txt` |
| `easylist_privacy` | `https://v.firebog.net/hosts/Easyprivacy.txt` |
| `adaway_hosts` | `https://adaway.org/hosts.txt` |
| `urlhaus_malware` | `https://malware-filter.gitlab.io/urlhaus-filter/urlhaus-filter-hosts-online.txt` |
| `oem_telemetry` | `https://raw.githubusercontent.com/Perflyst/PiHoleBlocklist/master/android-tracking.txt` |

The other 14 lists are available but disabled by default: `stevenblack`, `peter_lowe`, `phishing_army`, `openphish`, `hagezi_badware`, `hagezi_dyndns`, `notrack_tracker`, `windows_spy_blocker`, `samsung_telemetry`, `xiaomi_telemetry`, `huawei_telemetry`, `firebog_advertising`, `firebog_tracking`, and `netapi_adult_strict`. Their source URLs are defined in `AdBlockFilterEngine.DEFAULT_AD_FILTER_LISTS`.

## Built-in core shield

When AdBlock is enabled, `BUILTIN_AD_CORE_DOMAINS` loads before the downloaded lists. It covers common ad networks, mobile ad SDKs, analytics and attribution SDKs, social platform trackers, and OEM telemetry. The core shield works before any list is synced.

Stage 1B adds the narrow host `mdp-appconf-sg.heytapdl.com` to the core shield. The repository analytics fixture in `app/src/test/java/com/aistudio/netgate/AdAnalyticsDashboardCardTest.kt` records this exact hostname from `com.oplus.bds` as an ad request blocked through OISD. The rule keeps the `ADS` reason used in that fixture.

The rule matches the exact host and its subdomains. It does not add the parent `heytapdl.com`, so unrelated sibling hosts under `heytapdl.com` are not blocked by this rule. Other regional variants, such as `mdp-appconf-eu.heytapdl.com`, stay covered only by the downloaded lists.

## Classification

Classification is metadata only. It labels a blocked rule with an `AdBlockReason`. It does not change which requests are allowed or blocked.

### Core shield classification (Stage 2A.1)

`AdBlockFilterEngine.CORE_DOMAIN_REASONS` is an explicit table that classifies every domain in `BUILTIN_AD_CORE_DOMAINS` as `ADS`, `TRACKER`, or `TELEMETRY`. The old substring heuristics are removed. A test checks that the table covers the full core shield exactly.

Examples: `doubleclick.net` is `ADS`, `graph.facebook.com` and `analytics.twitter.com` are `TRACKER`, and `sentry.io` and `smetrics.samsung.com` are `TELEMETRY`. `ads.samsung.com` and `mdp-appconf-sg.heytapdl.com` are `ADS`. A domain not in the table falls back to `ADS`.

### Filter-list categories

`AdListCategory` is the typed source category: `ADS`, `TRACKER`, `TELEMETRY`, `MALWARE`, `PHISHING`, `ADULT`, `MIXED`, and `UNKNOWN`. `AdBlockFilterEngine.LIST_CATEGORY_BY_ID` maps all 21 default lists explicitly. Free-text catalog `category` text is not parsed.

| List id | Category | Fallback reason |
| :--- | :--- | :--- |
| `oisd_big` | `MIXED` | `ADS` |
| `adguard_dns` | `MIXED` | `ADS` |
| `hagezi_normal` | `MIXED` | `ADS` |
| `hagezi_tif` | `MALWARE` | `MALWARE` |
| `easylist_privacy` | `TRACKER` | `TRACKER` |
| `adaway_hosts` | `ADS` | `ADS` |
| `urlhaus_malware` | `MALWARE` | `MALWARE` |
| `oem_telemetry` | `TELEMETRY` | `TELEMETRY` |
| `stevenblack` | `MIXED` | `ADS` |
| `peter_lowe` | `TRACKER` | `TRACKER` |
| `phishing_army` | `PHISHING` | `PHISHING` |
| `openphish` | `PHISHING` | `PHISHING` |
| `hagezi_badware` | `MALWARE` | `MALWARE` |
| `hagezi_dyndns` | `MALWARE` | `MALWARE` |
| `notrack_tracker` | `TRACKER` | `TRACKER` |
| `windows_spy_blocker` | `TELEMETRY` | `TELEMETRY` |
| `samsung_telemetry` | `TELEMETRY` | `TELEMETRY` |
| `xiaomi_telemetry` | `TELEMETRY` | `TELEMETRY` |
| `huawei_telemetry` | `TELEMETRY` | `TELEMETRY` |
| `firebog_advertising` | `ADS` | `ADS` |
| `firebog_tracking` | `TRACKER` | `TRACKER` |
| `netapi_adult_strict` | `ADULT` | `ADS` |
| unknown list id | `UNKNOWN` | `ADS` |

Broad lists without reliable per-domain tags (`oisd_big`, `adguard_dns`, `hagezi_normal`, `stevenblack`) are `MIXED` and keep the documented `ADS` fallback. NetGate does not invent per-domain specificity for them. `UNKNOWN` also uses the `ADS` fallback. Lists with an explicit narrow purpose retain their previous mapping; `peter_lowe` stays `TRACKER` because its metadata says `Trackers` and the previous mapping listed it as a tracker source.

Before Stage 2A.1, `blockReasonForList()` matched free-text catalog categories. That made `oisd_big`, `adguard_dns`, and `hagezi_normal` resolve to `TRACKER` from the text `Ads & Trackers`, and `stevenblack` resolve to `MALWARE` from `Ads & Malware`. With the typed model, those broad lists are `MIXED` with the `ADS` fallback. Blocking behavior is unchanged.

### Duplicate and conflict behavior

- Core shield rules load first, then enabled lists in caller order. First-writer ownership is preserved: a duplicate domain keeps the owner and classification of the first rule that added it.
- A list rule that is a duplicate of a core domain keeps the core classification. Between two lists, the earlier list keeps ownership.
- The most specific rule wins over a parent rule. An exception rule wins over a block rule at the same domain.
- User website `ALLOW`, essential passthrough, website `BLOCK`, YouTube, and per-app firewall precedence are unchanged.
- In `AdBlockAnalyticsHub`, the first non-`NONE` category and the first non-blank filter list name for a domain are kept for the session. Later events for the same domain do not overwrite them. Per-event category counters still count each event's own category.

## Provenance (Stage 2A.2)

Every blocked AdBlock decision can carry an `AdBlockProvenance` object from the shared `data.model` package. It is metadata only and never changes enforcement or precedence.

Fields: `source`, `sourceListId`, `sourceListTitle`, `matchedRuleDomain`, and `ruleIdentifier`.

| Source | When it is used | List fields | Rule data |
| :--- | :--- | :--- | :--- |
| `BUILTIN_CORE` | A rule from `BUILTIN_AD_CORE_DOMAINS` | Empty | `matchedRuleDomain` |
| `FILTER_LIST` | A rule from an enabled downloaded list | `sourceListId` and `sourceListTitle` | `matchedRuleDomain` |
| `CUSTOM_RULE` | Custom AdBlock rule, website blocklist rule, or whitelist lockdown | Empty | `ruleIdentifier` (`custom_ad_rule:<rule-id>`, `website_block_rule`, or `whitelist_lockdown`), plus `matchedRuleDomain` for a domain rule |
| `URL_PATH` | A path-only ad/tracker URL rule | Empty | `ruleIdentifier = ad_tracker_url_path` |
| `YOUTUBE_RULE` | YouTube ad domain or path rule | Empty | `ruleIdentifier` (`youtube_domain` or `youtube_path`), plus `matchedRuleDomain` for a domain rule |
| `UNKNOWN` | A blocked domain with no owner metadata | Empty | `matchedRuleDomain` when the matched domain is known |

`sourceListId` and `sourceListTitle` are reserved for actual filter lists. Core, URL/path, YouTube and custom rules do not use them.

Propagation path: `AdLookupResult` -> `NetworkPolicyEngine` -> `PolicyDecision.Block` -> `ProxyFilterDecision` for HTTPS/SNI and `DnsOutcome.Blocked` for DNS -> `NetGateVpnService.recordDnsLog()` -> `DnsQueryLogEntry` and `AdBlockAnalyticsHub` (`TopDomainStat`).

Rules:
- A domain match keeps the matcher provenance. When a domain and a path both match, the domain provenance wins.
- Duplicate domains keep first-writer ownership and provenance: core first, then enabled lists in caller order.
- A blocked domain without owner metadata has `source = UNKNOWN`. The old display title fallback stays for compatibility, but it is not proof of a core rule.
- Non-AdBlock blocks (app firewall, DoH canary, hotspot caps/bans, proxy refusals) keep `UNKNOWN`.
- `AdBlockAnalyticsHub` captures `blockReason`, `filterListName` and `provenance` together from the first qualifying blocked event for a domain. Later events cannot replace any of the three. Per-event category counters still count each event.

Limitations:
- `ConnectionMonitorHub` and the Room `connection_events` table are unchanged. Persisted connection events still have only `isAdBlocked`; they do not store provenance.
- Hotspot proxy logging behavior is unchanged, so hotspot requests do not write to the VPN filter log or analytics.
- Lists skipped by the owner cap (over 120 tracked lists) have no owner metadata, so their domains are `UNKNOWN`.
- URL/path and YouTube rules report a rule identifier, not the exact matched URL fragment or path.

## Matching pipeline

- Domain rules match the exact host and parent suffixes. The most specific block or exception rule wins.
- On an exact domain tie, an exception wins over a block rule.
- User website `ALLOW` rules and essential OS/payment/push passthrough run before AdBlock.
- Per-app firewall rules and hotspot rules keep their existing higher precedence.
- Filter parsing accepts hosts lines with multiple hostnames, Adblock `||domain^` rules, wildcard `*.domain` rules, URL feeds, and `@@` exceptions. Invalid lines are ignored.
- Downloaded lists are cached as gzip files. Duplicate domains are stored once. The memory budget is 120,000 to 450,000 blocked domains based on device heap.

## Coverage

- DNS queries that pass through the NetGate VPN DNS path can be blocked for browsers and apps on the device. This does not require per-app code changes.
- When the HTTPS/SNI proxy path is active, the same policy can block domains and known ad/tracker URL paths.
- Coverage depends on enabled and synced lists. The core shield is a fallback, not a complete ad blocklist.

## Limitations

- NetGate does not claim Android-wide coverage for traffic that bypasses the VPN path, such as apps using their own external VPN or unhandled encrypted DNS.
- Universal HTTPS interception, universal DoH/DoT interception, and every IPv6 transport are not covered.
- The core shield is intentionally small. Full browser and in-app coverage comes from synced filter lists.
- A domain-level block can affect legitimate traffic that shares the domain. Use website allow rules or filter exceptions when needed.
- YouTube-specific blocking, Safe Search, UI behavior, and AI features are outside Stage 1B.

## CNAME observation (Stage 2B.1)

Stage 2B.1 adds diagnostic-only observation of CNAME records in successful DNS responses. It does not change AdBlock enforcement, policy precedence, allowlists, exceptions, SafeSearch, AdBlock matching, firewall behavior, or DNS cache behavior.

What it means:
- NetGate can observe CNAME records that are already present in a DNS response on the VPN DNS path.
- It can report a complete alias chain, including intermediate CNAME records.
- Each observed alias relationship keeps its own TTL.
- Cycle detection and a bounded hop limit prevent infinite or excessive traversal.

What it cannot establish:
- A CNAME target is not proof of tracking.
- Shared CDN, cloud, and service aliases can serve both legitimate and tracking traffic.
- Observation is based only on DNS responses that NetGate sees and can parse.
- Missing, malformed, truncated, empty, NXDOMAIN, NODATA, or SERVFAIL responses leave evidence unavailable.

Current visibility limitations:
- Only UDP/53 traffic handled by the NetGate VPN DNS path is observed.
- TCP/53 is not parsed by the current DNS query parser.
- Encrypted DNS that bypasses NetGate, Android Private DNS, and app-level DoH cannot be inspected.
- NetGate does not add external DNS dependencies or persistent storage for CNAME observation.

## CNAME alias cache (Stage 2B.2)

Stage 2B.2 adds a bounded, in-memory, TTL-aware cache for observed CNAME alias chains. It is diagnostic only and does not change AdBlock enforcement, policy precedence, allowlists, exceptions, SafeSearch, AdBlock matching, firewall behavior, or DNS cache behavior.

- Cache key: normalized queried host.
- Cache value: a complete `CnameObservation` plus its expiration time.
- Expiration uses the monotonic clock (`System.nanoTime()`).
- The whole chain expires when its shortest link TTL expires.
- Default capacity: 256 entries. This is intentionally smaller than the 1024-entry DNS response cache because alias observations are secondary diagnostic data.
- Eviction: oldest entry is removed when the cache reaches capacity.
- Reads, writes, expiration, and invalidation are synchronized.
- Upstream responses replace older observations for the same host.
- DNS response-cache hits may reuse a non-expired alias observation. They do not refresh the alias cache or extend link TTLs.
- `NONE` and `UNAVAILABLE` observations are not cached.
- The cache is not persisted and has no Room migration.

## CNAME diagnostics (Stage 2B.3)

Stage 2B.3 connects CNAME observations to AdBlock diagnostics and the filter log.

- `AdBlockDiagnosticEvent` and `DnsQueryLogEntry` carry a `cnameObservation`.
- Successful DNS responses record their observed CNAME chain, including per-link TTLs.
- Cached alias observations are reused without refreshing TTL.
- Missing, expired, or unavailable evidence is represented as `NONE` or `UNAVAILABLE`.
- The filter log displays the CNAME chain, per-link TTLs, final target, or the absence of CNAME evidence.
- A CNAME target is displayed only as an alias observation. It is never shown as a confirmed tracker.
- Diagnostics remain session-only and do not add persistent storage or Room migrations.

## Encrypted DNS detection (Stage 2C.2)

Stage 2C.2 adds conservative detection for encrypted DNS. It does not claim universal detection.

- Known DoH/DoT hostnames and discovery names are detected by hostname.
- TCP port 853 is treated as mitigated by NetGate's TCP RST handling.
- Known encrypted-DNS names on HTTPS port 443 are reported as blocked by NetGate DNS filtering.
- Unknown hosts on port 443 are reported as unknown; ordinary HTTPS is not treated as encrypted DNS.
- Port 53 is reported as unsupported for encrypted DNS.
- IP addresses are not used as proof of an encrypted-DNS provider.
- Shared CDN or hosting IPs are not blocked indiscriminately.
- Android Private DNS and app-level DoH can still bypass NetGate.

## Direct TLS SNI inspection (Stage 2C.3)

Stage 2C.3 adds conservative direct TLS SNI inspection without TLS interception.

- TLS ClientHello SNI is parsed without decrypting TLS.
- IPv4 and IPv6 single-segment ClientHello packets are supported.
- Live VPN packet paths now invoke the inspector and send a TCP RST for blocked SNI results.
- Missing SNI, non-TLS TCP traffic, malformed ClientHello, and incomplete packets are not blocked.
- Fragmented, out-of-order, or reassembled TCP streams are not reconstructed in this phase; only a safely identifiable ClientHello in one TCP payload is inspected.
- AdBlock matching and user exceptions are applied when a matcher snapshot or explicit blocked/exception sets are available.
- Connection-state helpers are bounded and expire old flows.
- Duplicate diagnostic events are suppressed per flow.
- No broad IP blocking is used.
- No TLS interception or certificate installation is performed.

## App attribution (Stage 2C.4)

Stage 2C.4 adds a consistent socket UID attribution model.

- The actual socket UID remains the primary evidence.
- A UID with one package is reported as EXACT.
- A UID with multiple packages is reported as SHARED_UID without choosing one package as the owner.
- System UIDs are reported as SYSTEM.
- Unresolved or missing ownership is reported as UNRESOLVED or UNKNOWN.
- Package names and app labels are preserved separately.
- Attribution is separate from blocking and does not change AdBlock or policy decisions.
- Metadata lookups are cached with bounded memory and invalidation.
- Missing package metadata is not fabricated.

Limitations:

- Android socket ownership is only available on Android 10 and later.
- Shared UIDs cannot be attributed to one app.
- System-owned and unresolved traffic may have no app package.

### Corrected attribution diagnostics

- DNS and TLS diagnostic events carry the complete `AppAttribution` value.
- Diagnostic records preserve attribution type, UID, package list, and labels.
- Shared UID events retain every associated package and do not invent one owner.
- System, unresolved, and unknown attribution remain distinguishable.
- Attribution caching is thread-safe and retains a 256-entry maximum with a 10-second TTL.
- PackageManager lookups happen on cache misses rather than every packet.
- Direct resolver calls below Android Q return unresolved without calling PackageManager.

## IP/endpoint fallback (Stage 2C.5)

Stage 2C.5 adds bounded DNS-to-IP endpoint association for cases where domain-based DNS
filtering cannot identify the destination.

- DNS answers associate resolved IPv4 and IPv6 addresses with the queried domain.
- Each association respects DNS TTL and expires automatically.
- Multiple domains can be associated with one IP.
- An IP is blocked only when all associated domains are blocked. Shared or ambiguous IPs
  fail open, so one blocked domain on a shared CDN or hosting IP does not block that IP.
- Allowlisted or unknown association evidence prevents blocking.
- The cache is bounded and thread-safe.
- Endpoint fallback is used only in the HTTPS proxy path for IP-literal destinations.

Limitations:

- Domains that were blocked by DNS do not produce new IP associations because no DNS
  answer is returned.
- Previously observed IP associations can be updated when a domain later becomes blocked.
- Shared infrastructure IPs are intentionally not blocked.
- Direct IP traffic without prior DNS evidence is not blocked.
- IPv6 literals are supported, but IPv6 zone identifiers are not.

### Stage 2C.5 acceptance corrections

- Passive DNS observations are retained as association evidence only.
- Passive DNS observations do not establish IP exclusivity and cannot authorize blocking.
- `shouldBlock` now fails open for all passive DNS evidence.
- Zero-TTL DNS records expire immediately and cannot be used.
- Endpoint fallback no longer runs before policy evaluation, so existing allowlists,
  essential-domain exceptions, firewall decisions, and policy precedence remain authoritative.
- IP-literal destinations are therefore fail-open unless a future independent exclusivity
  mechanism is added.

### Stage 2C.6 compatibility notes

- Shared CDN and hosting domains are not blocked merely because one hosted domain is blocked.
- CNAME observations are diagnostic/provenance only and do not independently prove tracker identity.
- User allowlists and essential-domain exceptions remain authoritative across DNS, TLS SNI, and proxy filtering.
- Endpoint IP fallback remains fail-open.
- Standard DNS, DoT on TCP 853, known DoH hostnames, ordinary HTTPS, unknown encrypted-DNS endpoints, and Android Private DNS limitations are reported with honest statuses.
- IPv4 and IPv6 TLS ClientHello inspection fail open on incomplete, malformed, fragmented, or unsupported traffic.
- App attribution remains diagnostic-only; shared UID traffic never receives a fabricated single-app owner.
- Remaining bypasses include QUIC/UDP traffic, ECH/unavailable SNI, encrypted DNS on unknown endpoints, and Android Private DNS outside NetGate control.

## Streaming diagnostics (Stage 3.2)

Stage 3.2 adds privacy-conscious, detection-only streaming diagnostics. It does not change AdBlock enforcement, policy precedence, allowlists, essential-domain exceptions, firewall decisions, DNS, TLS SNI, or proxy behavior.

- Classifications are candidates only: `STREAMING_CANDIDATE`, `AD_RELATED_HOST_CANDIDATE`, and `UNKNOWN`.
- Candidate classification is based on observable evidence such as DNS, TLS SNI, proxy, or flow metadata.
- A candidate is never treated as proof that a flow contains an advertisement.
- Each diagnostic records the evidence source, destination host, protocol, app attribution, observation timestamp, reason, and explicit confidence/evidence-quality.
- Missing, ambiguous, encrypted, fragmented, or unsupported evidence remains `UNKNOWN`.
- The diagnostic state is bounded, expiring, in-memory only. It does not add persistent storage or Room migrations.
- Full URLs, query strings, HTTP bodies, TLS payloads, personal content, and unnecessary IP information are not stored.
- Feature control is explicit through `StreamingDiagnostics.enabled` and `StreamingDiagnosticsHub.enabled`. Disabled mode preserves existing behavior and avoids diagnostic work.
- Endpoint association and passive DNS observations remain diagnostic-only and do not authorize blocking.
- No broad media-CDN classification or blocking is added.
- Known blind spots remain: QUIC/UDP, ECH or missing SNI, encrypted DNS on unknown endpoints, Android Private DNS, server-side ad insertion, and traffic that bypasses the VPN path.

### Stage 3.2 live observation integration

- DNS hostname observations are recorded from `NetGateVpnService.handleDnsQuery` when diagnostics are enabled.
- Supported TCP TLS SNI observations are recorded from both VPN packet read loops in `NetGateVpnService` when diagnostics are enabled.
- Proxy hostname observations are recorded from `NetGateVpnService.handleProxyLogged` when diagnostics are enabled.
- Flow metadata is only recorded when an observation explicitly provides it; unavailable metadata stays `UNKNOWN`.
- Disabled mode avoids classification and diagnostic recording.
- Streaming diagnostics remain detection-only and do not alter DNS, TLS, proxy, firewall, policy, or AdBlock decisions.

## Shared browser rule architecture (Phase 3.4)

Phase 3.4 adds a versioned shared rule contract and compiler for optional
browser integrations. It does not change DNS, TLS, proxy, firewall, or AdBlock
enforcement.

- `SharedBrowserRule` normalizes existing rule meaning, source identity,
  allow/exception semantics, essential-service protection, and provenance.
- `BrowserRuleCompiler` converts shared rules to browser-specific formats.
- Unsupported rules are reported instead of being broadened.
- Samsung Internet supports domain and exception rules in this phase.
- Firefox Android also supports URL path and resource-type conditions.
- `BrowserAdapter` defines capability reporting, rule delivery, update, and
  rollback boundaries.
- See `docs/BROWSER_RULE_ARCHITECTURE.md` for the architecture details.

## Browser diagnostics foundation (Phase 3.5)

Phase 3.5 adds a privacy-conscious diagnostic foundation for future browser
integrations. No browser integration is implemented in this phase.

- `BrowserDiagnosticEvent` supports `BLOCKED`, `ALLOWED`, `UNSUPPORTED`, and
  `ERROR`.
- Events retain browser identity, adapter version, hostname, resource type,
  reason, rule ID, list identity, provenance, and explicit unsupported/error
  explanations.
- `BrowserDiagnosticsHub` is bounded, expiring, thread-safe, and disabled by
  default.
- Only normalized hostnames are stored. Full URLs and request metadata are not.
- Diagnostics never affect VPN, DNS, TLS, proxy, firewall, or AdBlock
  decisions.

## Samsung Internet adapter (Phase 3.6)

Phase 3.6 adds a Samsung Internet adapter. It does not change VPN, DNS, TLS,
proxy, firewall, or AdBlock enforcement.

- `SamsungBrowserAdapter` reuses shared browser rules and provenance.
- Samsung output uses Adblock Plus filter syntax.
- Samsung supports domain and exception rules in this phase.
- URL path, resource-type, and cosmetic rules are unsupported and reported.
- Rule updates are validated before publication.
- Invalid updates preserve the last known good generated rules.
- Rollback restores a previously generated rule set.
- Samsung requires its own validation and registration process.
- Browser activation remains a manual user step.

## Firefox for Android adapter (Phase 3.7)

Phase 3.7 adds a Firefox for Android adapter. It does not change VPN, DNS,
TLS, proxy, firewall, or AdBlock enforcement.

- `FirefoxBrowserAdapter` reuses shared browser rules and provenance.
- Firefox supports domain, URL path, and resource-type conditions in this
  phase.
- Allow, exception, and essential-service rules remain allow rules.
- Unsupported rules are reported explicitly.
- Rule artifacts are validated before publication.
- Invalid updates preserve the last known good generated rules.
- Rollback restores a previously generated rule set.
- Firefox Android uses event-page WebExtensions and manual rule import.
- Native messaging is not available.
- Firefox 128.0 or later is required for the MV3 event-page extension.
- The extension requires `webRequest`, `webRequestBlocking`, `storage`, and
  `<all_urls>`.
- Rules are imported manually through the extension options page.
- Imported rules are validated before storage; failed imports keep existing
  rules.

## Phase 3.8 cross-browser validation

### Capability matrix

| Browser | Integration type | Supported rules | Activation |
| :--- | :--- | :--- | :--- |
| Samsung Internet | Adapter plus Adblock Plus export | Domain and exception rules | Manual in Samsung Internet settings |
| Firefox Android | Event-page WebExtension | Domain, URL path, and resource-type rules | Manual extension install and JSON import |
| Chrome Android | VPN-level filtering only | No direct browser rule integration | Not applicable |
| Edge Android | VPN-level filtering only | No verified direct integration | Not applicable |
| Brave | VPN-level filtering only | No verified direct integration | Not applicable |
| Vivaldi | VPN-level filtering only | No verified direct integration | Not applicable |

### Validation evidence

- Shared rule identity, provenance, allow/exception/essential precedence, and unsupported reporting are covered by `BrowserRuleCompilerTest`.
- Samsung behavior is covered by `SamsungBrowserAdapterTest`.
- Firefox behavior is covered by `FirefoxBrowserAdapterTest` and `FirefoxBrowserExtensionTest`.
- Browser diagnostics defaults, bounds, expiry, and privacy behavior are covered by `BrowserDiagnosticsTest`.
- Focused unit tests, `:app:compileDebugKotlin`, and `:app:lintDebug` passed.

### Limitations

- Browser adapters generate rules only. They do not replace VPN filtering.
- No native messaging, silent installation, silent activation, or automatic synchronization exists.
- Samsung does not support URL path, resource-type, or cosmetic rules in this phase.
- Firefox import and activation are manual.
- Diagnostics are disabled by default and never affect enforcement.

### Outstanding work

- Samsung validation and registration before public use.
- Firefox extension packaging and store submission.
- Verified integration paths for Chrome, Edge, Brave, and Vivaldi.
- UI surfaces for exporting and importing browser rule artifacts.

## Filter-list status reporting (Phase 4.4)

`AdFilterListStatusReporter` combines persisted DAO state, refresh status, retry/backoff fields, and non-destructive cache integrity checks.

Status values:

- `DISABLED`: intentionally disabled list.
- `REFRESHING`: refresh in progress.
- `SUCCESSFUL`: valid cache and no recorded refresh error.
- `FAILED`: last refresh attempt failed.
- `INVALID_CACHE`: cache file exists but fails gzip, CRC, size, or SHA-256 validation.
- `UNAVAILABLE`: enabled list has no usable cache.

Persisted fields:

- `status`, `lastRefreshAttemptAt`, `lastRefreshError`, `retryCount`, `nextRetryAtMs`, and `lastBackoffMs`.
- `lastSyncedAt` remains the last successful sync timestamp.
- Cache integrity is evaluated from the cache file and sidecar without deleting data.

Aggregate health is available through `AdFilterListHealthSummary`.
## Custom AdBlock rules (Phase 5.1)

Group 5.1 adds persistent storage for user-defined AdBlock allow and block rules. It does not change enforcement, precedence, matcher behavior, or provenance.

- Rule types: `ALLOW` and `BLOCK`.
- A rule targets a normalized domain, an app package, or both.
- Domain input is normalized with `DomainNormalizer.normalize`.
- Invalid domains or package names are rejected before persistence.
- Rules are stored in the `ad_custom_rules` Room table.
- Each rule carries a `profileId`; DAO queries support per-profile read, delete, and isolation.
- Database version is 13. Migration 12 to 13 creates the table and its profile index.

## Custom AdBlock rule management (Phase 5.2)

Group 5.2 adds repository and ViewModel management for persisted custom rules.

- `FirewallRepository` exposes `adCustomRulesFlow`, filtered by the active smart protection profile.
- Repository methods support create, update, enable/disable, delete, and read operations.
- Rules are stored under the active protection profile and stay isolated when the profile changes.
- `FirewallViewModel` exposes `customAdRulesFlow` and management methods.
- No filtering enforcement, precedence, matcher behavior, or provenance changed.

## Custom AdBlock rule enforcement (Phase 5.3)

Group 5.3 connects persisted custom rules to the deterministic AdBlock matcher.

- Only enabled custom rules for the active smart protection profile load into the matcher.
- Profile changes and rule edits change the matcher signature, so the matcher rebuilds.
- Domain rules and domain-plus-app rules are enforced. App-only rules do not match the domain pipeline.
- Invalid or disabled custom rules are ignored during matcher builds.

### Custom rule precedence

The existing safety order stays in place. From highest to lowest:

1. Hotspot client controls, hotspot relay, per-app firewall, and DoH canary checks.
2. Website allow rules, website block rules, and whitelist lockdown.
3. Essential OS, payment, push, and connectivity passthrough.
4. YouTube AdBlock rules.
5. AdBlock matching, walking from the exact host to parent domains.

At each matched domain, AdBlock resolution is:

1. Custom `ALLOW` rule.
2. Filter-list exception rule.
3. Custom `BLOCK` rule.
4. Built-in core or filter-list `BLOCK` rule.

A more-specific domain match wins over a broader parent match. On an exact tie, custom allow wins over custom block, and an existing filter exception wins over a custom block. A custom block does not override essential passthrough or a website allow rule.

### Custom rule provenance

- A custom block reports `AdRuleSource.CUSTOM_RULE`.
- `matchedRuleDomain` is the normalized matched domain.
- `ruleIdentifier` is `custom_ad_rule:<rule-id>`.
- `filterListName` is `Custom AdBlock Rule` and `blockReason` is `CUSTOM_RULE`.
- No full URL, query string, or rule-free user data is added to diagnostics.

## Custom AdBlock rule import and export (Phase 5.4)

Group 5.4 adds custom AdBlock rules to the existing plain JSON and encrypted backup paths.

### Plain JSON backups

`RulesBackupCodec` keeps format `netgate_adblock_rules_v1` and adds an optional `customRules` array. Each entry contains:

- `id`: rule identity.
- `ruleType`: `ALLOW` or `BLOCK`.
- `domain`: normalized domain, or null.
- `appPackage`: package name, or null.
- `isEnabled`: enabled state.
- `profileId`: smart protection profile name.
- `createdAt` and `updatedAt`: timestamps.

`SettingsTransferCodec` also includes an optional `customRules` array with the same fields.

Every imported entry is checked with `AdCustomRuleValidator`. Unknown profiles, invalid domains, invalid packages, invalid types, blank identifiers, and duplicate rule IDs reject the import.

Legacy backups without `customRules` stay valid. They leave existing custom rules unchanged instead of clearing them. A backup that contains `customRules` replaces the custom rule set atomically.

### Encrypted backups and rollback

`EncryptedBackupManager` includes `customRules` in export and import. Restore runs inside the guarded import boundary. Recovery snapshot schema 3 now captures custom rules, so a failed import restores the previous custom rules. Schema 1 and 2 snapshots remain readable and leave custom rules untouched during recovery.

Profile isolation is preserved. Imported rules keep their stored profile association and do not move to the active profile. Group 5.3 enforcement precedence, matcher behavior, and provenance are unchanged.

## Family policy model and provider registry (Phase 6.2)

Group 6.2 adds typed family protection policy data, a provider capability registry, validation, and profile-scoped persistence. It does not change DNS, proxy, matcher, precedence, provenance, UI, SNI/TLS, or browser behavior.

### Policy model

`FamilyProtectionPolicy` contains:

- `profileId`: stable built-in `SmartProtectionProfile` name.
- `schemaVersion` and `policyVersion`: version metadata. Current schema version is 1.
- `safeSearchEnabled` and `safeSearchMode`: `OFF` or `STRICT`, kept consistent by validation.
- `youtubeRestrictionMode`: existing `YouTubeRestrictedMode` value.
- `adultContentFiltering`: enabled state, `OFF` or `FILTER` mode, and filter-list IDs.
- `enabledProviderIds`: selected provider IDs.
- `exceptions`: excluded provider IDs and normalized allowed domains.

Default policies keep Safe Search and YouTube restriction off. The `FAMILY_SAFE` default keeps existing profile behavior: Safe Search strict and YouTube moderate.

### Provider registry

`FamilyProviderRegistry` is versioned (`REGISTRY_VERSION = 1`) and records capability, source hosts, safe aliases, mapping version, source reference, review date, documentation state, and notes.

| Provider ID | Capability | Source hosts | Alias | Documentation state |
| :--- | :--- | :--- | :--- | :--- |
| `google_search` | `SUPPORTED` | `google.com`, `www.google.com` | `forcesafesearch.google.com` | Documented |
| `bing` | `SUPPORTED` | `bing.com`, `www.bing.com`, `edgeservices.bing.com` | `strict.bing.com` | Documented |
| `duckduckgo` | `SUPPORTED` | `duckduckgo.com`, `www.duckduckgo.com`, `start.duckduckgo.com`, `html.duckduckgo.com` | `safe.duckduckgo.com` | Documented |
| `youtube` | `SUPPORTED` | `youtube.com`, `www.youtube.com`, `m.youtube.com`, `youtubei.googleapis.com`, `youtube.googleapis.com`, `youtube-nocookie.com`, `www.youtube-nocookie.com` | `restrictmoderate.youtube.com`, `restrict.youtube.com` | Documented |
| `brave_search` | `BEST_EFFORT` | `search.brave.com` | `safesearch.brave.com` | Not documented as stable |
| `yandex` | `BEST_EFFORT` | Existing Yandex search hosts | `familysearch.yandex.com` | Not documented as stable |
| `pixabay` | `BEST_EFFORT` | `pixabay.com`, `www.pixabay.com` | `safesearch.pixabay.com` | Not documented as stable |
| `unlisted_search_engines` | `DETECTION_ONLY` | None | None | No documented alias |
| `unlisted_video_services` | `UNSUPPORTED` | None | None | No documented alias |

Registry validation checks unique IDs, positive version numbers, metadata presence, canonical hostname syntax, alias syntax, and capability consistency. Detection-only and unsupported entries cannot be selected and cannot define aliases.

### Validation and serialization

`FamilyPolicyValidator` rejects unsupported profile IDs, schema versions, version values, inconsistent enablement and mode pairs, empty or malformed adult list IDs, unknown providers, non-selectable providers, conflicting enabled and excluded providers, and invalid exception domains. Exception domains normalize through `DomainNormalizer.normalize`.

`FamilyPolicyMapper` uses sorted comma-separated sets for entity columns. Malformed enum values or inconsistent stored rows fail validation when read back.

### Persistence and migration

- Table: `family_protection_policies`, keyed by `profileId`.
- DAO: `FamilyPolicyDao`.
- Repository: `FamilyPolicyRepository`. Missing rows fall back to deterministic profile defaults.
- Database version: 14.
- Migration 13 to 14 creates the table and seeds default rows for all five built-in profiles.
- Existing tables, profile preferences, custom rules, and other data are not modified.
- Each profile reads and writes its own policy row. Profiles stay isolated.

### Boundaries

- No policy is enforced in this group.
- Existing Safe Search, YouTube, essential-service, website-allow, and AdBlock precedence are unchanged.
- No AI decision path is added.
- No backup or UI changes are included.


## Family policy resolution and user controls (Phase 6.3)

Group 6.3 adds a deterministic resolver and ViewModel state for family protection policies. It does not change DNS, proxy, matcher, precedence, provenance, UI, SNI/TLS, or browser behavior.

### Resolver behavior

`FamilyPolicyResolver.resolveForProfile(profileId, storedPolicy, overrides)` resolves one policy for one stable profile ID.

- A stored row is used only when its `profileId` matches the active profile ID. A mismatched row is ignored and the profile default is used.
- A missing row uses the established `FamilyPolicyValidator` profile default.
- A stored row that fails validation uses the profile default.
- Explicit `FamilyPolicyOverrides` can set Safe Search mode, YouTube restriction mode, adult-content filtering, enabled providers, and exceptions.
- The result is an immutable `ResolvedFamilyPolicy` with `effectivePolicy`, resolved modes, active rewrite targets, best-effort provider IDs, excluded providers, normalized exception domains, and ordered `FamilyPolicyDecision` reasons.

Resolution order is fixed: stored policy, defaults, overrides, provider and exception conflict cleanup, registry capability checks, and target derivation.

### Provider and conflict handling

- Only `SUPPORTED` and `BEST_EFFORT` providers with a validated mapping can become active rewrite targets.
- `BEST_EFFORT` providers are listed in `bestEffortProviderIds` and each target carries `isBestEffort = true`.
- Detection-only, unsupported, unknown, unmapped, and excluded providers are dropped with explicit decision reasons.
- When a provider is both enabled and excluded, the exclusion wins.
- Exception domains normalize through `DomainNormalizer.normalize`; invalid domains are dropped with a decision reason.
- Adult-content filtering stays off when no filter list is selected.
- Safe Search or YouTube restriction resolves to `OFF` when no active provider mapping exists.
- Best-effort providers stay explicitly identified and are never shown as guaranteed coverage.

### Profile switching isolation

- The ViewModel observes the active `SmartProtectionProfile` and resolves only that profile ID.
- Profile changes cancel the previous observation and ignore results tagged with a stale profile ID.
- Draft policy state is discarded when the active profile changes.
- Missing rows resolve to that profile's established defaults.
- A repository read failure on switch falls back to the new profile's defaults and reports an error. Stale data from the previous profile is not shown.

### ViewModel state and operations

- `FirewallViewModel` exposes `familyProtectionState` and includes it in `FirewallUiState`.
- State contains the active profile ID, resolved policy, draft policy, loading/saving flags, and error message.
- Draft operations: `setFamilySafeSearchMode`, `setFamilyYoutubeRestrictionMode`, `setFamilyAdultContentFiltering`, `setFamilyEnabledProviders`, `setFamilyPolicyExceptions`, and `discardFamilyPolicyDraft`.
- `saveFamilyPolicy()` saves the draft; `saveFamilyPolicy(policy)` saves an explicit policy for the active profile only.
- A failed save keeps the existing resolved and draft state and reports the error.
- A policy for another profile is rejected without changing state.
- No UI is added or redesigned in this group.

### Boundaries

- No family policy is enforced in this group.
- Existing Safe Search, YouTube, essential-service, website-allow, and AdBlock precedence are unchanged.
- Existing profile defaults, migration 13 to 14 data, and stored policies are unchanged.
- No AI decision path is added.

## Safe Search and YouTube restriction integration (Phase 6.4)

Group 6.4 connects the active profile's `ResolvedFamilyPolicy` to the existing DNS Safe Search and YouTube rewrite path and reuses the existing proxy target-host rewrite. It does not add TLS interception, header injection, a new proxy architecture, AI-controlled enforcement, SNI/TLS expansion, browser integration, or changes to Group 5 custom-rule precedence or provenance.

### Verified provider mappings

Provider documentation was checked on 2026-12-24. Only explicit source hosts from the registry are rewritten.

| Provider | Verified source hosts | Target alias | Documentation |
| :--- | :--- | :--- | :--- |
| `google_search` | `google.com`, `www.google.com` | `forcesafesearch.google.com` | `support.google.com/websearch/answer/186669` |
| `bing` | `bing.com`, `www.bing.com`, `edgeservices.bing.com` | `strict.bing.com` | `support.microsoft.com/en-us/bing/blocking-explicit-content-with-safesearch` |
| `duckduckgo` | `duckduckgo.com`, `www.duckduckgo.com`, `start.duckduckgo.com`, `html.duckduckgo.com` | `safe.duckduckgo.com` | `duckduckgo.com/duckduckgo-help-pages/features/safe-search` |
| `youtube` (moderate) | `youtube.com`, `www.youtube.com`, `m.youtube.com`, `youtubei.googleapis.com`, `youtube.googleapis.com`, `youtube-nocookie.com`, `www.youtube-nocookie.com` | `restrictmoderate.youtube.com` | `support.google.com/a/answer/6214622` |
| `youtube` (strict) | Same explicit YouTube host list | `restrict.youtube.com` | `support.google.com/a/answer/6214622` |

- Regional Google domains are not in the explicit source list, so they are not rewritten. `google.co.uk` is not rewritten.
- YouTube hosts outside the explicit list, such as `s.ytimg.com`, `youtu.be`, broad `googleapis.com`, and `youtubeeducation.com`, are not rewritten.
- `brave_search`, `yandex`, and `pixabay` remain `BEST_EFFORT` and inactive for enforcement. They cannot rewrite in the family policy path or the legacy `DnsPacketFilter` mapping.
- Detection-only and unsupported providers never rewrite.

### Enforcement paths

- **DNS path (confirmed):** `NetGateVpnService` resolves the active profile's stored or default policy and passes it in `NetworkPolicy`. `DnsEngine` evaluates the family policy through `NetworkPolicyEngine.evaluateSafeRewrite`. `FamilySafeRewriteResolver` selects a verified target. The existing DNS alias query and answer-rebinding path builds a response for the original question and reports `REWRITE_CONFIRMED` only after that answer is built.
- **Proxy path (attempted):** `NetGateVpnService.resolveProxyTargetHost` and `HotspotProxyManager.resolveTargetHostForHotspot` reuse the same target alias in `NetworkPolicyEngine.evaluateSafeRewrite`. This path reports `POLICY_SELECTED` and `REWRITE_ATTEMPTED` only. It does not claim confirmed remote content behavior. Hotspot rewrites stay disabled when `hotspotApplyNetGateFilters` is off.
- **Service wiring:** `NetGateVpnService.observeRules` and `HotspotProxyService.observePolicies` include `FamilyPolicyDao` observations, resolve the active profile ID, and update the policy snapshot. Preference-only updates preserve the existing family policy.
- **Legacy compatibility:** `NetworkPolicy.familyPolicy == null` keeps the previous preference-flag path, now limited to the same verified provider mappings and labels.

### Precedence and exceptions

- Website `ALLOW` rules and essential-service passthrough keep precedence and skip rewrites.
- Website `BLOCK`, firewall, and canary decisions still run before Safe Search or YouTube rewrite selection.
- Validated family exception domains skip rewriting for the matching host or its subdomains.
- Excluded or unselected providers never rewrite. The active profile's resolved policy controls mode and provider selection, so profile switching changes rewrite behavior.

### Diagnostics

`FamilyRewriteDiagnosticsHub` is bounded in memory (200 events, 24-hour age limit). Events record provider ID and name, selected mode, normalized source hostname, alias, decision reason, state, path, and timestamp. Search terms, full URLs, query strings, and page content are never recorded.

States distinguish `POLICY_SELECTED`, `REWRITE_ATTEMPTED`, `REWRITE_CONFIRMED`, and `REWRITE_FAILED_FALLBACK`, plus explicit skip states: `PROVIDER_UNSUPPORTED`, `PROVIDER_BEST_EFFORT_INACTIVE`, `PROVIDER_EXCLUDED_OR_NOT_SELECTED`, `EXCEPTION_ALLOWED`, `RULE_ALLOWED`, and `ESSENTIAL_PASSTHROUGH`. DNS outcomes also carry provider, selected mode, source hostname, and reason metadata.

### Limitations

- Enforcement covers only DNS queries that pass through NetGate's DNS path and proxy connections that use NetGate's proxy path. Traffic outside those paths is not covered.
- DNS aliases cannot guarantee restriction if a client or app uses its own encrypted DNS, bypasses NetGate, or uses unsupported hosts, IP literals, or cached answers.
- Proxy enforcement is limited to target-host rewrite where the current proxy path supports it. There is no TLS interception, header injection, or content inspection.
- YouTube restriction is not universal. It is limited to the documented host list and the configured moderate or strict alias.
- Best-effort providers stay inactive until independently verified.

### Focused tests

- `FamilySafeRewriteResolverTest`: verified mappings, YouTube moderate/strict/off, profile switching, exceptions, excluded/best-effort/unsupported providers, website-allow and essential-passthrough precedence, proxy target-host reuse, and hotspot filter toggle.
- `DnsEngineTest`: confirmed DNS rewrite metadata and lifecycle diagnostics, strict YouTube alias, DNS failure fallback, exception/allow/block precedence, and regional/best-effort non-rewrite cases.
- `ExampleRobolectricTest`, `NetworkPolicyEngineTest`, `FamilyPolicyResolverTest`, and `FamilyProviderRegistryTest` remain green with the updated legacy mapping expectations.

## Adult-content domain filtering (Phase 6.5)

Group 6.5 connects the active profile's resolved family adult-content setting to the existing filter-list matcher and deterministic policy pipeline. It does not add hostname heuristics, automatic classification, passive-DNS/CNAME/IP guessing, AI classification, new TLS/SNI or browser behavior, or a new proxy architecture.

### Policy integration

- The active `ResolvedFamilyPolicy.adultContentFiltering` controls enforcement.
- `OFF` mode disables adult filtering without changing existing AdBlock, website, firewall, or Safe Search behavior.
- `FILTER` mode requires `isEnabled = true` and at least one validated filter-list ID. The resolved policy already turns the mode off when no list is selected.
- Profile isolation stays with the existing stable profile ID: the service resolves only the active profile's stored policy or default and passes it in `NetworkPolicy.familyPolicy`.
- Switching profiles changes `familyPolicy` and therefore adult filtering. Stored rows from another profile are ignored by the resolver.
- When adult filtering is active, the VPN and hotspot policy wiring builds filter-list matcher evidence even if the global AdBlock preference is off. Existing AdBlock behavior is unchanged when adult filtering is off.

### Filtering behavior

- Adult filtering runs in the existing `NetworkPolicyEngine` pipeline after website rules, firewall, DoH canary, YouTube Ad Blocker, and Ad/Tracker evaluation. Existing decisions keep their established precedence and provenance.
- A domain blocks only when the existing matcher returns a blocked rule owned by one of the explicitly selected adult filter-list IDs.
- Core shield, custom rules, URL-path rules, and rules owned by unselected lists do not become adult blocks. The matcher's existing provenance supplies the matching rule domain, list ID, and list title.
- Only rule evidence already loaded in the existing filter-list matcher is used. There are no broad hostname heuristics, automatic list classification, passive DNS checks, CNAME observations, IP fallback checks, or AI guesses.
- A domain owned by another loaded list keeps that list's existing ownership and provenance. Existing Ad/Tracker behavior is not changed.

### Exceptions and precedence

- Website `ALLOW` rules continue to skip ad/tracker and adult filtering.
- Essential-service passthrough continues to return before adult filtering.
- Validated family-policy exception domains skip adult filtering for the host and its subdomains.
- Filter-list `@@` exceptions and custom ALLOW rules (including app-specific custom ALLOW) keep precedence through the existing matcher.
- With AdBlock enabled, custom BLOCK rules continue to produce the existing `CUSTOM_RULE` decision and provenance before adult filtering is considered.
- Missing mode, missing selected lists, an empty matcher, or missing selected-list evidence fails open. A DNS failure on another path does not create an adult block.

### Enforcement paths

- The existing deterministic `NetworkPolicyEngine` pipeline is shared by DNS and the existing proxy/hotspot paths. Adult filtering adds no proxy-only path.
- DNS blocks carry `PolicyDecision.BlockCategory.ADULT_CONTENT` and the selected filter list's provenance through `DnsEngine` and the DNS log.
- Proxy and hotspot requests use the same shared policy decision when their existing path evaluates a hostname and matcher evidence is available. There is no new proxy inspection, TLS interception, or header injection.

### Diagnostics

`AdultContentFilterDiagnosticsHub` keeps a bounded in-memory policy state and event list (200 events, 24-hour age limit).

- Policy state reports active profile ID, mode, enabled state, and sorted selected list IDs.
- Events distinguish `POLICY_ENABLED`, `MATCHER_AVAILABLE`, `RULE_MATCHED`, and `BLOCK_ENFORCED`, plus `EXCEPTION_ALLOWED`, `MATCHER_UNAVAILABLE`, and `LIST_EVIDENCE_UNAVAILABLE`.
- Matching events report the normalized source hostname, matched rule domain, list ID/title, and provenance source. Booleans separate matcher availability, rule matching, and actual block enforcement.
- Events never record full URLs, query strings, search terms, page content, or the request path/query.

### Limitations

- Adult filtering blocks only domains in explicitly selected filter-list IDs. It does not contain a bundled adult list or classify lists automatically. Selecting an unrelated list applies that list's rules as the intended adult selection.
- Evidence must be loaded in the existing matcher. Disabled, uncached, empty, or unavailable selected lists fail open.
- The existing matcher stores one winning owner per domain. If another loaded list owns the same domain first, existing Ad/Tracker behavior and that list's provenance stay in effect.
- Filtering applies only where the existing policy pipeline sees a hostname. IP literals, encrypted/out-of-path DNS, proxy-bypassed traffic, and browser-only paths are not covered.
- No AI classification or enforcement is used.

### Focused tests

- `AdultContentFilterEvaluatorTest`: OFF/FILTER modes, profile switching and isolation, selected versus unselected lists, family and filter-list exceptions, website allow rules, essential-service passthrough, custom ALLOW/BLOCK precedence, missing matcher/list evidence fail-open behavior, provenance, and privacy-safe diagnostics.
- `DnsEngineTest`: adult block outcome through the DNS pipeline with `ADULT_CONTENT` category and filter-list provenance.
- Existing `NetworkPolicyEngineTest`, `AdBlockProvenanceTest`, `AdBlockClassificationTest`, `FamilyPolicyResolverTest`, and `FamilyPolicyValidatorTest` remain green.

## Adult-content secondary index (Phase 6.5 correction)

- Source: NetAPI Adult Strict, catalog ID `netapi_adult_strict`, category `ADULT`.
- Source URL: `https://netapi.com/api2/netapi-adult-strict-adblock.txt`
- Adblock format: `||domain^`, one rule per domain, with `! Last modified` metadata.
- License: CC BY 4.0. Attribution and an active source link are required: `https://netapi.com/list-of-adult-websites/`.
- The list is disabled by default and is excluded from balanced/default profiles.
- Domains load into the separate `adultBlockedDomains` index and its own owner metadata. They do not enter the primary `blockedDomains` set merely because the list is downloaded.
- The primary matcher, ownership, exceptions, and Group 5 provenance stay unchanged.
- The shared memory/domain budget covers both indexes. A truncated or failed adult load sets `adultTruncatedListCount`, clears `adultLoadComplete`, and makes adult evidence unavailable so filtering fails open.
- `FamilyPolicyValidator` accepts only catalog IDs whose `AdListCategory` is `ADULT`.
