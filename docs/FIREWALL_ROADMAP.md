# NetGate Firewall Reliability Roadmap

Group 5D (Firewall Reliability) deliverables:

- Foreground-service lifecycle correction (PR #69 generation race fix is the base; no duplicate work).
- Persisted firewall-state synchronization and race-condition fix: the service is the sole owner of the persisted `is_firewall_enabled` flag; UI toggles no longer write it directly.
- Deterministic regression tests: `NetGateVpnServiceForegroundTest` is the focused suite.
- Lock-ordering and concurrency safety review: documented in `docs/FIREWALL_PROJECT.md`.
- Documentation updates: this file and `docs/FIREWALL_PROJECT.md`.

## Validation

- Focused regression tests: `:app:testDebugUnitTest --tests "com.aistudio.netgate.service.NetGateVpnServiceForegroundTest"`.
- Full unit test suite: `:app:testDebugUnitTest`.
- Compile: `:app:compileDebugKotlin`.
- Build: `:app:assembleDebug`.

## Status

Group 5D implementation is integrated into `main` locally (see `docs/PROJECT_CONTROL.md`). Synchronization with `origin/main` is complete via merge commit `fbdd983a4334435639f39c6d5dd970372bfc284f`. Physical-device verification is still outstanding. Firewall is not claimed to be 100% verified.

All changes remain local until Group 5 is complete and explicitly approved. Nothing has been pushed.
