# NetGate System Overview

Status: IMPLEMENTED
Last verified commit: `fb2db573536c0be5fda8deb1d2ff5efaca50150d`
Last reviewed date: 2026-12-28

## Source References

- `app/src/main/java/com/aistudio/netgate/NetGateApplication.kt`
- `app/src/main/java/com/aistudio/netgate/service/NetGateVpnService.kt`
- `app/src/main/java/com/aistudio/netgate/service/LocalFilteringProxyServer.kt`
- `app/src/main/java/com/aistudio/netgate/service/dns/DnsEngine.kt`
- `app/src/main/java/com/aistudio/netgate/service/TlsSniInspector.kt`
- `app/src/main/java/com/aistudio/netgate/service/DpiBypassEngine.kt`
- `app/src/main/java/com/aistudio/netgate/service/policy/NetworkPolicy.kt`
- `app/src/main/java/com/aistudio/netgate/testcenter/BenchmarkMeasurementModel.kt`

## High-Level Service Architecture

```mermaid
flowchart TD
    App[Android Application] --> Main[MainActivity and Compose UI]
    Main --> VpnService[NetGateVpnService]
    VpnService --> Tun[TUN Interface]
    VpnService --> DnsLoop[DNS Proxy Loop]
    VpnService --> PacketLoop[Packet Drain Loop]
    VpnService --> Proxy[LocalFilteringProxyServer]
    DnsLoop --> DnsEngine[DnsEngine]
    PacketLoop --> Sni[TlsSniInspector]
    Proxy --> FilterEngine[AdBlockFilterEngine]
    DnsEngine --> FilterEngine
    Sni --> FilterEngine
    VpnService --> Policy[NetworkPolicy]
    VpnService --> Diagnostics[Diagnostics and Evidence]
    VpnService --> TestCenter[Protection Test Center]
```

## Network Packet Processing Flow

```mermaid
flowchart TD
    Tun[TUN packet] --> Parse[Parse IP and protocol]
    Parse --> KillSwitch{Kill switch active?}
    KillSwitch -->|Yes| Drop[Drop packet]
    KillSwitch -->|No| DnsCheck{UDP DNS query?}
    DnsCheck -->|Yes| Dns[DnsEngine.process]
    Dns --> DnsWrite[Write DNS response to TUN]
    DnsCheck -->|No| TcpCheck{TCP packet?}
    TcpCheck -->|Yes| SniCheck{Direct TLS SNI enabled?}
    SniCheck -->|Yes| Sni[TlsSniInspector]
    Sni --> Blocked{Blocked?}
    Blocked -->|Yes| Rst[Write TCP RST]
    Blocked -->|No| Forward[Forward packet]
    SniCheck -->|No| Forward
    TcpCheck -->|No| Forward
```

## Evidence and Diagnostics Flow

```mermaid
flowchart TD
    Observation[Engine observation] --> Decision[Policy decision]
    Decision --> Write[Local packet write]
    Write --> Outcome[Enforcement outcome]
    Outcome --> Diagnostic[Diagnostic event]
    Diagnostic --> Report[Reporting and aggregation]
    Report --> Classification[Benchmark classification]
```

## Component Notes

- `NetGateVpnService` owns the TUN interface and packet loops.
- DNS filtering and SNI filtering are separate hostname-filtering paths.
- `DpiBypassEngine` is a traffic circumvention and segmentation capability.
  It is not a third AdBlock filtering engine.
- `LocalFilteringProxyServer` filters HTTP, CONNECT, and TLS SNI traffic.
- `NetworkPolicy` and `AdBlockFilterEngine` provide shared policy inputs.
- Per-app attribution is used where exact attribution is available.
- Diagnostics record policy decisions, write outcomes, and evidence.
- The Protection Test Center measures behavior without changing production
  enforcement.

## Related Documents

- [ADBLOCK_ARCHITECTURE.md](ADBLOCK_ARCHITECTURE.md)
- [PROTECTION_TEST_CENTER.md](PROTECTION_TEST_CENTER.md)
- [Architecture Baseline](../ARCHITECTURE_BASELINE.md)
