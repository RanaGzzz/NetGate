package com.aistudio.netgate.health

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds the most recent [HealthReport] so other screens (e.g. the Self-Test export) can include
 * an aggregate health summary without re-running the collector.
 */
object HealthSummaryHolder {
    private val _report = MutableStateFlow<HealthReport?>(null)
    val report: StateFlow<HealthReport?> = _report.asStateFlow()

    fun update(report: HealthReport?) {
        _report.value = report
    }

    fun summaryText(): String? {
        val r = _report.value ?: return null
        return "overall=${r.overall.label}; healthy=${r.count(HealthSeverity.HEALTHY)}; " +
            "warning=${r.count(HealthSeverity.WARNING)}; critical=${r.count(HealthSeverity.CRITICAL)}; " +
            "notChecked=${r.count(HealthSeverity.NOT_CHECKED)}; notSupported=${r.count(HealthSeverity.NOT_SUPPORTED)}; " +
            "checkedAt=${r.checkedAtMs}"
    }
}
