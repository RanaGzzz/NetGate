package com.aistudio.netgate

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.repository.FirewallRepository
import com.aistudio.netgate.service.AdBlockFilterEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdFilterCatalogTest {

    private lateinit var context: Context
    private lateinit var database: NetGateDatabase
    private lateinit var preferences: FirewallPreferences
    private lateinit var repository: FirewallRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, NetGateDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = FirewallPreferences(context)
        repository = FirewallRepository(
            context = context,
            ruleDao = database.appNetworkRuleDao(),
            trafficUsageDao = database.appTrafficUsageDao(),
            websiteRuleDao = database.websiteRuleDao(),
            appTimerDao = database.appTimerDao(),
            adFilterListDao = database.adFilterListDao(),
            connectionHistoryDao = database.connectionHistoryDao(),
            preferences = preferences
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun catalogHasUniqueStableIdsAndMetadata() {
        val lists = AdBlockFilterEngine.DEFAULT_AD_FILTER_LISTS
        assertEquals(22, lists.size)
        assertEquals(lists.size, lists.map { it.id }.distinct().size)
        for (list in lists) {
            assertTrue(list.id.isNotBlank())
            assertTrue(list.title.isNotBlank())
            assertTrue(list.description.isNotBlank())
            assertTrue(list.category.isNotBlank())
            assertTrue(list.sourceUrl.startsWith("https://"))
        }
        val adultList = lists.first { it.id == "netapi_adult_strict" }
        assertEquals("NetAPI Adult Strict", adultList.title)
        assertEquals("Adult", adultList.category)
        assertFalse(adultList.isEnabled)
        assertTrue(adultList.description.contains("CC BY 4.0"))
    }

    @Test
    fun balancedDefaultsEnableEightLists() {
        val ids = AdBlockFilterEngine.DEFAULT_AD_FILTER_LISTS.map { it.id }
        val balanced = AdBlockFilterEngine.enabledListIdsForProfile(
            SmartProtectionProfile.BALANCED,
            ids
        )
        assertEquals(8, balanced.size)
        assertTrue(balanced.contains("oisd_big"))
        assertTrue(balanced.contains("adguard_dns"))
        assertFalse("Adult list is opt-in for Family Protection only", balanced.contains("netapi_adult_strict"))
    }

    @Test
    fun independentListTogglePersists() = runTest {
        repository.ensureDefaultAdFilterListsSeeded()
        repository.toggleAdFilterList("oisd_big", false)
        val seeded = repository.adFilterListsFlow.first().associateBy { it.id }
        assertFalse(seeded["oisd_big"]!!.isEnabled)
    }

    @Test
    fun profileSelectionChangesEnabledSet() = runTest {
        repository.ensureDefaultAdFilterListsSeeded()
        repository.applySmartProtectionProfile(SmartProtectionProfile.MAXIMUM_PROTECTION)
        val lists = repository.adFilterListsFlow.first().associateBy { it.id }
        assertEquals(22, lists.size)
        assertTrue(lists.values.all { it.isEnabled })
        assertTrue(lists["netapi_adult_strict"]!!.isEnabled)
        assertEquals(SmartProtectionProfile.MAXIMUM_PROTECTION, preferences.preferencesFlow.first().smartProtectionProfile)
    }

    @Test
    fun disablingListRemovesItFromSnapshot() = runTest {
        repository.ensureDefaultAdFilterListsSeeded()
        AdBlockFilterEngine.writeCompressedCache(context, "oisd_big", listOf("toggle-ad.example.com"))
        repository.warmAdBlockMatcherAsync()
        val before = AdBlockFilterEngine.currentMatcherSnapshot()
        assertNotNull(before)
        assertTrue(before!!.isBlockedByAdFilter("toggle-ad.example.com"))

        repository.toggleAdFilterList("oisd_big", false)

        val after = AdBlockFilterEngine.currentMatcherSnapshot()
        assertNotNull(after)
        assertFalse(after!!.isBlockedByAdFilter("toggle-ad.example.com"))
    }

    @Test
    fun reenablingListIncludesItInSnapshot() = runTest {
        repository.ensureDefaultAdFilterListsSeeded()
        repository.toggleAdFilterList("oisd_big", false)
        AdBlockFilterEngine.writeCompressedCache(context, "oisd_big", listOf("reenable-ad.example.com"))
        repository.toggleAdFilterList("oisd_big", true)

        val snapshot = AdBlockFilterEngine.currentMatcherSnapshot()
        assertNotNull(snapshot)
        assertTrue(snapshot!!.isBlockedByAdFilter("reenable-ad.example.com"))
    }

    @Test
    fun toggleUnderBuildLockRetainsPreviousSnapshot() = runTest {
        repository.ensureDefaultAdFilterListsSeeded()
        AdBlockFilterEngine.writeCompressedCache(context, "oisd_big", listOf("lock-ad.example.com"))
        repository.warmAdBlockMatcherAsync()
        val before = AdBlockFilterEngine.currentMatcherSnapshot()
        assertNotNull(before)

        val lockHeld = CountDownLatch(1)
        val release = CountDownLatch(1)
        val holder = Thread {
            AdBlockFilterEngine.buildLock.lock()
            lockHeld.countDown()
            release.await(10, TimeUnit.SECONDS)
            AdBlockFilterEngine.buildLock.unlock()
        }
        holder.start()
        assertTrue(lockHeld.await(10, TimeUnit.SECONDS))
        try {
            repository.toggleAdFilterList("oisd_big", false)
            assertSame(before, AdBlockFilterEngine.currentMatcherSnapshot())
        } finally {
            release.countDown()
            holder.join(10_000)
        }
    }

    @Test
    fun profileIsolationPreservesManualToggleAfterReseed() = runTest {
        repository.ensureDefaultAdFilterListsSeeded()
        repository.toggleAdFilterList("oisd_big", false)
        repository.ensureDefaultAdFilterListsSeeded()
        val list = repository.adFilterListsFlow.first().first { it.id == "oisd_big" }
        assertFalse(list.isEnabled)
    }

    @Test
    fun balancedProfileRestoresDefaultEnablement() = runTest {
        repository.ensureDefaultAdFilterListsSeeded()
        repository.applySmartProtectionProfile(SmartProtectionProfile.BALANCED)
        val lists = repository.adFilterListsFlow.first().associateBy { it.id }
        assertTrue(lists["oisd_big"]!!.isEnabled)
        assertFalse(lists["stevenblack"]!!.isEnabled)
    }
}
