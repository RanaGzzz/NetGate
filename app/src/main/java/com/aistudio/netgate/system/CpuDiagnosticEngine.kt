package com.aistudio.netgate.system

import android.content.Context
import android.os.Process
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Lightweight, privacy-safe diagnostic engine that attributes sustained CPU activity to NetGate
 * components using bounded, thread-safe aggregation.
 *
 * The engine never stores domains, IPs, SSIDs, package names or user targets. Reports contain only
 * component names, invocation counts and timing aggregates.
 */
class CpuDiagnosticEngine(
    private val context: Context? = null,
    private val clock: () -> Long = { runCatching { SystemClock.elapsedRealtime() }.getOrElse { System.currentTimeMillis() } },
    private val cpuTimeProvider: () -> Long = { runCatching { Process.getElapsedCpuTime() }.getOrElse { System.nanoTime() / 1_000_000L } },
    private val coreCount: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
) {

    enum class Component {
        TUN_PACKET_PROCESSING,
        TUN_PACKETS,
        PACKET_PROCESSING,
        CONNECTION_OWNER_UID,
        GET_CONNECTION_OWNER_UID,
        OWNER_CACHE_HIT,
        OWNER_CACHE_MISS,
        NEGATIVE_OWNER_LOOKUP,
        NEGATIVE_OWNER_RESULT,
        ADBLOCK_RECORD_EVENT,
        ADBLOCK_ANALYTICS,
        CONNECTION_MONITOR_GEOIP,
        GEO_IP_RESOLUTION,
        SECURITY_AUDIT_RISK,
        SECURITY_RISK_ASSESSMENT,
        WIFI_AUTOMATION_SAMPLING,
        WIFI_AUTOMATION
    }

    enum class Classification {
        CONFIRMED_EXPENSIVE,
        HIGH_FREQUENCY,
        POTENTIAL
    }

    data class CpuSample(
        val cpuTimeMs: Long,
        val wallTimeMs: Long,
        val timestampMs: Long = wallTimeMs
    )

    data class Counter(
        val name: String,
        val count: AtomicLong = AtomicLong(0L),
        val totalNanos: AtomicLong = AtomicLong(0L),
        val maxNanos: AtomicLong = AtomicLong(0L)
    )

    data class ComponentStats(
        val component: String,
        val count: Long,
        val totalNanos: Long,
        val averageNanos: Long,
        val maxNanos: Long,
        val classification: Classification
    ) {
        /** Elapsed wall-clock nanos from System.nanoTime(); not CPU time. */
        val totalElapsedNanos: Long get() = totalNanos
        val averageElapsedNanos: Long get() = averageNanos
        val maxElapsedNanos: Long get() = maxNanos
        /** Component CPU time is not measured by this engine. */
        val totalCpuNanos: Long get() = 0L
    }

    data class CpuUsageMeasurement(
        val processCpuTimeMs: Long,
        val wallTimeMs: Long,
        /** One-core process CPU percentage; may exceed 100% on multi-core devices. */
        val cpuPercent: Float?,
        val coreCount: Int,
        val sustainedDurationMs: Long = 0L
    )

    data class CpuDiagnosticReport(
        val timestampMs: Long,
        /** One-core process CPU percentage; may exceed 100% on multi-core devices. */
        val processCpuPercent: Float?,
        val sustainedCpuDurationMs: Long,
        val coreCount: Int,
        val components: List<ComponentStats>,
        val totalMeasuredComponentNanos: Long,
        val privacySafe: Boolean = true
    )

    data class CpuDiagnosticSessionState(
        val isRunning: Boolean = false,
        val progress: Float = 0f,
        val status: String = "Idle",
        val startedAtMs: Long? = null,
        val completedAtMs: Long? = null,
        val cancelled: Boolean = false,
        val error: String? = null,
        val averageCpuPercent: Float? = null,
        val peakCpuPercent: Float? = null,
        val oneCoreEquivalentPercent: Float? = null,
        val peakOneCoreCpuPercent: Float? = null,
        val sustained: Boolean = false,
        val sustainedDurationMs: Long = 0L,
        val samplesCollected: Int = 0,
        val report: CpuDiagnosticReport? = null,
        val summary: String? = null
    )

    private val counters = ConcurrentHashMap<String, Counter>()
    private val samples = ArrayDeque<CpuSample>()
    private val samplesLock = Any()
    private val maxSamples = 3600

    // Serializes all reads/writes of the CPU measurement baseline so the regular monitoring
    // loop and a diagnostic session can never mutate it concurrently.
    private val baselineLock = Any()
    // Serializes monitor start/stop so two callers cannot both launch a sampling job.
    private val monitorLock = Any()
    private val monitorRefCount = java.util.concurrent.atomic.AtomicInteger(0)

    @Volatile
    private var lastCpuTimeMs: Long = 0L
    @Volatile
    private var lastWallTimeMs: Long = 0L
    @Volatile
    private var hasBaseline: Boolean = false
    @Volatile
    private var sustainedDurationMs: Long = 0L
    @Volatile
    private var lastSustainedCheckMs: Long = 0L

    @Volatile
    var isMonitoring: Boolean = false
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null

    // Tracks whether the current diagnostic session started monitoring itself, so it can stop it
    // on completion/cancellation instead of leaving an orphan sampling job behind. Atomic so the
    // cancel path and the coroutine's finally path cannot both release the same reference.
    private val diagnosticOwnsMonitoring = java.util.concurrent.atomic.AtomicBoolean(false)

    private val _diagnosticSessionState = MutableStateFlow(CpuDiagnosticSessionState())
    val diagnosticSessionState: StateFlow<CpuDiagnosticSessionState> = _diagnosticSessionState.asStateFlow()
    val diagnosticSession: StateFlow<CpuDiagnosticSessionState> get() = diagnosticSessionState
    val sessionState: StateFlow<CpuDiagnosticSessionState> get() = diagnosticSessionState
    val diagnosticSessionFlow: StateFlow<CpuDiagnosticSessionState> get() = diagnosticSessionState

    @Volatile
    var isDiagnosticRunning: Boolean = false
        private set

    private var diagnosticJob: Job? = null

    // region CPU measurement

    /**
     * Acquires one reference to the monitoring sampler. The sampling job is created only when the
     * reference count transitions from 0 to 1, so multiple consumers can share one sampler. Returns
     * true when this call created the job (and therefore owns the right to release it).
     */
    fun start(intervalMs: Long = 2_000L): Boolean {
        synchronized(monitorLock) {
            val created = monitorRefCount.get() == 0
            if (created) {
                isMonitoring = true
                resetBaseline()
                monitorJob = scope.launch {
                    while (isActive) {
                        sampleNow()
                        delay(intervalMs.coerceAtLeast(250L))
                    }
                }
            }
            monitorRefCount.incrementAndGet()
            return created
        }
    }

    private fun releaseMonitoring() {
        synchronized(monitorLock) {
            if (monitorRefCount.get() > 0) monitorRefCount.decrementAndGet()
            if (monitorRefCount.get() == 0) {
                isMonitoring = false
                monitorJob?.cancel()
                monitorJob = null
            }
        }
    }

    /** Releases the diagnostic's monitoring reference at most once, even across concurrent paths. */
    private fun releaseDiagnosticMonitoring() {
        if (diagnosticOwnsMonitoring.compareAndSet(true, false)) {
            releaseMonitoring()
        }
    }

    fun startMonitoring(intervalMs: Long = 2_000L) = start(intervalMs)
    fun begin(intervalMs: Long = 2_000L) = start(intervalMs)
    fun startMonitoringCpu(intervalMs: Long = 2_000L) = start(intervalMs)

    fun stop() {
        releaseMonitoring()
    }

    fun stopMonitoring() = stop()
    fun end() = stop()
    fun close() = stop()
    fun destroy() {
        stop()
        cancelDiagnosticSession()
        runCatching { scope.cancel() }
    }

    // region Diagnostic session

    fun startDiagnosticSession(durationMs: Long = 30_000L, sampleIntervalMs: Long = 1_000L) {
        diagnosticJob?.cancel()
        isDiagnosticRunning = true
        val now = clock()
        _diagnosticSessionState.value = CpuDiagnosticSessionState(
            isRunning = true,
            progress = 0f,
            status = "Running diagnostic…",
            startedAtMs = now
        )
        diagnosticOwnsMonitoring.set(false)
        diagnosticJob = scope.launch {
            try {
                if (!isMonitoring) {
                    diagnosticOwnsMonitoring.set(start(sampleIntervalMs.coerceAtLeast(250L)))
                } else {
                    // Already running: do not take ownership; another consumer may need it.
                    diagnosticOwnsMonitoring.set(false)
                }
                val totalMs = durationMs.coerceAtLeast(sampleIntervalMs.coerceAtLeast(250L))
                val interval = sampleIntervalMs.coerceAtLeast(250L)
                val startWall = clock()
                val collected = mutableListOf<Float>()
                while (isActive) {
                    val elapsed = clock() - startWall
                    if (elapsed >= totalMs) break
                    val measurement = sampleNow()
                    val latestTotal = computeLatestPercentPublic()
                    if (latestTotal != null) collected += latestTotal
                    val progress = (elapsed.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                    _diagnosticSessionState.value = _diagnosticSessionState.value.copy(
                        isRunning = true,
                        progress = progress,
                        status = "Collecting samples… ${collected.size}",
                        samplesCollected = collected.size
                    )
                    val remaining = (startWall + totalMs) - clock()
                    val delayMs = minOf(interval, remaining.coerceAtLeast(0L))
                    if (delayMs > 0L) delay(delayMs)
                }
                if (!isActive) {
                    _diagnosticSessionState.value = _diagnosticSessionState.value.copy(
                        isRunning = false,
                        cancelled = true,
                        status = "Diagnostic cancelled"
                    )
                    return@launch
                }
                val avgTotal = if (collected.isNotEmpty()) collected.average().toFloat() else null
                val peakTotal = collected.maxOrNull()
                val avgOneCore = avgTotal?.times(coreCount.toFloat())
                val peakOneCore = peakTotal?.times(coreCount.toFloat())
                val sustained = isSustainedCpu(collected, SUSTAINED_CPU_THRESHOLD_PERCENT, 3)
                val sustainedMs = sustainedDurationMs(SUSTAINED_CPU_THRESHOLD_PERCENT)
                val report = generateReport()
                val summary = buildString {
                    appendLine("NetGate CPU diagnostic session (privacy-safe)")
                    appendLine("durationMs=$totalMs")
                    appendLine("samples=${collected.size}")
                    appendLine("averageCpuPercent=$avgTotal")
                    appendLine("peakCpuPercent=$peakTotal")
                    appendLine("oneCoreEquivalentPercent=$avgOneCore")
                    appendLine("peakOneCoreCpuPercent=$peakOneCore")
                    appendLine("sustained=$sustained")
                    appendLine("sustainedDurationMs=$sustainedMs")
                    appendLine("coreCount=$coreCount")
                    appendLine(toText())
                }
                _diagnosticSessionState.value = CpuDiagnosticSessionState(
                    isRunning = false,
                    progress = 1f,
                    status = "Diagnostic complete",
                    startedAtMs = startWall,
                    completedAtMs = clock(),
                    cancelled = false,
                    averageCpuPercent = avgTotal,
                    peakCpuPercent = peakTotal,
                    oneCoreEquivalentPercent = avgOneCore,
                    peakOneCoreCpuPercent = peakOneCore,
                    sustained = sustained,
                    sustainedDurationMs = sustainedMs,
                    samplesCollected = collected.size,
                    report = report,
                    summary = summary
                )
            } catch (ce: CancellationException) {
                _diagnosticSessionState.value = _diagnosticSessionState.value.copy(
                    isRunning = false,
                    cancelled = true,
                    status = "Diagnostic cancelled"
                )
                throw ce
            } catch (t: Throwable) {
                _diagnosticSessionState.value = _diagnosticSessionState.value.copy(
                    isRunning = false,
                    error = t.message,
                    status = "Diagnostic failed"
                )
            } finally {
                releaseDiagnosticMonitoring()
                isDiagnosticRunning = false
                diagnosticJob = null
            }
        }
    }

    fun startDiagnostic(durationMs: Long = 30_000L, sampleIntervalMs: Long = 1_000L) =
        startDiagnosticSession(durationMs, sampleIntervalMs)

    fun runDiagnosticAsync(durationMs: Long = 30_000L, sampleIntervalMs: Long = 1_000L) =
        startDiagnosticSession(durationMs, sampleIntervalMs)

    fun cancelDiagnosticSession() {
        diagnosticJob?.cancel()
        releaseDiagnosticMonitoring()
        if (_diagnosticSessionState.value.isRunning) {
            _diagnosticSessionState.value = _diagnosticSessionState.value.copy(
                isRunning = false,
                cancelled = true,
                status = "Diagnostic cancelled"
            )
        }
        isDiagnosticRunning = false
    }

    fun cancelDiagnostic() = cancelDiagnosticSession()

    suspend fun runDiagnostic(durationMs: Long = 30_000L, sampleIntervalMs: Long = 1_000L): CpuDiagnosticReport {
        startDiagnosticSession(durationMs, sampleIntervalMs)
        diagnosticJob?.join()
        return _diagnosticSessionState.value.report ?: generateReport()
    }

    suspend fun runDiagnosticSession(durationMs: Long = 30_000L, sampleIntervalMs: Long = 1_000L): CpuDiagnosticReport =
        runDiagnostic(durationMs, sampleIntervalMs)

    suspend fun runDiagnosticSessionState(durationMs: Long = 30_000L, sampleIntervalMs: Long = 1_000L): CpuDiagnosticSessionState {
        runDiagnostic(durationMs, sampleIntervalMs)
        return _diagnosticSessionState.value
    }

    private fun computeLatestPercentPublic(): Float? = computeLatestPercent()

    fun latestTotalCpuPercent(): Float? = computeLatestPercent()
    fun latestCpuPercentTotal(): Float? = computeLatestPercent()
    fun latestOneCoreCpuPercent(): Float? {
        val total = computeLatestPercent() ?: return null
        return total * coreCount.toFloat()
    }

    fun sampleNow(): CpuUsageMeasurement {
        synchronized(baselineLock) {
            val cpuNow = cpuTimeProvider()
            val wallNow = clock()
            val validCpu = cpuNow >= 0L
            val validWall = wallNow > 0L
            val percent = if (hasBaseline && validCpu && validWall && wallNow > lastWallTimeMs) {
                calculateCpuPercent(
                    cpuDeltaMs = cpuNow - lastCpuTimeMs,
                    wallDeltaMs = wallNow - lastWallTimeMs,
                    coreCount = 1
                )
            } else {
                null
            }
            if (hasBaseline && validCpu && validWall && wallNow > lastWallTimeMs) {
                sustainedDurationMs = computeSustainedDuration(SUSTAINED_CPU_THRESHOLD_PERCENT)
            } else if (!validCpu || !validWall) {
                sustainedDurationMs = 0L
            }
            if (validCpu && validWall) {
                lastCpuTimeMs = cpuNow
                lastWallTimeMs = wallNow
                hasBaseline = true
                recordSample(cpuNow, wallNow)
            }
            val measurement = CpuUsageMeasurement(
                processCpuTimeMs = cpuNow,
                wallTimeMs = wallNow,
                cpuPercent = percent,
                coreCount = coreCount,
                sustainedDurationMs = sustainedDurationMs
            )
            return measurement
        }
    }

    private fun resetBaseline() {
        synchronized(baselineLock) {
            sustainedDurationMs = 0L
            val cpuNow = cpuTimeProvider()
            val wallNow = clock()
            if (cpuNow >= 0L && wallNow > 0L) {
                lastCpuTimeMs = cpuNow
                lastWallTimeMs = wallNow
                hasBaseline = true
            } else {
                lastCpuTimeMs = 0L
                lastWallTimeMs = 0L
                hasBaseline = false
            }
        }
    }

    private fun recordSample(cpuTimeMs: Long, wallTimeMs: Long) {
        synchronized(samplesLock) {
            samples.addLast(CpuSample(cpuTimeMs = cpuTimeMs, wallTimeMs = wallTimeMs))
            while (samples.size > maxSamples) samples.removeFirst()
        }
    }

    fun sustainedDurationMs(thresholdPercent: Float = SUSTAINED_CPU_THRESHOLD_PERCENT): Long {
        val computed = computeSustainedDuration(thresholdPercent)
        sustainedDurationMs = computed
        return computed
    }

    fun isSustained(
        thresholdPercent: Float = SUSTAINED_CPU_THRESHOLD_PERCENT,
        minDurationMs: Long = SUSTAINED_CPU_MIN_DURATION_MS
    ): Boolean {
        return sustainedDurationMs(thresholdPercent) >= minDurationMs
    }

    private fun computeSustainedDuration(thresholdPercent: Float): Long {
        val snapshot = synchronized(samplesLock) { samples.toList() }
        if (snapshot.size < 2) return 0L
        var total = 0L
        var run = 0L
        for (i in 1 until snapshot.size) {
            val prev = snapshot[i - 1]
            val curr = snapshot[i]
            val wallDelta = (curr.wallTimeMs - prev.wallTimeMs).coerceAtLeast(0L)
            val cpuDelta = curr.cpuTimeMs - prev.cpuTimeMs
            // Use total CPU capacity (same basis as latestTotalCpuPercent and the 35% threshold),
            // not the one-core equivalent, so measurement and threshold agree.
            val percent = if (cpuDelta >= 0L) calculateCpuPercent(cpuDelta, wallDelta, coreCount) else null
            if (percent != null && percent >= thresholdPercent) {
                run += wallDelta
            } else {
                if (run > total) total = run
                run = 0L
            }
        }
        if (run > total) total = run
        return total
    }

    // region CPU percentage helpers

    /**
     * One-core CPU percentage: CPU delta / wall delta * 100. This can exceed 100% on multi-core devices.
     */
    fun calculateCpuPercent(cpuDeltaMs: Long, wallDeltaMs: Long): Float? =
        calculateCpuPercent(cpuDeltaMs, wallDeltaMs, 1)

    /**
     * CPU percentage normalized by [coreCount]. Use this only when a total-capacity percentage is
     * explicitly requested; [coreCount] is not used to cap the result.
     */
    fun calculateCpuPercent(cpuDeltaMs: Long, wallDeltaMs: Long, coreCount: Int): Float? {
        if (wallDeltaMs <= 0L || cpuDeltaMs < 0L) return null
        val cores = coreCount.coerceAtLeast(1)
        val base = cpuDeltaMs.toDouble() / wallDeltaMs.toDouble() * 100.0
        return (base / cores.toDouble()).toFloat()
    }

    fun cpuPercent(cpuDeltaMs: Long, wallDeltaMs: Long): Float? = calculateCpuPercent(cpuDeltaMs, wallDeltaMs)
    fun cpuPercent(cpuDeltaMs: Long, wallDeltaMs: Long, coreCount: Int): Float? =
        calculateCpuPercent(cpuDeltaMs, wallDeltaMs, coreCount)

    fun calculateCpuUsagePercent(cpuDeltaMs: Long, wallDeltaMs: Long): Float? =
        calculateCpuPercent(cpuDeltaMs, wallDeltaMs)
    fun calculateCpuUsagePercent(cpuDeltaMs: Long, wallDeltaMs: Long, coreCount: Int): Float? =
        calculateCpuPercent(cpuDeltaMs, wallDeltaMs, coreCount)

    fun cpuUsagePercent(cpuDeltaMs: Long, wallDeltaMs: Long): Float? = calculateCpuPercent(cpuDeltaMs, wallDeltaMs)
    fun cpuUsagePercent(cpuDeltaMs: Long, wallDeltaMs: Long, coreCount: Int): Float? =
        calculateCpuPercent(cpuDeltaMs, wallDeltaMs, coreCount)

    fun calculatePercentage(cpuDeltaMs: Long, wallDeltaMs: Long): Float? = calculateCpuPercent(cpuDeltaMs, wallDeltaMs)
    fun calculatePercentage(cpuDeltaMs: Long, wallDeltaMs: Long, coreCount: Int): Float? =
        calculateCpuPercent(cpuDeltaMs, wallDeltaMs, coreCount)

    fun percent(cpuDeltaMs: Long, wallDeltaMs: Long): Float? = calculateCpuPercent(cpuDeltaMs, wallDeltaMs)
    fun percent(cpuDeltaMs: Long, wallDeltaMs: Long, coreCount: Int): Float? =
        calculateCpuPercent(cpuDeltaMs, wallDeltaMs, coreCount)

    // Multi-core-aware total capacity percentage (normalizes by available cores).
    fun calculateTotalCpuPercent(cpuDeltaMs: Long, wallDeltaMs: Long): Float? =
        calculateCpuPercent(cpuDeltaMs, wallDeltaMs, coreCount)
    fun totalCpuPercent(cpuDeltaMs: Long, wallDeltaMs: Long): Float? = calculateTotalCpuPercent(cpuDeltaMs, wallDeltaMs)

    // One-core percentage (existing semantics), can exceed 100 on multi-core.
    fun calculateOneCoreCpuPercent(cpuDeltaMs: Long, wallDeltaMs: Long): Float? =
        calculateCpuPercent(cpuDeltaMs, wallDeltaMs, 1)
    fun oneCoreCpuPercent(cpuDeltaMs: Long, wallDeltaMs: Long): Float? = calculateOneCoreCpuPercent(cpuDeltaMs, wallDeltaMs)

    // region sustained detection (stateless helpers)

    fun isSustainedCpu(samples: List<Float>, thresholdPercent: Float, minConsecutive: Int): Boolean {
        var run = 0
        for (value in samples) {
            if (value >= thresholdPercent) {
                run++
                if (run >= minConsecutive) return true
            } else {
                run = 0
            }
        }
        return false
    }

    fun detectSustainedCpu(samples: List<Float>, thresholdPercent: Float, minConsecutive: Int): Boolean =
        isSustainedCpu(samples, thresholdPercent, minConsecutive)

    fun isSustainedCpu(samples: List<Float>, thresholdPercent: Float, minDurationMs: Long, sampleIntervalMs: Long): Boolean {
        val minConsecutive = if (sampleIntervalMs <= 0L) 1 else ((minDurationMs + sampleIntervalMs - 1) / sampleIntervalMs).toInt().coerceAtLeast(1)
        return isSustainedCpu(samples, thresholdPercent, minConsecutive)
    }

    fun detectSustainedCpu(samples: List<Float>, thresholdPercent: Float, minDurationMs: Long, sampleIntervalMs: Long): Boolean =
        isSustainedCpu(samples, thresholdPercent, minDurationMs, sampleIntervalMs)

    fun detectSustained(samples: List<Float>, thresholdPercent: Float, minConsecutive: Int): Boolean =
        isSustainedCpu(samples, thresholdPercent, minConsecutive)

    // region component counters

    private fun counterFor(name: String): Counter =
        counters.computeIfAbsent(name) { Counter(name = name) }

    fun record(component: Component, elapsedNanos: Long = 0L) {
        record(component.name, elapsedNanos)
    }

    fun record(componentName: String, elapsedNanos: Long = 0L) {
        val counter = counterFor(componentName)
        counter.count.incrementAndGet()
        if (elapsedNanos > 0L) {
            counter.totalNanos.addAndGet(elapsedNanos)
            updateMax(counter.maxNanos, elapsedNanos)
        }
    }

    fun recordInvocation(component: Component) = record(component, 0L)
    fun recordInvocation(componentName: String) = record(componentName, 0L)

    /** Records elapsed timing for an operation without changing its invocation count. */
    fun recordTiming(component: Component, elapsedNanos: Long) {
        if (elapsedNanos <= 0L) return
        val counter = counterFor(component.name)
        counter.totalNanos.addAndGet(elapsedNanos)
        updateMax(counter.maxNanos, elapsedNanos)
    }

    fun recordTiming(componentName: String, elapsedNanos: Long) {
        if (elapsedNanos <= 0L) return
        val counter = counterFor(componentName)
        counter.totalNanos.addAndGet(elapsedNanos)
        updateMax(counter.maxNanos, elapsedNanos)
    }

    fun increment(component: Component) = record(component, 0L)
    fun increment(componentName: String) = record(componentName, 0L)

    fun recordOwnerCacheHit() = record(Component.OWNER_CACHE_HIT, 0L)
    fun recordOwnerCacheMiss() = record(Component.OWNER_CACHE_MISS, 0L)
    fun recordNegativeOwnerLookup() = record(Component.NEGATIVE_OWNER_LOOKUP, 0L)

    fun getStats(component: Component): ComponentStats? = getStats(component.name)
    fun getStats(componentName: String): ComponentStats? {
        val counter = counters[componentName] ?: return null
        val count = counter.count.get()
        val total = counter.totalNanos.get()
        val avg = if (count > 0L) total / count else 0L
        val classification = classify(count)
        return ComponentStats(
            component = componentName,
            count = count,
            totalNanos = total,
            averageNanos = avg,
            maxNanos = counter.maxNanos.get(),
            classification = classification
        )
    }

    fun snapshot(): List<ComponentStats> {
        val total = totalMeasuredComponentNanos()
        return counters.values.map { counter ->
            val count = counter.count.get()
            val totalNanos = counter.totalNanos.get()
            val avg = if (count > 0L) totalNanos / count else 0L
            ComponentStats(
                component = counter.name,
                count = count,
                totalNanos = totalNanos,
                averageNanos = avg,
                maxNanos = counter.maxNanos.get(),
                classification = classify(count)
            )
        }.sortedByDescending { it.totalNanos }
    }

    fun reset() {
        counters.clear()
        synchronized(samplesLock) { samples.clear() }
        sustainedDurationMs = 0L
        hasBaseline = false
    }

    fun clear() = reset()

    private fun totalMeasuredComponentNanos(): Long =
        counters.values.fold(0L) { acc, counter -> acc + counter.totalNanos.get() }

    private fun classify(count: Long): Classification {
        // Elapsed duration and invocation counts are not CPU time. Component-level CPU usage is
        // not measured by this engine, so it can never be CONFIRMED_EXPENSIVE here.
        if (count >= HIGH_FREQUENCY_MIN_COUNT) {
            return Classification.HIGH_FREQUENCY
        }
        return Classification.POTENTIAL
    }

    // region report generation

    fun generateReport(): CpuDiagnosticReport {
        val percent = if (hasBaseline && lastWallTimeMs > 0L) {
            // Use the most recent delta if available; fall back to sustained 0.
            null
        } else {
            null
        }
        val recentPercent = computeLatestPercent()
        return CpuDiagnosticReport(
            timestampMs = clock(),
            processCpuPercent = recentPercent,
            sustainedCpuDurationMs = sustainedDurationMs(SUSTAINED_CPU_THRESHOLD_PERCENT),
            coreCount = coreCount,
            components = snapshot(),
            totalMeasuredComponentNanos = totalMeasuredComponentNanos(),
            privacySafe = true
        )
    }

    private fun computeLatestPercent(): Float? {
        val snapshot = synchronized(samplesLock) { samples.toList() }
        if (snapshot.size < 2) return null
        val prev = snapshot[snapshot.size - 2]
        val curr = snapshot.last()
        val wallDelta = (curr.wallTimeMs - prev.wallTimeMs).coerceAtLeast(0L)
        val cpuDelta = (curr.cpuTimeMs - prev.cpuTimeMs).coerceAtLeast(0L)
        return calculateCpuPercent(cpuDelta, wallDelta, coreCount)
    }

    fun report(): CpuDiagnosticReport = generateReport()

    fun toText(): String {
        val r = generateReport()
        val sb = StringBuilder()
        sb.appendLine("NetGate CPU diagnostic report (privacy-safe)")
        sb.appendLine("timestampMs=${r.timestampMs}")
        sb.appendLine("processCpuPercent=${r.processCpuPercent}")
        sb.appendLine("sustainedCpuDurationMs=${r.sustainedCpuDurationMs}")
        sb.appendLine("coreCount=${r.coreCount}")
        sb.appendLine("components:")
        for (c in r.components) {
            sb.appendLine("  ${c.component}: count=${c.count}, totalElapsedNanos=${c.totalElapsedNanos}, avgElapsedNanos=${c.averageElapsedNanos}, classification=${c.classification}")
        }
        return sb.toString()
    }

    fun reportText(): String = toText()
    fun generateTextReport(): String = toText()

    private fun updateMax(target: AtomicLong, value: Long) {
        var current = target.get()
        while (value > current) {
            if (target.compareAndSet(current, value)) return
            current = target.get()
        }
    }

    companion object {
        const val SUSTAINED_CPU_THRESHOLD_PERCENT = 35f
        const val SUSTAINED_CPU_MIN_DURATION_MS = 30_000L
        const val CONFIRMED_EXPENSIVE_MIN_NANOS = 50_000_000L
        const val CONFIRMED_EXPENSIVE_MIN_SHARE = 0.05
        const val HIGH_FREQUENCY_MIN_COUNT = 1000L

        private val defaultInstance = CpuDiagnosticEngine()

        fun start(intervalMs: Long = 2_000L) = defaultInstance.start(intervalMs)
        fun stop() = defaultInstance.stop()
        fun sampleNow() = defaultInstance.sampleNow()
        fun reset() = defaultInstance.reset()
        fun clear() = defaultInstance.clear()

        val diagnosticSessionState: StateFlow<CpuDiagnosticEngine.CpuDiagnosticSessionState>
            get() = defaultInstance.diagnosticSessionState
        val diagnosticSession: StateFlow<CpuDiagnosticEngine.CpuDiagnosticSessionState>
            get() = defaultInstance.diagnosticSession
        val sessionState: StateFlow<CpuDiagnosticEngine.CpuDiagnosticSessionState>
            get() = defaultInstance.sessionState
        val diagnosticSessionFlow: StateFlow<CpuDiagnosticEngine.CpuDiagnosticSessionState>
            get() = defaultInstance.diagnosticSessionFlow

        fun record(component: Component, elapsedNanos: Long = 0L) = defaultInstance.record(component, elapsedNanos)
        fun record(componentName: String, elapsedNanos: Long = 0L) = defaultInstance.record(componentName, elapsedNanos)
        fun recordInvocation(component: Component) = defaultInstance.recordInvocation(component)
        fun recordInvocation(componentName: String) = defaultInstance.recordInvocation(componentName)
        fun recordTiming(component: Component, elapsedNanos: Long) = defaultInstance.recordTiming(component, elapsedNanos)
        fun recordTiming(componentName: String, elapsedNanos: Long) = defaultInstance.recordTiming(componentName, elapsedNanos)
        fun increment(component: Component) = defaultInstance.increment(component)
        fun increment(componentName: String) = defaultInstance.increment(componentName)
        fun recordOwnerCacheHit() = defaultInstance.recordOwnerCacheHit()
        fun recordOwnerCacheMiss() = defaultInstance.recordOwnerCacheMiss()
        fun recordNegativeOwnerLookup() = defaultInstance.recordNegativeOwnerLookup()

        fun getStats(component: Component) = defaultInstance.getStats(component)
        fun getStats(componentName: String) = defaultInstance.getStats(componentName)
        fun snapshot() = defaultInstance.snapshot()
        fun generateReport() = defaultInstance.generateReport()
        fun report() = defaultInstance.report()
        fun toText() = defaultInstance.toText()

        fun startDiagnosticSession(durationMs: Long = 30_000L, sampleIntervalMs: Long = 1_000L) =
            defaultInstance.startDiagnosticSession(durationMs, sampleIntervalMs)
        fun startDiagnostic(durationMs: Long = 30_000L, sampleIntervalMs: Long = 1_000L) =
            defaultInstance.startDiagnostic(durationMs, sampleIntervalMs)
        fun runDiagnosticAsync(durationMs: Long = 30_000L, sampleIntervalMs: Long = 1_000L) =
            defaultInstance.runDiagnosticAsync(durationMs, sampleIntervalMs)
        fun cancelDiagnosticSession() = defaultInstance.cancelDiagnosticSession()
        fun cancelDiagnostic() = defaultInstance.cancelDiagnostic()
        suspend fun runDiagnostic(durationMs: Long = 30_000L, sampleIntervalMs: Long = 1_000L) =
            defaultInstance.runDiagnostic(durationMs, sampleIntervalMs)
        suspend fun runDiagnosticSession(durationMs: Long = 30_000L, sampleIntervalMs: Long = 1_000L) =
            defaultInstance.runDiagnosticSession(durationMs, sampleIntervalMs)
        fun latestTotalCpuPercent() = defaultInstance.latestTotalCpuPercent()
        fun latestCpuPercentTotal() = defaultInstance.latestCpuPercentTotal()
        fun latestOneCoreCpuPercent() = defaultInstance.latestOneCoreCpuPercent()

        fun calculateCpuPercent(cpuDeltaMs: Long, wallDeltaMs: Long): Float? =
            defaultInstance.calculateCpuPercent(cpuDeltaMs, wallDeltaMs)
        fun calculateCpuPercent(cpuDeltaMs: Long, wallDeltaMs: Long, coreCount: Int): Float? =
            defaultInstance.calculateCpuPercent(cpuDeltaMs, wallDeltaMs, coreCount)
        fun isSustainedCpu(samples: List<Float>, thresholdPercent: Float, minConsecutive: Int): Boolean =
            defaultInstance.isSustainedCpu(samples, thresholdPercent, minConsecutive)
        fun isSustainedCpu(samples: List<Float>, thresholdPercent: Float, minDurationMs: Long, sampleIntervalMs: Long): Boolean =
            defaultInstance.isSustainedCpu(samples, thresholdPercent, minDurationMs, sampleIntervalMs)
    }
}

// Type aliases for likely naming variants.
typealias CpuDiagnosticsEngine = CpuDiagnosticEngine
typealias CpuDiagnosticMonitor = CpuDiagnosticEngine
typealias CpuUsageDiagnosticEngine = CpuDiagnosticEngine
typealias DiagnosticCpuEngine = CpuDiagnosticEngine
typealias CpuDiagnostics = CpuDiagnosticEngine
typealias CpuDiagnosticSession = CpuDiagnosticEngine.CpuDiagnosticSessionState
typealias DiagnosticSessionState = CpuDiagnosticEngine.CpuDiagnosticSessionState
typealias CpuDiagnosticSessionResult = CpuDiagnosticEngine.CpuDiagnosticSessionState
