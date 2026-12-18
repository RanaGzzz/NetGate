NetGate — Animation, Chart Performance & UI Consistency Plan
Created: 17 December 2026
Comprehensively consolidated: 18 December 2026
Status: Master reference plan; full app-wide workstream remains on hold until all prerequisites are accepted.
Implementation authorization: This document records sequencing and scope. It does not independently authorize implementation, Git operations, or phase advancement.

1. Roadmap order and current gate

This document is the reference point for NetGate's animation, chart-performance, visual-state, and icon-consistency roadmap. The sequence is mandatory:

Complete the active DPI Bypass upgrade through its agreed phases, with review and explicit owner acceptance at each phase.
Physically test the completed DPI Bypass upgrade, review the evidence, and obtain explicit owner acceptance.
Complete the separate SNI Proxy Live Logs and activity-visualization follow-up; review, physically verify, and explicitly accept it.
Only then resume this document's full app-wide workstream at Phase 0.

Do not start this document's Phase 0 or any later phase while the preceding gates remain open. Do not skip, combine, or silently advance phases.

Previously completed historical work

The earlier animation work package's Phases 1, 2, and 3 were completed, reviewed, and explicitly accepted. They are closed; do not reopen or repeat them unless the owner reports a regression or separately authorizes it.

Those historical phase numbers do not mean that Phases 1–3 in this document are complete.

DPI Bypass upgrade phases are a separate prerequisite and are not silently folded into this app-wide plan.

2. Project and workflow decisions

UI development tool

Google AI Studio is the primary and preferred tool for all future NetGate UI design and implementation. This restores the original workflow and is the chosen environment for Compose UI, screens, cards, charts, visual polish, and UI animation work.

Freebuff is no longer to be used for NetGate UI work. Do not assign it new chart, screen, card, Compose, visual-design, or UI-animation tasks.

The owner has stopped the current Freebuff TCP Split Wave visual-correction work. Do not resume it or send further UI corrections to Freebuff.

Remaining DPI Phase 3 visual corrections are to be handled in Google AI Studio, after the owner provides or identifies the exact current source/workspace. Do not assume files are present or modify a guessed copy.

Freebuff may be considered for a separately approved non-UI engineering task only if genuinely useful; it is not the default project agent.

Repository and Git safety

Official repository: RanaGzzz/NetGate; official main is protected and remains separate from the AI Studio workspace.

AI Studio work must remain separate from official main. Review changes, selectively import only accepted work into a dedicated feature branch, and use the normal pull-request process.

Never sync directly from the temporary workspace into official main, and never push directly to official main.

No commit, push, branch creation, PR creation, merge, or other Git operation without the owner's explicit authorization for that operation.

No Git operation is authorized by this document.

Working discipline

One active task and one active phase at a time.

Do not begin the next phase until the current phase is complete, reviewed, and explicitly accepted by the owner.

Avoid duplicate audits, repeated validation, scope creep, and reopening accepted work without a reported regression.

Preserve the rootless-first product direction. ADB, Shizuku, root-dependent prototypes, and deeper architecture work remain deferred unless separately authorized.

3. Non-negotiable engineering and visual rules

Preserve existing functionality and real data sources.

No fake network activity, synthetic telemetry, fabricated measurements, or decorative chart movement that implies real traffic.

Animations must respond to genuine application state changes, measured values, or actual events; they must settle when idle.

Never infer unavailable values. If a measurement is not recorded, do not display it as if measured.

Preserve chart timestamp fidelity, real gaps, and the distinction between data series. Do not redistribute or invent points to make a chart look fuller.

Respect Android lifecycle, reduced-motion settings, and battery/performance constraints.

Visual work must not alter VPN, Firewall, DNS, DPI, or SNI Proxy networking behavior unless a separate engineering task is explicitly approved.

Preserve established layouts, colors, chart styles, data meanings, and controls unless a specific visual change is approved.

Keep Notification Center separate; it is not part of this workstream.

Do not perform Git operations without explicit authorization.

4. Active prerequisite — DPI Bypass upgrade

The DPI Bypass upgrade is the active prerequisite. Its agreed phase order is:

Phase 1 — Real Telemetry Contract.
Phase 2 — Pure Wave State and Data Model.
Phase 3 — TCP Split Wave Chart.
Phase 4 — DPI card hierarchy and labels.
Phase 5 — Subtle data-driven animation and interaction feedback for secondary cards.
Phase 6 — Verification and physical-device testing.

The next phase must not start until the previous phase is reviewed and explicitly accepted. Phase 4 onward remain locked while Phase 3 is open.

DPI Phase 1 — Real Telemetry Contract: ACCEPTED / CLOSED

The telemetry implementation records actual DPI write activity at the engine write boundary. The agreed data includes monotonic timestamps, protocol, actual strategy, SPLIT/ORIGINAL classification, bytes accepted by successful upstream writes, segment counts, and segment-size bounds.

Important semantics and safeguards:

One sample per DPI write operation; SPLIT means multiple emitted segments, ORIGINAL means one unsplit segment, including applicable DIRECT fallback writes.

Bytes are counted only after successful writes. Partial failures account only for completed segments.

Excludes unrelated CONNECT responses, DNS bytes, post-handshake relay bodies, and non-TLS raw tunnel payloads as defined by the telemetry contract.

Bounded in-memory ring buffer, bounded retention, aggregation window, stale expiry, synchronized snapshots, and no persistence.

Service lifecycle and DPI OFF/reset behavior clear or enable telemetry according to the accepted lifecycle contract; repeated enabled preference updates do not erase active samples.

Telemetry is recorded at the actual write boundary; callbacks must not double-count events.

Files reported for Phase 1:

Modified: service/DpiBypassEngine.kt, service/LocalFilteringProxyServer.kt, service/NetGateVpnService.kt.

Added: service/DpiTelemetry.kt, DpiTelemetryTest.kt, DpiTelemetryServiceLifecycleTest.kt.

Focused tests reported passing: 17 telemetry tests and 3 service-lifecycle tests, along with Kotlin compilation and the relevant DPI regression suite. The complete Phase 1 diff was reviewed and the owner explicitly accepted Phase 1. Do not reopen absent a regression.

DPI Phase 2 — Pure Wave State and Data Model: ACCEPTED / CLOSED

The pure Kotlin mapping layer converts real telemetry snapshots into immutable-by-contract, ordered time-window points. It preserves SPLIT and ORIGINAL byte/segment counts, sample counts, actual timestamps, window boundaries, and ignored-sample counts. It rejects invalid/stale samples and does not synthesize activity.

Files reported:

Added: service/DpiWaveModel.kt.

Added: DpiWaveModelTest.kt.

Reported tests passed: 7 wave-model tests, 17 telemetry tests, 16 DPI bypass regression tests, plus Kotlin compilation. The full source diff was reviewed and the owner explicitly accepted Phase 2. Do not reopen absent a regression.

DPI Phase 3 — TCP Split Wave Chart: ACTIVE / NOT ACCEPTED

Phase 3 is not complete. Its purpose is to render real SPLIT and ORIGINAL telemetry as two distinct, truthful series while preserving actual time positions and gaps.

Expected chart behavior:

Teal represents actual SPLIT traffic.

Blue represents actual ORIGINAL (unsplit) traffic.

Show only series supported by real samples; never fabricate a missing series.

Preserve timestamp-based horizontal positions and proportional elapsed time. Do not redistribute samples into equally spaced lanes.

Preserve gaps by breaking paths across missing intervals; do not bridge interruptions.

Isolated samples must remain at their true timestamps and use neighboring timestamps or chart boundaries only to define visual bounds.

Any nonlinear visual scale must be disclosed (for example, square-root scale) while raw telemetry values and totals remain unchanged.

Animations may draw in or briefly emphasize a newly received real sample, but must be event-driven, finite, and settled when idle.

Respect reduced-motion, lifecycle, and battery-efficiency settings.

DPI OFF must not draw stale series or imply active DPI traffic.

No networking behavior or Phase 1/2 telemetry semantics may change as part of this chart correction.

Current Phase 3 device findings and correction status

The owner physically tested the chart and confirmed that both Split and Original traffic are working/being represented on device; the earlier concern that Original/blue traffic was missing was subsequently clarified as resolved at the telemetry/series level.

The remaining reported blocker is visual: the TCP Split Wave bars/wave presentation is badly messed up and needs correction.

The owner rejected a speculative threshold change in DpiWaveChart.kt and directed that the actual cause be investigated rather than masking the symptom. Any future fix must be evidence-based and have a failing test before the fix where applicable.

Freebuff's chart/UI work has been stopped. Do not continue that implementation path.

Google AI Studio is the approved environment for the remaining UI/chart correction. First establish the exact current source and workspace; do not assume the revised diff or screenshot is available if it has not been attached or surfaced.

Phase 3 remains open and unaccepted until the