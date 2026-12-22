# Recovery Governor

## Overview

The Recovery Governor is NetGate's deterministic crash-loop protection for the VPN firewall service. It decides whether and when to attempt recovery. It does not control enforcement directly.

## States

- HEALTHY: protection available, governor idle.
- RETRYING: a recovery attempt is in progress.
- COOLDOWN: automatic recovery paused.
- PROBE_PENDING: one automatic probe is eligible.
- MANUAL_RETRY_PENDING: automatic recovery exhausted; user action required.
- RECOVERY_HOLD: a durable recovery block is active.

Protection availability is a separate derived runtime condition. It is never a governor state. A running service does not imply active protection.

## Failure Classification

Counted: REBUILD_FAILED, unexpected process termination, transient platform failure.

Not counted: intentional shutdown, user disable, missing/revoked consent, permission transitions, expected lifecycle, network transitions, stale generation, REBUILD_BLOCKED, REBUILD_CANCELLED, VPN Guard slot contention, recovery block active.

## Retry Policy

- Rolling window: 60 seconds.
- Budget: 3 counted failures in the window.
- Backoff: 1s, 3s, 10s (TunnelRetryPolicy).
- Cooldown: 5 minutes initial, 15 minutes after first failed probe.
- Probes: 2 automatic. After second failed probe, MANUAL_RETRY_PENDING.
- Manual retry: grants one serialized attempt. Does not reset history or budget.

## Persistence

File in noBackupFilesDir, atomic write (temp, fsync, rename). Schema v1. See RecoveryGovernorStore.

## Startup Protocol

1. Load persisted state.
2. Generate new sessionId.
3. Compare previousCleanStopSessionId to previousSessionId.
4. If mismatch and interrupted attempt exists, finalize it (count once).
5. Persist new session identity and clear clean-stop marker.
6. Complete startup accounting.
7. Proceed with foreground promotion and normal initialization.

## Concurrency

- governorLock (ReentrantLock) held only briefly for claim and finalize.
- Never held during tunnel execution.
- Lock order: governorLock -> recoveryLock -> tunnelMutex.
- Dedup by durable attempt IDs.

## Foreground Promotion

Independent eligibility gate. Promotion failure sets foregroundPromotionBlocked, enters COOLDOWN, preserves state. Does not consume tunnel budget. Blocks recovery until successful promotion on subsequent start.

## Diagnostics

RecoveryDiagnostics interface provides read-only access. AI components may read but never modify.

## Security Boundaries

The governor and firewall are authoritative. AI may explain and recommend only. No autonomous enforcement changes.

## Attempt Identity (Corrected)

Clean-stop and interrupted detection use the persisted (previousSessionId, previousCleanStopSessionId) pair from the prior process. A new session ID is generated only after the pair is compared. Clean shutdown sets previousCleanStopSessionId == currentSessionId. Unexpected termination leaves them unequal, triggering exactly-once finalization of any in-progress attempt.

One durable attempt ID per logical recovery attempt. Reused across callbacks. Finalized exactly once. Active fields cleared after finalization.

## Retry Gating

scheduleTunnelRetry checks governor state before scheduling. Retries blocked during COOLDOWN, MANUAL_RETRY_PENDING, RECOVERY_HOLD, foreground blocking, or recovery block.

## RecoveryBlockStore Integration

Recovery block state is checked before authorizing automatic recovery. Fail-closed semantics preserved.

## Startup Protocol

One session ID per process. Previous-session and clean-stop identity verified. Interrupted attempts finalized exactly once. Ordinary recovery blocked until startup accounting completes.

## Known Limitations

- VPN Guard slot coordination is consulted via VpnSessionCoordinator but governor does not directly track slot state.
- Persistence failure during claim blocks execution; during finalization, conservative state retained.
