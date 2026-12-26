package com.aistudio.netgate.service.backup

import android.os.SystemClock
import java.util.UUID

/**
 * A private, request-bound authorization for a recovery-only tunnel rebuild.
 *
 * The constructor is private. Instances are created through the internal factory, which is owned by
 * the recovery coordinator. Kotlin cannot make an `internal` factory truly private to one class,
 * so this is a module-level boundary, not a class-level guarantee.
 */
@ConsistentCopyVisibility
internal data class RecoveryAuthorization private constructor(
    val requestId: UUID,
    val expiresAtMillis: Long
) {
    companion object {
        fun issue(ttlMillis: Long = 30_000L): RecoveryAuthorization =
            RecoveryAuthorization(
                requestId = UUID.randomUUID(),
                expiresAtMillis = SystemClock.elapsedRealtime() + ttlMillis
            )
    }
}