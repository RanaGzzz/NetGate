---
name: android-network-security
description: Android VPNService, DNS, firewall design, network security, traffic monitoring, and secure networking. Use when building VPNs, firewalls, DNS filters, or monitoring network traffic on Android.
---

# Android Network Security

## When to Use

Use this skill when you:
- Build a VPN, firewall, or DNS filter.
- Intercept or route network traffic.
- Monitor per-app or per-UID traffic.
- Configure network security or certificate pinning.

## VpnService

- Extend `VpnService` to create a VPN. It creates a virtual network interface and returns a file descriptor for packet I/O.
- Declare the service in the manifest guarded by `BIND_VPN_SERVICE`.
- Build the interface with `VpnService.Builder`: addresses, routes, DNS servers, allowed/disallowed apps.
- Each read returns an outgoing packet; each write injects an incoming packet.
- Only one VPN can be active at a time; the system manages conflicts.
  - Source: https://developer.android.com/reference/android/net/VpnService
  - Source: https://developer.android.com/develop/connectivity/vpn

## Always-On VPN

- Support always-on VPN via `VpnService.SERVICE_META_DATA_SUPPORTS_ALWAYS_ON`.
- Target API 24+ and do not opt out of always-on.
- Use lockdown mode carefully: it blocks all non-VPN traffic.
  - Source: https://developer.android.com/reference/android/app/admin/DevicePolicyManager

## Per-App VPN

- Use `addAllowedApplication` / `addDisallowedApplication` to control which apps use the VPN.
- Warn users when changing allow/disallow lists; apps not in the list lose connectivity under lockdown.
  - Source: https://developer.android.com/develop/connectivity/vpn

## DNS

- Add DNS servers with `addDnsServer` and search domains with `addSearchDomain`.
- For DNS filtering, intercept DNS queries on the tunnel and resolve/forward selectively.
- Prefer DoH/DoT where the platform supports it.

## Network Security Configuration

- Use `res/xml/network_security_config.xml` for declarative TLS settings.
- Capabilities: custom trust anchors, debug-only overrides, cleartext opt-out, certificate transparency, certificate pinning.
  - Source: https://developer.android.com/privacy-and-security/security-config

## Traffic Monitoring

- Use `TrafficStats` for per-UID and interface byte/packet counts.
- Use `NetworkStatsManager` for historical statistics.
- Tag sockets with `TrafficStats.setThreadStatsTag()` for attribution.
  - Source: https://developer.android.com/reference/android/net/TrafficStats
  - Source: https://developer.android.com/develop/connectivity/troubleshoot-network-issues

## Service Lifecycle and Foreground

- A VPN service that runs in the background must be a foreground service with a notification.
- Handle start/stop races carefully; use generation or ownership tokens to avoid stale stops.
- Close and drain queues on exit so pending work does not strand.

## Security Practices

- Validate and sanitize all packet data.
- Avoid logging sensitive payloads.
- Use certificate pinning for control-plane connections.
- Keep the tunnel interface minimal: only routes and DNS needed.

## Checklist

- [ ] VpnService declared with BIND_VPN_SERVICE.
- [ ] Foreground service with notification.
- [ ] Allowed/disallowed apps configured deliberately.
- [ ] DNS servers and routes set correctly.
- [ ] Network security config for TLS.
- [ ] Traffic stats attributed correctly.
- [ ] Lifecycle races handled with ownership tokens.
