package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.service.TlsSniInspectionStatus

data class SniCoverageCounts(
    val inspectionEvents: Int,
    val hostnamesExtracted: Int,
    val deterministicMatches: Int,
    val confirmedBlocks: Int,
    val explicitAllows: Int,
    val nonMatches: Int,
    val failOpen: Int,
    val noSni: Int,
    val incomplete: Int,
    val unsupported: Int,
    val notTls: Int
)

object SniCoverageAggregator {
    fun aggregate(events: List<AdBlockDiagnosticEvent>): SniCoverageCounts {
        val sniEvents = events.filter { it.origin == AdBlockDiagnosticOrigin.TLS_SNI }
        return SniCoverageCounts(
            inspectionEvents = sniEvents.size,
            hostnamesExtracted = sniEvents.count { it.domain.isNotBlank() },
            deterministicMatches = sniEvents.count {
                it.blockReason != com.aistudio.netgate.data.model.AdBlockReason.NONE ||
                    it.provenance.matchedRuleDomain.isNotBlank()
            },
            confirmedBlocks = sniEvents.count { it.decision == com.aistudio.netgate.data.model.AdBlockDiagnosticDecision.BLOCKED },
            explicitAllows = sniEvents.count { it.decision == com.aistudio.netgate.data.model.AdBlockDiagnosticDecision.ALLOWED },
            nonMatches = sniEvents.count {
                it.decision == com.aistudio.netgate.data.model.AdBlockDiagnosticDecision.PASSTHROUGH && it.domain.isNotBlank()
            },
            failOpen = sniEvents.count {
                it.tlsSniStatus == TlsSniInspectionStatus.NO_SNI ||
                    it.tlsSniStatus == TlsSniInspectionStatus.INCOMPLETE ||
                    it.tlsSniStatus == TlsSniInspectionStatus.UNSUPPORTED ||
                    it.tlsSniStatus == TlsSniInspectionStatus.NOT_TLS
            },
            noSni = sniEvents.count { it.tlsSniStatus == TlsSniInspectionStatus.NO_SNI },
            incomplete = sniEvents.count { it.tlsSniStatus == TlsSniInspectionStatus.INCOMPLETE },
            unsupported = sniEvents.count { it.tlsSniStatus == TlsSniInspectionStatus.UNSUPPORTED },
            notTls = sniEvents.count { it.tlsSniStatus == TlsSniInspectionStatus.NOT_TLS }
        )
    }
}
