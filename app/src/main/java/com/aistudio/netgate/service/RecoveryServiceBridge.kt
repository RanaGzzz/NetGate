package com.aistudio.netgate.service

import com.aistudio.netgate.service.backup.RecoveryAuthorization
import kotlinx.coroutines.CompletableDeferred
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Narrow bridge between the recovery coordinator and the VPN service.
 *
 * It is keyed by request ID only. It is not a general-purpose token setter.
 */
internal object RecoveryServiceBridge {
    private data class PendingRequest(
        val authorization: RecoveryAuthorization,
        val result: CompletableDeferred<Result<Unit>>
    )

    private val pending = ConcurrentHashMap<UUID, PendingRequest>()

    fun register(authorization: RecoveryAuthorization, result: CompletableDeferred<Result<Unit>>) {
        pending[authorization.requestId] = PendingRequest(authorization, result)
    }

    fun lookup(requestId: UUID?): Pair<RecoveryAuthorization, CompletableDeferred<Result<Unit>>>? {
        if (requestId == null) return null
        val request = pending[requestId] ?: return null
        return request.authorization to request.result
    }

    fun complete(requestId: UUID, result: Result<Unit>) {
        pending.remove(requestId)?.result?.complete(result)
    }

    fun remove(requestId: UUID?) {
        if (requestId != null) pending.remove(requestId)
    }

    fun failAll(result: Result<Unit>) {
        for (entry in pending.values.toList()) {
            entry.result.complete(result)
        }
        pending.clear()
    }
}