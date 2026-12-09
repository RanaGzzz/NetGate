package com.aistudio.netgate.selftest

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SelfTestNotificationDeciderTest {

    @Test
    fun `notifies only when failures exist and text excludes details`() {
        assertTrue(SelfTestNotifier.shouldNotify(1))
        assertFalse(SelfTestNotifier.shouldNotify(0))

        // Check details that must never reach the notification text.
        val sensitiveDetails = "192.168.1.5 example.com com.other.app"
        val body = SelfTestNotifier.buildBody(
            failedCount = 1,
            failedNames = listOf("dns-parse-v4")
        )
        assertFalse(body.contains("192.168.1.5"))
        assertFalse(body.contains("example.com"))
        assertFalse(body.contains("com.other.app"))
        // The sensitive text from details is not the notification text.
        assertFalse(body.contains(sensitiveDetails))
    }

    @Test
    fun `notification title and body exclude sensitive check details`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sensitive = listOf(
            "192.168.1.5", "fe80::1", "aa:bb:cc:dd:ee:ff",
            "HomeWifi", "com.other.app", "example.com"
        )
        val joined = sensitive.joinToString(" ")
        val results = listOf(
            TestResult(
                id = "synthetic-check-1",
                group = "group",
                name = joined,
                status = TestStatus.FAIL,
                durationMs = 1L,
                message = joined,
                detail = joined
            )
        )
        val title = SelfTestNotifier.buildNotificationTitle(context)
        val body = SelfTestNotifier.buildNotificationBody(context, results)
        sensitive.forEach { value ->
            assertFalse("title leaked $value", title.contains(value))
            assertFalse("body leaked $value", body.contains(value))
        }
    }

    @Test
    fun `notification title and body exclude sensitive details for multiple failures`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sensitive = listOf(
            "192.168.1.5", "fe80::1", "aa:bb:cc:dd:ee:ff",
            "HomeWifi", "com.other.app", "example.com"
        )
        val joined = sensitive.joinToString(" ")
        val results = listOf(
            TestResult(
                id = "synthetic-check-1",
                group = "group",
                name = joined,
                status = TestStatus.FAIL,
                durationMs = 1L,
                message = joined,
                detail = joined
            ),
            TestResult(
                id = "synthetic-check-2",
                group = "group",
                name = joined,
                status = TestStatus.FAIL,
                durationMs = 2L,
                message = joined,
                detail = joined
            )
        )
        val title = SelfTestNotifier.buildNotificationTitle(context)
        val body = SelfTestNotifier.buildNotificationBody(context, results)
        sensitive.forEach { value ->
            assertFalse("title leaked $value", title.contains(value))
            assertFalse("body leaked $value", body.contains(value))
        }
    }
}
