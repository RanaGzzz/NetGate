package com.aistudio.netgate

import android.app.Service
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.service.DpiBypassEngine
import com.aistudio.netgate.service.DpiStrategy
import com.aistudio.netgate.service.DpiTelemetry
import com.aistudio.netgate.service.DpiTelemetryProtocol
import com.aistudio.netgate.service.DpiTelemetryTraffic
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.session.VpnSessionCoordinator
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowVpnService

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DpiTelemetryServiceLifecycleTest {

    private lateinit var context: Context
    private lateinit var controller: ServiceController<NetGateVpnService>
    private lateinit var preferences: FirewallPreferences

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        preferences = FirewallPreferences(context)
        DpiBypassEngine.clearAutopilotCache()
        DpiTelemetry.resetForTest()
        VpnSessionCoordinator.instance.releaseLocalFirewall()
        runBlocking { preferences.setDpiBypassMode(DpiBypassMode.OFF) }
    }

    @After
    fun tearDown() {
        if (::controller.isInitialized) {
            runCatching { controller.destroy() }
        }
        DpiTelemetry.resetForTest()
        DpiBypassEngine.clearAutopilotCache()
        VpnSessionCoordinator.instance.releaseLocalFirewall()
        runBlocking { preferences.setDpiBypassMode(DpiBypassMode.OFF) }
    }

    @Test
    fun `fresh service start clears stale telemetry before enabling recording`() {
        runBlocking { preferences.setDpiBypassMode(DpiBypassMode.AUTOPILOT) }
        DpiTelemetry.onDpiModeChanged(DpiBypassMode.AUTOPILOT)
        seedSample(bytes = 111)
        assertEquals(1, DpiTelemetry.snapshot().sampleCount)

        controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        val service = controller.get()
        awaitDpiMode(service, DpiBypassMode.AUTOPILOT)
        ShadowVpnService.setPrepareResult(null)

        assertEquals(Service.START_STICKY, service.onStartCommand(startIntent(), 0, 1))

        assertTrue(DpiTelemetry.snapshot().isEmpty)
        seedSample(bytes = 60)
        val snapshot = DpiTelemetry.snapshot()
        assertEquals(1, snapshot.sampleCount)
        assertEquals(60, snapshot.samples.single().bytes)
    }

    @Test
    fun `service stop clears telemetry and a restart records fresh samples`() {
        runBlocking { preferences.setDpiBypassMode(DpiBypassMode.AUTOPILOT) }
        controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        val service = controller.get()
        awaitDpiMode(service, DpiBypassMode.AUTOPILOT)
        ShadowVpnService.setPrepareResult(null)
        service.onStartCommand(startIntent(), 0, 1)

        seedSample(bytes = 70)
        assertEquals(1, DpiTelemetry.snapshot().sampleCount)

        service.onStartCommand(stopIntent(), 0, 2)
        assertTrue(awaitStopped(service))
        assertTrue(DpiTelemetry.snapshot().isEmpty)

        seedSample(bytes = 71)
        assertTrue(DpiTelemetry.snapshot().isEmpty)

        service.onStartCommand(startIntent(), 0, 3)
        DpiTelemetry.record(
            DpiTelemetryProtocol.TLS,
            DpiStrategy.SNI_MIDPOINT_SPLIT,
            DpiTelemetryTraffic.SPLIT,
            90,
            2,
            40,
            50
        )
        val snapshot = DpiTelemetry.snapshot()
        assertEquals(1, snapshot.sampleCount)
        assertEquals(90, snapshot.samples.single().bytes)
    }

    @Test
    fun `DPI OFF preference update clears telemetry through the running service`() {
        runBlocking { preferences.setDpiBypassMode(DpiBypassMode.AUTOPILOT) }
        controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        val service = controller.get()
        awaitDpiMode(service, DpiBypassMode.AUTOPILOT)

        seedSample(bytes = 80)
        assertEquals(1, DpiTelemetry.snapshot().sampleCount)

        runBlocking { preferences.setDpiBypassMode(DpiBypassMode.OFF) }
        awaitDpiMode(service, DpiBypassMode.OFF)

        assertTrue(DpiTelemetry.snapshot().isEmpty)
        seedSample(bytes = 81)
        assertTrue(DpiTelemetry.snapshot().isEmpty)
    }

    private fun seedSample(bytes: Int) {
        DpiTelemetry.record(
            DpiTelemetryProtocol.TLS,
            DpiStrategy.SNI_MIDPOINT_SPLIT,
            DpiTelemetryTraffic.SPLIT,
            bytes,
            2,
            bytes / 2,
            bytes / 2
        )
    }

    private fun awaitDpiMode(service: NetGateVpnService, mode: DpiBypassMode, timeoutMs: Long = 5_000L) {
        val field = NetGateVpnService::class.java.getDeclaredField("latestDpiBypassMode")
        field.isAccessible = true
        val deadline = System.currentTimeMillis() + timeoutMs
        while (field.get(service) != mode && System.currentTimeMillis() < deadline) {
            Thread.sleep(10)
        }
        assertEquals(mode, field.get(service))
    }

    private fun awaitStopped(service: NetGateVpnService, timeoutMs: Long = 5_000L): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!shadowOf(service).isStoppedBySelf && System.currentTimeMillis() < deadline) {
            Thread.sleep(10)
        }
        return shadowOf(service).isStoppedBySelf
    }

    private fun startIntent(): Intent =
        Intent(context, NetGateVpnService::class.java).setAction(NetGateVpnService.ACTION_START)

    private fun stopIntent(): Intent =
        Intent(context, NetGateVpnService::class.java).setAction(NetGateVpnService.ACTION_STOP)
}
