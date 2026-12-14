package com.aistudio.netgate.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.model.VpnGuardProfile
import com.aistudio.netgate.data.model.VpnGuardProviderType
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import com.aistudio.netgate.service.OpenVpnConfigHelper
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VpnGuardProfileRepositoryTest {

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
    fun `credentials can be edited and reloaded securely`() = runBlocking {
        val profile = VpnGuardProfile(
            id = "profile_1",
            name = "Test OVPN",
            providerType = VpnGuardProviderType.CUSTOM_OPENVPN,
            rawConfig = "client\ndev tun\nremote example.org 1194\nauth-user-pass\n",
            endpointHost = "example.org:1194 (udp)",
            interfaceAddresses = "Dynamic OpenVPN TUN",
            dnsServers = "Tunnel DNS",
            mtu = 1500,
            routingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
            targetPackages = emptySet()
        )
        repo.saveVpnGuardProfile(profile)

        val ok = repo.updateVpnGuardProfileCredentials("profile_1", "alice", "secret")
        assertEquals(true, ok)

        val entity = db.vpnGuardProfileDao().getProfileById("profile_1")
        val reloaded = entity!!.toModel()
        val creds = OpenVpnConfigHelper.extractCredentials(reloaded.rawConfig)
        assertEquals("alice" to "secret", creds)
    }
}
