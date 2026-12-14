package com.aistudio.netgate.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.model.VpnGuardProfile
import com.aistudio.netgate.data.model.VpnGuardProviderType
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VpnGuardProfileMigrationTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, NetGateDatabase::class.java).build()
    private val repo = FirewallRepository(
        context = context,
        ruleDao = db.appNetworkRuleDao(),
        trafficUsageDao = db.appTrafficUsageDao(),
        websiteRuleDao = db.websiteRuleDao(),
        appTimerDao = db.appTimerDao(),
        adFilterListDao = db.adFilterListDao(),
        connectionHistoryDao = db.connectionHistoryDao(),
        preferences = com.aistudio.netgate.data.local.FirewallPreferences(context),
        vpnGuardProfileDao = db.vpnGuardProfileDao()
    )

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `legacy ip-keyed profile migrates preserving credentials and scope`() = runBlocking {
        val createdAt = 1234L
        val lastConnectedAt = 5678L
        val legacy = VpnGuardProfile(
            id = "vpngate_203.0.113.77",
            name = "Japan (203.0.113.77)",
            providerType = VpnGuardProviderType.VPNGATE,
            rawConfig = "client\ndev tun\nremote 203.0.113.77 1195\nauth-user-pass\n#!netgate-user-b64:YWxpY2U=\n#!netgate-pass-b64:c2VjcmV0\n<ca>\ndummy\n</ca>",
            endpointHost = "203.0.113.77:1195 (udp)",
            interfaceAddresses = "Dynamic OpenVPN TUN",
            dnsServers = "Tunnel DNS",
            mtu = 1500,
            routingMode = VpnGuardRoutingMode.SELECTED_APPS,
            targetPackages = setOf("com.example.app"),
            createdAt = createdAt,
            lastConnectedAt = lastConnectedAt
        )
        repo.saveVpnGuardProfile(legacy)

        val mapping = repo.migrateLegacyVpnGateProfiles()
        assertEquals(1, mapping.size)
        val oldId = "vpngate_203.0.113.77"
        assertTrue(mapping.containsKey(oldId))
        val newId = mapping[oldId]!!
        assertTrue(newId.startsWith("vpngate_"))
        assertTrue(!newId.matches(Regex("""vpngate_\d+\.\d+\.\d+\.\d+""")))

        val migrated = db.vpnGuardProfileDao().getProfileById(newId)
        assertTrue(migrated != null)
        val model = migrated!!.toModel()
        val creds = com.aistudio.netgate.service.OpenVpnConfigHelper.extractCredentials(model.rawConfig)
        assertEquals("alice" to "secret", creds)
        assertEquals(VpnGuardRoutingMode.SELECTED_APPS, model.routingMode)
        assertEquals(setOf("com.example.app"), model.targetPackages)
        assertEquals(createdAt, model.createdAt)
        assertEquals(lastConnectedAt, model.lastConnectedAt)

        val old = db.vpnGuardProfileDao().getProfileById(oldId)
        assertTrue(old == null)
    }

    @Test
    fun `migration is idempotent`() = runBlocking {
        val legacy = VpnGuardProfile(
            id = "vpngate_198.51.100.9",
            name = "Germany (198.51.100.9)",
            providerType = VpnGuardProviderType.VPNGATE,
            rawConfig = "client\ndev tun\nremote 198.51.100.9 1195\n<ca>\ndummy2\n</ca>",
            endpointHost = "198.51.100.9:1195 (udp)",
            interfaceAddresses = "Dynamic OpenVPN TUN",
            dnsServers = "Tunnel DNS",
            mtu = 1500,
            routingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
            targetPackages = emptySet()
        )
        repo.saveVpnGuardProfile(legacy)

        val first = repo.migrateLegacyVpnGateProfiles()
        val second = repo.migrateLegacyVpnGateProfiles()
        assertEquals(1, first.size)
        assertTrue(second.isEmpty())
    }

    @Test
    fun `uncertain identity is not migrated`() = runBlocking {
        val baseConfig = "client\ndev tun\nremote 203.0.113.1 1195\n<ca>\nsame\n</ca>"
        repo.saveVpnGuardProfile(
            VpnGuardProfile(
                id = "vpngate_203.0.113.1",
                name = "A",
                providerType = VpnGuardProviderType.VPNGATE,
                rawConfig = baseConfig.replace("203.0.113.1", "203.0.113.1"),
                endpointHost = "203.0.113.1:1195 (udp)",
                interfaceAddresses = "Dynamic OpenVPN TUN",
                dnsServers = "Tunnel DNS",
                mtu = 1500,
                routingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
                targetPackages = emptySet()
            )
        )
        // A second legacy profile with the same non-IP configuration makes identity uncertain.
        repo.saveVpnGuardProfile(
            VpnGuardProfile(
                id = "vpngate_203.0.113.2",
                name = "B",
                providerType = VpnGuardProviderType.VPNGATE,
                rawConfig = baseConfig.replace("203.0.113.1", "203.0.113.2"),
                endpointHost = "203.0.113.2:1195 (udp)",
                interfaceAddresses = "Dynamic OpenVPN TUN",
                dnsServers = "Tunnel DNS",
                mtu = 1500,
                routingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
                targetPackages = emptySet()
            )
        )

        val mapping = repo.migrateLegacyVpnGateProfiles()
        assertTrue(mapping.isEmpty())
        assertTrue(db.vpnGuardProfileDao().getProfileById("vpngate_203.0.113.1") != null)
        assertTrue(db.vpnGuardProfileDao().getProfileById("vpngate_203.0.113.2") != null)
    }
}
