# NetGate Architecture Knowledge Base

Last verified commit: `ba37cc3008947f6cd19c90c3755d87cdfdf49dcd`
Last reviewed date: 2026-12-28

## Purpose

This directory is NetGate's permanent engineering knowledge base.
It records implemented architecture, ownership, data flow, tests, and known
limits.

This documentation is read-only reference material. It does not change
runtime behavior.

## Document Index

| Document | Status | Scope |
|---|---|---|
| [SYSTEM_OVERVIEW.md](SYSTEM_OVERVIEW.md) | IMPLEMENTED | High-level service architecture and packet flow |
| [ADBLOCK_ARCHITECTURE.md](ADBLOCK_ARCHITECTURE.md) | IMPLEMENTED | AdBlock engine, DNS, SNI, policy and enforcement |
| [PROTECTION_TEST_CENTER.md](PROTECTION_TEST_CENTER.md) | IMPLEMENTED | Measurement model and evidence reporting |

## Planned Architecture Documents

These documents are planned. Their detailed audits are separate checkpoints.

- `FIREWALL_ARCHITECTURE.md` — PLANNED
- `DNS_ARCHITECTURE.md` — PLANNED
- `VPN_ARCHITECTURE.md` — PLANNED
- `DPI_BYPASS_ARCHITECTURE.md` — PLANNED
- `DIAGNOSTICS_ARCHITECTURE.md` — PLANNED
- `NETWORK_POLICY_ARCHITECTURE.md` — PLANNED
- `PER_APP_PROTECTION.md` — PLANNED
- `PRIVACY_AND_DATA_FLOW.md` — PLANNED
- `EXTENSION_GUIDE.md` — PLANNED
- `KNOWN_LIMITATIONS.md` — PLANNED

## Related Existing Documents

- [Architecture Baseline](../ARCHITECTURE_BASELINE.md)
- [AdBlock Roadmap](../roadmaps/ADBLOCK_ROADMAP.md)
- [Browser Rule Architecture](../BROWSER_RULE_ARCHITECTURE.md)
- [VPN Session Transitions](../VPN_SESSION_TRANSITIONS.md)
- [Crash Loop Protection Plan](../CRASH_LOOP_PROTECTION_PLAN.md)

## Permanent Documentation Standard

Every major feature must document:

- Purpose and responsibilities.
- Architecture and component ownership.
- Main source files and important classes.
- Execution and data flows.
- Dependencies and service integrations.
- Inputs, outputs and data retention.
- Policy decisions and enforcement behavior.
- Lifecycle and state management.
- Error handling and fail-open or fail-closed behavior.
- Tests and actual coverage.
- Known limitations and technical debt.
- Device-validation status.
- Safe extension points.
- Future improvement opportunities.

Every document must include:

- Implementation status.
- Last verified commit.
- Last reviewed date.
- Source references.
- Related architecture documents.
- Known gaps.

## Status Vocabulary

- `IMPLEMENTED`: present in source code.
- `AUTOMATED_TESTED`: covered by automated tests.
- `PARTIALLY_SUPPORTED`: implemented with limits.
- `EXPERIMENTAL`: available but not production-hardened.
- `DEVICE_VALIDATION_PENDING`: needs physical device validation.
- `UNSUPPORTED`: not supported.
- `PLANNED`: not implemented yet.

## Maintenance Rule

Before implementation:

1. Read affected architecture documents.
2. Identify impacted services and dependencies.

After implementation:

1. Update architecture documents if behavior, ownership, data flow,
   lifecycle, or integration changed.
2. Verify documentation against source and tests.
3. Keep documentation updates separate from functional commits
   when practical.

At project completion:

1. Review all related architecture documents.
2. Update this index.
3. Record unresolved limitations.
