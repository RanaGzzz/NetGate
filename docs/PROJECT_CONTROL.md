# NetGate Project Control (Ledger)

This file is the local project ledger. It records integration, synchronization, validation, and publication state. It is updated as work progresses. It does not claim that any feature is fully verified on physical devices.

## Current state

- Branch: `main`
- HEAD: `fbdd983a4334435639f39c6d5dd970372bfc284f`
- origin/main: `43cdba6bdad0d6af2aad8d91b42789977a5c00ef`
- Local status: `main` is ahead of `origin/main` by 5 commits. Nothing is pushed.
- Working tree (documentation review state): tracked modifications in `docs/FIREWALL_PROJECT.md` and `docs/FIREWALL_ROADMAP.md`; untracked files: `docs/PROJECT_CONTROL.md`, `docs/CRASH_LOOP_PROTECTION_PLAN.md`, and the two protected files listed below.
- Protected file hashes (unchanged):
  - `TmpRebuildInvestigationTest.kt`: `adfc24281e2ef6fb6f3df387bc8a439fa8f9fd2be7122afd0a1df426c0d81e61`
  - `probe_test.txt`: `2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824`

## Group 5D firewall reliability: integration and synchronization

Group 5D was integrated manually from commit `6d4c661130ef1cb530337251d9481f96847ee0b9`, not cherry-picked.

Key commits on `main`:

- `34a2d6f59e133364d8bd781feaebe0dd1420cd1f` — `feat(firewall): integrate recovery governor into main`
- `4eb1010963f01e9192e0dacc81ed1113a5eea175` — `chore: reconcile settings transfer codec line endings` (content unchanged, LF line endings)
- `fbdd983a4334435639f39c6d5dd970372bfc284f` — `Merge origin/main into main for synchronization` (merge base `d02ea3da635dd9c2d79f6ba1ee6dc01cbceacda2`)

Remote head at synchronization time: `43cdba6bdad0d6af2aad8d91b42789977a5c00ef` (PR #69 foreground-service lifecycle generation race fix).

Merge conflict resolutions:

- `NetGateVpnService.kt`: kept remote lifecycle-generation guarantees and added local Recovery Governor behavior.
- `FirewallViewModel.kt`: kept service-owned persistence and remote restore decisions.
- `MainActivity.kt`: auto-merged; `startOrReloadChecked` preserved.
- `SettingsTransferCodec.kt`: excluded from content changes; only line endings reconciled.

## Validation results

- `:app:compileDebugKotlin`: passed after merge.
- `:app:assembleDebug`: passed after merge.
- Focused tests (run in a temporary copy that excluded the protected test): passed.
  - `NetGateVpnServiceForegroundTest` (foreground promotion, superseded teardowns, stale persistence writes, generation registration serialization, stop ownership).
  - Recovery governor tests (`RecoveryGovernorFocusedTest`, `RecoveryGovernorStoreFocusedTest`, `RecoveryGovernorTest`).
- Persisted firewall state test adapted; two observer-gate tests removed because their generation persistence-gate APIs are absent.
- Full unit-test compilation in the actual worktree: blocked by the protected `TmpRebuildInvestigationTest.kt`, which is missing the `kotlinx.coroutines.flow.first` import. The file is protected and was not modified.
- Physical-device verification: outstanding. Not completed.

Firewall is not claimed to be 100% verified.

## Remaining firewall reliability work

- Physical-device verification of foreground-service lifecycle, Recovery Governor behavior, and persisted-state reconciliation on launch.
- Any further hardening listed in `docs/FIREWALL_ROADMAP.md`.
- Keep the protected test file out of commits until its import issue is resolved separately.

## Next phase

- Crash-Loop Protection. Architecture and implementation plan: `docs/CRASH_LOOP_PROTECTION_PLAN.md` (plan only, not implemented).

## Following feature

- AdBlock.

## Publication status

- Not pushed. All commits are local. Awaiting explicit approval before any push, PR, release, or tag.