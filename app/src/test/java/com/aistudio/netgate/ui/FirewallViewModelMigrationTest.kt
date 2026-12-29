package com.aistudio.netgate.ui

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.model.VpnGuardProfile
import com.aistudio.netgate.data.model.VpnGuardProviderType
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import kotlinx.coroutines.runBlocking
import org.robolectric.Shadows
import android.os.Looper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FirewallViewModelMigrationTest {
    @Before
    fun setUpWorkManager() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        runCatching {
            androidx.work.WorkManager.initialize(
                app,
                androidx.work.Configuration.Builder().build()
            )
        }
    }

    private fun await(job: kotlinx.coroutines.Job) {
        var spins = 0
        while (!job.isCompleted && spins < 10_000) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            spins++
        }
    }

    private fun awaitSelectedProfileMigrated(
        prefs: android.content.SharedPreferences,
        oldId: String
    ): String? {
        // The ViewModel also starts migration from init; wait for its continuation to persist.
        var selected = prefs.getString("selected_profile_id", null)
        val deadline = System.currentTimeMillis() + 5_000L
        while (selected == oldId && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5L)
            selected = prefs.getString("selected_profile_id", null)
        }
        return selected
    }

    @After
    fun cleanup() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = NetGateDatabase.getInstance(app)
        db.vpnGuardProfileDao().getAllProfilesOnce().forEach { entity ->
            db.vpnGuardProfileDao().deleteProfile(entity.id)
        }
        app.getSharedPreferences("netgate_vpn_guard", android.content.Context.MODE_PRIVATE)
            .edit().remove("selected_profile_id").apply()
    }

    @Test
    fun `selected profile id is remapped after migration`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = NetGateDatabase.getInstance(app)
        val oldId = "vpngate_203.0.113.77"
        val legacy = VpnGuardProfile(
            id = oldId,
            name = "Japan (203.0.113.77)",
            providerType = VpnGuardProviderType.VPNGATE,
            rawConfig = "client\\ndev tun\\nremote 203.0.113.77 1195\\n<ca>\\ndummy\\n</ca>",
            endpointHost = "203.0.113.77:1195 (udp)",
            interfaceAddresses = "Dynamic OpenVPN TUN",
            dnsServers = "Tunnel DNS",
            mtu = 1500,
            routingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
            targetPackages = emptySet()
        )
        db.vpnGuardProfileDao().upsertProfile(com.aistudio.netgate.data.local.VpnGuardProfileEntity.fromModel(legacy))

        val prefs = app.getSharedPreferences("netgate_vpn_guard", android.content.Context.MODE_PRIVATE)
        prefs.edit().putString("selected_profile_id", oldId).apply()

        val vm = FirewallViewModel(app)
        await(vm.migrateLegacyVpnGateProfiles())

        val newId = awaitSelectedProfileMigrated(prefs, oldId)
        assertTrue("selected=$newId", newId != null)
        assertTrue("selected=$newId old=$oldId", newId != oldId)
        assertTrue(newId!!.startsWith("vpngate_"))
        assertTrue(db.vpnGuardProfileDao().getProfileById(oldId) == null)
    }

    @Test
    fun `missing selection stays null`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = NetGateDatabase.getInstance(app)
        val oldId = "vpngate_198.51.100.9"
        val legacy = VpnGuardProfile(
            id = oldId,
            name = "Germany (198.51.100.9)",
            providerType = VpnGuardProviderType.VPNGATE,
            rawConfig = "client\\ndev tun\\nremote 198.51.100.9 1195\\n<ca>\\ndummy2\\n</ca>",
            endpointHost = "198.51.100.9:1195 (udp)",
            interfaceAddresses = "Dynamic OpenVPN TUN",
            dnsServers = "Tunnel DNS",
            mtu = 1500,
            routingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
            targetPackages = emptySet()
        )
        db.vpnGuardProfileDao().upsertProfile(com.aistudio.netgate.data.local.VpnGuardProfileEntity.fromModel(legacy))

        val prefs = app.getSharedPreferences("netgate_vpn_guard", android.content.Context.MODE_PRIVATE)
        prefs.edit().remove("selected_profile_id").apply()

        val vm = FirewallViewModel(app)
        await(vm.migrateLegacyVpnGateProfiles())

        assertEquals(null, prefs.getString("selected_profile_id", null))
    }

    @Test
    fun `already migrated profile is not remigrated`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = NetGateDatabase.getInstance(app)
        val stableId = "vpngate_stable123"
        val profile = VpnGuardProfile(
            id = stableId,
            name = "Stable",
            providerType = VpnGuardProviderType.VPNGATE,
            rawConfig = "client\\ndev tun\\nremote 203.0.113.5 1195\\n<ca>\\nstable\\n</ca>",
            endpointHost = "203.0.113.5:1195 (udp)",
            interfaceAddresses = "Dynamic OpenVPN TUN",
            dnsServers = "Tunnel DNS",
            mtu = 1500,
            routingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
            targetPackages = emptySet()
        )
        db.vpnGuardProfileDao().upsertProfile(com.aistudio.netgate.data.local.VpnGuardProfileEntity.fromModel(profile))

        val prefs = app.getSharedPreferences("netgate_vpn_guard", android.content.Context.MODE_PRIVATE)
        prefs.edit().putString("selected_profile_id", stableId).apply()

        val vm = FirewallViewModel(app)
        await(vm.migrateLegacyVpnGateProfiles())

        assertEquals(stableId, prefs.getString("selected_profile_id", null))
    }

    @Test
    fun `repeated migration does not change ids`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = NetGateDatabase.getInstance(app)
        val oldId = "vpngate_192.0.2.10"
        val legacy = VpnGuardProfile(
            id = oldId,
            name = "Repeated",
            providerType = VpnGuardProviderType.VPNGATE,
            rawConfig = "client\\ndev tun\\nremote 192.0.2.10 1195\\n<ca>\\nrepeated\\n</ca>",
            endpointHost = "192.0.2.10:1195 (udp)",
            interfaceAddresses = "Dynamic OpenVPN TUN",
            dnsServers = "Tunnel DNS",
            mtu = 1500,
            routingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
            targetPackages = emptySet()
        )
        db.vpnGuardProfileDao().upsertProfile(com.aistudio.netgate.data.local.VpnGuardProfileEntity.fromModel(legacy))
        val prefs = app.getSharedPreferences("netgate_vpn_guard", android.content.Context.MODE_PRIVATE)
        prefs.edit().putString("selected_profile_id", oldId).apply()

        val vm = FirewallViewModel(app)
        await(vm.migrateLegacyVpnGateProfiles())
        await(vm.migrateLegacyVpnGateProfiles())
        await(vm.migrateLegacyVpnGateProfiles())
        val finalId = awaitSelectedProfileMigrated(prefs, oldId)
        assertTrue(finalId != null && finalId != oldId && !finalId.matches(Regex("""vpngate_\d+\.\d+\.\d+\.\d+""")))
    }

    @Test
    fun `repeated migration preserves the selected profile id`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = NetGateDatabase.getInstance(app)
        val oldId = "vpngate_192.0.2.99"
        val legacy = VpnGuardProfile(
            id = oldId,
            name = "Stable selection",
            providerType = VpnGuardProviderType.VPNGATE,
            rawConfig = "client\\ndev tun\\nremote 192.0.2.99 1195\\n<ca>\\nstable\\n</ca>",
            endpointHost = "192.0.2.99:1195 (udp)",
            interfaceAddresses = "Dynamic OpenVPN TUN",
            dnsServers = "Tunnel DNS",
            mtu = 1500,
            routingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
            targetPackages = emptySet()
        )
        db.vpnGuardProfileDao().upsertProfile(com.aistudio.netgate.data.local.VpnGuardProfileEntity.fromModel(legacy))
        val prefs = app.getSharedPreferences("netgate_vpn_guard", android.content.Context.MODE_PRIVATE)
        prefs.edit().putString("selected_profile_id", oldId).apply()

        val vm = FirewallViewModel(app)
        await(vm.migrateLegacyVpnGateProfiles())
        val migratedId = awaitSelectedProfileMigrated(prefs, oldId)
        await(vm.migrateLegacyVpnGateProfiles())
        await(vm.migrateLegacyVpnGateProfiles())
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(migratedId, prefs.getString("selected_profile_id", null))
    }

    @Test
    fun `migration before async flow initialization remaps selection`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = NetGateDatabase.getInstance(app)
        val oldId = "vpngate_198.51.100.77"
        val legacy = VpnGuardProfile(
            id = oldId,
            name = "Race (198.51.100.77)",
            providerType = VpnGuardProviderType.VPNGATE,
            rawConfig = "client\\ndev tun\\nremote 198.51.100.77 1195\\n<ca>\\nrace\\n</ca>",
            endpointHost = "198.51.100.77:1195 (udp)",
            interfaceAddresses = "Dynamic OpenVPN TUN",
            dnsServers = "Tunnel DNS",
            mtu = 1500,
            routingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
            targetPackages = emptySet()
        )
        db.vpnGuardProfileDao().upsertProfile(com.aistudio.netgate.data.local.VpnGuardProfileEntity.fromModel(legacy))

        val prefs = app.getSharedPreferences("netgate_vpn_guard", android.content.Context.MODE_PRIVATE)
        prefs.edit().putString("selected_profile_id", oldId).apply()

        // Invoke migration immediately, before the init coroutine can populate the StateFlow.
        val vm = FirewallViewModel(app)
        await(vm.migrateLegacyVpnGateProfiles())

        val newId = awaitSelectedProfileMigrated(prefs, oldId)
        assertTrue("selected=$newId", newId != null && newId != oldId)
        assertTrue(newId!!.startsWith("vpngate_"))
        assertEquals(newId, prefs.getString("selected_profile_id", null))
        // Repeated migration stays idempotent.
        await(vm.migrateLegacyVpnGateProfiles())
        await(vm.migrateLegacyVpnGateProfiles())
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(newId, prefs.getString("selected_profile_id", null))
    }
}