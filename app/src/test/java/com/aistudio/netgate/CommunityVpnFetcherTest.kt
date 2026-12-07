package com.aistudio.netgate

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.aistudio.netgate.data.model.RemoteVpnServer
import com.aistudio.netgate.data.model.VpnGuardProtocol
import com.aistudio.netgate.data.model.VpnGuardProviderType
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import com.aistudio.netgate.data.model.VpnGuardSubTab
import com.aistudio.netgate.data.model.VpnGuardUiState
import com.aistudio.netgate.service.CommunityOvpnFeedClient
import com.aistudio.netgate.service.LeapVpnClient
import com.aistudio.netgate.service.OpenVpnConfigHelper
import com.aistudio.netgate.service.RemoteOvpnEntry
import com.aistudio.netgate.service.RepoOvpnSource
import com.aistudio.netgate.ui.components.VpnGuardContent
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.robolectric.shadows.ShadowVpnService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CommunityVpnFetcherTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `leap provider bootstrap parser resolves api versioned uri, ca url, and fingerprint`() {
        val providerJson = """
            {
              "api_uri": "https://api.black.riseup.net:443",
              "api_version": "3",
              "ca_cert_uri": "https://black.riseup.net/ca.crt",
              "ca_cert_fingerprint": "SHA256: a5244308a1374709a9afce95e3ae47c1b44bc2398c0a70ccbf8b3a8a97f29494"
            }
        """.trimIndent()

        val info = LeapVpnClient.parseProviderBootstrapJson(providerJson)
        assertNotNull(info)
        assertEquals("https://api.black.riseup.net/3", info!!.apiBaseUrl)
        assertEquals("https://black.riseup.net/ca.crt", info.caCertUrl)
        assertEquals(
            "SHA256: a5244308a1374709a9afce95e3ae47c1b44bc2398c0a70ccbf8b3a8a97f29494",
            info.caCertFingerprint
        )

        val parsedFp = LeapVpnClient.parseFingerprintSpec(info.caCertFingerprint)
        assertNotNull(parsedFp)
        assertEquals("SHA-256", parsedFp!!.first)
        assertEquals("a5244308a1374709a9afce95e3ae47c1b44bc2398c0a70ccbf8b3a8a97f29494", parsedFp.second)
    }

    @Test
    fun `leap eip-service parser produces valid RiseupVPN OpenVPN profiles with inline PEMs`() {
        val eipJson = """
            {
              "locations": {
                "seattle": { "name": "Seattle", "country_code": "US" },
                "paris": { "name": "Paris", "country_code": "FR" }
              },
              "openvpn_configuration": {
                "cipher": "AES-256-GCM",
                "auth": "SHA512",
                "tls-client": true,
                "verify-x509-name": "vpn.riseup.net name-prefix"
              },
              "gateways": [
                {
                  "host": "vpn01-sea.riseup.net",
                  "ip_address": "198.51.100.11",
                  "location": "seattle",
                  "capabilities": {
                    "transport": [
                      {
                        "type": "openvpn",
                        "ports": ["1194", "443"],
                        "protocols": ["udp", "tcp"]
                      }
                    ]
                  }
                },
                {
                  "host": "vpn02-par.riseup.net",
                  "ip_address": "198.51.100.22",
                  "location": "paris",
                  "capabilities": {
                    "transport": [
                      {
                        "type": "openvpn",
                        "ports": ["443"],
                        "protocols": ["tcp"]
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val caPem = """
            -----BEGIN CERTIFICATE-----
            MIICA_TEST_ROOT
            -----END CERTIFICATE-----
        """.trimIndent()

        val clientCertAndKey = """
            -----BEGIN RSA PRIVATE KEY-----
            MIIKEY_TEST_PRIVATE
            -----END RSA PRIVATE KEY-----
            -----BEGIN CERTIFICATE-----
            MIICERT_TEST_CLIENT
            -----END CERTIFICATE-----
        """.trimIndent()

        val profiles = LeapVpnClient.parseEipServiceAndBuildProfiles(
            eipServiceJson = eipJson,
            caCertPem = caPem,
            clientCertAndKeyPem = clientCertAndKey
        )

        assertEquals(2, profiles.size)

        val seattle = profiles[0]
        assertEquals("riseup_seattle_198.51.100.11", seattle.id)
        assertEquals("RiseupVPN • Seattle (US)", seattle.name)
        assertEquals(VpnGuardProviderType.RISEUP_VPN, seattle.providerType)
        assertEquals(VpnGuardProtocol.OPENVPN, seattle.protocol)
        assertEquals("198.51.100.11:1194 (udp)", seattle.endpointHost)

        val runtimeCfg = OpenVpnConfigHelper.prepareRuntimeConfig(seattle.rawConfig)
        assertTrue(runtimeCfg.contains("remote 198.51.100.11 1194 udp"))
        assertTrue(runtimeCfg.contains("cipher AES-256-GCM"))
        assertTrue(runtimeCfg.contains("<ca>"))
        assertTrue(runtimeCfg.contains("<cert>"))
        assertTrue(runtimeCfg.contains("<key>"))
        assertFalse(runtimeCfg.contains("auth-user-pass"))

        val paris = profiles[1]
        assertEquals("riseup_paris_198.51.100.22", paris.id)
        assertEquals("198.51.100.22:443 (tcp)", paris.endpointHost)
    }

    @Test
    fun `github tree parser extracts ovpn blobs and preserves proton and community credentials`() {
        val treeJson = """
            {
              "tree": [
                { "path": "README.md", "type": "blob" },
                { "path": "udp/jp-free-01.protonvpn.udp.ovpn", "type": "blob" },
                { "path": "tcp/nl-free-01.protonvpn.tcp.ovpn", "type": "blob" },
                { "path": "udp/us-free-01.protonvpn.udp.ovpn", "type": "blob" }
              ]
            }
        """.trimIndent()

        val udpEntries = CommunityOvpnFeedClient.parseGitHubTreeEntries(
            jsonText = treeJson,
            owner = "Atemu",
            repo = "protonvpn-free-configs",
            branch = "HEAD",
            pathPrefix = "udp"
        )
        assertEquals(2, udpEntries.size)
        assertEquals(
            "https://raw.githubusercontent.com/Atemu/protonvpn-free-configs/HEAD/udp/jp-free-01.protonvpn.udp.ovpn",
            udpEntries[0].rawUrl
        )

        val protonSource = RepoOvpnSource(
            idPrefix = "proton_free",
            displayLabel = "Proton Free",
            owner = "Atemu",
            repo = "protonvpn-free-configs",
            providerType = VpnGuardProviderType.PROTON_VPN
        )
        val rawProtonOvpn = """
            client
            dev tun
            proto udp
            remote 203.0.113.55 1194
            auth-user-pass
            <ca>
            -----BEGIN CERTIFICATE-----
            PROTON_CA
            -----END CERTIFICATE-----
            </ca>
        """.trimIndent()

        val protonProfile = CommunityOvpnFeedClient.buildProfileFromRawOvpn(
            rawOvpn = rawProtonOvpn,
            entry = udpEntries[0],
            source = protonSource,
            usernameOverride = "protonOpenVpnUser",
            passwordOverride = "protonOpenVpnPass"
        ).getOrThrow()

        assertEquals(VpnGuardProviderType.PROTON_VPN, protonProfile.providerType)
        assertEquals(VpnGuardProtocol.OPENVPN, protonProfile.protocol)
        assertEquals("proton_free_udp_jp-free-01.protonvpn.udp.ovpn", protonProfile.id)
        val (pUser, pPass) = OpenVpnConfigHelper.extractCredentials(protonProfile.rawConfig)
        assertEquals("protonOpenVpnUser", pUser)
        assertEquals("protonOpenVpnPass", pPass)

        val communitySource = RepoOvpnSource(
            idPrefix = "community_ovpn",
            displayLabel = "Free OpenVPN",
            owner = "9xN",
            repo = "auto-ovpn",
            pathPrefix = "configs",
            providerType = VpnGuardProviderType.MULLVAD_OR_OTHER,
            defaultUsername = "vpn",
            defaultPassword = "vpn"
        )
        val communityProfile = CommunityOvpnFeedClient.buildProfileFromRawOvpn(
            rawOvpn = rawProtonOvpn,
            entry = RemoteOvpnEntry("server_12_RO.ovpn", "configs/server_12_RO.ovpn", "https://example.invalid/ro.ovpn"),
            source = communitySource
        ).getOrThrow()

        assertEquals(VpnGuardProviderType.MULLVAD_OR_OTHER, communityProfile.providerType)
        val (cUser, cPass) = OpenVpnConfigHelper.extractCredentials(communityProfile.rawConfig)
        assertEquals("vpn", cUser)
        assertEquals("vpn", cPass)

        val htmlRejection = CommunityOvpnFeedClient.buildProfileFromRawOvpn(
            rawOvpn = "<html>404 Not Found</html>",
            entry = udpEntries[0],
            source = protonSource
        )
        assertTrue(htmlRejection.isFailure)
    }

    @Test
    fun `open source providers tab triggers RiseupVPN, Proton Free, and Community OpenVPN auto-fetch callbacks`() {
        var riseupCalls = 0
        var protonUser = ""
        var protonCalled = false
        var communityCalls = 0

        composeRule.setContent {
            NetGateTheme {
                VpnGuardContent(
                    state = VpnGuardUiState(selectedSubTab = VpnGuardSubTab.PROVIDERS),
                    allManagedApps = emptyList(),
                    isLocalFirewallActive = false,
                    nowMillis = System.currentTimeMillis(),
                    loadIcon = { null },
                    onSelectSubTab = {},
                    onSelectProfile = {},
                    onImportWireGuardConfig = { _, _, _, _ -> },
                    onGenerateWarpProfile = { _, _, _, _ -> },
                    onGenerateKeypairTemplate = {},
                    onUpdateProfileRouting = { _, _, _ -> },
                    onDeleteProfile = {},
                    onConnectProfile = {},
                    onDisconnect = {},
                    onRefreshVpnGate = {},
                    onVpnGateSearchChange = {},
                    onVpnGateSortChange = {},
                    onNotifyMessage = {},
                    onFetchRiseupVpn = { riseupCalls++ },
                    onFetchProtonVpn = { user, _ ->
                        protonCalled = true
                        protonUser = user
                    },
                    onFetchCommunityOvpn = { communityCalls++ }
                )
            }
        }

        composeRule.onNodeWithTag("vpn_guard_screen")
            .performScrollToNode(hasTestTag("provider_fetch_riseup_button"))
        composeRule.onNodeWithTag("provider_fetch_riseup_button")
            .assertIsDisplayed()
            .performClick()
        assertEquals(1, riseupCalls)

        composeRule.onNodeWithTag("vpn_guard_screen")
            .performScrollToNode(hasTestTag("provider_fetch_community_button"))
        composeRule.onNodeWithTag("provider_fetch_community_button")
            .assertIsDisplayed()
            .performClick()
        assertEquals(1, communityCalls)

        composeRule.onNodeWithTag("vpn_guard_screen")
            .performScrollToNode(hasTestTag("provider_fetch_proton_button"))
        composeRule.onNodeWithTag("provider_fetch_proton_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithTag("proton_fetch_confirm_button")
            .assertIsDisplayed()
            .performClick()
        assertTrue(protonCalled)
        assertEquals("", protonUser)
    }

    @Test
    fun `leap eip-service parser and community ovpn parser produce RemoteVpnServer entries`() {
        val eipJson = """
            {
              "locations": {
                "montreal": { "name": "Montreal", "country_code": "CA" }
              },
              "openvpn_configuration": { "cipher": "AES-256-GCM" },
              "gateways": [
                {
                  "host": "vpn01-mtl.riseup.net",
                  "ip_address": "198.51.100.33",
                  "location": "montreal",
                  "capabilities": {
                    "transport": [
                      { "type": "openvpn", "ports": ["1194"], "protocols": ["udp"] }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        val caPem = "-----BEGIN CERTIFICATE-----\nCA_CERT\n-----END CERTIFICATE-----"
        val clientPem = "-----BEGIN RSA PRIVATE KEY-----\nKEY\n-----END RSA PRIVATE KEY-----\n-----BEGIN CERTIFICATE-----\nCERT\n-----END CERTIFICATE-----"

        val riseupServers = LeapVpnClient.parseEipServiceToServers(eipJson, caPem, clientPem)
        assertEquals(1, riseupServers.size)
        assertEquals("riseup_montreal_198.51.100.33", riseupServers[0].id)
        assertEquals("CA", riseupServers[0].countryShort)
        assertEquals("UDP 1194", riseupServers[0].badgeLabel)
        assertEquals(VpnGuardProviderType.RISEUP_VPN, riseupServers[0].providerType)

        val communitySource = RepoOvpnSource(
            idPrefix = "community_ovpn",
            displayLabel = "Public OpenVPN",
            owner = "9xN",
            repo = "auto-ovpn",
            pathPrefix = "configs",
            providerType = VpnGuardProviderType.MULLVAD_OR_OTHER,
            defaultUsername = "vpn",
            defaultPassword = "vpn"
        )
        val rawOvpn = """
            client
            dev tun
            proto udp
            remote 198.51.100.77 1194
            auth-user-pass
            <ca>
            -----BEGIN CERTIFICATE-----
            TEST_CA
            -----END CERTIFICATE-----
            </ca>
        """.trimIndent()

        val publicServer = CommunityOvpnFeedClient.buildServerFromRawOvpn(
            rawOvpn = rawOvpn,
            entry = RemoteOvpnEntry("server_jp.ovpn", "configs/server_jp.ovpn", "https://example.invalid/jp.ovpn"),
            source = communitySource
        ).getOrThrow()

        assertEquals("JP", publicServer.countryShort)
        assertEquals("UDP", publicServer.badgeLabel)
        assertEquals("198.51.100.77:1194 (udp)", publicServer.endpointSummary)
        assertEquals(VpnGuardProviderType.MULLVAD_OR_OTHER, publicServer.providerType)
    }

    @Test
    fun `riseup and public openvpn server list tabs render live server cards and trigger connect callbacks`() {
        ShadowVpnService.setPrepareResult(null)
        val riseupServer = RemoteVpnServer(
            id = "riseup_sea_1",
            title = "RiseupVPN • Seattle (US)",
            hostOrIp = "vpn01-sea.riseup.net",
            endpointSummary = "198.51.100.11:1194 (UDP)",
            subtitle = "LEAP Anonymous Cert • UDP:1194 • vpn01-sea.riseup.net",
            countryShort = "US",
            badgeLabel = "UDP 1194",
            ovpnConfig = "client\ndev tun\nremote 198.51.100.11 1194 udp",
            providerType = VpnGuardProviderType.RISEUP_VPN
        )
        val publicServer = RemoteVpnServer(
            id = "community_ovpn_jp_1",
            title = "Public OpenVPN • SERVER JP",
            hostOrIp = "198.51.100.77",
            endpointSummary = "198.51.100.77:1194 (udp)",
            subtitle = "9xN/auto-ovpn • User 'vpn' • DNS 1.1.1.1",
            countryShort = "JP",
            badgeLabel = "UDP",
            ovpnConfig = "client\ndev tun\nremote 198.51.100.77 1194 udp",
            providerType = VpnGuardProviderType.MULLVAD_OR_OTHER
        )

        var connectedRiseup: RemoteVpnServer? = null
        var connectedPublic: RemoteVpnServer? = null
        val selectedTab = androidx.compose.runtime.mutableStateOf(VpnGuardSubTab.RISEUP)

        composeRule.setContent {
            NetGateTheme {
                VpnGuardContent(
                    state = VpnGuardUiState(
                        selectedSubTab = selectedTab.value,
                        riseupServers = listOf(riseupServer),
                        publicOpenVpnServers = listOf(publicServer)
                    ),
                    allManagedApps = emptyList(),
                    isLocalFirewallActive = false,
                    nowMillis = System.currentTimeMillis(),
                    loadIcon = { null },
                    onSelectSubTab = { selectedTab.value = it },
                    onSelectProfile = {},
                    onImportWireGuardConfig = { _, _, _, _ -> },
                    onGenerateWarpProfile = { _, _, _, _ -> },
                    onGenerateKeypairTemplate = {},
                    onUpdateProfileRouting = { _, _, _ -> },
                    onDeleteProfile = {},
                    onConnectProfile = {},
                    onDisconnect = {},
                    onRefreshVpnGate = {},
                    onVpnGateSearchChange = {},
                    onVpnGateSortChange = {},
                    onNotifyMessage = {},
                    onConnectRiseupServer = { connectedRiseup = it },
                    onConnectPublicOpenVpnServer = { connectedPublic = it }
                )
            }
        }

        composeRule.onNodeWithTag("vpn_guard_tab_riseup").assertIsDisplayed()
        composeRule.onNodeWithTag("vpn_guard_tab_public_openvpn").assertIsDisplayed()
        composeRule.onNodeWithTag("riseup_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("riseup_refresh_button").assertIsDisplayed()
        composeRule.onNodeWithTag("vpn_guard_screen")
            .performScrollToNode(hasTestTag("remote_connect_${riseupServer.id}"))
        composeRule.onNodeWithTag("remote_connect_${riseupServer.id}")
            .assertIsDisplayed()
            .performClick()
        assertEquals(riseupServer.id, connectedRiseup?.id)

        composeRule.onNodeWithTag("vpn_guard_tab_public_openvpn")
            .performClick()
        composeRule.onNodeWithTag("public_openvpn_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("public_openvpn_refresh_button").assertIsDisplayed()
        composeRule.onNodeWithTag("vpn_guard_screen")
            .performScrollToNode(hasTestTag("remote_connect_${publicServer.id}"))
        composeRule.onNodeWithTag("remote_connect_${publicServer.id}")
            .assertIsDisplayed()
            .performClick()
        assertEquals(publicServer.id, connectedPublic?.id)
    }

    @Test
    fun `leap tls verifier handles out of order chains, clock-skewed PKIX, AIA parsing, and rejects spoofed certs`() {
        val now = System.currentTimeMillis()
        val yearMs = 365L * 24L * 60L * 60L * 1000L
        val rootKp = generateRsaKeyPair()
        val interKp = generateRsaKeyPair()
        val leafKp = generateRsaKeyPair()
        val rogueKp = generateRsaKeyPair()

        val rootCa = createTestX509Certificate(
            subjectCn = "Test Root CA",
            issuerCn = "Test Root CA",
            subjectKeyPair = rootKp,
            issuerKeyPair = rootKp,
            notBeforeMillis = now - 5 * yearMs,
            notAfterMillis = now + 5 * yearMs,
            isCa = true
        )
        val intermediateCa = createTestX509Certificate(
            subjectCn = "Test Intermediate CA",
            issuerCn = "Test Root CA",
            subjectKeyPair = interKp,
            issuerKeyPair = rootKp,
            notBeforeMillis = now - 2 * yearMs,
            notAfterMillis = now + 2 * yearMs,
            isCa = true
        )
        val leafCert = createTestX509Certificate(
            subjectCn = "api.black.riseup.net",
            issuerCn = "Test Intermediate CA",
            subjectKeyPair = leafKp,
            issuerKeyPair = interKp,
            notBeforeMillis = now - yearMs,
            notAfterMillis = now + yearMs,
            isCa = false,
            aiaCaIssuerUrl = "http://ca.example.test/inter.crt"
        )
        val expiredWindowLeaf = createTestX509Certificate(
            subjectCn = "api.black.riseup.net",
            issuerCn = "Test Intermediate CA",
            subjectKeyPair = leafKp,
            issuerKeyPair = interKp,
            notBeforeMillis = now - 4 * yearMs,
            notAfterMillis = now - 3 * yearMs,
            isCa = false
        )
        val rogueCa = createTestX509Certificate(
            subjectCn = "Rogue CA",
            issuerCn = "Rogue CA",
            subjectKeyPair = rogueKp,
            issuerKeyPair = rogueKp,
            notBeforeMillis = now - yearMs,
            notAfterMillis = now + yearMs,
            isCa = true
        )
        val spoofedLeaf = createTestX509Certificate(
            subjectCn = "api.black.riseup.net",
            issuerCn = "Rogue CA",
            subjectKeyPair = leafKp,
            issuerKeyPair = rogueKp,
            notBeforeMillis = now - yearMs,
            notAfterMillis = now + yearMs,
            isCa = false
        )

        // Ordered chain -> trusted
        assertTrue(LeapVpnClient.verifyChainDirectlyAgainstCas(arrayOf(leafCert, intermediateCa), listOf(rootCa)))
        // Unordered + trailing unrelated cert -> still trusted via BFS signature walk
        assertTrue(
            LeapVpnClient.verifyChainDirectlyAgainstCas(
                arrayOf(leafCert, rogueCa, intermediateCa),
                listOf(rootCa)
            )
        )
        // Spoofed leaf not signed by trusted CA -> rejected
        assertFalse(LeapVpnClient.verifyChainDirectlyAgainstCas(arrayOf(spoofedLeaf), listOf(rootCa)))

        // Clock-skewed cert signed by trusted root -> validated within leaf validity window
        assertTrue(
            LeapVpnClient.verifySystemPkixWithinLeafWindow(
                arrayOf(expiredWindowLeaf, intermediateCa),
                arrayOf(rootCa)
            )
        )
        // Spoofed leaf -> still rejected by PKIX within leaf validity window
        assertFalse(
            LeapVpnClient.verifySystemPkixWithinLeafWindow(
                arrayOf(spoofedLeaf),
                arrayOf(rootCa)
            )
        )

        // AIA caIssuers extraction
        assertEquals(listOf("http://ca.example.test/inter.crt"), LeapVpnClient.extractAiaCaIssuerUrls(leafCert))
    }

    private fun generateRsaKeyPair(): java.security.KeyPair {
        val gen = java.security.KeyPairGenerator.getInstance("RSA")
        gen.initialize(2048)
        return gen.generateKeyPair()
    }

    private fun createTestX509Certificate(
        subjectCn: String,
        issuerCn: String,
        subjectKeyPair: java.security.KeyPair,
        issuerKeyPair: java.security.KeyPair,
        notBeforeMillis: Long,
        notAfterMillis: Long,
        isCa: Boolean,
        aiaCaIssuerUrl: String? = null
    ): java.security.cert.X509Certificate {
        fun derTag(tag: Int, content: ByteArray): ByteArray {
            val lenBytes = when {
                content.size < 128 -> byteArrayOf(content.size.toByte())
                content.size < 256 -> byteArrayOf(0x81.toByte(), content.size.toByte())
                else -> byteArrayOf(0x82.toByte(), (content.size shr 8).toByte(), content.size.toByte())
            }
            return byteArrayOf(tag.toByte()) + lenBytes + content
        }

        fun derSeq(vararg items: ByteArray): ByteArray {
            val total = items.fold(ByteArray(0)) { acc, b -> acc + b }
            return derTag(0x30, total)
        }

        fun derInt(value: Long): ByteArray {
            var v = value
            val bytes = ArrayList<Byte>()
            do {
                bytes.add(0, (v and 0xFF).toByte())
                v = v ushr 8
            } while (v > 0)
            if ((bytes[0].toInt() and 0x80) != 0) bytes.add(0, 0)
            return derTag(0x02, bytes.toByteArray())
        }

        fun derOid(vararg encodedBytes: Int): ByteArray =
            derTag(0x06, encodedBytes.map { it.toByte() }.toByteArray())

        fun derNameCn(cn: String): ByteArray {
            val cnOid = derOid(0x55, 0x04, 0x03)
            val cnVal = derTag(0x0C, cn.toByteArray(Charsets.UTF_8))
            val attr = derSeq(cnOid, cnVal)
            val rdn = derTag(0x31, attr)
            return derSeq(rdn)
        }

        fun derGeneralizedTime(millis: Long): ByteArray {
            val fmt = java.text.SimpleDateFormat("yyyyMMddHHmmss'Z'", java.util.Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone("UTC")
            }
            return derTag(0x18, fmt.format(java.util.Date(millis)).toByteArray(Charsets.US_ASCII))
        }

        val sha256WithRsaAlgId = derSeq(
            derOid(0x2A, 0x86, 0x48, 0x86, 0xF7, 0x0D, 0x01, 0x01, 0x0B),
            byteArrayOf(0x05, 0x00)
        )

        val extensions = mutableListOf<ByteArray>()
        // BasicConstraints (2.5.29.19)
        val bcInner = if (isCa) derSeq(derTag(0x01, byteArrayOf(0xFF.toByte()))) else derSeq()
        extensions.add(
            derSeq(
                derOid(0x55, 0x1D, 0x13),
                derTag(0x01, byteArrayOf(0xFF.toByte())),
                derTag(0x04, bcInner)
            )
        )
        if (!aiaCaIssuerUrl.isNullOrBlank()) {
            val accessDesc = derSeq(
                derOid(0x2B, 0x06, 0x01, 0x05, 0x05, 0x07, 0x30, 0x02),
                derTag(0x86, aiaCaIssuerUrl.toByteArray(Charsets.US_ASCII))
            )
            val aiaSeq = derSeq(accessDesc)
            extensions.add(
                derSeq(
                    derOid(0x2B, 0x06, 0x01, 0x05, 0x05, 0x07, 0x01, 0x01),
                    derTag(0x04, aiaSeq)
                )
            )
        }

        val tbs = derSeq(
            derTag(0xA0, derInt(2)), // v3
            derInt(System.nanoTime() and 0x7FFFFFFFL),
            sha256WithRsaAlgId,
            derNameCn(issuerCn),
            derSeq(derGeneralizedTime(notBeforeMillis), derGeneralizedTime(notAfterMillis)),
            derNameCn(subjectCn),
            subjectKeyPair.public.encoded,
            derTag(0xA3, derSeq(*extensions.toTypedArray()))
        )

        val sig = java.security.Signature.getInstance("SHA256withRSA").apply {
            initSign(issuerKeyPair.private)
            update(tbs)
        }.sign()

        val bitStringSig = derTag(0x03, byteArrayOf(0x00) + sig)
        val fullCert = derSeq(tbs, sha256WithRsaAlgId, bitStringSig)
        return java.security.cert.CertificateFactory.getInstance("X.509")
            .generateCertificate(java.io.ByteArrayInputStream(fullCert)) as java.security.cert.X509Certificate
    }
}
