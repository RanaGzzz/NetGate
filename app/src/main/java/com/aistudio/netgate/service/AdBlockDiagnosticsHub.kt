package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

object AdBlockDiagnosticsHub {

    const val MAX_EVENTS = 200
    const val MAX_AGE_MS = 24L * 60L * 60L * 1000L

    @Volatile
    var enabled: Boolean = true

    private val idCounter = AtomicLong(0L)
    private val lock = Any()
    private val events = ArrayDeque<AdBlockDiagnosticEvent>(MAX_EVENTS)
    private val _eventsFlow = MutableStateFlow<List<AdBlockDiagnosticEvent>>(emptyList())
    val eventsFlow: StateFlow<List<AdBlockDiagnosticEvent>> = _eventsFlow.asStateFlow()

    fun recordEvent(event: AdBlockDiagnosticEvent): AdBlockDiagnosticEvent {
        if (!enabled) return event
        val normalized = if (event.id > 0L) event else event.copy(id = idCounter.incrementAndGet())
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

    fun snapshot(): List<AdBlockDiagnosticEvent> {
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
