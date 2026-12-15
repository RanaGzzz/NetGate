package com.aistudio.netgate.service.backup

import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.sync.Mutex
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Process-wide lock shared by every settings writer.
 *
 * The settings recovery coordinator holds this lock for an entire guarded import or recovery. Normal
 * preference writes acquire the same lock, so a write cannot land between snapshot capture and
 * rollback. The lock is reentrant for the coroutine that already holds it; this lets recovery restore
 * methods call preference writers without deadlocking.
 */
object SettingsWriteLock {
    private val mutex = Mutex()
    private val owner = AtomicReference<Job?>(null)
    private val count = AtomicInteger(0)

    suspend fun <T> withLock(block: suspend () -> T): T {
        val currentJob = currentCoroutineContext()[Job]
        if (currentJob != null && owner.get() == currentJob) {
            count.incrementAndGet()
            try {
                return block()
            } finally {
                count.decrementAndGet()
            }
        }

        mutex.lock()
        owner.set(currentJob)
        count.set(1)
        try {
            return block()
        } finally {
            count.set(0)
            owner.set(null)
            mutex.unlock()
        }
    }

}