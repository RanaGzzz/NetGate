package com.aistudio.netgate.service

/**
 * Conservative encrypted-DNS detection.
 *
 * Detection is based on hostnames and standard ports. An IP address is never treated as proof
 * of an encrypted-DNS provider because shared CDN and hosting addresses are common.
 */
enum class EncryptedDnsStatus {
    DETECTED,
    MITIGATED,
    BLOCKED,
    UNKNOWN,
    UNSUPPORTED
}

data class EncryptedDnsDetection(
    val host: String,
    val port: Int,
    val protocol: String,
    val status: EncryptedDnsStatus,
    val knownEndpoint: Boolean,
    val evidence: String
)

object EncryptedDnsDetector {

    // Hostnames that are used for browser DoH discovery or encrypted DNS. Blocking these names
    // makes browsers fall back to NetGate's filtered DNS path.
    private val KNOWN_ENCRYPTED_DNS_HOSTS = setOf(
        "dns.google",
        "dns.google.com",
        "8888.google",
        "cloudflare-dns.com",
        "mozilla.cloudflare-dns.com",
        "chrome.cloudflare-dns.com",
        "one.one.one.one",
        "dns.quad9.net",
        "doh.opendns.com",
        "dns.nextdns.io",
        "dns.adguard-dns.com",
        "mask.icloud.com",
        "mask-h2.icloud.com"
    )

    fun normalizeHost(host: String?): String =
        (host ?: "").trim().trimEnd('.').lowercase()

    fun isKnownEncryptedDnsHost(host: String?): Boolean =
        normalizeHost(host) in KNOWN_ENCRYPTED_DNS_HOSTS

    // Port 443 is only a possible encrypted-DNS port when the hostname is known. Keeping this helper
    // port-only would incorrectly imply that all HTTPS traffic is encrypted DNS.
    fun isEncryptedDnsPort(port: Int, host: String? = null): Boolean =
        port == 853 || (port == 443 && isKnownEncryptedDnsHost(host))

    fun detect(host: String?, port: Int, protocol: String = "TCP"): EncryptedDnsDetection {
        val normalized = normalizeHost(host)
        val normalizedProtocol = protocol.trim().uppercase().ifBlank { "TCP" }

        if (normalized.isEmpty()) {
            return EncryptedDnsDetection(
                host = normalized,
                port = port,
                protocol = normalizedProtocol,
                status = EncryptedDnsStatus.UNKNOWN,
                knownEndpoint = false,
                evidence = "No hostname was available for encrypted-DNS detection."
            )
        }

        if (DnsPacketFilter.isInternalBypassCanary(normalized)) {
            return EncryptedDnsDetection(
                host = normalized,
                port = port,
                protocol = normalizedProtocol,
                status = EncryptedDnsStatus.BLOCKED,
                knownEndpoint = true,
                evidence = "Known DoH discovery or resolver hostname is blocked by NetGate."
            )
        }

        val known = isKnownEncryptedDnsHost(normalized)

        // Standard DoT is reset by NetGate only for TCP connections.
        if (port == 853) {
            return EncryptedDnsDetection(
                host = normalized,
                port = port,
                protocol = normalizedProtocol,
                status = if (normalizedProtocol == "TCP") {
                    EncryptedDnsStatus.MITIGATED
                } else {
                    EncryptedDnsStatus.DETECTED
                },
                knownEndpoint = known,
                evidence = if (normalizedProtocol == "TCP") {
                    "Standard DoT port 853 is handled by NetGate TCP mitigation."
                } else {
                    "Standard DoT port 853 was detected, but UDP is not reset by this mitigation."
                }
            )
        }

        // Known DoH discovery hosts are blocked by DnsPacketFilter before allowlist checks. Keep that
        // behavior explicit instead of reporting a separate mitigation state.
        if (known && port == 443) {
            return EncryptedDnsDetection(
                host = normalized,
                port = port,
                protocol = normalizedProtocol,
                status = EncryptedDnsStatus.BLOCKED,
                knownEndpoint = true,
                evidence = "Known encrypted-DNS host is blocked by NetGate DNS filtering."
            )
        }

        if (port == 443) {
            return EncryptedDnsDetection(
                host = normalized,
                port = port,
                protocol = normalizedProtocol,
                status = EncryptedDnsStatus.UNKNOWN,
                knownEndpoint = false,
                evidence = "Ordinary HTTPS on port 443 is not confirmed encrypted DNS."
            )
        }

        if (port == 53) {
            return EncryptedDnsDetection(
                host = normalized,
                port = port,
                protocol = normalizedProtocol,
                status = EncryptedDnsStatus.UNSUPPORTED,
                knownEndpoint = known,
                evidence = "Port 53 is not an encrypted-DNS transport."
            )
        }

        return EncryptedDnsDetection(
            host = normalized,
            port = port,
            protocol = normalizedProtocol,
            status = EncryptedDnsStatus.UNKNOWN,
            knownEndpoint = known,
            evidence = "No encrypted-DNS evidence was available."
        )
    }
}

// Compatibility name for callers that use a mitigation object instead of the detector.
object EncryptedDnsMitigation

// Mirror the detector API on the mitigation object without changing behavior.
fun EncryptedDnsMitigation.detect(host: String?, port: Int, protocol: String = "TCP"): EncryptedDnsDetection =
    EncryptedDnsDetector.detect(host, port, protocol)

fun EncryptedDnsMitigation.isKnownEncryptedDnsHost(host: String?): Boolean =
    EncryptedDnsDetector.isKnownEncryptedDnsHost(host)
