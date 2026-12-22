<p align="center">
  <img src="docs/assets/netgate-icon.svg" width="132" alt="NetGate shield logo">
</p>

<h1 align="center">NetGate</h1>

<p align="center">
  <b>Root-free Android firewall, ad &amp; tracker blocker, DNS filter, DPI bypass shield, hotspot proxy and live network monitor.</b>
</p>

NetGate runs entirely on the device. It uses Android's local `VpnService`, a userspace DNS resolver and local HTTP/HTTPS proxies to enforce per-app Wi-Fi and mobile-data rules, block ads and unwanted domains, bypass ISP deep packet inspection without root, keep tethered clients filtered, and show what the network is actually doing.

## Core features

### Per-app firewall
- Block or allow **Wi-Fi** and **mobile data** independently for every installed app, with no root and no remote VPN server.
- Batch actions (`Block Wi-Fi`, `Block Data`, `Block Both`, `Allow All`), search, and filters by network state, system apps, or apps without internet permission.
- Optional **auto-disable countdown timers** that cut an app's network access after a preset or custom duration.

### Ad, tracker and website blocking
- System-wide **ad and tracker blocking** through 10+ built-in hosts/Adblock lists (StevenBlack, AdGuard DNS, OISD, HaGeZi and more), custom lists, exception rules, and essential OS/push passthrough.
- **Domain blocking** in Blocklist mode or a **whitelist-only lockdown**, with per-app bypass and live DNS query logs.
- **SafeSearch** enforcement across Google, Bing, DuckDuckGo and Brave, plus **YouTube Restricted Mode** (Moderate/Strict) and YouTube ad-endpoint blocking.

### DPI bypass shield (no root)
- Defeats ISP **SNI and HTTP deep packet inspection** on the device with **Autopilot** (learns and escalates working strategies per domain), **SNI Split** (fragments the TLS `ClientHello` across the SNI midpoint), **Micro Chunks**, and **HTTP Desync**.
- **QUIC downgrade** (`UDP/443` blocking and DNS `SVCB`/`HTTPS` `QTYPE 65` stripping) so filtered traffic stays on TCP.
- **DNS over TCP**, `DoH + DoTCP`, and **anti-DNS-poisoning** validation, with live bypass, poison and QUIC counters.

### DNS control and diagnostics
- Choose Cloudflare (`1.1.1.1`, `1.1.1.2`, `1.1.1.3`), AdGuard, Quad9, Google, or a custom **DoH/UDP** resolver, with selectable transport (`DoH`, `DoTCP`, `UDP + DoTCP`).
- **DNS check** shows the resolver and exit server actually in use, and a **DNS leak test** verifies queries are not escaping the filter.

### Hotspot proxy and Wi-Fi automation
- Share NetGate's ad, website and SafeSearch rules with tethered devices through a LAN **HTTP/HTTPS proxy** on the Hotspot interface (custom port supported), or relay tethered traffic through an active external VPN.
- Per-device speed and usage tracking, device nicknames, one-tap client blocking and per-device **data caps**.
- **Global Wi-Fi lock**, scheduled Wi-Fi cut-off countdowns, and **auto-lock when idle** when throughput stays below a threshold.

### Live network monitor and history
- Real-time system-wide download/upload speed with peak and session totals, plus a live throughput chart.
- Today's **Wi-Fi and mobile** traffic at a glance, and an optional **status bar speed readout**.
- **Sites, regions and security audit:** see contacted domains and IPs grouped by country (GeoIP), inspect live sockets, and scan for suspicious connections or risky accessibility/admin hooks.
- **Wi-Fi diagnostics:** inspect active, saved, and nearby Wi-Fi networks with Wi-Fi standard (`Wi-Fi 4–7`), band/frequency/channel, `dBm` signal strength, `Tx/Rx` link speed, and signal quality thresholds (`-67 dBm` or stronger = Good).

### WireGuard and WARP VPN Guard
- Import or generate **WireGuard** profiles and **Cloudflare WARP** configurations, connect from the app, and watch tunnel status and live telemetry alongside firewall state.

## Screenshots

| Per-app firewall | Ad &amp; website blocker |
| --- | --- |
| ![NetGate firewall screen](docs/screenshots/firewall.png) | ![NetGate ad and website blocker](docs/screenshots/websites.png) |

| Network monitor &amp; usage | DNS &amp; security |
| --- | --- |
| ![NetGate network monitor and data usage](docs/screenshots/usage.png) | ![NetGate DNS and security screen](docs/screenshots/dns.png) |

## Download

Grab the signed APK from the [latest release](https://github.com/RanaGzzz/NetGate/releases/latest) — download the **universal** `netgate-release-<version>.apk` under **Assets** (or a smaller per-ABI APK).

Requirements: Android 7.0 (API 24) or newer. NetGate uses a local VPN, so Android allows only one active VPN at a time.

## Install

1. Download the APK to the device.
2. Allow installation from the browser or file manager when prompted.
3. Open NetGate, turn on the firewall, and accept Android's VPN consent dialog.
4. If you enable DNS/ad/website filtering or DPI bypass, keep Android **Private DNS** set to **Automatic** or **Off** so queries reach NetGate's local filter.

## Build from source

Requirements:

- JDK 21
- Android SDK with platform **API 36.1** and build-tools 36.0.0
- `local.properties` pointing at your SDK (`sdk.dir=...`)

Build a debug APK:

```shell
./gradlew :app:assembleDebug
```

ABI splits are enabled, so each build emits one APK per architecture plus a universal APK. The universal debug APK is written to `app/build/outputs/apk/debug/app-universal-debug.apk`. Install it with:

```shell
adb install -r app/build/outputs/apk/debug/app-universal-debug.apk
```

To test the smaller per-ABI build instead, install `app/build/outputs/apk/debug/app-<abi>-debug.apk` (for example `app-arm64-v8a-debug.apk`).

Run the unit and Robolectric test suite:

```shell
./gradlew :app:testDebugUnitTest
```

Release builds use the keystore configured in `app/build.gradle.kts`; supply `STORE_PASSWORD` and `KEY_PASSWORD` in the environment and run `./gradlew :app:assembleRelease`. Pushing a version tag (e.g. `v3.9.7`) triggers the GitHub Actions release workflow to run tests, sign one APK per ABI plus a universal APK using repository secrets (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`), extract release notes from `CHANGELOG.md`, and publish the GitHub Release. Release assets are named `netgate-release-<version>-<abi>.apk` (smaller, architecture-specific) and `netgate-release-<version>.apk` (universal, installs anywhere); each has a `.sha256` alongside it. See [docs/RELEASING.md](docs/RELEASING.md) for the signing secrets, the `RELEASE_CERT_SHA256` variable, key rotation and how to withdraw a release.

### Native library alignment

The release workflow runs Android's `check_elf_alignment.sh` on every release APK and prints the alignment of each packaged `.so` file. The step reports only; it does not fail the release. In the `v3.10.0` universal APK, `libandroidx.graphics.path.so`, `libdatastore_shared_counter.so` and `libovpn3.so` were 16 KB aligned on all ABIs; `libmmkv.so` was 16 KB aligned on 64-bit ABIs and 4 KB aligned on 32-bit ABIs. The WireGuard libraries `libwg-go.so`, `libwg-quick.so` and `libwg.so` were 4 KB aligned on every ABI in that build. After the bump to `com.wireguard.android:tunnel:1.0.20260102`, all three are 16 KB aligned on both packaged ABIs (`arm64-v8a` and `x86_64`).

### Beta releases

A beta publishes a GitHub prerelease instead of a full release, so testers can install it while the stable channel keeps pointing at the last full release. To cut one:

1. Set `versionName` to the beta version (for example `3.6-beta.1`) and bump `versionCode` in `app/build.gradle.kts`.
2. Add a matching `# What's New — NetGate 3.6-beta.1` section to `CHANGELOG.md`.
3. Run the **Release Signed NetGate APK** workflow on `main` with **prerelease** checked, or push a matching version tag such as `v3.6-beta.1`.

A manual run with prerelease checked publishes under the rolling `beta` tag, so testers always resolve the newest beta. A manual run without it publishes `v<versionName>` as a full release. Pushed tags must still equal `versionName` exactly, and any version containing a `-` is published as a prerelease. Because a beta carries its own `versionCode`, the next stable release must use a higher one.

## How it works

- **Per-app firewall:** `NetGateVpnService` applies per-app rules for the active transport, `TunPacketInspector` rejects unauthorized packets, and global Wi-Fi lock plus UID checks prevent bypasses without root.
- **DNS, SafeSearch and filtering:** IPv4/IPv6 UDP/53 queries are intercepted; browser DoH discovery is blocked; QUIC hints are stripped when DPI bypass is active; poisoned private/bogon answers are rejected; SafeSearch and YouTube restricted domains are rewritten; allowed queries are forwarded over DoH, DNS-over-TCP, or protected UDP sockets.
- **HTTPS/SNI and DPI bypass:** `LocalFilteringProxyServer` and `DpiBypassEngine` run on `127.0.0.1`, enforcing host/SNI rules, stripping tracking parameters (`utm_*`, `fbclid`, `gclid`), optionally chaining to an upstream proxy, and reshaping outbound TLS `ClientHello` / HTTP `Host` headers in userspace.
- **Hotspot proxy and automation:** `HotspotProxyService` binds an HTTP/HTTPS proxy on the detected Hotspot interface for per-client caps, blocking and filters, while `AlarmManager` and throughput checks power scheduled and idle Wi-Fi locks.
- **Home screen widget, recents privacy & updates:** `NetGateWidgetProvider` renders a Liquid Glass & Material You dynamic-color widget with 1-tap toggles for VPN, DPI Bypass, Ad Blocker, and Hotspot Proxy; Settings adds Exclude from Recents, GitHub Release update checking, changelog browsing, and passive VPN/DPI logs.
- **Persistence:** Room stores per-app rules, timers, filter lists, website rules, traffic snapshots, daily history and site/region logs; Jetpack DataStore stores DNS, DPI bypass, proxy, Hotspot, UI and privacy preferences.

## Permissions

| Permission / declaration | Purpose |
| --- | --- |
| `BIND_VPN_SERVICE` | Runs the local firewall, DNS filter, ad/website blocker and Wi-Fi traffic lock |
| `INTERNET` | Speed tests, DoH/DoTCP forwarding, filter list sync, hotspot relay, GitHub update checks and GeoIP lookups |
| `ACCESS_NETWORK_STATE` | Detects active Wi-Fi vs. mobile data, DNS servers, external VPN tunnels and Private DNS state |
| `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE` | Reads Wi-Fi link telemetry and hotspot interface state, and joins a saved network from the Wi-Fi tab |
| `ACCESS_LOCAL_NETWORK` *(optional, Android 17+)* | Reaches tethered clients on the local network for the hotspot proxy and per-device usage; inherited from `INTERNET` on Android 16 and older |
| `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` *(optional)* | Reveals connected Wi-Fi SSID & live nearby Wi-Fi scans in the Wi-Fi tab |
| `PACKAGE_USAGE_STATS` *(optional)* | Reads per-app and OS tethering traffic totals |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Keeps filtering, timers, live speed icon and the hotspot proxy alive in the background |
| `POST_NOTIFICATIONS` *(optional)* | Shows firewall, hotspot and live status bar speed readout notifications |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` *(optional)* | Lets users exempt NetGate from Battery Saver restrictions so background VPN and speed icon stay active |
| `<queries>` launcher intent | Enumerates installed apps for per-app rules |

## Documentation

- Architecture baseline: [docs/ARCHITECTURE_BASELINE.md](docs/ARCHITECTURE_BASELINE.md)
- Third-party notices: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
- Licensing and source availability: [docs/licensing/README.md](docs/licensing/README.md)
- Release process: [docs/RELEASING.md](docs/RELEASING.md)

## Technology

- **Language & UI:** Kotlin, Jetpack Compose, Material 3, custom Canvas charts
- **Architecture:** MVVM, repository pattern, coroutines, `StateFlow`
- **Storage:** Room, Jetpack DataStore
- **Networking & system:** Android `VpnService`, local `ServerSocket` SNI/hotspot proxies, `ConnectivityManager`, `NetworkStatsManager`, `TrafficStats`, `WifiManager`, `AlarmManager`

## Acknowledgements

NetGate builds on the work of open-source projects, independent developers, standards communities, and service providers. We sincerely thank everyone whose work and contributions have helped make NetGate possible.

Projects, libraries, datasets, and services used by or integrated with NetGate include:

- Android and application foundations: Android Open Source Project, AndroidX, Kotlin and JetBrains.
- Networking and VPN technologies: WireGuard, OpenVPN 3, OpenSSL, OkHttp, Okio, Asio and LZ4.
- Other open-source libraries: MMKV, Koin, Stately, ZXing, Liquid and Guava.
- DNS and filtering services: Cloudflare DNS and WARP, AdGuard DNS, Quad9 and Google Public DNS.
- Filter lists and public resources: StevenBlack, OISD, HaGeZi and the Public Suffix List.
- Design resources: Google Material Design Icons, Space Grotesk and Plus Jakarta Sans.

We appreciate the developers, maintainers and organisations behind these projects and services. Their work provides technologies and resources that we build upon in NetGate.

## Ownership and intellectual property

All third-party software, services, libraries, datasets, fonts, artwork, trademarks and other materials remain the property of their respective authors, developers, organisations and rights holders.

NetGate does not claim ownership of their original work or intellectual property. Their names and contributions are acknowledged with respect and gratitude. Acknowledgement does not imply endorsement, affiliation or transfer of ownership.

Where licence information is confirmed, we retain the applicable licence information and notices in our third-party documentation. Where details have not been verified, we do not invent a licence or claim ownership. We acknowledge identifiable work without making unsupported claims about its licensing.

NetGate's own licensing applies only to original material owned by the NetGate project. It does not replace or override the rights and terms applicable to third-party materials.

Thank you to everyone whose work has helped us build NetGate.

## Development Status and Project Ownership

NetGate is currently under active and substantial development. Its source code, architecture, features, interfaces, and implementation details may change at any time as development progresses.

The project is provided in its current development state. Features, functionality, and compatibility are subject to change without notice.

Original contributions to NetGate remain subject to the rights of their respective authors and contributors. Third-party software, libraries, artwork, fonts, and other materials remain the property of their respective rights holders and are subject to their applicable licences and terms.

See "THIRD_PARTY_NOTICES.md" (THIRD_PARTY_NOTICES.md) for acknowledgements and available third-party licensing information.
