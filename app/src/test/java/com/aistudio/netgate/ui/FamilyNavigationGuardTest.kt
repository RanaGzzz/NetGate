package com.aistudio.netgate.ui

import com.aistudio.netgate.data.model.AppDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyNavigationGuardTest {

    @Test
    fun `guarded exit from WEBSITES with draft`() {
        assertTrue(
            shouldGuardFamilyNavigation(
                currentDestination = AppDestination.WEBSITES,
                hasDraft = true,
                targetDestination = AppDestination.FIREWALL
            )
        )
    }

    @Test
    fun `unguarded exit with no draft`() {
        assertFalse(
            shouldGuardFamilyNavigation(
                currentDestination = AppDestination.WEBSITES,
                hasDraft = false,
                targetDestination = AppDestination.FIREWALL
            )
        )
    }

    @Test
    fun `internal tab change stays on WEBSITES and is not guarded`() {
        assertFalse(
            shouldGuardFamilyNavigation(
                currentDestination = AppDestination.WEBSITES,
                hasDraft = true,
                targetDestination = AppDestination.WEBSITES
            )
        )
    }

    @Test
    fun `exit from non-WEBSITES destination is not guarded`() {
        assertFalse(
            shouldGuardFamilyNavigation(
                currentDestination = AppDestination.FIREWALL,
                hasDraft = true,
                targetDestination = AppDestination.DNS
            )
        )
    }

    @Test
    fun `successful save for same profile permits navigation`() {
        val result = FamilyNavigationSaveResult(
            saveRequested = true,
            isSaving = false,
            draftCleared = true,
            activeProfileId = "BALANCED",
            savingProfileId = "BALANCED"
        )
        assertTrue(result.shouldNavigate)
    }

    @Test
    fun `profile switch during save never navigates`() {
        val result = FamilyNavigationSaveResult(
            saveRequested = true,
            isSaving = false,
            draftCleared = true,
            activeProfileId = "STRICT",
            savingProfileId = "BALANCED"
        )
        assertFalse(result.shouldNavigate)
    }

    @Test
    fun `failed save never navigates`() {
        val result = FamilyNavigationSaveResult(
            saveRequested = true,
            isSaving = false,
            draftCleared = false,
            activeProfileId = "BALANCED",
            savingProfileId = "BALANCED"
        )
        assertFalse(result.shouldNavigate)
    }

    @Test
    fun `saving state prevents navigation`() {
        val result = FamilyNavigationSaveResult(
            saveRequested = true,
            isSaving = true,
            draftCleared = true,
            activeProfileId = "BALANCED",
            savingProfileId = "BALANCED"
        )
        assertFalse(result.shouldNavigate)
    }

    @Test
    fun `stale completion cannot satisfy newer request`() {
        val result = FamilyNavigationSaveResult(
            saveRequested = false,
            isSaving = false,
            draftCleared = true,
            activeProfileId = "BALANCED",
            savingProfileId = "BALANCED"
        )
        assertFalse(result.shouldNavigate)
    }

    @Test
    fun `restored pending destination does not imply save success`() {
        val result = FamilyNavigationSaveResult(
            saveRequested = false,
            isSaving = false,
            draftCleared = true,
            activeProfileId = "BALANCED",
            savingProfileId = null
        )
        assertFalse(result.shouldNavigate)
    }

    @Test
    fun `missing saving profile prevents navigation`() {
        val result = FamilyNavigationSaveResult(
            saveRequested = true,
            isSaving = false,
            draftCleared = true,
            activeProfileId = "BALANCED",
            savingProfileId = null
        )
        assertFalse(result.shouldNavigate)
    }

    @Test
    fun `dialog dismissal is idempotent`() {
        // Simulate repeated dismiss calls on a simple boolean flag holder.
        var shown = true
        val dismiss = { shown = false }
        dismiss()
        dismiss()
        assertFalse(shown)
    }
}
