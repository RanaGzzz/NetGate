package com.aistudio.netgate.data.model

enum class AdBlockDiagnosticCompleteness {
    COMPLETE,
    PARTIAL,
    UNKNOWN;

    companion object {
        fun classify(
            decision: AdBlockDiagnosticDecision,
            blockReason: AdBlockReason,
            provenance: AdBlockProvenance,
            filterListName: String
        ): AdBlockDiagnosticCompleteness {
            if (decision != AdBlockDiagnosticDecision.BLOCKED) {
                return if (blockReason != AdBlockReason.NONE || filterListName.isNotBlank()) {
                    PARTIAL
                } else {
                    UNKNOWN
                }
            }

            if (provenance.source == AdRuleSource.UNKNOWN) {
                return UNKNOWN
            }

            val hasEvidence = provenance.matchedRuleDomain.isNotBlank() ||
                provenance.ruleIdentifier.isNotBlank() ||
                (provenance.source == AdRuleSource.FILTER_LIST &&
                    (provenance.sourceListId.isNotBlank() || provenance.sourceListTitle.isNotBlank())) ||
                filterListName.isNotBlank()

            return if (hasEvidence) COMPLETE else PARTIAL
        }
    }
}
