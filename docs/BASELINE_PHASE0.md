# NetGate — Phase 0 Stabilization Baseline

**Commit audited:** `3bbb984` (`main`, working tree at audit start was clean)
**Audit date:** 30 November 2026
**Scope:** read-only audit of the existing repository plus one confirmed test-isolation fix (see §8)
**Supersedes nothing:** `docs/ARCHITECTURE_BASELINE.md` and `docs/ARCHITECTURE_BASELINE_V2.md` are kept as-is; this file records the current state and corrects facts that have drifted.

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

1. `installCrashHandlingOnce()` — installs `AppLog` then `CrashLogRecorder`, now exactly once per process (§8).
2. `AppLogCollector.init(this)` — bounded 500-entry in-memory ring buffer; seeds stored crash reports; logcat reader is skipped under Robolectric.
3. `runBlocking { SelfTestChecks.restorePendingFirewallIfNeeded(this) }` — if a self-test was killed mid-run, restores the firewall.

Ordering matters: `AppLog` is installed first so `CrashLogRecorder` (installed second) chains *through* it; either handler alone still hands control to the platform handler it replaced.

**Risk noted (not changed):** step 3 performs a DataStore read on the main thread through `runBlocking`. It is a single small preference read and executed once per process, but it is main-thread I/O at startup. Candidate for a Phase 1+ change with a startup benchmark behind it.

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
- Committed schema: `app/schemas/com.aistudio.netgate.data.local.NetGateDatabase/10.json` — **tracked**, not untracked, not ignored. It declares `"version": 10` and identity hash `173ddcb4129b62683b346be26bc46403`. A full KSP build regenerated it byte-identically (`git status` clean for `app/schemas`), so the schema matches the entities.
- DataStore: `FirewallPreferences` (firewall/DNS/UI/proxy keys), `AdvancedPreferences` (kill switch etc.), self-test bookkeeping store, live-usage preferences.
- Sensitive data handling: rules/usage excluded from backup/transfer; WireGuard profiles sealed with an Android Keystore key (existing, untouched).

---

## 7. Test infrastructure and Gradle

- **Unit/Robolectric:** 64 test classes, **461** `@Test` methods, Robolectric 4.16.1 with `isIncludeAndroidResources = true`; Robolectric jars are fetched from `repo.maven.apache.org` (CI rate-limit workaround).
- **Instrumentation:** `NetGateDeviceSmokeTest` (launcher activity, Wi-Fi permissions/join paths, package identity) and `ExampleInstrumentedTest`; CI runs them on an API 34 emulator per push to `main`.
- **Benchmarks:** `:baselineprofile` macrobenchmark (weekly cold start) and a manually triggered baseline-profile generator.
- **Gradle:** Gradle 9.3.1, AGP 9.1.1, Kotlin 2.2.10, KSP 2.3.6, JDK 21, compileSdk 36.1, minSdk 24, targetSdk 36, versionCode 24 / versionName 3.10.0. Configuration cache and build cache enabled. Lint runs with `abortOnError = true`.
- Tests that use wall-clock sleeps or real sockets (flakiness candidates, currently green): `DpiEnginePerformanceTest`, `DnsSingleFlightTest`, `DohConnectionReuseTest`, `WakeupBudgetTest` (2.1 s sleep), `ProxyTunnelThreadBoundTest`, `NetGateVpnServiceForegroundTest`, `PerAppVpnFirewallTest`.

---

## 8. Confirmed defect fixed in this phase

**Crash handlers were re-installed on every application creation, stacking handler layers.**

- Evidence (measured, before the fix): a test that installs `AppLog` twice and raises one uncaught exception recorded **4** `F/Crash` lines for a single crash. Each `AppLog.install` wrapped the current handler; because `CrashLogRecorder` is installed above `AppLog`, re-installing could not detect its own layer, so every recreated application (which is what Robolectric does per test class) added another recording layer. A crash was therefore logged once per layer, and the chain grew for the life of the process/JVM.
- Production impact: none observed (a device process runs `onCreate` once), but it is a real test-isolation defect and a latent fragility if initialization ever runs twice.
- Fix (small, targeted):
  - `AppLog.install` is now idempotent — it repoints the log directory but does not re-wrap when its own handler is already installed.
  - `NetGateApplication` installs crash handling exactly once per process, behind a volatile flag, so a re-created application cannot add a layer above `CrashLogRecorder`.
  - `ProcessTerminator`, `CrashLogRecorder` and the existing proxy cleanup paths were **not** modified.
- Regression tests added in `AppLogTest`:
  - `installing twice does not add another handler layer` (handler identity is stable across a second install).
  - `installing twice with no previous handler records the crash once` (exactly one `F/Crash` line).
  - The pre-fix build fails both; the post-fix build passes both.

---

## 9. Other findings (identified, deliberately not changed in Phase 0)

| # | Finding | Severity | Evidence |
| :--- | :--- | :--- | :--- |
| F1 | `CrashLogRecorder` stores the exception **message** (`exception: <class>: <message>`) and the message is also pushed into `AppLogCollector` and the self-test report, which can be shared through FileProvider. `AppLog` deliberately never stores messages for exactly this reason. A hostname, URL or config fragment in an exception message can therefore reach a shared diagnostic file. | Medium (privacy) | `CrashLogRecorder.writeCrashReport` vs `AppLog.describe`; `SelfTestReport` uses `CrashLogRecorder.reports(...).first().headline` |
| F2 | `CrashLogRecorder.install` keeps the first `Application` context forever (its `installed` flag makes later calls no-ops). In a re-created-application JVM, crash files may be written under the first sandbox's `filesDir`. | Low (test-only) | `CrashLogRecorder.installed` guard |
| F3 | `NetGateApplication.onCreate` performs a main-thread DataStore read via `runBlocking`. | Low (startup) | see §3 |
| F4 | `AppLog` rotation depends on `File.renameTo`, whose failure is swallowed; if the rename fails the active log can exceed its 512 KB cap. | Low | `AppLog.append` |
| F5 | Instrumentation covers API 34 only while `minSdk` is 24 and `targetSdk` is 36. | Medium (coverage) | `instrumentation.yml` |
| F6 | Stale baseline docs: `ARCHITECTURE_BASELINE_V2.md` still records v8/101 tests/`mods/netgate-custom`. This document is the current reference; the older files were left in place. | Low (docs) | v2 header |
| F7 | `DpiEnginePerformanceTest` and socket-based DNS tests remain the most timing-sensitive in the suite; both full passes in this audit were green, but they are the first place to look if CI flakes. | Low | see §7 |

No reproducible crash was found in the unit suite, and no crash reports were available from a device in this environment.

---

## 10. Baseline verification (this audit)

| Check | Result |
| :--- | :--- |
| `./gradlew :app:testDebugUnitTest` (pass 1, `--rerun-tasks`) | BUILD SUCCESSFUL, exit 0 |
| `./gradlew :app:testDebugUnitTest` (pass 2, `--rerun-tasks`) | BUILD SUCCESSFUL, exit 0 — 64 classes / **461 tests / 0 failures / 0 errors / 0 skipped**, 65.6 s |
| `./gradlew :app:assembleDebug` | BUILD SUCCESSFUL, exit 0 |
| `./gradlew :app:lintDebug` | BUILD SUCCESSFUL, exit 0 — 0 errors, 151 warnings, 2 hints (pre-change baseline: 0 errors / 151 warnings / 2 hints) |

Command environment: `JAVA_HOME=C:/Program Files/Android/openjdk/jdk-21.0.8`, `ANDROID_HOME=C:/Users/stole/AppData/Local/Android/Sdk`.

Reproduce from a clean checkout:

```shell
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:lintDebug
```

---

## 11. Residual risks and what is *not* verified

- No device/emulator validation of VPN consent, FGS promotion, revocation, hotspot relay or DPI behaviour in this phase; those remain covered only by the API 34 instrumentation job and the manual checklist in `ARCHITECTURE_BASELINE_V2.md`.
- Crash-report privacy (F1) is unfixed; treat shared crash reports as potentially containing user-supplied strings until it is addressed.
- The self-test's active checks (tunnel, speed test, hotspot) still depend on real permissions/state; only the deterministic subset is exercised by unit tests.
