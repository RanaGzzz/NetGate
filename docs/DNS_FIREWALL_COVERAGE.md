# DNS and Domain Firewall Coverage

This document describes the inspected and verified coverage of NetGate's DNS/domain firewall path.

## Interception

- UDP/53 is intercepted for IPv4 and IPv6.
- TCP/53 is reset rather than forwarded.
- DoH/DoT protection is partial and depends on known resolver mitigations.
- Unknown encrypted DNS endpoints are not universally intercepted.

## Policy evaluation

- Domain normalization happens through `DomainNormalizer`.
- Website rules support exact and parent-domain matching.
- More specific rules take precedence over less specific rules.
- `ALLOW` wins ties on the same domain.
- `WHITELIST_ONLY` blocks domains that are not explicitly allowed.
- App firewall UID/package checks run before website rules.

## Cache behavior

- `DnsResponseCache` stores upstream DNS answers only.
- Policy evaluation runs before cache lookup.
- A newly blocked domain is not served from cache.
- Cache keys are lowercased and trimmed.
- Cache bounds, TTL clamping, and transaction-ID rewriting are preserved.

## Not covered

- Universal HTTPS interception.
- Universal DoH/DoT interception.
- TCP DNS forwarding.
- Every IPv6 transport or network configuration.
