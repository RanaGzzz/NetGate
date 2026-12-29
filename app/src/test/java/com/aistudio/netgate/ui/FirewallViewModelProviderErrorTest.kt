package com.aistudio.netgate.ui

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.model.VpnGuardProfile
import com.aistudio.netgate.service.WireGuardConfigHelper
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FirewallViewModelProviderErrorTest {

    private lateinit var app: Application
    private lateinit var vm: FirewallViewModel
    private lateinit var uiCollector: Job

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        runCatching {
            androidx.work.WorkManager.initialize(
                app,
                androidx.work.Configuration.Builder().build()
            )
        }
        runBlocking { AdvancedPreferences(app).setAutoCheckUpdates(false) }
        vm = FirewallViewModel(app)
        uiCollector = CoroutineScope(Dispatchers.Default).launch {
            vm.uiState.collect { }
        }
    }

    @After
    fun tearDown() {
        runCatching { uiCollector.cancel() }
    }

    @Test
    fun `warp error clears when another fetch starts and stays cleared after success`() {
        val profile = sampleProfile()
        var attempt = 0
        val secondStarted = CompletableDeferred<Unit>()
        val secondResult = CompletableDeferred<Result<VpnGuardProfile>>()
        vm.warpProfileFetcherForTesting = { _, _, _ ->
            when (attempt++) {
                0 -> Result.failure(IllegalStateException("warp failed"))
                else -> {
                    secondStarted.complete(Unit)
                    secondResult.await()
                }
            }
        }

        vm.generateWarpProfile()
        assertTrue(waitFor { vm.uiState.value.vpnGuardState.warpError == "warp failed" })

        vm.generateWarpProfile()
        assertTrue(
            waitFor {
                secondStarted.isCompleted && vm.uiState.value.vpnGuardState.warpError == null
            }
        )

        secondResult.complete(Result.success(profile))
        assertTrue(waitFor { !vm.uiState.value.vpnGuardState.isGeneratingWarp })
        assertNull(vm.uiState.value.vpnGuardState.warpError)
        assertTrue(
            waitFor { vm.uiState.value.vpnGuardState.selectedProfileId == profile.id }
        )
    }

    @Test
    fun `riseup error clears when another fetch starts and stays cleared after success`() {
        var attempt = 0
        val secondStarted = CompletableDeferred<Unit>()
        val secondResult = CompletableDeferred<Result<List<VpnGuardProfile>>>()
        vm.riseupProfileFetcherForTesting = {
            when (attempt++) {
                0 -> Result.failure(IllegalStateException("riseup failed"))
                else -> {
                    secondStarted.complete(Unit)
                    secondResult.await()
                }
            }
        }

        vm.fetchRiseupVpnProfiles()
        assertTrue(waitFor { vm.uiState.value.vpnGuardState.riseupFetchError == "riseup failed" })

        vm.fetchRiseupVpnProfiles()
        assertTrue(
            waitFor {
                secondStarted.isCompleted && vm.uiState.value.vpnGuardState.riseupFetchError == null
            }
        )

        secondResult.complete(Result.success(emptyList()))
        assertTrue(waitFor { !vm.uiState.value.vpnGuardState.isFetchingRiseup })
        assertNull(vm.uiState.value.vpnGuardState.riseupFetchError)
    }

    @Test
    fun `proton error clears when another fetch starts and stays cleared after success`() {
        var attempt = 0
        val secondStarted = CompletableDeferred<Unit>()
        val secondResult = CompletableDeferred<Result<List<VpnGuardProfile>>>()
        vm.protonProfileFetcherForTesting = { _, _ ->
            when (attempt++) {
                0 -> Result.failure(IllegalStateException("proton failed"))
                else -> {
                    secondStarted.complete(Unit)
                    secondResult.await()
                }
            }
        }

        vm.fetchProtonFreeProfiles()
        assertTrue(waitFor { vm.uiState.value.vpnGuardState.protonFetchError == "proton failed" })

        vm.fetchProtonFreeProfiles()
        assertTrue(
            waitFor {
                secondStarted.isCompleted && vm.uiState.value.vpnGuardState.protonFetchError == null
            }
        )

        secondResult.complete(Result.success(emptyList()))
        assertTrue(waitFor { !vm.uiState.value.vpnGuardState.isFetchingProton })
        assertNull(vm.uiState.value.vpnGuardState.protonFetchError)
    }

    @Test
    fun `community openvpn error clears when another fetch starts and stays cleared after success`() {
        var attempt = 0
        val secondStarted = CompletableDeferred<Unit>()
        val secondResult = CompletableDeferred<Result<List<VpnGuardProfile>>>()
        vm.communityProfileFetcherForTesting = {
            when (attempt++) {
                0 -> Result.failure(IllegalStateException("community failed"))
                else -> {
                    secondStarted.complete(Unit)
                    secondResult.await()
                }
            }
        }

        vm.fetchCommunityFreeOvpnProfiles()
        assertTrue(
            waitFor {
                vm.uiState.value.vpnGuardState.communityOvpnFetchError == "community failed"
            }
        )

        vm.fetchCommunityFreeOvpnProfiles()
        assertTrue(
            waitFor {
                secondStarted.isCompleted &&
                    vm.uiState.value.vpnGuardState.communityOvpnFetchError == null
            }
        )

        secondResult.complete(Result.success(emptyList()))
        assertTrue(waitFor { !vm.uiState.value.vpnGuardState.isFetchingCommunityOvpn })
        assertNull(vm.uiState.value.vpnGuardState.communityOvpnFetchError)
    }

    private fun sampleProfile(): VpnGuardProfile {
        val (conf, _) = WireGuardConfigHelper.generateTemplateConfig("nl.example.org:51820")
        return WireGuardConfigHelper.parseToProfile(conf, "Proton NL").getOrThrow()
    }

    private fun waitFor(timeoutMs: Long = 10_000L, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return true
            Thread.sleep(10)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        return condition()
    }
}
