package com.aistudio.netgate

import com.aistudio.netgate.data.local.AppNetworkRuleEntity
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.NetworkPolicyEngine
import com.aistudio.netgate.service.FirewallTunnelMode
import com.aistudio.netgate.service.PerAppFirewallEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UidResolutionRegressionTest {

    @Test
    fun `hybrid plan keeps blocked package when uid resolver returns null`() {
        val prefs = FirewallPreferencesState(
            isAdBlockerEnabled = true,
            firewallPriority = false
        )

        val plan = PerAppFirewallEngine.buildTunnelPlan(
            networkType = ActiveNetworkType.WIFI,
            rules = listOf(AppNetworkRuleEntity("com.blocked.app", blockWifi = true, blockMobileData = false)),
            preferences = prefs,
            selfPackageName = "com.aistudio.netgate",
            isPackageInstalled = { it == "com.blocked.app" },
            resolvePackageUid = { null }
        )

        assertEquals(FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER, plan.mode)
        assertEquals(listOf("com.blocked.app"), plan.blockedPackages)
        assertTrue(plan.blockedUids.isEmpty())
    }

    @Test
    fun `hybrid bypass keeps resolved uid outside blocked uids`() {
        val prefs = FirewallPreferencesState(
            isAdBlockerEnabled = true,
            firewallPriority = false,
            websiteBypassPackages = setOf("com.bypass.app")
        )
        val uids = mapOf("com.blocked.app" to 10201, "com.bypass.app" to 10202)

        val plan = PerAppFirewallEngine.buildTunnelPlan(
            networkType = ActiveNetworkType.WIFI,
            rules = listOf(AppNetworkRuleEntity("com.blocked.app", blockWifi = true, blockMobileData = false)),
            preferences = prefs,
            selfPackageName = "com.aistudio.netgate",
            isPackageInstalled = { it in setOf("com.blocked.app", "com.bypass.app") },
            resolvePackageUid = { uids[it] }
        )

        assertEquals(FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER, plan.mode)
        assertEquals(listOf("com.blocked.app"), plan.blockedPackages)
        assertEquals(setOf(10201), plan.blockedUids)
        assertEquals(setOf("com.bypass.app"), plan.bypassPackages)
    }

    @Test
    fun `hybrid bypass excludes package with unresolved uid`() {
        val prefs = FirewallPreferencesState(
            isAdBlockerEnabled = true,
            firewallPriority = false,
            websiteBypassPackages = setOf("com.bypass.app")
        )

        val plan = PerAppFirewallEngine.buildTunnelPlan(
            networkType = ActiveNetworkType.WIFI,
            rules = listOf(AppNetworkRuleEntity("com.blocked.app", blockWifi = true, blockMobileData = false)),
            preferences = prefs,
            selfPackageName = "com.aistudio.netgate",
            isPackageInstalled = { it in setOf("com.blocked.app", "com.bypass.app") },
            resolvePackageUid = { pkg ->
                if (pkg == "com.blocked.app") 10201 else null
            }
        )

        assertEquals(FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER, plan.mode)
        assertEquals(listOf("com.blocked.app"), plan.blockedPackages)
        assertEquals(setOf(10201), plan.blockedUids)
        assertFalse(plan.bypassPackages.contains("com.bypass.app"))
        assertTrue(plan.bypassPackages.isEmpty())
    }

    @Test
    fun `hybrid bypass excludes package sharing blocked uid`() {
        val prefs = FirewallPreferencesState(
            isAdBlockerEnabled = true,
            firewallPriority = false,
            websiteBypassPackages = setOf("com.shared.app")
        )
        val uids = mapOf("com.blocked.app" to 10201, "com.shared.app" to 10201)

        val plan = PerAppFirewallEngine.buildTunnelPlan(
            networkType = ActiveNetworkType.WIFI,
            rules = listOf(AppNetworkRuleEntity("com.blocked.app", blockWifi = true, blockMobileData = false)),
            preferences = prefs,
            selfPackageName = "com.aistudio.netgate",
            isPackageInstalled = { it in setOf("com.blocked.app", "com.shared.app") },
            resolvePackageUid = { uids[it] }
        )

        assertEquals(FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER, plan.mode)
        assertFalse(plan.bypassPackages.contains("com.shared.app"))
    }

    @Test
    fun `unresolved package not in block list does not broaden blocking`() {
        val prefs = FirewallPreferencesState(
            isAdBlockerEnabled = true,
            firewallPriority = false,
            websiteBypassPackages = setOf("com.unknown.app")
        )

        val plan = PerAppFirewallEngine.buildTunnelPlan(
            networkType = ActiveNetworkType.WIFI,
            rules = listOf(AppNetworkRuleEntity("com.blocked.app", blockWifi = true, blockMobileData = false)),
            preferences = prefs,
            selfPackageName = "com.aistudio.netgate",
            isPackageInstalled = { it in setOf("com.blocked.app", "com.unknown.app") },
            resolvePackageUid = { pkg ->
                if (pkg == "com.blocked.app") 10201 else null
            }
        )

        assertEquals(FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER, plan.mode)
        assertEquals(listOf("com.blocked.app"), plan.blockedPackages)
        assertEquals(setOf(10201), plan.blockedUids)
        assertFalse(plan.blockedPackages.contains("com.unknown.app"))
        assertFalse(plan.blockedUids.contains(0))
    }

    @Test
    fun `non-hybrid mode keeps bypass packages empty`() {
        val prefs = FirewallPreferencesState(
            isAdBlockerEnabled = true,
            firewallPriority = true,
            websiteBypassPackages = setOf("com.bypass.app")
        )
        val uids = mapOf("com.blocked.app" to 10201, "com.bypass.app" to 10202)

        val plan = PerAppFirewallEngine.buildTunnelPlan(
            networkType = ActiveNetworkType.WIFI,
            rules = listOf(AppNetworkRuleEntity("com.blocked.app", blockWifi = true, blockMobileData = false)),
            preferences = prefs,
            selfPackageName = "com.aistudio.netgate",
            isPackageInstalled = { it in setOf("com.blocked.app", "com.bypass.app") },
            resolvePackageUid = { uids[it] }
        )

        assertEquals(FirewallTunnelMode.PER_APP_SINKHOLE, plan.mode)
        assertEquals(listOf("com.blocked.app"), plan.blockedPackages)
        assertTrue(plan.bypassPackages.isEmpty())
        assertEquals(listOf("com.blocked.app"), plan.signature.sinkholePackages)
    }

    @Test
    fun `sinkhole plan uses package names when uid resolver returns null`() {
        val prefs = FirewallPreferencesState(
            isAdBlockerEnabled = false,
            firewallPriority = true
        )

        val plan = PerAppFirewallEngine.buildTunnelPlan(
            networkType = ActiveNetworkType.WIFI,
            rules = listOf(AppNetworkRuleEntity("com.blocked.app", blockWifi = true, blockMobileData = false)),
            preferences = prefs,
            selfPackageName = "com.aistudio.netgate",
            isPackageInstalled = { it == "com.blocked.app" },
            resolvePackageUid = { null }
        )

        assertEquals(FirewallTunnelMode.PER_APP_SINKHOLE, plan.mode)
        assertEquals(listOf("com.blocked.app"), plan.blockedPackages)
        assertTrue(plan.blockedUids.isEmpty())
        assertEquals(listOf("com.blocked.app"), plan.signature.sinkholePackages)
    }

    @Test
    fun `network policy blocks by package when uid is null`() {
        val policy = NetworkPolicy(
            blockedUids = emptySet(),
            blockedPackages = setOf("com.blocked.app")
        )

        assertTrue(
            NetworkPolicyEngine.isAppBlocked(
                policy,
                null,
                listOf("com.blocked.app")
            )
        )
    }

    @Test
    fun `network policy does not block unresolved uid with no packages`() {
        val policy = NetworkPolicy(
            blockedUids = setOf(10150),
            blockedPackages = setOf("com.blocked.app")
        )

        assertFalse(
            NetworkPolicyEngine.isAppBlocked(
                policy,
                null,
                emptyList()
            )
        )
    }

    @Test
    fun `app attribution distinguishes unresolved uid from uid with no packages`() {
        val unresolved = com.aistudio.netgate.service.AppAttributionResolver.resolve(0, emptyArray())
        val unknown = com.aistudio.netgate.service.AppAttributionResolver.resolve(10003, emptyArray())

        assertEquals(com.aistudio.netgate.service.AppAttributionType.UNRESOLVED, unresolved.type)
        assertEquals(0, unresolved.uid)
        assertTrue(unresolved.packages.isEmpty())
        assertFalse(unresolved.resolved)

        assertEquals(com.aistudio.netgate.service.AppAttributionType.UNKNOWN, unknown.type)
        assertEquals(10003, unknown.uid)
        assertTrue(unknown.packages.isEmpty())
        assertFalse(unknown.resolved)
    }
}
