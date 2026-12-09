package com.aistudio.netgate.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AppTrafficHistoryEntity
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.model.AppUsageToday
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppUsageTodayFlowTest {

    @Test
    fun `maps today rx plus tx per package`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, NetGateDatabase::class.java).build()
        val repo = FirewallRepository(
            context = context,
            ruleDao = db.appNetworkRuleDao(),
            trafficUsageDao = db.appTrafficUsageDao(),
            websiteRuleDao = db.websiteRuleDao(),
            appTimerDao = db.appTimerDao(),
            adFilterListDao = db.adFilterListDao(),
            connectionHistoryDao = db.connectionHistoryDao(),
            preferences = com.aistudio.netgate.data.local.FirewallPreferences(context)
        )

        val epochDay = 12345L
        db.appTrafficUsageDao().upsertHistoryEntries(
            listOf(
                AppTrafficHistoryEntity(
                    dateEpochDay = epochDay,
                    packageName = "com.example.app",
                    wifiRxBytes = 10L,
                    wifiTxBytes = 20L,
                    mobileRxBytes = 5L,
                    mobileTxBytes = 15L,
                    recordedAt = System.currentTimeMillis()
                )
            )
        )

        val result = repo.appUsageTodayFlow(epochDay).first()
        assertEquals(AppUsageToday(wifiBytes = 30L, mobileBytes = 20L), result["com.example.app"])
        db.close()
    }
}
