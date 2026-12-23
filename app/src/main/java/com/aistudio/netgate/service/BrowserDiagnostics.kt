package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.BrowserDiagnosticEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Safe feature control for browser diagnostics. Disabled by default.
 */
object BrowserDiagnostics {
    @Volatile
    var enabled: Boolean = false
}

/**
 * Bounded, expiring, in-memory hub for browser diagnostic events.
 *
 * The hub stores normalized hostnames only. It never affects enforcement.
 */
object BrowserDiagnosticsHub {

    const val MAX_EVENTS = 200
    const val MAX_AGE_MS = 24L * 60L * 60L * 1000L

    var enabled: Boolean
        get() = BrowserDiagnostics.enabled
        set(value) {
            BrowserDiagnostics.enabled = value
        }

    private val idCounter = java.util.concurrent.atomic.AtomicLong(0L)
    private val lock = Any()
    private val events = java.util.ArrayDeque<BrowserDiagnosticEvent>(MAX_EVENTS)
    private val _eventsFlow = MutableStateFlow<List<BrowserDiagnosticEvent>>(emptyList())
    val eventsFlow: StateFlow<List<BrowserDiagnosticEvent>> = _eventsFlow.asStateFlow()

    fun recordEvent(event: BrowserDiagnosticEvent): BrowserDiagnosticEvent {
        if (!enabled) return event
        val normalizedEvent = if (event.id > 0L) event else event.copy(id = idCounter.incrementAndGet())
        val normalized = normalizedEvent.copy(
            hostname = normalizedEvent.hostname.trim().trimEnd('.').lowercase()
        )
        val now = System.currentTimeMillis()
        synchronized(lock) {
            removeExpiredLocked(now)
            while (events.size >= MAX_EVENTS) {
                events.removeFirst()
            }
            events.addLast(normalized)
            _eventsFlow.value = events.toList()
        }
        return normalized
    }

    fun snapshot(): List<BrowserDiagnosticEvent> {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            removeExpiredLocked(now)
            return events.toList()
        }
    }

    fun clear() {
        synchronized(lock) {
            events.clear()
            _eventsFlow.value = emptyList()
        }
    }

    private fun removeExpiredLocked(now: Long) {
        while (events.isNotEmpty() && now - events.first().timestampMs > MAX_AGE_MS) {
            events.removeFirst()
        }
    }
}

/** Compatibility alias for callers that use hub naming. */
typealias BrowserDiagnosticHub = BrowserDiagnosticsHub