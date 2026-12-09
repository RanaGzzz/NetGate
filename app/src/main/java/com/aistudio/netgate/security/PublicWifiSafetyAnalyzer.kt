package com.aistudio.netgate.security

/**
 * Root-free public Wi-Fi safety analysis.
 *
 * The engine never claims a network is compromised only because a user-installed CA
 * exists. It separates certificate states and returns a verdict with reasons and
 * relevant NetGate actions. Network probes are supplied by callers; this object
 * does not send browsing history or bypass certificate validation.
 */
object PublicWifiSafetyAnalyzer {

    enum class Verdict { SAFE, CAUTION, RISKY }

    enum class CertState {
        SYSTEM_TRUSTED,
        USER_INSTALLED_CA_PRESENT,
        VALIDATION_FAILED,
        UNSUPPORTED_OR_INCONCLUSIVE
    }

    data class Input(
        val securityType: String? = null,
        val openNetwork: Boolean = false,
        val captivePortal: Boolean = false,
        val dnsHijacked: Boolean? = null,
        val certState: CertState = CertState.UNSUPPORTED_OR_INCONCLUSIVE,
        val channelCongested: Boolean = false,
        val localDeviceCount: Int = 0
    )

    data class Result(
        val verdict: Verdict,
        val reasons: List<String>,
        val actions: List<String>
    )

    fun evaluate(input: Input): Result {
        val reasons = mutableListOf<String>()
        val actions = mutableListOf<String>()
        var verdict = Verdict.SAFE

        fun raise(v: Verdict) {
            if (v.ordinal > verdict.ordinal) verdict = v
        }

        if (input.openNetwork) {
            reasons += "The Wi-Fi network is open; nearby devices can read or modify traffic."
            actions += "Avoid sensitive logins"
            actions += "Use a VPN"
            raise(Verdict.RISKY)
        } else {
            when (input.securityType?.uppercase()) {
                "WPA3", "WPA3-SAE", "WPA3 ENTERPRISE" -> {
                    reasons += "Wi-Fi uses WPA3."
                }
                "WPA2", "WPA2-PSK", "WPA2 ENTERPRISE" -> {
                    reasons += "Wi-Fi uses WPA2; acceptable but older."
                    raise(Verdict.CAUTION)
                }
                "WEP", "WPA" -> {
                    reasons += "Wi-Fi uses a deprecated cipher."
                    actions += "Avoid this network"
                    raise(Verdict.RISKY)
                }
                null -> {
                    reasons += "Android did not report the Wi-Fi security type."
                    raise(Verdict.CAUTION)
                }
                else -> {
                    reasons += "Unrecognized Wi-Fi security type."
                    raise(Verdict.CAUTION)
                }
            }
        }

        if (input.captivePortal) {
            reasons += "A captive portal was detected; verify its certificate before signing in."
            actions += "Verify portal certificate"
            raise(Verdict.CAUTION)
        }

        when (input.dnsHijacked) {
            true -> {
                reasons += "DNS responses differ between the system resolver and the HTTPS DoH reference."
                actions += "Enable private DNS"
                raise(Verdict.RISKY)
            }
            false -> {
                reasons += "DNS checks agree between the system resolver and the HTTPS DoH reference."
            }
            null -> {
                reasons += "DNS hijacking check was inconclusive."
                raise(Verdict.CAUTION)
            }
        }

        when (input.certState) {
            CertState.SYSTEM_TRUSTED -> {
                reasons += "TLS certificate validated against the system trust store."
            }
            CertState.USER_INSTALLED_CA_PRESENT -> {
                reasons += "A user-installed CA is present; this alone does not mean the network is compromised."
                actions += "Review installed CAs"
                raise(Verdict.CAUTION)
            }
            CertState.VALIDATION_FAILED -> {
                reasons += "TLS certificate validation failed."
                actions += "Do not trust this network"
                raise(Verdict.RISKY)
            }
            CertState.UNSUPPORTED_OR_INCONCLUSIVE -> {
                reasons += "TLS validation was unsupported or inconclusive."
                raise(Verdict.CAUTION)
            }
        }

        if (input.channelCongested) {
            reasons += "Wi-Fi channel congestion was detected."
            raise(Verdict.CAUTION)
        }
        if (input.localDeviceCount > 10) {
            reasons += "Many local devices were discovered on this network."
            raise(Verdict.CAUTION)
        }

        val uniqueActions = actions.distinct()
        return Result(verdict, reasons, uniqueActions)
    }
}
