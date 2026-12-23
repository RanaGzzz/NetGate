# AdBlock Coverage

This document describes the AdBlock sources, blocking coverage, and limits.

## Filter-list catalog

`AdBlockFilterEngine.DEFAULT_AD_FILTER_LISTS` defines 21 HTTPS filter sources. The balanced default enables 8 of them:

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

The other 13 lists are available but disabled by default: `stevenblack`, `peter_lowe`, `phishing_army`, `openphish`, `hagezi_badware`, `hagezi_dyndns`, `notrack_tracker`, `windows_spy_blocker`, `samsung_telemetry`, `xiaomi_telemetry`, `huawei_telemetry`, `firebog_advertising`, and `firebog_tracking`. Their source URLs are defined in `AdBlockFilterEngine.DEFAULT_AD_FILTER_LISTS`.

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

`AdListCategory` is the typed source category: `ADS`, `TRACKER`, `TELEMETRY`, `MALWARE`, `PHISHING`, `MIXED`, and `UNKNOWN`. `AdBlockFilterEngine.LIST_CATEGORY_BY_ID` maps all 21 default lists explicitly. Free-text catalog `category` text is not parsed.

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
| `CUSTOM_RULE` | Website blocklist rule or whitelist lockdown | Empty | `ruleIdentifier` (`website_block_rule` or `whitelist_lockdown`), plus `matchedRuleDomain` for a blocklist rule |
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
