package com.aistudio.netgate.service

import com.aistudio.netgate.service.policy.DomainNormalizer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

enum class TlsSniInspectionStatus {
    NOT_TLS,
    NO_SNI,
    ALLOWED,
    BLOCKED,
    INCOMPLETE,
    UNSUPPORTED
}

data class TlsSniInspection(
    val host: String?,
    val status: TlsSniInspectionStatus,
    val ipVersion: Int = 0,
    val protocol: String = "",
    val evidence: String = ""
)

data class TlsSniFlowKey(
    val srcIp: String,
    val dstIp: String,
    val srcPort: Int,
    val dstPort: Int
)

data class TlsSniFlowState(
    val host: String?,
    val status: TlsSniInspectionStatus,
    val firstSeenMillis: Long,
    var lastSeenMillis: Long,
    var diagnosticEmitted: Boolean = false
)

object TlsSniInspector {

    const val MAX_FLOW_STATES = 1024
    const val FLOW_EXPIRY_MILLIS = 30_000L

    private val flowStates = ConcurrentHashMap<String, TlsSniFlowState>()
    private val flowSequence = AtomicLong(0L)

    fun inspectPacket(
        packet: ByteArray,
        length: Int,
        snapshot: AdBlockMatcherSnapshot? = AdBlockFilterEngine.currentMatcherSnapshot(),
        blockedDomains: Set<String> = emptySet(),
        exceptionDomains: Set<String> = emptySet(),
        nowMillis: Long = System.currentTimeMillis()
    ): TlsSniInspection {
        if (length <= 0 || length > packet.size) {
            return TlsSniInspection(null, TlsSniInspectionStatus.UNSUPPORTED, evidence = "Invalid packet length.")
        }

        val header = IpHeaderView()
        if (!TunPacketInspector.parseIpHeader(packet, length, header)) {
            return TlsSniInspection(null, TlsSniInspectionStatus.UNSUPPORTED, evidence = "Not an IP packet.")
        }
        if (header.version == 4) {
            val flagsAndOffset = ((packet[6].toInt() and 0xFF) shl 8) or (packet[7].toInt() and 0xFF)
            val moreFragments = (flagsAndOffset and 0x2000) != 0
            val fragmentOffset = flagsAndOffset and 0x1FFF
            if (moreFragments || fragmentOffset != 0) {
                return TlsSniInspection(null, TlsSniInspectionStatus.UNSUPPORTED, ipVersion = 4, protocol = TunPacketInspector.protocolName(header.protocol), evidence = "IPv4 fragments are not inspected.")
            }
        }
        if (header.protocol != TunPacketInspector.IPPROTO_TCP) {
            return TlsSniInspection(null, TlsSniInspectionStatus.UNSUPPORTED, ipVersion = header.version, protocol = TunPacketInspector.protocolName(header.protocol), evidence = "Not TCP.")
        }

        val ipHeaderLen = header.headerLength
        val ipTotalLen = header.totalLength.coerceAtMost(length)
        if (ipTotalLen < ipHeaderLen) {
            return TlsSniInspection(null, TlsSniInspectionStatus.INCOMPLETE, ipVersion = header.version, protocol = "TCP", evidence = "Truncated IP packet.")
        }
        val tcpSegment = packet.copyOfRange(ipHeaderLen, ipTotalLen)
        return inspectTcpSegment(tcpSegment, header.version, snapshot, blockedDomains, exceptionDomains, nowMillis)
    }

    fun inspectTcpPayload(
        payload: ByteArray,
        length: Int = payload.size,
        snapshot: AdBlockMatcherSnapshot? = AdBlockFilterEngine.currentMatcherSnapshot(),
        blockedDomains: Set<String> = emptySet(),
        exceptionDomains: Set<String> = emptySet()
    ): TlsSniInspection {
        val safeLen = length.coerceIn(0, payload.size)
        val tcpSegment = payload.copyOfRange(0, safeLen)
        return inspectTcpSegment(tcpSegment, 0, snapshot, blockedDomains, exceptionDomains)
    }

    private fun inspectTcpSegment(
        tcpSegment: ByteArray,
        ipVersion: Int,
        snapshot: AdBlockMatcherSnapshot?,
        blockedDomains: Set<String>,
        exceptionDomains: Set<String>,
        nowMillis: Long = System.currentTimeMillis()
    ): TlsSniInspection {
        if (tcpSegment.size < 20) {
            return TlsSniInspection(null, TlsSniInspectionStatus.INCOMPLETE, ipVersion = ipVersion, protocol = "TCP", evidence = "TCP header is incomplete.")
        }
        val tcpDataOffset = (tcpSegment[12].toInt() ushr 4) and 0x0F
        val tcpHeaderLen = tcpDataOffset * 4
        if (tcpHeaderLen < 20 || tcpHeaderLen > tcpSegment.size) {
            return TlsSniInspection(null, TlsSniInspectionStatus.INCOMPLETE, ipVersion = ipVersion, protocol = "TCP", evidence = "TCP data offset is invalid.")
        }
        val tlsPayload = tcpSegment.copyOfRange(tcpHeaderLen, tcpSegment.size)
        if (tlsPayload.isEmpty()) {
            return TlsSniInspection(null, TlsSniInspectionStatus.NOT_TLS, ipVersion = ipVersion, protocol = "TCP", evidence = "No TCP payload.")
        }

        val hello = DpiBypassEngine.parseTlsClientHello(tlsPayload, tlsPayload.size)
        if (hello == null) {
            return if (tlsPayload[0].toInt() and 0xFF == 0x16) {
                TlsSniInspection(null, TlsSniInspectionStatus.INCOMPLETE, ipVersion = ipVersion, protocol = "TCP", evidence = "TLS ClientHello is incomplete or fragmented.")
            } else {
                TlsSniInspection(null, TlsSniInspectionStatus.NOT_TLS, ipVersion = ipVersion, protocol = "TCP", evidence = "Not a TLS ClientHello.")
            }
        }

        val host = hello.sniHost?.trim()?.trimEnd('.')?.lowercase()
        if (host.isNullOrEmpty()) {
            return TlsSniInspection(null, TlsSniInspectionStatus.NO_SNI, ipVersion = ipVersion, protocol = "TCP", evidence = "TLS ClientHello has no SNI.")
        }

        val blocked = isBlockedHost(host, snapshot, blockedDomains, exceptionDomains)
        return TlsSniInspection(
            host = host,
            status = if (blocked) TlsSniInspectionStatus.BLOCKED else TlsSniInspectionStatus.ALLOWED,
            ipVersion = ipVersion,
            protocol = "TCP",
            evidence = if (blocked) "Direct TLS SNI matched an AdBlock rule." else "Direct TLS SNI is allowed."
        )
    }

    fun extractSni(packet: ByteArray, length: Int): String? {
        val inspection = inspectPacket(packet, length, snapshot = null)
        return inspection.host
    }

    fun extractSniFromTcpPayload(payload: ByteArray, length: Int = payload.size): String? {
        val inspection = inspectTcpPayload(payload, length, snapshot = null)
        return inspection.host
    }

    fun isBlockedHost(
        host: String,
        snapshot: AdBlockMatcherSnapshot? = AdBlockFilterEngine.currentMatcherSnapshot(),
        blockedDomains: Set<String> = emptySet(),
        exceptionDomains: Set<String> = emptySet()
    ): Boolean {
        val normalized = DomainNormalizer.normalizeHost(host)
        if (normalized.isEmpty()) return false
        if (normalized in exceptionDomains.map { DomainNormalizer.normalizeHost(it) }.toSet()) return false
        if (blockedDomains.map { DomainNormalizer.normalizeHost(it) }.contains(normalized)) return true
        val matcher = snapshot ?: return false
        if (matcher.isEssentialPassthrough(normalized)) return false
        return matcher.isBlockedByAdFilter(normalized)
    }

    fun flowKey(packet: ByteArray, length: Int): TlsSniFlowKey? {
        val header = IpHeaderView()
        if (!TunPacketInspector.parseIpHeader(packet, length, header)) return null
        val tcpSegment = packet.copyOfRange(header.headerLength, header.totalLength.coerceAtMost(length))
        if (tcpSegment.size < 4) return null
        val srcPort = ((tcpSegment[0].toInt() and 0xFF) shl 8) or (tcpSegment[1].toInt() and 0xFF)
        val dstPort = ((tcpSegment[2].toInt() and 0xFF) shl 8) or (tcpSegment[3].toInt() and 0xFF)
        return TlsSniFlowKey(
            srcIp = packet.copyOfRange(header.srcIpOffset, header.srcIpOffset + header.ipAddressLength).joinToString(".") { (it.toInt() and 0xFF).toString() },
            dstIp = packet.copyOfRange(header.dstIpOffset, header.dstIpOffset + header.ipAddressLength).joinToString(".") { (it.toInt() and 0xFF).toString() },
            srcPort = srcPort,
            dstPort = dstPort
        )
    }

    fun recordFlow(
        key: TlsSniFlowKey,
        inspection: TlsSniInspection,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        synchronized(flowStates) {
            expireFlowsLocked(nowMillis)
            val flowId = "${key.srcIp}|${key.srcPort}->${key.dstIp}|${key.dstPort}"
            val existing = flowStates[flowId]
            if (existing != null && existing.host == inspection.host && existing.diagnosticEmitted) {
                existing.lastSeenMillis = nowMillis
                return false
            }
            if (flowStates.size >= MAX_FLOW_STATES) {
                val oldestKey = flowStates.entries.minByOrNull { it.value.lastSeenMillis }?.key
                if (oldestKey != null) flowStates.remove(oldestKey)
            }
            flowStates[flowId] = TlsSniFlowState(
                host = inspection.host,
                status = inspection.status,
                firstSeenMillis = existing?.firstSeenMillis ?: nowMillis,
                lastSeenMillis = nowMillis,
                diagnosticEmitted = inspection.status == TlsSniInspectionStatus.BLOCKED
            )
            flowSequence.incrementAndGet()
            return true
        }
    }

    fun shouldEmitDiagnostic(
        key: TlsSniFlowKey,
        inspection: TlsSniInspection,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        synchronized(flowStates) {
            val flowId = "${key.srcIp}|${key.srcPort}->${key.dstIp}|${key.dstPort}"
            val existing = flowStates[flowId]
            if (existing != null && existing.host == inspection.host && existing.diagnosticEmitted) {
                existing.lastSeenMillis = nowMillis
                return false
            }
            return inspection.status == TlsSniInspectionStatus.BLOCKED
        }
    }

    /**
     * Atomically checks and marks a blocked flow so only one diagnostic/enforcement event is emitted.
     */
    fun tryEmitDiagnostic(
        key: TlsSniFlowKey,
        inspection: TlsSniInspection,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        synchronized(flowStates) {
            expireFlowsLocked(nowMillis)
            val flowId = "${key.srcIp}|${key.srcPort}->${key.dstIp}|${key.dstPort}"
            val existing = flowStates[flowId]
            if (existing != null && existing.host == inspection.host && existing.diagnosticEmitted) {
                existing.lastSeenMillis = nowMillis
                return false
            }
            if (inspection.status != TlsSniInspectionStatus.BLOCKED) {
                return false
            }
            if (flowStates.size >= MAX_FLOW_STATES) {
                val oldestKey = flowStates.entries.minByOrNull { it.value.lastSeenMillis }?.key
                if (oldestKey != null) flowStates.remove(oldestKey)
            }
            flowStates[flowId] = TlsSniFlowState(
                host = inspection.host,
                status = inspection.status,
                firstSeenMillis = existing?.firstSeenMillis ?: nowMillis,
                lastSeenMillis = nowMillis,
                diagnosticEmitted = true
            )
            flowSequence.incrementAndGet()
            return true
        }
    }

    fun expireFlows(nowMillis: Long = System.currentTimeMillis()) {
        synchronized(flowStates) { expireFlowsLocked(nowMillis) }
    }

    private fun expireFlowsLocked(nowMillis: Long) {
        val iterator = flowStates.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (nowMillis - entry.value.lastSeenMillis > FLOW_EXPIRY_MILLIS) {
                iterator.remove()
            }
        }
    }

    fun flowStateCount(): Int = synchronized(flowStates) { flowStates.size }

    fun clearFlowStates() = synchronized(flowStates) { flowStates.clear() }
}

// Compatibility aliases for callers that use different names for the same direct SNI inspection.
typealias DirectTlsSniFilter = TlsSniInspector
typealias DirectTlsSniInspector = TlsSniInspector
typealias SniFilter = TlsSniInspector
typealias TlsSniFilter = TlsSniInspector
