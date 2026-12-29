package com.aistudio.netgate

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdCustomRuleDao
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleType
import com.aistudio.netgate.data.local.AdCustomRuleValidator
import com.aistudio.netgate.data.local.NetGateDatabase
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class AdCustomRulePersistenceTest {

    private lateinit var context: Context
    private lateinit var database: NetGateDatabase
    private lateinit var dao: AdCustomRuleDao

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, NetGateDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.adCustomRuleDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `validator normalizes domains and rejects invalid input`() {
        val valid = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.BLOCK,
            domainRaw = "HTTPS://Ads.Example.com/path?q=1"
        )
        assertTrue(valid.isSuccess)
        assertEquals("ads.example.com", valid.getOrThrow().domain)
        assertEquals(AdCustomRuleType.BLOCK, valid.getOrThrow().ruleType)

        val invalid = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.BLOCK,
            domainRaw = "not a domain"
        )
        assertTrue(invalid.isFailure)

        val missing = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.ALLOW
        )
        assertTrue(missing.isFailure)

        val badType = AdCustomRuleValidator.validate(
            ruleType = "MAYBE",
            domainRaw = "example.com"
        )
        assertTrue(badType.isFailure)
    }

    @Test
    fun `validator accepts app package rules`() {
        val result = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.ALLOW,
            appPackageRaw = " com.Example.App "
        )
        assertTrue(result.isSuccess)
        assertEquals("com.Example.App", result.getOrThrow().appPackage)
    }

    @Test
    fun `rules persist and can be read back`() = runTest {
        val rule = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.BLOCK,
            domainRaw = "tracker.example.com",
            profileId = "profile-a"
        ).getOrThrow()

        dao.upsertRule(rule)
        val stored = dao.getRuleById(rule.id)
        assertNotNull(stored)
        assertEquals(rule.domain, stored?.domain)
        assertEquals(rule.ruleType, stored?.ruleType)
        assertEquals("profile-a", stored?.profileId)
        assertTrue(stored?.isEnabled == true)

        dao.setRuleEnabled(rule.id, false)
        assertFalse(dao.getRuleById(rule.id)?.isEnabled == true)

        dao.deleteRule(rule.id)
        assertNull(dao.getRuleById(rule.id))
    }

    @Test
    fun `rules are isolated by profile`() = runTest {
        val first = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.BLOCK,
            domainRaw = "ads.example.com",
            profileId = "profile-a"
        ).getOrThrow()
        val second = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.ALLOW,
            domainRaw = "safe.example.com",
            profileId = "profile-b"
        ).getOrThrow()

        dao.upsertRules(listOf(first, second))

        val profileARules = dao.getRulesForProfileOnce("profile-a")
        val profileBRules = dao.getRulesForProfileOnce("profile-b")
        assertEquals(1, profileARules.size)
        assertEquals(1, profileBRules.size)
        assertEquals("ads.example.com", profileARules.first().domain)
        assertEquals("safe.example.com", profileBRules.first().domain)

        dao.deleteRulesForProfile("profile-a")
        assertEquals(0, dao.getRulesForProfileOnce("profile-a").size)
        assertEquals(1, dao.getRulesForProfileOnce("profile-b").size)
    }

    @Test
    fun `app-package-only rule persists and can be read back`() = runTest {
        val rule = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.ALLOW,
            appPackageRaw = "com.example.app",
            profileId = "profile-a"
        ).getOrThrow()

        dao.upsertRule(rule)
        val stored = dao.getRuleById(rule.id)
        assertNotNull(stored)
        assertEquals(null, stored?.domain)
        assertEquals("com.example.app", stored?.appPackage)
        assertEquals(rule.ruleType, stored?.ruleType)
        assertEquals("profile-a", stored?.profileId)

        dao.deleteRule(rule.id)
        assertNull(dao.getRuleById(rule.id))
    }

    @Test
    fun `upsert replaces an existing rule`() = runTest {
        val original = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.BLOCK,
            domainRaw = "example.com"
        ).getOrThrow()
        dao.upsertRule(original)

        val updated = original.copy(isEnabled = false, updatedAt = original.updatedAt + 1)
        dao.upsertRule(updated)

        val stored = dao.getRuleById(original.id)
        assertNotNull(stored)
        assertFalse(stored?.isEnabled == true)
    }
}
