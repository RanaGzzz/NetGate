package com.aistudio.netgate.data.local

import androidx.room.migration.Migration
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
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
    fun `migration 1 to 11`() {
        helper.createDatabase(TEST_DB, 1).close()
        helper.runMigrationsAndValidate(TEST_DB, 11, true, *ALL_MIGRATIONS).close()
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
            NetGateDatabase.MIGRATION_10_11
        )
    }
}
