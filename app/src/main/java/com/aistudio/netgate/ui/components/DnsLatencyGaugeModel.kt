package com.aistudio.netgate.ui.components

/**
 * Rendering-only mapping for the DNS hero latency gauge.
 *
 * The only input is the measured [DnsCheckState.resolutionLatencyMs] probe value. The gauge never
 * invents a latency, a history, or a fallback. When the state has no valid measurement, the gauge
 * reports an empty state and draws no fill. [targetFraction] is used only to place the marker on
 * the drawing surface; it is never displayed as a number.
 */
/** Upper visual range for the DNS Flow Pulse. */
internal const val DNS_LATENCY_GAUGE_SCALE_MS = 500

/** Latency below this value is treated as low. */
internal const val DNS_FLOW_PULSE_LOW_MS = 50

/** Latency at or above this value is treated as high. */
internal const val DNS_FLOW_PULSE_HIGH_MS = 150

internal data class DnsLatencyGaugeState(
    val measuredLatencyMs: Int?,
    val valueLabel: String,
    val isEmpty: Boolean,
    val targetFraction: Float
)

internal fun dnsLatencyGaugeState(resolutionLatencyMs: Int?): DnsLatencyGaugeState {
    val measured = resolutionLatencyMs?.takeIf { it > 0 } ?: return DnsLatencyGaugeState(
        measuredLatencyMs = null,
        valueLabel = "—",
        isEmpty = true,
        targetFraction = 0f
    )
    return DnsLatencyGaugeState(
        measuredLatencyMs = measured,
        valueLabel = "$measured ms",
        isEmpty = false,
        targetFraction = when {
            measured < DNS_FLOW_PULSE_LOW_MS ->
                0.10f + (measured.toFloat() / DNS_FLOW_PULSE_LOW_MS.toFloat()) * 0.15f
            measured < DNS_FLOW_PULSE_HIGH_MS ->
                0.25f + ((measured - DNS_FLOW_PULSE_LOW_MS).toFloat() /
                    (DNS_FLOW_PULSE_HIGH_MS - DNS_FLOW_PULSE_LOW_MS).toFloat()) * 0.30f
            else ->
                0.55f + ((measured - DNS_FLOW_PULSE_HIGH_MS).toFloat() /
                    (DNS_LATENCY_GAUGE_SCALE_MS - DNS_FLOW_PULSE_HIGH_MS).toFloat()) * 0.45f
        }.coerceIn(0.06f, 1f)
    )
}
