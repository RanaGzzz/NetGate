package com.aistudio.netgate.service.recovery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecoveryStartupCoordinatorTest {

    @Test
    fun loadedV2ExistingAllowsRestoreAndPersist() {
        val d = RecoveryStartupCoordinator.decide(
            StoreLoadOutcome.LOADED_V2,
            InstallationState.EXISTING_INSTALLATION
        )
        assertTrue(d.allowSnapshotRestore)
        assertFalse(d.allowFreshInitialization)
        assertFalse(d.activateRecoveryBlock)
        assertTrue(d.allowSessionPersistence)
    }

    @Test
    fun migratedV1ExistingAllowsRestoreAndPersist() {
        val d = RecoveryStartupCoordinator.decide(
            StoreLoadOutcome.MIGRATED_V1,
            InstallationState.EXISTING_INSTALLATION
        )
        assertTrue(d.allowSnapshotRestore)
        assertFalse(d.allowFreshInitialization)
        assertFalse(d.activateRecoveryBlock)
        assertTrue(d.allowSessionPersistence)
    }

    @Test
    fun missingConfirmedFreshAllowsFreshInit() {
        val d = RecoveryStartupCoordinator.decide(
            StoreLoadOutcome.MISSING,
            InstallationState.CONFIRMED_FRESH_LOCAL_STATE
        )
        assertFalse(d.allowSnapshotRestore)
        assertTrue(d.allowFreshInitialization)
        assertFalse(d.activateRecoveryBlock)
        assertTrue(d.allowSessionPersistence)
    }

    @Test
    fun missingExistingBlocks() {
        val d = RecoveryStartupCoordinator.decide(
            StoreLoadOutcome.MISSING,
            InstallationState.EXISTING_INSTALLATION
        )
        assertFalse(d.allowSnapshotRestore)
        assertFalse(d.allowFreshInitialization)
        assertTrue(d.activateRecoveryBlock)
        assertFalse(d.allowSessionPersistence)
    }

    @Test
    fun missingIndeterminateBlocks() {
        val d = RecoveryStartupCoordinator.decide(
            StoreLoadOutcome.MISSING,
            InstallationState.INDETERMINATE
        )
        assertFalse(d.allowSnapshotRestore)
        assertFalse(d.allowFreshInitialization)
        assertTrue(d.activateRecoveryBlock)
        assertFalse(d.allowSessionPersistence)
    }

    @Test
    fun corruptBlocks() {
        val d = RecoveryStartupCoordinator.decide(
            StoreLoadOutcome.CORRUPT,
            InstallationState.EXISTING_INSTALLATION
        )
        assertFalse(d.allowSnapshotRestore)
        assertFalse(d.allowFreshInitialization)
        assertTrue(d.activateRecoveryBlock)
        assertFalse(d.allowSessionPersistence)
    }

    @Test
    fun unsupportedBlocks() {
        val d = RecoveryStartupCoordinator.decide(
            StoreLoadOutcome.UNSUPPORTED_VERSION,
            InstallationState.EXISTING_INSTALLATION
        )
        assertFalse(d.allowSnapshotRestore)
        assertFalse(d.allowFreshInitialization)
        assertTrue(d.activateRecoveryBlock)
        assertFalse(d.allowSessionPersistence)
    }

    @Test
    fun migrationFailedBlocks() {
        val d = RecoveryStartupCoordinator.decide(
            StoreLoadOutcome.MIGRATION_FAILED,
            InstallationState.EXISTING_INSTALLATION
        )
        assertFalse(d.allowSnapshotRestore)
        assertFalse(d.allowFreshInitialization)
        assertTrue(d.activateRecoveryBlock)
        assertFalse(d.allowSessionPersistence)
    }

    @Test
    fun noUnsafeOutcomePermitsFreshInit() {
        val outcomes = listOf(
            StoreLoadOutcome.LOADED_V2,
            StoreLoadOutcome.MIGRATED_V1,
            StoreLoadOutcome.CORRUPT,
            StoreLoadOutcome.UNSUPPORTED_VERSION,
            StoreLoadOutcome.MIGRATION_FAILED,
            StoreLoadOutcome.MISSING
        )
        for (outcome in outcomes) {
            for (state in InstallationState.values()) {
                if (outcome == StoreLoadOutcome.MISSING &&
                    state == InstallationState.CONFIRMED_FRESH_LOCAL_STATE) continue
                val d = RecoveryStartupCoordinator.decide(outcome, state)
                assertFalse(d.allowFreshInitialization)
            }
        }
    }

    @Test
    fun deterministicOutput() {
        val a = RecoveryStartupCoordinator.decide(
            StoreLoadOutcome.CORRUPT,
            InstallationState.INDETERMINATE
        )
        val b = RecoveryStartupCoordinator.decide(
            StoreLoadOutcome.CORRUPT,
            InstallationState.INDETERMINATE
        )
        assertEquals(a, b)
    }
}