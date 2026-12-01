package com.aistudio.netgate.service

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AppTimerEntity
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppTimerReceiverTest {

    private lateinit var context: Context
    private lateinit var alarmManager: AlarmManager

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val db = NetGateDatabase.getInstance(context)
        db.appTimerDao().clearAllTimers()
        db.appNetworkRuleDao().getAllRulesOnce().forEach { rule ->
            db.appNetworkRuleDao().deleteRule(rule.packageName)
        }
    }

    private fun scheduledAlarms() = shadowOf(alarmManager).scheduledAlarms

    @Test
    fun `boot reschedules a pending app timer alarm`() = runBlocking {
        val expiresAt = System.currentTimeMillis() + 60_000L
        NetGateDatabase.getInstance(context).appTimerDao().upsertTimer(
            AppTimerEntity(
                packageName = "com.example.app",
                blockWifiOnExpire = true,
                blockMobileDataOnExpire = false,
                durationMillis = 60_000L,
                expiresAtMillis = expiresAt
            )
        )

        AppTimerReceiver().rescheduleAfterSystemEvent(context)

        // Regression: AlarmManager drops pending alarms on reboot/update and nothing re-armed them,
        // so a timer created before the reboot never expired.
        val alarms = scheduledAlarms()
        assertEquals(1, alarms.size)
        assertEquals(expiresAt, alarms.first().triggerAtTime)
    }

    @Test
    fun `boot applies a timer that expired while the device was off`() = runBlocking {
        FirewallPreferences(context).setFirewallEnabled(false)
        val db = NetGateDatabase.getInstance(context)
        db.appTimerDao().upsertTimer(
            AppTimerEntity(
                packageName = "com.example.app",
                blockWifiOnExpire = true,
                blockMobileDataOnExpire = false,
                durationMillis = 1_000L,
                expiresAtMillis = System.currentTimeMillis() - 1_000L
            )
        )

        AppTimerReceiver().rescheduleAfterSystemEvent(context)

        val rule = db.appNetworkRuleDao().getAllRulesOnce()
            .first { it.packageName == "com.example.app" }
        assertTrue(rule.blockWifi)
        assertTrue(db.appTimerDao().getAllTimersOnce().isEmpty())
        assertTrue(scheduledAlarms().isEmpty())
    }

    @Test
    fun `scheduling the same timer twice keeps one alarm`() = runBlocking {
        val now = System.currentTimeMillis()
        val db = NetGateDatabase.getInstance(context)
        db.appTimerDao().upsertTimers(
            listOf(
                AppTimerEntity("com.example.one", true, false, 60_000L, now + 60_000L),
                AppTimerEntity("com.example.two", true, false, 120_000L, now + 120_000L)
            )
        )

        AppTimerScheduler.scheduleNextAlarm(context)
        AppTimerScheduler.scheduleNextAlarm(context)

        // Same action/request code, so a repeat schedule replaces the pending alarm instead of
        // queueing a second one that would deliver the same broadcast twice.
        assertEquals(1, scheduledAlarms().size)
    }

    @Test
    fun `boot and package replacement are declared for the timer receiver`() {
        val packageName = context.packageName
        listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED).forEach { action ->
            val matches = context.packageManager.queryBroadcastReceivers(
                Intent(action).setPackage(packageName),
                0
            )
            assertTrue(
                "$action is not routed to AppTimerReceiver",
                matches.any { it.activityInfo.name == AppTimerReceiver::class.java.name }
            )
        }
    }
}
