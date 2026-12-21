# What's New — NetGate 3.11.1-beta.2

### Notification Center
- **Persistent in-app notifications:** important app events now live in the Notification Center instead of disappearing as transient toast messages.
- **Unread and severity controls:** browse notifications by category and unread state, with grouped history and clear notification details.
- **Local-first storage:** notification history is stored on-device, with deduplication, aggregation, bounded retention, and protection for unread critical alerts.

### Speed Test & VPN
- **Speed Test history:** review previous results and follow trends over time.
- **Down Sites monitor:** check service reachability and distinguish slow, unavailable, DNS-related, and firewall-blocked results.
- **VPN Command Center:** a more focused overview of VPN status, protocol, split tunneling, and protection controls.

### Analytics
- **Ad analytics:** clearer visibility into ad-protection activity and its reported results.

### Networking & Protection
- **DPI Bypass improvements:** clearer independent control and more reliable synchronization with VPN and proxy state.
- **Live SNI Proxy analytics:** see live proxy activity and relay/block information directly in the DPI/SNI experience.
- **Expanded DNS diagnostics:** DNS Connection Checker, resolver benchmarking and comparison, latency gauge, and Ping All make resolver troubleshooting easier.
- **DNS Groups A+B:** expanded DNS protection and resolver-management workflows.
- **More useful network charts:** chart updates preserve real telemetry and improve performance without inventing activity or changing sampling behavior.

### Data Usage & Interface
- **Redesigned Data Usage experience:** refreshed screen hierarchy, clearer usage presentation, and new usage guard and insight cards.
- **Customizable navigation:** additional bottom-navigation styles, including a vertical rail, with placement and behavior controls in Appearance settings.
- **Refined Firewall and visual experience:** updated Firewall presentation, glass tabs, game-logo components, and startup splash designs.

### Permissions, Privacy & Reliability
- **Clearer permission diagnostics:** unified Usage Access and Location permission state, with Location guidance in Device & Permissions and Wi-Fi Diagnostics.
- **Better permission recovery:** clearer paths back to Android Settings when optional access has been denied.
- **Crash-log backup exclusion:** local crash logs are excluded from Android backup and device transfer.
- **More reliable background guidance:** battery settings navigation now uses Android's standard settings destination with an App Info fallback.
- **Continued system and performance stabilization:** improved health-check placement and safer permission-derived state refresh.

### Beta Preview
- **Versioned beta candidate:** this release gathers pre-release feedback on the latest official NetGate features and reliability improvements. No stable OTA release is published by this beta.

# What's New — NetGate 3.11.0

### Improvements
- **Improved VPN session reliability:** concurrent VPN session state transitions are handled more safely.
- **Stronger diagnostic privacy:** crash reports and exported diagnostics redact sensitive information.
- **Continued stabilization:** release-readiness and reliability improvements.

# What's New — NetGate 3.10.1

### Performance
- **Lower memory use in the background:** Android memory-trim events now clear the DNS response cache and the GeoIP cache, and keep only the newest 100 in-app log entries.
- **Fewer log screen updates:** a burst of log writes now updates the log screen at most every 250 ms. The full 500-entry buffer is still kept.
- **Less work when the screen is not visible:** the uptime timer and the live system-performance pulse pause when the screen is not resumed.

### Logging & Privacy
- **Logcat runs only when needed:** collection starts when an app screen or a NetGate service is active, and stops when none remain. Services now report their start and stop.
- **Safer diagnostics:** self-test reports and exported logs now replace hardware addresses and Wi-Fi network names with placeholders.

### Lifecycle
- **Cleaner component handling:** `MainActivity` is no longer exported, service log state follows service creation and destruction, and proxy pacing stops cleanly when its thread is interrupted.
- **Update check fallback:** the GitHub update check now runs only when the OTA check fails.

### Maintenance
- **Room migration coverage:** added exported schemas 1-9 and MigrationTestHelper tests for every step from 1 to 10 and the full chain.
- **Release APK alignment report:** the release workflow now prints the 16 KB ELF alignment of each packaged `.so` file. The report does not fail the build.
- **HTTP client update:** updated okhttp to 4.12.0.

# What's New — NetGate 3.10.0

### New Features
- **System & Performance Center:** new "System & Performance" destination (navigation rail + bottom nav) with device overview, battery monitor (level, temperature via ACTION_BATTERY_CHANGED, voltage, charging status/source/health, technology, current draw, estimated power), device thermal monitor (thermal status, headroom, best-effort CPU/GPU/skin temperatures from thermal zones), performance monitor (memory, CPU time, uptime), NetGate runtime status, network & protection statistics, optimization & efficiency, session history (60 samples, clearable), and battery-usage shortcuts. All metrics use public APIs only; unavailable metrics show "Unavailable" instead of fabricated values.
- **Adaptive performance self-test:** self-test now covers adaptive load policy (battery/thermal) intervals.

### Reliability & Performance
- **Lifecycle-safe monitoring:** event-driven battery receiver plus 2 s polling for non-battery metrics; receiver unregistered and polling cancelled on stop/destroy; no new permissions or dependencies.

# What's New — NetGate 3.9.9

### Interface & Appearance
- **Customizable scrolling navigation:** choose which destinations appear in the bottom bar and scroll through them when they do not fit.
- **Refined frosted-glass UI:** clearer selected states, provider-matched accents, improved firewall filters and rule controls, and more legible protection statuses.
- **VPN Hub naming:** navigation and guidance now reflect support for WireGuard, OpenVPN, and WARP.

### Reliability & Performance
- **Filtering costs a fraction of what it did per packet:** the TUN read path parsed every packet into a throwaway object; it now fills one reused header view. Measured on the reference benchmark, header parsing went from ~698 B of garbage and ~244 ns per packet to **0 B and ~14 ns** (about 17×), which at 10 000 packets/s removes roughly 7 MB/s of allocation from the packet thread.
- **Fewer copies per DNS query:** the DNS proxy loop no longer duplicates the read buffer before parsing, and TCP resets are only built for TCP traffic instead of every non-DNS packet.
- **DNS lookups reuse their HTTPS connection:** DoH used to open a new connection for every query with `Connection: close`, so each lookup paid a TCP connect and a full TLS handshake. One pooled client now keeps connections alive (HTTP/2 when the endpoint offers it), drains them when the tunnel stops or the network changes, and aborts in-flight lookups on teardown.
- **Duplicate lookups are answered once:** when several apps or connections ask the same question at the same moment, one upstream resolution serves them all; every client still gets its own transaction ID, and differently armed queries never share.
- **DPI no longer sleeps 128 times per TLS connection:** fragmentation paused 1 ms before every 4-byte micro chunk, so one ClientHello paid ~128 thread wake-ups and ~128 ms before anything reached the network. The chunked writes and flushes already land as separate TCP segments, so spacing now applies only while the hostname is being split, bounded to that span (a typical hostname costs about five gaps, at most 64). Measured 128 gaps → 5 (1.9 s → 75 ms at 15 ms spacing, ~128 ms → ~5 ms at the default 1 ms) with byte-identical output and the same segment layout.
- **One ClientHello parse per connection:** the proxy walked the same buffer up to four times (TLS detection, hostname extraction, and the segmenter's own lookup). A single parse now returns both the hostname and its byte range and drives the block decision and the fragmentation plan — one walk (~1 µs) instead of three (~5 µs).
- **Cheaper segmentation:** the per-connection segment list (one boxed integer per chunk, ~2.1 KB) is gone; the writer streams the layout and allocates ~150 B per segmented connection. A hostname that starts past 512 bytes is still fragmented because the micro-chunk prefix now follows the hostname (up to 1 024 bytes).
- **Stopping the tunnel is not delayed by fragment pacing:** fragment delays no longer swallow interrupts, so a cancelled connection aborts mid-write instead of sleeping out the remaining gaps.
- **Plain-HTTP splitting is cheaper:** the `Host:` split point is found by scanning bytes with a precompiled pattern instead of decoding the header block into a String, and its micro-chunk pacing is bounded the same way.
- **Connection-owner lookups are cached:** finding the app behind a flow used to be a netd binder call for every DNS query and every logged blocked packet. A bounded 128-entry, 10-second cache now answers repeated flows and is cleared when the tunnel stops. It only feeds logging and DNS-log attribution — allow/block decisions never read it.
- **Single-package filter mode skips the owner lookup** entirely, and the tunnel cache is released on teardown.
- **Less background wake-up work:** countdowns tick on their deadline instead of once a second, DNS statistics publish at most once every 250 ms, the Wi-Fi automation loop waits on a conflated signal instead of polling, the network snapshot is reused for 3 seconds and invalidated on connectivity changes, and VPN Guard ignores idle broadcasts that change nothing.
- **The live connection feed refreshes about four times a second, not once per connection:** every logged connection rebuilt the 120-row site list and pushed it into the dashboard state, so a busy page rebuilt the entire screen state dozens of times a second for a list a person reads at a glance (each rebuild copied ~520 B just for the list). The feed now publishes the newest snapshot at most ~4×/s while the list itself is still updated on every event, so counts, byte attribution and ordering are unchanged — and a window-edge event no longer publishes a snapshot that a queued, newer one is about to replace.
- **Reopening the app no longer re-queries every app's usage:** a full usage sync costs 16 NetworkStats queries, a package-manager lookup per installed app, and a full rewrite of the usage table (delete-all plus insert) that invalidates every dashboard flow. A sync that completed in the last minute is now reused; the Sync action, a time-range change and any sync after the minute still query fresh data.
- **A screen-off tunnel no longer rebuilds its notification every second:** sampling continues unchanged (the counters are kernel totals), but the status-bar repaint is skipped while nothing can be seen and resumes with the first sample after the screen returns.
- **Connection audit rows survive a failed write:** a batch that could not be written used to be dropped; it is now merged back into the pending batch and retried up to three times before being logged as lost.
- **A background hotspot card no longer polls all night:** the hotspot proxy refreshed its client list, interface detection and notification every 3 seconds for the whole service lifetime, screen off and no clients included. The refresh loop now suspends on a screen-on signal instead — zero wakeups until the screen returns — and its first pass afterwards republishes from absolute counters.
- **OS tethering totals are read once every 30 seconds, not every 3:** each refresh ran two `NetworkStatsManager` queries over the last 24 hours (~2 400 an hour) for a cumulative day total shown on a card. The value is now reused for 30 seconds, which removes ~2 280 of those binder queries per hour without changing what is displayed.
- **VPN Guard stops its 1 Hz speed poll while the screen is off:** the tunnel stats loop that feeds the guard notification now parks itself while nothing can be seen and resumes on the screen-on broadcast, with the first sample after the gap used as a baseline instead of being reported as a one-second spike. Totals stay exact because they are absolute counters.
- **The speed monitor follows the platform's power and thermal state:** on battery saver, in device idle or under severe thermal pressure, the 1 Hz traffic sample becomes a 5 s sample (720 wakeups an hour instead of 3 600). Totals stay exact because the counters are cumulative and the rate is derived from the actual elapsed time — a slower sample only averages over a longer window. The state comes from Android's battery-saver and doze broadcasts and its thermal status listener, never from polling, and the cadence returns to 1 s as soon as the platform reports normal conditions. Your own Low Power Mode still selects the same 5 s cadence and always takes precedence.
- **The hotspot card refresh widens under the same conditions:** the client list, interface detection and notification refresh every 10 s instead of every 3 s while the device is in battery saver, dozing or thermally pressured. The proxy, its filtering and every connected client keep running unchanged — only the displayed refresh slows, and it recovers automatically.
- **Nothing security-critical adapts:** the TUN read loop, per-app policy, DNS filtering, the kill switch, DPI, VPN Guard's checks and retries, and hotspot enforcement read none of these signals and behave identically at 1 Hz, 5 s, on the charger, in doze or on fire. There is no battery-saving mode to turn on and nothing that stays throttled after the device recovers.
- **VPN startup is more reliable:** the service enters the foreground before early-return checks, and failed tunnel establishment attempts retry with a visible status reason.
- **Live network telemetry starts reliably:** the sampler now starts after the view model's UI state is built instead of racing it from an earlier constructor step, so a fast first sample can no longer read a half-constructed state and crash the firewall screen.
- **Tearing the tunnel down no longer races state updates:** the service marks itself as stopping the moment destruction begins, so queued callbacks are ignored during teardown instead of touching a released TUN interface.
- **A policy decision got ~2× cheaper:** each connection normalized its hostname up to six times and walked the website rules twice (once for the decision, once more for the SafeSearch target). A canonical name now passes through untouched, the rule walk is indexed and runs on the already-normalized host, and a bounded per-snapshot memo answers the second lookup. A proxy connection went from 0.79 µs / 656 B to **0.41 µs / 32 B**, a rule-heavy allow from 1.17 µs / 976 B to **0.50 µs / 72 B** (warm) and a DNS query with safe search from 1.60 µs / 1 496 B to **0.66 µs / 288 B** — with identical allow/block results.
- **Cached policy answers cannot outlive a rule change:** the memo belongs to the immutable policy snapshot and is keyed by the exact normalized host, so publishing new rules creates a fresh snapshot with an empty cache. Nothing is shared across snapshots, and fail-closed defaults are untouched.
- **One app lookup per proxied connection:** the per-app block check and the DNS log attribution both asked the OS which app owned the same socket. One memoised answer, keyed on the socket's identity, now serves both — a new connection always re-queries.
- **DoH-canary and essential-passthrough checks allocate nothing:** both walked parent domains, allocating a substring per label on every decision. They now compare fixed lists by suffix, and the default allow reason is no longer rebuilt per request.
- **Bounded network work:** proxy relay concurrency and DNS lookups are capped to prevent unbounded thread and coroutine growth.
- **Safer background operations:** service state updates are guarded during shutdown, timer-triggered starts handle Android restrictions, and API-specific Private DNS access is protected.

### Diagnostics & Privacy
- **In-app self-test:** run policy, DNS, tunnel, parser, storage, and read-only device checks; share redacted Markdown or JSON results when needed.
- **Local-only failure log:** selected service failures are recorded in app-private storage with sensitive network and configuration data excluded; logs are not uploaded.
- **Sensitive data stays on-device:** rules and usage snapshots are excluded from Android backup and device transfer, and WireGuard profiles are encrypted with an Android Keystore key.

### New Features
- **Optional DNS response cache:** successful upstream responses can be cached with bounded TTLs and invalidation when network rules or settings change.
- **Settings export and import:** move supported rules, custom filter lists, and preferences between devices without exporting profiles or usage history.
- **Always-on VPN shortcut:** open Android's VPN settings directly from NetGate settings.
- **Widget action hardening:** widget broadcasts are no longer exported to other apps.
