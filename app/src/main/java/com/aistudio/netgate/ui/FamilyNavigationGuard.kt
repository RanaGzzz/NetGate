package com.aistudio.netgate.ui

import com.aistudio.netgate.data.model.AppDestination

/**
 * Pure decision: should leaving [currentDestination] for [targetDestination]
 * be guarded because of an unsaved family-protection draft?
 */
fun shouldGuardFamilyNavigation(
    currentDestination: AppDestination,
    hasDraft: Boolean,
    targetDestination: AppDestination
): Boolean =
    currentDestination == AppDestination.WEBSITES &&
        hasDraft &&
        targetDestination != AppDestination.WEBSITES

/**
 * Pure decision for whether a pending family-navigation request may proceed
 * after a save attempt completes.
 *
 * A profile switch during save must never count as success, even if the draft
 * disappeared for the new profile. The captured [savingProfileId] must still
 * match the active profile.
 */
data class FamilyNavigationSaveResult(
    val saveRequested: Boolean,
    val isSaving: Boolean,
    val draftCleared: Boolean,
    val activeProfileId: String,
    val savingProfileId: String?
) {
    val shouldNavigate: Boolean
        get() = saveRequested &&
            !isSaving &&
            draftCleared &&
            savingProfileId != null &&
            activeProfileId == savingProfileId
}
