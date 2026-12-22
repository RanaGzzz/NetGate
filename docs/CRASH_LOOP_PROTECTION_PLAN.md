# Crash-Loop Protection — Architecture and Implementation Plan (Draft)

Status: plan only. Nothing in this document is implemented. No code changes are included.

This plan builds on the existing Recovery Governor (`docs/RECOVERY_GOVERNOR.md`, `app/.../service/recovery/`). It defines the Crash-Loop Protection phase that follows the Firewall reliability work and precedes AdBlock.

## 0. Existing Foundations (Do Not Duplicate)

The following are already implemented and must be reused, not duplicated:

- PR #69 foreground-service generation-race correction: monotonic generation ids, `beginGenerationRegistration()`, FIFO registration worker, `isGenerationActive` gating for teardown and finalization, pending-registration handling.
- Service ownership of the persisted `is_firewall_enabled` flag: the service writes `true` only after successful generation registration and `false` only after successful teardown (unless `preserveEnabled`); the UI does not write this flag directly; launch-time reconciliation starts the service when persisted state is enabled but the service is not running.
- Existing Recovery Governor and retry/cooldown controls: states, rolling 60-second window, budget of 3, backoff 1s/3s/10s, 5-minute and 15-minute cooldowns, 2 automatic probes, manual retry, recovery hold, foreground-promotion-blocked gate.
- Existing foreground-service regression tests: `NetGateVpnServiceForegroundTest` (foreground promotion, superseded teardowns, stale persistence writes, generation registration serialization, stop ownership).
- Existing lock-ordering and concurrency protections: `tunnelMutex` -> `lifecycleLock`, `firewallEnabledMutex` -> `lifecycleLock`, `lifecycleLock` -> `policyLock`, `governorLock` -> `recoveryLock` -> `tunnelMutex`; `firewallEnabledMutex` is a coroutine Mutex whose holder may suspend; `lifecycleLock` is a short JVM monitor never held across suspension.

## 1. Goal

Provide deterministic, bounded, user-controllable recovery from crash loops in the NetGate VPN firewall service. Recovery decisions must not depend on AI. AI components may read diagnostics and explain or recommend; they may not change enforcement.

## 2. Crash-loop detection and identification

- A crash loop is a sequence of counted failures inside a rolling time window (default 60 seconds, budget 3).
- Counted failures: `REBUILD_FAILED`, unexpected process termination, transient platform failure.
- Not counted: intentional shutdown, user disable, missing/revoked consent, permission transitions, expected lifecycle, network transitions, stale generation, `REBUILD_BLOCKED`, `REBUILD_CANCELLED`, VPN Guard slot contention, recovery block active.
- Each logical recovery attempt gets one durable attempt ID. The ID is reused across callbacks and finalized exactly once.

## 3. Distinguishing genuine crashes from normal stops and recoverable failures

- Normal stops: user disable, intentional shutdown, clean teardown. These set `previousCleanStopSessionId == currentSessionId` and do not count.
- Recoverable failures: transient platform failures that may succeed on retry. They count but allow bounded retries.
- Genuine crashes: unexpected process termination. Detected at next startup by comparing `previousCleanStopSessionId` to `previousSessionId`; a mismatch with an in-progress attempt finalizes it once.
- Permission/consent transitions and network transitions are classified as not counted to avoid false positives.

An unclean session (`previousCleanStopSessionId != previousSessionId`) does not by itself prove an application crash. It only means the previous process did not record a clean stop. Termination classification must be evidence-based:

- Clean stop: clean shutdown recorded (`previousCleanStopSessionId == previousSessionId`); not counted.
- Recoverable failure: a recorded transient platform failure; counted but allows bounded retries.
- Genuine crash: counted only when corroborated by evidence such as a recorded failure reason, exception, watchdog timeout, or abnormal process termination signal.
- System or external termination: reboot, system kill, or permission/consent transition; not counted.
- Unknown: unclean session with no corroborating evidence; not counted until evidence is available.

## 4. Persistent, versioned crash history

- Storage: `recovery_governor.json` in `noBackupFilesDir`, atomic write (temp, fsync, rename), directory sync.
- Schema version 1 (`SCHEMA_VERSION`). Future changes require a version bump and a migration path; older schemas are rejected (load returns null).
- Persisted fields: governor state, failure records (attempt ID, timestamp, reason), cooldown expiry, probe count, finalized attempt IDs, foreground-promotion-blocked flag, last success/failure, session identities, in-progress attempt metadata.
- Retention: rolling window plus a grace period for finalized IDs; prune stale entries on load and on record.

## 5. Bounded recovery and cooldown policies

- Rolling window: 60 seconds.
- Budget: 3 counted failures in the window.
- Backoff: 1s, 3s, 10s (`TunnelRetryPolicy`).
- Cooldown: 5 minutes initial, 15 minutes after first failed probe.
- Probes: 2 automatic. After the second failed probe, state becomes `MANUAL_RETRY_PENDING`.
- Manual retry grants one serialized attempt and does not reset history or budget.
- Recovery is blocked during `COOLDOWN`, `MANUAL_RETRY_PENDING`, `RECOVERY_HOLD`, foreground blocking, or recovery block active.

## 6. Manual recovery and user control

- User can trigger a manual retry from the UI; it is serialized and does not reset history.
- User can acknowledge a recovery block (`acknowledgeRecoveryBlock`).
- State and eligibility are exposed read-only via `RecoveryDiagnostics`.
- No autonomous enforcement changes by AI or background components.

## 7. VPN ownership and foreground-service lifecycle interactions

- `NetGateVpnService` owns foreground promotion and calls `startForeground()` before consent checks, slot claims, or tunnel setup.
- `promoteToForeground()` falls back to a minimal notification on failure, setting `foregroundPromotionBlocked` and entering `COOLDOWN`.
- Foreground promotion is an independent eligibility gate; promotion failure does not consume the tunnel budget.
- Lock order: `governorLock` -> `recoveryLock` -> `tunnelMutex`; `governorLock` is a `ReentrantLock` held only briefly for claim and finalize; never held during tunnel execution.

## 8. Process-death, reboot, and stale-state handling

- One session ID per process. On startup, load persisted state, generate a new session ID, compare `previousCleanStopSessionId` to `previousSessionId`.
- On mismatch with an in-progress attempt, finalize it exactly once (count once).
- Persist new session identity and clear the clean-stop marker before normal initialization.
- Clean shutdown sets `previousCleanStopSessionId == currentSessionId`.
- Reboot clears volatile state; persisted governor state is reloaded and stale in-progress attempts are finalized once.
- Stale generation writes cannot commit after a newer command has registered or is waiting to register.

## 9. Privacy-conscious diagnostics and future AI-readable event records

- Diagnostics expose `RecoveryEvent` records with redacted fields: no hardware addresses, no Wi-Fi SSIDs, no user data.
- Crash logs are excluded from Android backup and device transfer.
- Future AI-readable event records: structured, append-only, read-only access for AI explanation/recommendation only; never used for enforcement.
- Exported diagnostics redact sensitive network and configuration data.

## 10. Deterministic enforcement independent of AI

- All recovery decisions are made by the Recovery Governor and firewall service using deterministic rules.
- AI components have read-only access via `RecoveryDiagnostics` and may explain or recommend only.
- No autonomous enforcement changes are permitted.

## 11. Focused unit, service, and device tests

Unit tests:

- Governor state transitions and budget exhaustion.
- Cooldown expiry and probe eligibility.
- Manual retry gating.
- Finalized attempt deduplication.
- Store parse/serialize round-trip and corrupt-file handling.
- Session identity comparison and exactly-once finalization.

Service tests:

- Foreground promotion failure sets blocked state and does not consume budget.
- Superseded teardown does not demote or stop a newer start.
- Stale `finalizeStop` cannot stop a service that received a newer start.
- Pending registrations released on worker cancellation or failure.

Device tests:

- Process-death recovery: kill process mid-attempt, verify single finalization on restart.
- Reboot: verify persisted state reload and stale attempt finalization.
- Manual retry from UI after `MANUAL_RETRY_PENDING`.
- Foreground promotion failure recovery on subsequent start.

## 12. Acceptance criteria

- All unit, service, and device tests listed in section 11 pass.
- Physical-device validation is completed on at least one physical device and covers: process-death recovery, reboot recovery, manual retry after `MANUAL_RETRY_PENDING`, and recovery after a foreground-promotion failure.
- No endless automatic restart loop is observed; cooldown and manual-retry gates are enforced.
- Deterministic enforcement remains unchanged; AI access stays read-only.
- Protected files and unrelated features remain untouched.

## 13. Implementation notes (future)

- Reuse existing `RecoveryGovernor`, `RecoveryGovernorStore`, `RecoveryDiagnostics`.
- Do not alter unrelated features.
- Implementation is deferred; this document is the plan only.