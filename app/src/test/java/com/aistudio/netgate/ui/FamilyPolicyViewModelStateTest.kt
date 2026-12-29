package com.aistudio.netgate.ui

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.local.FamilyPolicyDao
import com.aistudio.netgate.data.local.FamilyPolicyEntity
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.FamilyPolicyDecisionCode
import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyProtectionPolicy
import com.aistudio.netgate.data.model.FamilyProviderRegistry
import com.aistudio.netgate.data.model.SafeSearchMode
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.data.repository.FamilyPolicyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FamilyPolicyViewModelStateTest {

    private lateinit var app: Application
    private lateinit var db: NetGateDatabase
    private lateinit var vm: FirewallViewModel
    private var uiCollector: Job? = null
    private var emissionCollector: Job? = null

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        runCatching {
            androidx.work.WorkManager.initialize(
                app,
                androidx.work.Configuration.Builder().build()
            )
        }
        runBlocking { AdvancedPreferences(app).setAutoCheckUpdates(false) }
        runBlocking {
            FirewallPreferences(app).setSmartProtectionProfile(SmartProtectionProfile.BALANCED)
            FirewallPreferences(app).setSafeSearchEnabled(false)
            FirewallPreferences(app).setYoutubeRestrictedMode(YouTubeRestrictedMode.OFF)
        }
        db = NetGateDatabase.getInstance(app)
        runBlocking { db.familyPolicyDao().clearAllPolicies() }
        vm = FirewallViewModel(app)
        uiCollector = CoroutineScope(Dispatchers.Default).launch {
            vm.uiState.collect { }
        }
    }

    @After
    fun tearDown() {
        emissionCollector?.cancel()
        uiCollector?.cancel()
    }

    private fun switchProfile(profile: SmartProtectionProfile) {
        runBlocking { FirewallPreferences(app).setSmartProtectionProfile(profile) }
    }

    private fun waitFor(timeoutMs: Long = 10_000L, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return true
            Thread.sleep(10)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        return condition()
    }

    private fun awaitResolved(profile: SmartProtectionProfile): FamilyProtectionUiState {
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                state.activeProfileId == profile.name &&
                    state.resolvedPolicy?.profileId == profile.name &&
                    !state.isLoading
            }
        )
        return vm.familyProtectionState.value
    }

    @Test
    fun `resolved state uses active profile defaults when the row is missing`() {
        val balanced = awaitResolved(SmartProtectionProfile.BALANCED)
        val balancedPolicy = balanced.resolvedPolicy!!
        assertEquals(SafeSearchMode.OFF, balancedPolicy.safeSearchMode)
        assertEquals(YouTubeRestrictedMode.OFF, balancedPolicy.youtubeRestrictionMode)
        assertEquals(
            FamilyProviderRegistry.DEFAULT_ENABLED_PROVIDER_IDS,
            balancedPolicy.activeProviderIds
        )
        assertTrue(balancedPolicy.decisions.any {
            it.code == FamilyPolicyDecisionCode.DEFAULT_POLICY_USED
        })
        assertTrue(
            waitFor {
                vm.uiState.value.familyProtectionState.resolvedPolicy?.profileId ==
                    SmartProtectionProfile.BALANCED.name
            }
        )

        switchProfile(SmartProtectionProfile.FAMILY_SAFE)
        val family = awaitResolved(SmartProtectionProfile.FAMILY_SAFE)
        val familyPolicy = family.resolvedPolicy!!
        assertEquals(SafeSearchMode.STRICT, familyPolicy.safeSearchMode)
        assertEquals(YouTubeRestrictedMode.MODERATE, familyPolicy.youtubeRestrictionMode)
        assertEquals(
            "restrictmoderate.youtube.com",
            familyPolicy.youtubeTarget?.alias
        )
        assertNull(family.draftPolicy)
    }

    @Test
    fun `changing and saving policy settings updates resolved and persisted state`() {
        awaitResolved(SmartProtectionProfile.BALANCED)

        vm.setFamilySafeSearchMode(SafeSearchMode.STRICT)
        vm.setFamilyYoutubeRestrictionMode(YouTubeRestrictedMode.STRICT)
        vm.setFamilyAdultContentFiltering(
            AdultContentFilteringConfig(
                isEnabled = false,
                mode = AdultContentFilterMode.FILTER,
                filterListIds = setOf("netapi_adult_strict")
            )
        )
        vm.setFamilyEnabledProviders(
            setOf(
                FamilyProviderRegistry.GOOGLE_SEARCH_ID,
                FamilyProviderRegistry.BING_ID,
                FamilyProviderRegistry.YOUTUBE_ID,
                FamilyProviderRegistry.BRAVE_SEARCH_ID
            )
        )
        vm.setFamilyPolicyExceptions(
            FamilyPolicyExceptions(
                allowedDomains = setOf("HTTPS://Safe.Example.com/path")
            )
        )

        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                state.resolvedPolicy?.safeSearchMode == SafeSearchMode.STRICT &&
                    state.resolvedPolicy?.adultContentFiltering?.isEnabled == true &&
                    state.draftPolicy != null &&
                    state.errorMessage == null &&
                    !state.isSaving
            }
        )
        val draft = vm.familyProtectionState.value.draftPolicy
        assertNotNull(draft)
        assertEquals(SmartProtectionProfile.BALANCED.name, draft!!.profileId)
        assertTrue(draft.safeSearchEnabled)
        assertEquals(SafeSearchMode.STRICT, draft.safeSearchMode)
        assertTrue(draft.adultContentFiltering.isEnabled)

        vm.saveFamilyPolicy()
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                state.draftPolicy == null &&
                    !state.isSaving &&
                    state.errorMessage == null &&
                    state.resolvedPolicy?.safeSearchMode == SafeSearchMode.STRICT
            }
        )

        val resolved = vm.familyProtectionState.value.resolvedPolicy!!
        assertEquals(YouTubeRestrictedMode.STRICT, resolved.youtubeRestrictionMode)
        assertEquals("restrict.youtube.com", resolved.youtubeTarget?.alias)
        assertEquals(setOf(FamilyProviderRegistry.BRAVE_SEARCH_ID), resolved.bestEffortProviderIds)
        assertEquals(setOf("safe.example.com"), resolved.allowedExceptionDomains)
        assertEquals(setOf("netapi_adult_strict"), resolved.adultContentFiltering.filterListIds)

        val stored = runBlocking {
            FamilyPolicyRepository(db.familyPolicyDao())
                .getPolicy(SmartProtectionProfile.BALANCED.name)
        }
        assertNotNull(stored)
        assertEquals(SafeSearchMode.STRICT, stored?.safeSearchMode)
        assertEquals(YouTubeRestrictedMode.STRICT, stored?.youtubeRestrictionMode)
        assertEquals(setOf("safe.example.com"), stored?.exceptions?.allowedDomains)
        assertEquals(setOf("netapi_adult_strict"), stored?.adultContentFiltering?.filterListIds)
    }

    @Test
    fun `profile switches resolve only the stored policy for that profile`() {
        val repository = FamilyPolicyRepository(db.familyPolicyDao())
        runBlocking {
            repository.savePolicy(
                FamilyProtectionPolicy(
                    profileId = SmartProtectionProfile.BALANCED.name,
                    safeSearchEnabled = true,
                    safeSearchMode = SafeSearchMode.STRICT,
                    youtubeRestrictionMode = YouTubeRestrictedMode.OFF,
                    enabledProviderIds = setOf(FamilyProviderRegistry.GOOGLE_SEARCH_ID)
                )
            ).getOrThrow()
            repository.savePolicy(
                FamilyProtectionPolicy(
                    profileId = SmartProtectionProfile.GAMING_MODE.name,
                    youtubeRestrictionMode = YouTubeRestrictedMode.STRICT,
                    enabledProviderIds = setOf(FamilyProviderRegistry.YOUTUBE_ID)
                )
            ).getOrThrow()
        }

        assertTrue(
            waitFor {
                val resolved = vm.familyProtectionState.value.resolvedPolicy
                vm.familyProtectionState.value.activeProfileId ==
                    SmartProtectionProfile.BALANCED.name &&
                    resolved?.safeSearchMode == SafeSearchMode.STRICT &&
                    resolved.activeProviderIds == setOf(FamilyProviderRegistry.GOOGLE_SEARCH_ID)
            }
        )

        switchProfile(SmartProtectionProfile.GAMING_MODE)
        val gaming = awaitResolved(SmartProtectionProfile.GAMING_MODE)
        val gamingPolicy = gaming.resolvedPolicy!!
        assertEquals(
            setOf(FamilyProviderRegistry.YOUTUBE_ID),
            gamingPolicy.activeProviderIds
        )
        assertEquals(YouTubeRestrictedMode.STRICT, gamingPolicy.youtubeRestrictionMode)
        assertEquals("restrict.youtube.com", gamingPolicy.youtubeTarget?.alias)
        assertEquals(SafeSearchMode.OFF, gamingPolicy.safeSearchMode)

        switchProfile(SmartProtectionProfile.FAMILY_SAFE)
        val family = awaitResolved(SmartProtectionProfile.FAMILY_SAFE)
        assertEquals(SafeSearchMode.STRICT, family.resolvedPolicy?.safeSearchMode)
        assertEquals(
            YouTubeRestrictedMode.MODERATE,
            family.resolvedPolicy?.youtubeRestrictionMode
        )
        assertEquals(
            FamilyProviderRegistry.DEFAULT_ENABLED_PROVIDER_IDS,
            family.resolvedPolicy?.activeProviderIds
        )

        switchProfile(SmartProtectionProfile.BALANCED)
        val balanced = awaitResolved(SmartProtectionProfile.BALANCED)
        assertEquals(SafeSearchMode.STRICT, balanced.resolvedPolicy?.safeSearchMode)
        assertEquals(YouTubeRestrictedMode.OFF, balanced.resolvedPolicy?.youtubeRestrictionMode)
        assertEquals(
            setOf(FamilyProviderRegistry.GOOGLE_SEARCH_ID),
            balanced.resolvedPolicy?.activeProviderIds
        )
    }

    @Test
    fun `rapid profile changes never expose resolved state for another profile`() {
        awaitResolved(SmartProtectionProfile.BALANCED)
        val emissions = java.util.Collections.synchronizedList(
            mutableListOf<FamilyProtectionUiState>()
        )
        emissionCollector = CoroutineScope(Dispatchers.Default).launch {
            vm.familyProtectionState.collect { state -> emissions.add(state) }
        }

        val order = listOf(
            SmartProtectionProfile.FAMILY_SAFE,
            SmartProtectionProfile.GAMING_MODE,
            SmartProtectionProfile.PRIVACY_FOCUSED,
            SmartProtectionProfile.BALANCED,
            SmartProtectionProfile.MAXIMUM_PROTECTION,
            SmartProtectionProfile.FAMILY_SAFE
        )
        order.forEach { switchProfile(it) }

        val finalState = awaitResolved(SmartProtectionProfile.FAMILY_SAFE)
        assertEquals(SafeSearchMode.STRICT, finalState.resolvedPolicy?.safeSearchMode)
        assertTrue(
            waitFor {
                synchronized(emissions) {
                    emissions.any {
                        it.activeProfileId == SmartProtectionProfile.FAMILY_SAFE.name &&
                            it.resolvedPolicy?.profileId == SmartProtectionProfile.FAMILY_SAFE.name
                    }
                }
            }
        )
        synchronized(emissions) {
            emissions.forEach { state ->
                state.resolvedPolicy?.let { resolved ->
                    assertEquals(
                        "Resolved policy leaked across profiles",
                        state.activeProfileId,
                        resolved.profileId
                    )
                }
            }
        }
    }

    @Test
    fun `save failure preserves existing resolved and draft state`() {
        val initial = awaitResolved(SmartProtectionProfile.BALANCED)
        val resolvedBefore = initial.resolvedPolicy

        vm.familyPolicyRepository = FamilyPolicyRepository(
            FailingSaveDao(db.familyPolicyDao())
        )
        vm.setFamilyEnabledProviders(
            setOf(
                FamilyProviderRegistry.GOOGLE_SEARCH_ID,
                FamilyProviderRegistry.BING_ID
            )
        )
        val draftBefore = vm.familyProtectionState.value.draftPolicy
        assertNotNull(draftBefore)

        vm.saveFamilyPolicy()
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                !state.isSaving && state.errorMessage != null
            }
        )

        val after = vm.familyProtectionState.value
        assertEquals(resolvedBefore, after.resolvedPolicy)
        assertEquals(draftBefore, after.draftPolicy)
        assertEquals("forced family policy failure", after.errorMessage)
        assertNull(
            runBlocking {
                db.familyPolicyDao().getPolicy(SmartProtectionProfile.BALANCED.name)
            }
        )
    }

    @Test
    fun `repository read failure on profile switch falls back to that profile defaults`() {
        awaitResolved(SmartProtectionProfile.BALANCED)

        vm.familyPolicyRepository = FamilyPolicyRepository(
            FailingObserveDao(db.familyPolicyDao())
        )
        switchProfile(SmartProtectionProfile.FAMILY_SAFE)
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                state.activeProfileId == SmartProtectionProfile.FAMILY_SAFE.name &&
                    state.resolvedPolicy?.profileId == SmartProtectionProfile.FAMILY_SAFE.name &&
                    state.errorMessage != null
            }
        )

        val state = vm.familyProtectionState.value
        val resolved = state.resolvedPolicy!!
        assertEquals(SafeSearchMode.STRICT, resolved.safeSearchMode)
        assertEquals(YouTubeRestrictedMode.MODERATE, resolved.youtubeRestrictionMode)
        assertEquals(
            FamilyProviderRegistry.DEFAULT_ENABLED_PROVIDER_IDS,
            resolved.activeProviderIds
        )
        assertEquals("forced family policy read failure", state.errorMessage)
        assertNull(state.draftPolicy)
    }

    @Test
    fun `saving a policy for another profile is rejected without changing state`() {
        val initial = awaitResolved(SmartProtectionProfile.BALANCED)
        val resolvedBefore = initial.resolvedPolicy
        val foreign = FamilyProtectionPolicy(
            profileId = SmartProtectionProfile.FAMILY_SAFE.name,
            safeSearchEnabled = true,
            safeSearchMode = SafeSearchMode.STRICT
        )
        vm.saveFamilyPolicy(foreign)
        assertTrue(
            waitFor {
                vm.familyProtectionState.value.errorMessage?.contains("does not match") == true
            }
        )
        assertEquals(resolvedBefore, vm.familyProtectionState.value.resolvedPolicy)
        assertEquals(
            SmartProtectionProfile.BALANCED.name,
            vm.familyProtectionState.value.activeProfileId
        )
        assertNull(
            runBlocking {
                db.familyPolicyDao().getPolicy(SmartProtectionProfile.FAMILY_SAFE.name)
            }
        )
    }

    @Test
    fun `concurrent saves are serialized`() {
        awaitResolved(SmartProtectionProfile.BALANCED)
        vm.setFamilyEnabledProviders(
            setOf(FamilyProviderRegistry.GOOGLE_SEARCH_ID)
        )

        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val counter = java.util.concurrent.atomic.AtomicInteger(0)
        val delayedDao = object : FamilyPolicyDao by db.familyPolicyDao() {
            override suspend fun upsertPolicy(policy: FamilyPolicyEntity) {
                counter.incrementAndGet()
                gate.await()
                db.familyPolicyDao().upsertPolicy(policy)
            }
        }
        vm.familyPolicyRepository = FamilyPolicyRepository(delayedDao)

        vm.saveFamilyPolicy()
        assertTrue(
            waitFor {
                counter.get() == 1
            }
        )
        assertTrue(vm.familyProtectionState.value.isSaving)

        vm.saveFamilyPolicy()
        assertEquals(1, counter.get())

        gate.complete(Unit)
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                !state.isSaving && state.draftPolicy == null && state.errorMessage == null
            }
        )
        assertEquals(2, counter.get())
    }

    @Test
    fun `failed save can be retried successfully`() {
        val initial = awaitResolved(SmartProtectionProfile.BALANCED)
        vm.familyPolicyRepository = FamilyPolicyRepository(
            FailingSaveDao(db.familyPolicyDao())
        )
        vm.setFamilySafeSearchMode(SafeSearchMode.STRICT)
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                !state.isSaving && state.errorMessage != null
            }
        )
        assertEquals(SafeSearchMode.OFF, vm.familyProtectionState.value.resolvedPolicy?.safeSearchMode)

        vm.familyPolicyRepository = FamilyPolicyRepository(db.familyPolicyDao())
        vm.setFamilySafeSearchMode(SafeSearchMode.STRICT)
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                !state.isSaving && state.errorMessage == null &&
                    state.resolvedPolicy?.safeSearchMode == SafeSearchMode.STRICT
            }
        )
    }

    @Test
    fun `cancelled save does not report success and retains draft`() {
        awaitResolved(SmartProtectionProfile.BALANCED)
        vm.setFamilyEnabledProviders(
            setOf(FamilyProviderRegistry.GOOGLE_SEARCH_ID)
        )
        vm.familyPolicyRepository = FamilyPolicyRepository(
            CancellingSaveDao(db.familyPolicyDao())
        )
        vm.saveFamilyPolicy()
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                !state.isSaving
            }
        )
        val state = vm.familyProtectionState.value
        assertNotNull(state.draftPolicy)
        assertEquals(null, state.errorMessage)
    }

    @Test
    fun `discard clears draft and error without persistence`() {
        awaitResolved(SmartProtectionProfile.BALANCED)
        val beforeResolved = vm.familyProtectionState.value.resolvedPolicy
        vm.setFamilyEnabledProviders(
            setOf(FamilyProviderRegistry.GOOGLE_SEARCH_ID)
        )
        vm.setFamilyPolicyExceptions(
            FamilyPolicyExceptions(
                allowedDomains = setOf("example.com")
            )
        )
        // establish an error state via a mismatched-profile save attempt
        val foreign = FamilyProtectionPolicy(
            profileId = SmartProtectionProfile.GAMING_MODE.name,
            safeSearchMode = SafeSearchMode.STRICT
        )
        vm.saveFamilyPolicy(foreign)
        assertTrue(
            waitFor {
                vm.familyProtectionState.value.errorMessage != null
            }
        )
        assertNotNull(vm.familyProtectionState.value.draftPolicy)

        val countBefore = runBlocking { db.familyPolicyDao().getAllPoliciesOnce().size }

        vm.discardFamilyPolicyDraft()

        val after = vm.familyProtectionState.value
        assertNull(after.draftPolicy)
        assertNull(after.errorMessage)
        assertEquals(beforeResolved, after.resolvedPolicy)

        val countAfter = runBlocking { db.familyPolicyDao().getAllPoliciesOnce().size }
        assertEquals(countBefore, countAfter)
    }

    @Test
    fun `family adult filter edits update draft filterListIds without touching global ad filters`() {
        awaitResolved(SmartProtectionProfile.BALANCED)
        val globalBefore = runBlocking { db.adFilterListDao().getAllFilterListsOnce() }

        val config = AdultContentFilteringConfig(
            isEnabled = true,
            mode = AdultContentFilterMode.FILTER,
            filterListIds = setOf("netapi_adult_strict")
        )
        vm.setFamilyAdultContentFiltering(config)
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                state.resolvedPolicy?.adultContentFiltering?.filterListIds == config.filterListIds &&
                    !state.isSaving && state.errorMessage == null
            }
        )

        val resolved = vm.familyProtectionState.value.resolvedPolicy
        assertNotNull(resolved)
        assertEquals(config.filterListIds, resolved!!.adultContentFiltering.filterListIds)

        val globalAfter = runBlocking { db.adFilterListDao().getAllFilterListsOnce() }
        assertEquals(globalBefore.map { it.id to it.isEnabled }, globalAfter.map { it.id to it.isEnabled })
    }

    @Test
    fun `older save cannot overwrite newer profile state`() {
        awaitResolved(SmartProtectionProfile.BALANCED)
        vm.setFamilyEnabledProviders(
            setOf(FamilyProviderRegistry.GOOGLE_SEARCH_ID)
        )

        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val delayedDao = object : FamilyPolicyDao by db.familyPolicyDao() {
            override suspend fun upsertPolicy(policy: FamilyPolicyEntity) {
                gate.await()
                db.familyPolicyDao().upsertPolicy(policy)
            }
        }
        vm.familyPolicyRepository = FamilyPolicyRepository(delayedDao)

        vm.saveFamilyPolicy()
        assertTrue(
            waitFor {
                vm.familyProtectionState.value.isSaving
            }
        )

        // switch to a different profile while the old save is suspended
        switchProfile(SmartProtectionProfile.GAMING_MODE)
        runBlocking { FirewallPreferences(app).setSmartProtectionProfile(SmartProtectionProfile.GAMING_MODE) }
        // trigger reload by re-creating vm? Instead rely on vm observing profile changes via preferences.
        // Wait for active profile to change
        assertTrue(
            waitFor {
                vm.familyProtectionState.value.activeProfileId == SmartProtectionProfile.GAMING_MODE.name
            }
        )

        val strictStateBefore = vm.familyProtectionState.value

        gate.complete(Unit)
        assertTrue(
            waitFor {
                !vm.familyProtectionState.value.isSaving
            }
        )

        val strictStateAfter = vm.familyProtectionState.value
        assertEquals(strictStateBefore.activeProfileId, strictStateAfter.activeProfileId)
        assertEquals(strictStateBefore.resolvedPolicy, strictStateAfter.resolvedPolicy)
        assertEquals(strictStateBefore.draftPolicy, strictStateAfter.draftPolicy)
        assertEquals(false, strictStateAfter.isSaving)
    }

    @Test
    fun `immediate safe search does not flush pending provider draft`() {
        awaitResolved(SmartProtectionProfile.BALANCED)
        val defaultProviders = vm.familyProtectionState.value.resolvedPolicy!!.activeProviderIds

        vm.setFamilyEnabledProviders(setOf(FamilyProviderRegistry.BRAVE_SEARCH_ID))
        assertNotNull(vm.familyProtectionState.value.draftPolicy)

        vm.setFamilySafeSearchMode(SafeSearchMode.STRICT)
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                state.resolvedPolicy?.safeSearchMode == SafeSearchMode.STRICT &&
                    !state.isSaving && state.errorMessage == null
            }
        )

        // Provider change remains an unsaved draft.
        assertNotNull(vm.familyProtectionState.value.draftPolicy)
        assertEquals(
            setOf(FamilyProviderRegistry.BRAVE_SEARCH_ID),
            vm.familyProtectionState.value.draftPolicy!!.enabledProviderIds
        )
        // Persisted policy has Safe Search but not the provider change.
        val stored = runBlocking {
            FamilyPolicyRepository(db.familyPolicyDao())
                .getPolicy(SmartProtectionProfile.BALANCED.name)
        }
        assertNotNull(stored)
        assertEquals(SafeSearchMode.STRICT, stored?.safeSearchMode)
        assertEquals(defaultProviders, stored?.enabledProviderIds)

        vm.discardFamilyPolicyDraft()
        assertNull(vm.familyProtectionState.value.draftPolicy)
        assertEquals(
            SafeSearchMode.STRICT,
            vm.familyProtectionState.value.resolvedPolicy?.safeSearchMode
        )
    }

    @Test
    fun `immediate safe search does not flush pending exception draft`() {
        awaitResolved(SmartProtectionProfile.BALANCED)

        vm.setFamilyPolicyExceptions(
            FamilyPolicyExceptions(allowedDomains = setOf("example.com"))
        )
        assertNotNull(vm.familyProtectionState.value.draftPolicy)

        vm.setFamilySafeSearchMode(SafeSearchMode.STRICT)
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                state.resolvedPolicy?.safeSearchMode == SafeSearchMode.STRICT &&
                    !state.isSaving && state.errorMessage == null
            }
        )

        assertNotNull(vm.familyProtectionState.value.draftPolicy)
        assertEquals(
            setOf("example.com"),
            vm.familyProtectionState.value.draftPolicy!!.exceptions.allowedDomains
        )
        val stored = runBlocking {
            FamilyPolicyRepository(db.familyPolicyDao())
                .getPolicy(SmartProtectionProfile.BALANCED.name)
        }
        assertNotNull(stored)
        assertEquals(SafeSearchMode.STRICT, stored?.safeSearchMode)
        assertTrue(stored?.exceptions?.allowedDomains?.isEmpty() == true)

        vm.discardFamilyPolicyDraft()
        assertNull(vm.familyProtectionState.value.draftPolicy)
        assertEquals(
            SafeSearchMode.STRICT,
            vm.familyProtectionState.value.resolvedPolicy?.safeSearchMode
        )
    }

    @Test
    fun `immediate setting cancellation rolls back to persisted state`() {
        awaitResolved(SmartProtectionProfile.BALANCED)
        vm.familyPolicyRepository = FamilyPolicyRepository(
            CancellingSaveDao(db.familyPolicyDao())
        )
        vm.setFamilySafeSearchMode(SafeSearchMode.STRICT)
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                !state.isSaving
            }
        )
        assertEquals(
            SafeSearchMode.OFF,
            vm.familyProtectionState.value.resolvedPolicy?.safeSearchMode
        )
        assertNull(vm.familyProtectionState.value.draftPolicy)
    }

    @Test
    fun `immediate setting failure rolls back to persisted state`() {
        val initial = awaitResolved(SmartProtectionProfile.BALANCED)
        vm.familyPolicyRepository = FamilyPolicyRepository(
            FailingSaveDao(db.familyPolicyDao())
        )
        vm.setFamilySafeSearchMode(SafeSearchMode.STRICT)
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                !state.isSaving && state.errorMessage != null
            }
        )
        assertEquals(
            initial.resolvedPolicy?.safeSearchMode,
            vm.familyProtectionState.value.resolvedPolicy?.safeSearchMode
        )
        assertNull(vm.familyProtectionState.value.draftPolicy)
    }

    @Test
    fun `adult content filtering rejects empty list`() {
        awaitResolved(SmartProtectionProfile.BALANCED)
        vm.setFamilyAdultContentFiltering(
            AdultContentFilteringConfig(
                isEnabled = true,
                mode = AdultContentFilterMode.FILTER,
                filterListIds = emptySet()
            )
        )
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                !state.isSaving && state.errorMessage != null
            }
        )
        assertEquals(
            AdultContentFilterMode.OFF,
            vm.familyProtectionState.value.resolvedPolicy?.adultContentFiltering?.mode
        )
    }

    @Test
    fun `simple only changes keep global save bar hidden`() {
        awaitResolved(SmartProtectionProfile.BALANCED)
        vm.setFamilySafeSearchMode(SafeSearchMode.STRICT)
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                state.resolvedPolicy?.safeSearchMode == SafeSearchMode.STRICT &&
                    !state.isSaving && state.errorMessage == null
            }
        )
        assertNull(vm.familyProtectionState.value.draftPolicy)
    }

    @Test
    fun `draft save after immediate setting preserves immediate change`() {
        awaitResolved(SmartProtectionProfile.BALANCED)
        vm.setFamilySafeSearchMode(SafeSearchMode.STRICT)
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                state.resolvedPolicy?.safeSearchMode == SafeSearchMode.STRICT &&
                    !state.isSaving && state.errorMessage == null
            }
        )
        vm.setFamilyEnabledProviders(
            setOf(FamilyProviderRegistry.BRAVE_SEARCH_ID)
        )
        vm.saveFamilyPolicy()
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                state.draftPolicy == null && !state.isSaving && state.errorMessage == null
            }
        )
        val stored = runBlocking {
            FamilyPolicyRepository(db.familyPolicyDao())
                .getPolicy(SmartProtectionProfile.BALANCED.name)
        }
        assertNotNull(stored)
        assertEquals(SafeSearchMode.STRICT, stored?.safeSearchMode)
        assertEquals(
            setOf(FamilyProviderRegistry.BRAVE_SEARCH_ID),
            stored?.enabledProviderIds
        )
    }

    @Test
    fun `draft discard after immediate setting preserves immediate change`() {
        awaitResolved(SmartProtectionProfile.BALANCED)
        vm.setFamilySafeSearchMode(SafeSearchMode.STRICT)
        assertTrue(
            waitFor {
                val state = vm.familyProtectionState.value
                state.resolvedPolicy?.safeSearchMode == SafeSearchMode.STRICT &&
                    !state.isSaving && state.errorMessage == null
            }
        )
        vm.setFamilyEnabledProviders(
            setOf(FamilyProviderRegistry.BRAVE_SEARCH_ID)
        )
        vm.discardFamilyPolicyDraft()
        assertNull(vm.familyProtectionState.value.draftPolicy)
        assertEquals(
            SafeSearchMode.STRICT,
            vm.familyProtectionState.value.resolvedPolicy?.safeSearchMode
        )
    }

    private class CancellingSaveDao(
        private val delegate: FamilyPolicyDao
    ) : FamilyPolicyDao by delegate {
        override suspend fun upsertPolicy(policy: FamilyPolicyEntity) {
            throw kotlinx.coroutines.CancellationException("forced cancellation")
        }
    }

    private class FailingSaveDao(
        private val delegate: FamilyPolicyDao
    ) : FamilyPolicyDao by delegate {
        override suspend fun upsertPolicy(policy: FamilyPolicyEntity) {
            throw IllegalStateException("forced family policy failure")
        }
    }

    private class FailingObserveDao(
        private val delegate: FamilyPolicyDao
    ) : FamilyPolicyDao by delegate {
        override fun observePolicy(profileId: String): Flow<FamilyPolicyEntity?> = flow {
            throw IllegalStateException("forced family policy read failure")
        }
    }
}
