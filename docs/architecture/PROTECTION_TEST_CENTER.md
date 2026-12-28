# NetGate Protection Test Center

Status: IMPLEMENTED with DEVICE_VALIDATION_PENDING areas
Last verified commit: `fb2db573536c0be5fda8deb1d2ff5efaca50150d`
Last reviewed date: 2026-12-28

## Source References

- `app/src/main/java/com/aistudio/netgate/testcenter/BenchmarkMeasurementModel.kt`
- `app/src/main/java/com/aistudio/netgate/testcenter/BenchmarkEvidenceReportContract.kt`
- `app/src/main/java/com/aistudio/netgate/testcenter/DnsSniCorrelationModel.kt`
- `app/src/androidTest/java/com/aistudio/netgate/testcenter/probe/AndroidDnsSniComponentBenchmarkTest.kt`
- `app/src/test/java/com/aistudio/netgate/testcenter/BenchmarkMeasurementModelTest.kt`
- `app/src/test/java/com/aistudio/netgate/testcenter/BenchmarkEvidenceReportContractTest.kt`
- `app/src/test/java/com/aistudio/netgate/testcenter/DnsSniCorrelationModelTest.kt`

## Measurement Model

The Test Center uses controlled scenarios and synthetic evidence.

Classifications:

- `SUCCESSFUL_BLOCK`: confirmed prevented test resource.
- `MISSED_BLOCK`: expected block but request completed.
- `FALSE_POSITIVE`: legitimate request was prevented.
- `EXPECTED_ALLOW`: legitimate request completed as expected.
- `UNSUPPORTED`: scenario or capability is unsupported.
- `INCONCLUSIVE`: decision or write exists without enough evidence.

Confirmed prevention requires:

- A unique request identity.
- A server record.
- A baseline success.
- Client evidence.
- A matched correlation.
- No duplicate or ambiguous evidence.

## Controlled Fixtures

Tests use local and synthetic fixtures only.

- Loopback HTTP and HTTPS endpoints.
- Synthetic DNS queries.
- Synthetic TLS ClientHello packets.
- Harmless test domains.

No live malicious infrastructure is used.

## DNS and SNI Component Benchmarks

Component benchmarks test production parsers and policy helpers.

They measure:

- DNS query parsing.
- DNS policy results.
- SNI extraction.
- SNI policy results.
- Flow-state isolation.
- Evidence provenance.

They do not claim end-to-end prevention without independent evidence.

## Evidence Reporting and Aggregation

Evidence records are immutable.

Reporting preserves:

- Run identity.
- Scenario identity.
- Observation.
- Policy decision.
- Local delivery outcome.
- External result.
- Classification.
- Evidence fields.
- Trace identifiers.

Aggregation deduplicates exact duplicate observations only.
Distinct attempts remain distinct.

## DNS/SNI Correlation Model

The correlation model is reporting-only.

Confidence values:

- `EXACT`: requires a genuinely shared unique attempt or connection identity.
- `STRONG`: multiple matching signals without proven shared identity.
- `WEAK`: limited contextual similarity.
- `UNCORRELATED`: no defensible relationship.
- `AMBIGUOUS`: multiple plausible matches or conflicting evidence.

Rules:

- A run ID alone is not an exact per-attempt identity.
- Hostname equality alone cannot establish STRONG.
- Conflicting app attribution prevents strong correlation.
- Shared IP or CDN evidence cannot establish EXACT.
- Timestamp windows do not establish identity.
- Correlation does not prove connection prevention.

## Optional Run-Scoped Correlation Reporting

An optional reporting layer converts eligible benchmark evidence into
`DnsObservationReference` and `SniObservationReference` values.

The report contains:

- Source DNS observation IDs.
- Source SNI observation IDs.
- Correlation groups.
- Uncorrelated DNS observations.
- Uncorrelated SNI observations.
- Evidence that could not be evaluated.
- Explicit limitations.

The report is immutable and in-memory.
It does not replace `BenchmarkRunEvidenceReport`.
It does not modify `BenchmarkEvidenceAggregator`.

Evidence mapping rules:

- Preserve original evidence IDs.
- Use only explicitly available timestamps.
- Use only explicitly available app attribution.
- Use only explicitly available destination IP and IP family.
- Never infer missing fields.
- Never invent connection or attempt identities.
- Omit unsupported or incomplete evidence from correlation.

Confidence semantics remain:

- `EXACT`: shared unique attempt or connection identity.
- `STRONG`: multiple matching signals without proven shared identity.
- `WEAK`: limited contextual similarity.
- `UNCORRELATED`: no defensible relationship.
- `AMBIGUOUS`: multiple plausible matches or conflicting evidence.

Correlation does not prove connection prevention.
`COMBINED_BLOCKED_EVENTS` is not implemented in this checkpoint.

## Limitations

- Component tests do not collect remote receipts.
- Physical-device validation is still required for some scenarios.
- Automated tests cannot prove all real-world network behavior.
- DNS and SNI observations can overlap without sharing one connection.

## Related Documents

- [ADBLOCK_ARCHITECTURE.md](ADBLOCK_ARCHITECTURE.md)
- [SYSTEM_OVERVIEW.md](SYSTEM_OVERVIEW.md)
- [Architecture Baseline](../ARCHITECTURE_BASELINE.md)
