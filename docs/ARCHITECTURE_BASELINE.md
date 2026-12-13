# NetGate — Architecture Baseline

**Commit audited:** `3bbb984` (`main`, working tree at audit start was clean)
**Audit date:** 30 November 2026
**Scope:** read-only audit of the existing repository plus one confirmed test-isolation fix (see §8)
**Authoritative file:** `docs/ARCHITECTURE_BASELINE.md`. `docs/ARCHITECTURE_BASELINE_V2.md` and `docs/BASELINE_PHASE0.md` were consolidated into this file.

---

## 1. Method and limits

- Source, Gradle files, manifest, schema and tests were read directly from the repository at `3bbb984`.
- Unit/Robolectric suite, `assembleDebug` and `lintDebug` were executed locally (JDK 21, Android SDK 36.1).
- **No device or emulator run was performed in this phase.** Anything marked *device-unverified* cannot be proven by the JVM suite.
- No commit, push, tag or version change was made.

---

## 2. Current architecture (verified)

```
app/src/main/java/com/aistudio/netgate/
├── NetGateApplication.kt        process entry point: crash handlers, log collector, self-test restore
├── MainActivity.kt              Compose host, consent, notification permission, splash
├── AppLog.kt                    append-only file log + uncaught-exception handler
├── ui/                          30 files (FirewallViewModel ~3 170 lines, screens, sheets, theme)
├── data/
│   ├── local/                   8 @Entity, 7 @Dao, NetGateDatabase v10, DataStore preferences
│   ├── model/                   UI/runtime models, enums, formatters
│   ├── network/                 update check, APK download/install, DNS checkers, speed test
│   └── repository/              FirewallRepository (Room + prefs + platform APIs)
├── service/                     38 files — TUN, DNS, proxy, DPI, hotspot, VPN Guard, timers, monitoring
│   ├── NetGateVpnService.kt     2 567 lines — TUN lifecycle, DNS loop, proxy host, notifications
│   ├── LocalFilteringProxyServer.kt 1 127 — HTTP/HTTPS CONNECT proxy, SNI, DPI, tracking strip
│   ├── AdBlockFilterEngine.kt   1 380 — hosts/Adblock parsing, matcher snapshot, DoH client
│   ├── dns/ (8 files), proxy/ (3 files), session/ (3 files), policy/ (5 files)
│   └── CrashLogRecorder.kt, ProcessTerminator.kt, AppLogCollector.kt
├── selftest/                    in-app self-test runner, checks, report, view model
├── system/                      battery/thermal/performance monitor
└── widget/                      home-screen widget + action receiver
```

Conventions that still hold from the v2 baseline: no DI container and no module boundaries. Engines are Kotlin `object`s or classes built at the call site; services reach `NetGateDatabase.getInstance()` and `FirewallPreferences(context)` directly. The ViewModel remains the single state owner for the UI.

Manifest entry points (unchanged in shape): `MainActivity`; `NetGateVpnService`, `NetGateOpenVpnService` (both `BIND_VPN_SERVICE`, `specialUse`); `NetworkMonitorService`, `HotspotProxyService`, `VpnGuardService` (`specialUse`); WireGuard's merged `GoBackend$VpnService`; receivers `AppTimerReceiver`, `HotspotApprovalReceiver`, `UpdateInstallReceiver`, widget receivers (all `exported=false` except the widget provider); one FileProvider.

---

## 3. Application initialization

`NetGateApplication.onCreate()` runs, in order:

1. `installCrashHandlingOnce()` — installs `AppLog` then `CrashLogRecorder`, now exactly once per process.
2. `AppLogCollector.init(this)` — bounded 500-entry in-memory ring buffer; seeds stored crash reports; logcat reader is skipped under Robolectric.
3. `runBlocking { SelfTestChecks.restorePendingFirewallIfNeeded(this) }` — if a self-test was killed mid-run, restores the firewall.

Ordering matters: `AppLog` is installed first so `CrashLogRecorder` (installed second) chains *through* it; either handler alone still hands control to the platform handler it replaced.

**Risk noted (not changed):** step 3 performs a DataStore read on the main thread through `runBlocking`. It is a single small preference read and executed once per process, but it is main-thread I/O at startup.

---

## 4. VPN service lifecycle

`NetGateVpnService` owns one TUN interface, one loopback proxy and the DNS responder.

| Concern | Mechanism (verified) |
| :--- | :--- |
| Start requests | `onStartCommand` bumps `startGeneration`, promotes to foreground **before** consent/claim/observers/tunnel work, then handles START / STOP / RELOAD_RULES |
| Stop supersession | `stopFirewall(expectedGeneration)` returns early when a newer start owns the instance; `finalizeStopIfCurrent` refuses to demote a superseded stop |
| Foreground | `promoteToForeground()` falls back to a minimal notification if the rich notification throws (FGS timeout protection) |
| VPN slot arbitration | `VpnSessionCoordinator.instance.claimLocalFirewall()/releaseLocalFirewall()`; a start that loses the slot disables the preference and stops cleanly |
| Consent loss | `onRevoke()` disables the preference and tears down; `super.onRevoke()` still called |
| Teardown | `onDestroy` cancels every job (rules, timers, Wi-Fi automation, advanced prefs, drain, retry), releases the wake lock, cancels `serviceScope`, stops the proxy, closes the TUN, clears owner caches and DoH connections, releases the VPN slot |
| Retry | `TunnelRetryPolicy` 1 s / 3 s / 10 s, cancelled by rebuild, STOP and destroy |

---

## 5. Coroutine and socket ownership

| Owner | Scope / resource | Release path (verified) |
| :--- | :--- | :--- |
| `NetGateVpnService` | `CoroutineScope(SupervisorJob() + Dispatchers.Default)` | `serviceScope.cancel()` in `onDestroy` |
| `LocalFilteringProxyServer` | accept + worker executors, `ServerSocket`, active client/upstream sockets | `stop()` closes server socket, closes every tracked client and upstream, `shutdownNow()` + bounded `awaitTermination` on both executors |
| `ProxyCoordinator` | one listener per role | `stopLocked` stops the server and releases the registered port |
| `AdBlockFilterEngine` | pooled OkHttp DoH client | `closeDohConnections()` on tunnel stop and network change |
| `DnsResponseCache`, single-flight map | process-wide caches | `clear()` on network change / tunnel teardown |
| `NetworkMonitorService`, `VpnGuardManager`, `HotspotProxyService` | jobs for stats/config/refresh | each cancel their job(s) in their stop path; receivers unregistered in `ScreenStateMonitor.stop` and `DeviceStateSource.stop` |
| `SystemPerformanceMonitor` | poll job + battery receiver | `stop()` cancels the job and unregisters the receiver |

No `GlobalScope` usage was found in `service/`. The one unbounded-looking executor use is the proxy's worker pool, which is bounded/closed in `stop()`.

---

## 6. Data layer

- Room **version 10**, `exportSchema = true`; 8 entities, 9 explicit migrations (`MIGRATION_1_2` … `MIGRATION_9_10`), no destructive fallback, no `allowMainThreadQueries`.
- Committed schema: `app/schemas/com.aistudio.netgate.data.local.NetGateDatabase/10.json` — tracked.
- DataStore: `FirewallPreferences` (firewall/DNS/UI/proxy keys), `AdvancedPreferences` (kill switch etc.), self-test bookkeeping store, live-usage preferences.
- Sensitive data handling: rules/usage excluded from backup/transfer; WireGuard profiles sealed with an Android Keystore key.

---

## 7. Test infrastructure and Gradle

- **Unit/Robolectric:** 64 test classes, 461 `@Test` methods, Robolectric 4.16.1 with `isIncludeAndroidResources = true`.
- **Instrumentation:** `NetGateDeviceSmokeTest` and `ExampleInstrumentedTest`; CI runs them on an API 34 emulator per push to `main`.
- **Benchmarks:** `:baselineprofile` macrobenchmark (weekly cold start) and a manually triggered baseline-profile generator.
- **Gradle:** Gradle 9.3.1, AGP 9.1.1, Kotlin 2.2.10, KSP 2.3.6, JDK 21, compileSdk 36.1, minSdk 24, targetSdk 36, versionCode 26 / versionName 3.11.0. Configuration cache and build cache enabled. Lint runs with `abortOnError = true`.

---

## 8. Confirmed defect fixed in Phase 0

**Crash handlers were re-installed on every application creation, stacking handler layers.**

- Evidence: a test that installs `AppLog` twice and raises one uncaught exception recorded 4 `F/Crash` lines for a single crash.
- Fix: `AppLog.install` is now idempotent; `NetGateApplication` installs crash handling exactly once per process.
- Regression tests added in `AppLogTest`.

---

## 9. Other findings (identified, deliberately not changed in Phase 0)

| # | Finding | Severity | Evidence |
| :--- | :--- | :--- | :--- |
| F1 | `CrashLogRecorder` stores the exception message and pushes it into `AppLogCollector` and the self-test report, which can be shared through FileProvider. | Medium (privacy) | `CrashLogRecorder.writeCrashReport` vs `AppLog.describe`; `SelfTestReport` |
| F2 | `CrashLogRecorder.install` keeps the first `Application` context forever. | Low (test-only) | `CrashLogRecorder.installed` guard |
| F3 | `NetGateApplication.onCreate` performs a main-thread DataStore read via `runBlocking`. | Low (startup) | see §3 |
| F4 | `AppLog` rotation depends on `File.renameTo`, whose failure is swallowed. | Low | `AppLog.append` |
| F5 | Instrumentation covers API 34 only while `minSdk` is 24 and `targetSdk` is 36. | Medium (coverage) | instrumentation workflow |
| F6 | Stale baseline docs consolidated. | Low (docs) | this file |
| F7 | `DpiEnginePerformanceTest` and socket-based DNS tests remain timing-sensitive. | Low | see §7 |

---

## 10. Baseline verification

| Check | Result |
| :--- | :--- |
| `./gradlew :app:testDebugUnitTest` | BUILD SUCCESSFUL |
| `./gradlew :app:assembleDebug` | BUILD SUCCESSFUL |
| `./gradlew :app:lintDebug` | BUILD SUCCESSFUL, 0 errors |

---

## 11. Residual risks

- No device/emulator validation of VPN consent, FGS promotion, revocation, hotspot relay or DPI behaviour in this phase.
- Crash-report privacy (F1) is fixed in Phase A1.
- The self-test's active checks still depend on real permissions/state.

---

## 12. Toolchain

See `docs/TOOLCHAIN.md` for setup and baseline test commands.
