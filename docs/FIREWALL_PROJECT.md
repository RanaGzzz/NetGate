# NetGate Firewall: Project Notes

This note covers the firewall service reliability model for NetGate. It is updated as part of Group 5D (Firewall Reliability).

## Foreground service lifecycle

`NetGateVpnService` answers every `startForegroundService()` request with `startForeground()` before doing consent checks, VPN slot claims, or tunnel setup. `promoteToForeground()` builds the notification and falls back to a minimal notification if building throws, so a foreground-service timeout crash is avoided.

Each start/stop/reload command gets a monotonic generation id. `beginGenerationRegistration()` reserves a slot synchronously on the main thread. The single consumer `startGenerationRegistrationWorker()` registers generations in FIFO order under `firewallEnabledMutex`. Teardown and finalization only run while their generation is still the newest (`isGenerationActive`), including when a newer command is only waiting to register (`pendingGenerationRegistrations > 0`).

## Lock order

- `tunnelMutex` -> `lifecycleLock` (teardown checks)
- `firewallEnabledMutex` -> `lifecycleLock` (registration and persistence checks)
- `lifecycleLock` -> `policyLock` (successful finalization)

`lifecycleLock` is a short JVM monitor; it is never held across suspension. `firewallEnabledMutex` is a coroutine `Mutex` whose holder may suspend on a DataStore write; the main thread never waits for it. `SettingsWriteLock` is acquired inside `LockedDataStore.updateData`, which is called while `firewallEnabledMutex` is held, so `SettingsWriteLock` is always acquired after `firewallEnabledMutex`. No path acquires these locks in reverse order.

## Persisted firewall state

The service is the single owner of the persisted `is_firewall_enabled` flag. It writes `true` only in the start path after generation registration succeeds, and `false` only in the stop path after teardown succeeds (unless `preserveEnabled` is set). The UI no longer writes this flag directly, so a refused or failed start/stop cannot leave persisted state claiming the opposite of the running service. The app reconciles on launch: if persisted state is enabled and the service is not running, it starts the service.

## Concurrency safety review (Group 5D)

- Stale generation writes cannot commit after a newer command has registered or is waiting to register.
- A teardown superseded by a newer start does not demote or stop the service.
- A stale `finalizeStop` cannot stop a service that has since received a newer start.
- Pending generation registrations are released on worker cancellation or failure.
- Lock order is documented above and holds across all paths reviewed.

## Regression tests

`NetGateVpnServiceForegroundTest` covers foreground promotion, superseded teardowns, stale persistence writes, generation registration serialization, and stop ownership. Run it as the focused regression suite for this area.

## Integration and synchronization status

Group 5D is integrated into `main` and synchronized with `origin/main` via merge commit `fbdd983a4334435639f39c6d5dd970372bfc284f`. See `docs/PROJECT_CONTROL.md` for the full commit list, validation results, and publication status.

Validation summary: `:app:compileDebugKotlin` and `:app:assembleDebug` passed; focused tests passed in a temporary copy excluding the protected test; full unit-test compilation in the actual worktree is blocked by the protected `TmpRebuildInvestigationTest.kt` missing `kotlinx.coroutines.flow.first`. Physical-device verification is outstanding. Firewall is not claimed to be 100% verified.
