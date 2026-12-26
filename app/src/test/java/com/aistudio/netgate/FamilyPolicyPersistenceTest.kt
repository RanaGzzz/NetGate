package com.aistudio.netgate

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.FamilyPolicyDao
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyPolicyValidator
import com.aistudio.netgate.data.model.FamilyProtectionPolicy
import com.aistudio.netgate.data.model.FamilyProviderRegistry
import com.aistudio.netgate.data.model.SafeSearchMode
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.data.repository.FamilyPolicyRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FamilyPolicyPersistenceTest {

    private lateinit var context: Context
    private lateinit var database: NetGateDatabase
    private lateinit var dao: FamilyPolicyDao
    private lateinit var repository: FamilyPolicyRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, NetGateDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.familyPolicyDao()
        repository = FamilyPolicyRepository(dao)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `policy persists and reads back`() = runTest {
        val policy = FamilyPolicyValidator.validate(
            FamilyProtectionPolicy(
                profileId = SmartProtectionProfile.FAMILY_SAFE.name,
                policyVersion = 2,
                safeSearchEnabled = true,
                safeSearchMode = SafeSearchMode.STRICT,
                youtubeRestrictionMode = YouTubeRestrictedMode.STRICT,
                adultContentFiltering = AdultContentFilteringConfig(
                    isEnabled = true,
                    mode = AdultContentFilterMode.FILTER,
                    filterListIds = setOf("netapi_adult_strict")
                ),
                enabledProviderIds = setOf(
                    FamilyProviderRegistry.GOOGLE_SEARCH_ID,
                    FamilyProviderRegistry.YOUTUBE_ID
                ),
                exceptions = FamilyPolicyExceptions(
                    excludedProviderIds = setOf(FamilyProviderRegistry.PIXABAY_ID),
                    allowedDomains = setOf("safe.example.com")
                )
            )
        ).getOrThrow()

        val saved = repository.savePolicy(policy).getOrThrow()
        assertEquals(policy, saved)

        val stored = repository.getPolicy(SmartProtectionProfile.FAMILY_SAFE.name)
        assertNotNull(stored)
        assertEquals(policy, stored)
        assertEquals(policy, repository.observePolicy(SmartProtectionProfile.FAMILY_SAFE.name).first())

        val entity = dao.getPolicy(SmartProtectionProfile.FAMILY_SAFE.name)
        assertEquals(2, entity?.policyVersion)
        assertEquals("netapi_adult_strict", entity?.adultContentFilterListIdsCsv)
    }

    @Test
    fun `policies are isolated by stable profile ID`() = runTest {
        val balanced = FamilyPolicyValidator.defaultPolicy(SmartProtectionProfile.BALANCED.name).getOrThrow()
        val maximum = FamilyProtectionPolicy(
            profileId = SmartProtectionProfile.MAXIMUM_PROTECTION.name,
            safeSearchEnabled = true,
            safeSearchMode = SafeSearchMode.STRICT,
            youtubeRestrictionMode = YouTubeRestrictedMode.STRICT,
            enabledProviderIds = setOf(FamilyProviderRegistry.GOOGLE_SEARCH_ID)
        )
        repository.savePolicy(balanced).getOrThrow()
        repository.savePolicy(maximum).getOrThrow()

        assertEquals(balanced, repository.getPolicy(SmartProtectionProfile.BALANCED.name))
        assertEquals(maximum, repository.getPolicy(SmartProtectionProfile.MAXIMUM_PROTECTION.name))
        assertNull(repository.getPolicy(SmartProtectionProfile.GAMING_MODE.name))

        val all = repository.observeAllPolicies().first()
        assertEquals(listOf(SmartProtectionProfile.BALANCED.name, SmartProtectionProfile.MAXIMUM_PROTECTION.name),
            all.map { it.profileId })
        assertEquals(2, all.size)

        repository.deletePolicy(SmartProtectionProfile.BALANCED.name)
        assertNull(repository.getPolicy(SmartProtectionProfile.BALANCED.name))
        assertEquals(maximum, repository.getPolicy(SmartProtectionProfile.MAXIMUM_PROTECTION.name))
    }

    @Test
    fun `missing policy falls back to deterministic profile defaults`() = runTest {
        assertNull(repository.getPolicy(SmartProtectionProfile.BALANCED.name))

        val balanced = repository.getPolicyOrDefault(SmartProtectionProfile.BALANCED.name).getOrThrow()
        assertEquals(SafeSearchMode.OFF, balanced.safeSearchMode)
        assertEquals(YouTubeRestrictedMode.OFF, balanced.youtubeRestrictionMode)
        assertEquals(FamilyProviderRegistry.DEFAULT_ENABLED_PROVIDER_IDS, balanced.enabledProviderIds)

        val family = repository.getPolicyOrDefault(SmartProtectionProfile.FAMILY_SAFE.name).getOrThrow()
        assertTrue(family.safeSearchEnabled)
        assertEquals(SafeSearchMode.STRICT, family.safeSearchMode)
        assertEquals(YouTubeRestrictedMode.MODERATE, family.youtubeRestrictionMode)

        assertTrue(repository.getPolicyOrDefault("not_a_profile").isFailure)
    }

    @Test
    fun `invalid policies are rejected without changing stored data`() = runTest {
        val original = FamilyPolicyValidator.defaultPolicy(SmartProtectionProfile.BALANCED.name).getOrThrow()
        repository.savePolicy(original).getOrThrow()

        val invalid = original.copy(profileId = "custom")
        assertTrue(repository.savePolicy(invalid).isFailure)
        assertEquals(original, repository.getPolicy(SmartProtectionProfile.BALANCED.name))

        val invalidProvider = original.copy(enabledProviderIds = setOf("unknown_provider"))
        assertTrue(repository.savePolicy(invalidProvider).isFailure)
        assertEquals(original, repository.getPolicy(SmartProtectionProfile.BALANCED.name))
    }

    @Test
    fun `database exposes family policy dao`() {
        assertNotNull(database.familyPolicyDao())
    }
}
