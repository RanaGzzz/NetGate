package com.aistudio.netgate.system

/**
 * NetGate's own resource use, as far as Android exposes it.
 *
 * CPU is an estimate derived from [android.os.Process.getElapsedCpuTime] deltas (the platform has no
 * CPU-percentage API), so it can exceed 100% on multi-core devices. Memory is the process PSS.
 */
data class NetGateResourceSnapshot(
    val processMemoryBytes: Long = 0L,
    val cpuEstimatePercent: Float? = null,
    val cpuWindowMs: Long = 0L,
    val threadCount: Int = 0,
    val openFileDescriptorCount: Int = 0
)

/** Derives the CPU estimate from the monitor's existing 2 s history samples. */
object CpuEstimate {

    private fun logicalCoreCount(): Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

    /** Total logical CPU capacity percentage (0-100%). */
    fun percent(history: List<SystemHistorySample>, coreCount: Int = logicalCoreCount()): Float? {
        val oneCore = oneCorePercent(history) ?: return null
        val cores = coreCount.coerceAtLeast(1)
        return (oneCore / cores.toFloat()).coerceAtMost(100f)
    }

    /** One-core equivalent percentage; may exceed 100% on multi-core devices. */
    fun oneCorePercent(history: List<SystemHistorySample>): Float? {
        val last = history.lastOrNull() ?: return null
        val previous = history.dropLast(1).lastOrNull { it.cpuTimeMs > 0L } ?: return null
        if (last.cpuTimeMs <= 0L) return null
        val windowMs = last.timestampMs - previous.timestampMs
        val cpuMs = last.cpuTimeMs - previous.cpuTimeMs
        if (windowMs <= 0L || cpuMs < 0L) return null
        return cpuMs.toFloat() / windowMs.toFloat() * 100f
    }

    fun percentOneCore(history: List<SystemHistorySample>): Float? = oneCorePercent(history)
    fun totalPercent(history: List<SystemHistorySample>, coreCount: Int = logicalCoreCount()): Float? =
        percent(history, coreCount)

    fun windowMs(history: List<SystemHistorySample>): Long {
        val last = history.lastOrNull() ?: return 0L
        val previous = history.dropLast(1).lastOrNull { it.cpuTimeMs > 0L } ?: return 0L
        return (last.timestampMs - previous.timestampMs).coerceAtLeast(0L)
    }
}

enum class ResourceWarningKind { MEMORY, CPU, FILE_DESCRIPTORS, RESTARTS }

enum class ResourceWarningSeverity { WARNING, CRITICAL }

data class ResourceWarning(
    val kind: ResourceWarningKind,
    val severity: ResourceWarningSeverity,
    val title: String,
    val detail: String
)

data class ResourceWarningInput(
    val processMemoryBytes: Long = 0L,
    val cpuEstimatePercent: Float? = null,
    val openFileDescriptorCount: Int = 0,
    val recoveries: Int = 0
)

/**
 * Thresholds for "unusually high resource use" warnings.
 *
 * Pure and side-effect free so the values can be tested without a device. The thresholds are
 * deliberately conservative: this is a 24/7 VPN app, not a benchmark suite, and a warning that fires
 * during normal use is worse than no warning. Thresholds only produce a warning for a measured
 * value; a missing measurement never produces one.
 */
object ResourceWarningPolicy {

    const val MEMORY_WARNING_BYTES = 400L * 1024L * 1024L
    const val MEMORY_CRITICAL_BYTES = 700L * 1024L * 1024L

    const val CPU_WARNING_PERCENT = 35f
    const val CPU_CRITICAL_PERCENT = 70f

    const val FD_WARNING_COUNT = 700
    const val FD_CRITICAL_COUNT = 950

    const val RECOVERY_WARNING_COUNT = 3
    const val RECOVERY_CRITICAL_COUNT = 6

    fun evaluate(input: ResourceWarningInput): List<ResourceWarning> {
        val warnings = mutableListOf<ResourceWarning>()

        if (input.processMemoryBytes >= MEMORY_WARNING_BYTES) {
            val severity = if (input.processMemoryBytes >= MEMORY_CRITICAL_BYTES) {
                ResourceWarningSeverity.CRITICAL
            } else {
                ResourceWarningSeverity.WARNING
            }
            warnings += ResourceWarning(
                kind = ResourceWarningKind.MEMORY,
                severity = severity,
                title = "High memory use",
                detail = "NetGate is using ${input.processMemoryBytes / (1024L * 1024L)} MB of private memory."
            )
        }

        input.cpuEstimatePercent?.let { percent ->
            if (percent >= CPU_WARNING_PERCENT) {
                val severity = if (percent >= CPU_CRITICAL_PERCENT) {
                    ResourceWarningSeverity.CRITICAL
                } else {
                    ResourceWarningSeverity.WARNING
                }
                warnings += ResourceWarning(
                    kind = ResourceWarningKind.CPU,
                    severity = severity,
                    title = "Sustained CPU use",
                    detail = "Estimated ${percent.toInt()}% of total CPU capacity over the last sample window. " +
                        "This is a delta of process CPU time, not a platform CPU measurement."
                )
            }
        }

        if (input.openFileDescriptorCount >= FD_WARNING_COUNT) {
            val severity = if (input.openFileDescriptorCount >= FD_CRITICAL_COUNT) {
                ResourceWarningSeverity.CRITICAL
            } else {
                ResourceWarningSeverity.WARNING
            }
            warnings += ResourceWarning(
                kind = ResourceWarningKind.FILE_DESCRIPTORS,
                severity = severity,
                title = "Many open files",
                detail = "${input.openFileDescriptorCount} file descriptors are open; this can precede a leak."
            )
        }

        if (input.recoveries >= RECOVERY_WARNING_COUNT) {
            val severity = if (input.recoveries >= RECOVERY_CRITICAL_COUNT) {
                ResourceWarningSeverity.CRITICAL
            } else {
                ResourceWarningSeverity.WARNING
            }
            warnings += ResourceWarning(
                kind = ResourceWarningKind.RESTARTS,
                severity = severity,
                title = "Repeated VPN Guard recoveries",
                detail = "The watchdog recovered VPN Guard ${input.recoveries} times. " +
                    "Check the diagnostic logs for the drops."
            )
        }

        return warnings.sortedByDescending { it.severity }
    }
}
