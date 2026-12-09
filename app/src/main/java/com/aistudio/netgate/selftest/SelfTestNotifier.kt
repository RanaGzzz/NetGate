package com.aistudio.netgate.selftest

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.aistudio.netgate.MainActivity
import com.aistudio.netgate.R

object SelfTestNotifier {

    const val CHANNEL_ID = "selftest_schedule"
    const val NOTIFICATION_ID = 7301

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.selftest_schedule_channel_name),
            NotificationManager.IMPORTANCE_LOW
        )
        runCatching { manager.createNotificationChannel(channel) }
    }

    fun shouldNotify(failedCount: Int): Boolean = failedCount > 0

    fun buildBody(failedCount: Int, failedNames: List<String>): String {
        // Only counts and synthetic check names are used; details are never included.
        return failedNames.joinToString(", ").ifBlank { "" }
    }

    fun buildNotificationTitle(context: Context): String =
        context.getString(R.string.selftest_schedule_failed_title)

    fun buildNotificationBody(context: Context, failed: List<TestResult>): String {
        val failedIds = failed.map { it.id }
        return context.getString(R.string.selftest_schedule_failed_body, failed.size) +
            "\n" + buildBody(failed.size, failedIds)
    }

    fun notifyIfNeeded(context: Context, failed: List<TestResult>) {
        notifyIfNeeded(context, failed.size, failed.map { it.id })
    }

    fun notifyIfNeeded(context: Context, failedCount: Int, failedNames: List<String>) {
        if (!shouldNotify(failedCount)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = buildNotificationTitle(context)
        val body = context.getString(
            R.string.selftest_schedule_failed_body,
            failedCount
        ) + "\n" + buildBody(failedCount, failedNames)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }
}
