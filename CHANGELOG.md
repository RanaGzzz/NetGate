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
- **VPN startup is more reliable:** the service enters the foreground before early-return checks, and failed tunnel establishment attempts retry with a visible status reason.
- **Live network telemetry starts reliably:** the telemetry observer subscribes from the view model's constructor instead of the later setup pass, so a startup ordering problem can no longer crash the firewall screen.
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
