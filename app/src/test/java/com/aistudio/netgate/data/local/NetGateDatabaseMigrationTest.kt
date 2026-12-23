package com.aistudio.netgate.data.local

import androidx.room.migration.Migration
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateDatabaseMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        NetGateDatabase::class.java
    )

    @Test
    fun `migration 1 to 2`() = migrate(1, 2, NetGateDatabase.MIGRATION_1_2)

    @Test
    fun `migration 2 to 3`() = migrate(2, 3, NetGateDatabase.MIGRATION_2_3)

    @Test
    fun `migration 3 to 4`() = migrate(3, 4, NetGateDatabase.MIGRATION_3_4)

    @Test
    fun `migration 4 to 5`() = migrate(4, 5, NetGateDatabase.MIGRATION_4_5)

    @Test
    fun `migration 5 to 6`() = migrate(5, 6, NetGateDatabase.MIGRATION_5_6)

    @Test
    fun `migration 6 to 7`() = migrate(6, 7, NetGateDatabase.MIGRATION_6_7)

    @Test
    fun `migration 7 to 8`() = migrate(7, 8, NetGateDatabase.MIGRATION_7_8)

    @Test
    fun `migration 8 to 9`() = migrate(8, 9, NetGateDatabase.MIGRATION_8_9)

    @Test
    fun `migration 9 to 10`() = migrate(9, 10, NetGateDatabase.MIGRATION_9_10)

    @Test
    fun `migration 10 to 11`() = migrate(10, 11, NetGateDatabase.MIGRATION_10_11)

    @Test
    fun `migration 11 to 12`() = migrate(11, 12, NetGateDatabase.MIGRATION_11_12)

    @Test
    fun `migration 12 to 13`() = migrate(12, 13, NetGateDatabase.MIGRATION_12_13)

    @Test
    fun `migration 13 to 14`() = migrate(13, 14, NetGateDatabase.MIGRATION_13_14)

    @Test
    fun `migration 11 to 12 preserves filter list settings and defaults`() {
        val db = helper.createDatabase(TEST_DB, 11)
        db.execSQL(
            "INSERT INTO ad_filter_lists (id,title,description,sourceUrl,category,isEnabled,domainCount,lastSyncedAt) " +
                "VALUES ('oisd_big','OISD Big','desc','https://example.com','Ads',1,42,12345)"
        )
        db.close()
        val migrated = helper.runMigrationsAndValidate(TEST_DB, 12, true, NetGateDatabase.MIGRATION_11_12)
        migrated.query(
            "SELECT id,title,isEnabled,domainCount,lastSyncedAt,status,lastRefreshAttemptAt,lastRefreshError,retryCount,nextRetryAtMs,lastBackoffMs " +
                "FROM ad_filter_lists WHERE id='oisd_big'"
        ).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("oisd_big", c.getString(0))
            assertEquals("OISD Big", c.getString(1))
            assertEquals(1, c.getInt(2))
            assertEquals(42, c.getInt(3))
            assertEquals(12345L, c.getLong(4))
            assertEquals("UNAVAILABLE", c.getString(5))
            assertEquals(0L, c.getLong(6))
            assertTrue(c.isNull(7))
            assertEquals(0, c.getInt(8))
            assertEquals(0L, c.getLong(9))
            assertEquals(0L, c.getLong(10))
        }
        migrated.execSQL("UPDATE ad_filter_lists SET retryCount=2 WHERE id='oisd_big'")
        migrated.query("SELECT retryCount FROM ad_filter_lists WHERE id='oisd_big'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(2, c.getInt(0))
        }
        migrated.close()
    }

    @Test
    fun `migration 1 to 11`() {
        helper.createDatabase(TEST_DB, 1).close()
        helper.runMigrationsAndValidate(TEST_DB, 11, true, *ALL_MIGRATIONS.dropLast(1).toTypedArray()).close()
    }

    @Test
    fun `migration 1 to 13`() {
        helper.createDatabase(TEST_DB, 1).close()
        helper.runMigrationsAndValidate(TEST_DB, 13, true, *ALL_MIGRATIONS.dropLast(1).toTypedArray()).close()
    }

    @Test
    fun `migration 13 to 14 preserves existing rows and seeds profile defaults`() {
        val db = helper.createDatabase(TEST_DB, 13)
        db.execSQL(
            "INSERT INTO ad_custom_rules " +
                "(id,ruleType,domain,appPackage,isEnabled,profileId,createdAt,updatedAt) " +
                "VALUES ('rule-1','BLOCK','ads.example.com',NULL,1,'BALANCED',100,100)"
        )
        db.close()

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            14,
            true,
            NetGateDatabase.MIGRATION_13_14
        )
        migrated.query("SELECT COUNT(*) FROM family_protection_policies").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(5, c.getInt(0))
        }
        migrated.query(
            "SELECT schemaVersion,policyVersion,safeSearchEnabled,safeSearchMode," +
                "youtubeRestrictionMode,adultContentFilteringEnabled,enabledProviderIdsCsv " +
                "FROM family_protection_policies WHERE profileId='FAMILY_SAFE'"
        ).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
            assertEquals(1, c.getInt(1))
            assertEquals(1, c.getInt(2))
            assertEquals("STRICT", c.getString(3))
            assertEquals("MODERATE", c.getString(4))
            assertEquals(0, c.getInt(5))
            assertEquals("bing,duckduckgo,google_search,youtube", c.getString(6))
        }
        migrated.query(
            "SELECT safeSearchEnabled,safeSearchMode,youtubeRestrictionMode " +
                "FROM family_protection_policies WHERE profileId='BALANCED'"
        ).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
            assertEquals("OFF", c.getString(1))
            assertEquals("OFF", c.getString(2))
        }
        migrated.query(
            "SELECT id,domain,profileId FROM ad_custom_rules WHERE id='rule-1'"
        ).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("rule-1", c.getString(0))
            assertEquals("ads.example.com", c.getString(1))
            assertEquals("BALANCED", c.getString(2))
        }
        migrated.close()
    }

    @Test
    fun `migration 1 to 14`() {
        helper.createDatabase(TEST_DB, 1).close()
        helper.runMigrationsAndValidate(TEST_DB, 14, true, *ALL_MIGRATIONS).close()
    }

    private fun migrate(fromVersion: Int, toVersion: Int, vararg migrations: Migration) {
        helper.createDatabase(TEST_DB, fromVersion).close()
        helper.runMigrationsAndValidate(TEST_DB, toVersion, true, *migrations).close()
    }

    private companion object {
        const val TEST_DB = "migration-test"

        val ALL_MIGRATIONS = arrayOf(
            NetGateDatabase.MIGRATION_1_2,
            NetGateDatabase.MIGRATION_2_3,
            NetGateDatabase.MIGRATION_3_4,
            NetGateDatabase.MIGRATION_4_5,
            NetGateDatabase.MIGRATION_5_6,
            NetGateDatabase.MIGRATION_6_7,
            NetGateDatabase.MIGRATION_7_8,
            NetGateDatabase.MIGRATION_8_9,
            NetGateDatabase.MIGRATION_9_10,
            NetGateDatabase.MIGRATION_10_11,
            NetGateDatabase.MIGRATION_11_12,
            NetGateDatabase.MIGRATION_12_13,
            NetGateDatabase.MIGRATION_13_14
        )
    }
}
