package com.aistudio.netgate.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aistudio.netgate.ui.components.BufferbloatCard
import com.aistudio.netgate.ui.components.CaptivePortalCard
import com.aistudio.netgate.ui.components.ConnectivityDiagnosticsCard
import com.aistudio.netgate.ui.components.GlassTabItem
import com.aistudio.netgate.ui.components.GlassTabVariant
import com.aistudio.netgate.ui.components.GlassTabs
import com.aistudio.netgate.ui.components.LanScannerCard
import com.aistudio.netgate.ui.components.PingCard
import com.aistudio.netgate.ui.components.PortCheckerCard
import com.aistudio.netgate.ui.components.TracerouteCard
import com.aistudio.netgate.ui.components.WakeOnLanCard
import com.aistudio.netgate.ui.components.rememberBottomNavClearancePadding

private enum class ToolsTab(val label: String, val testTag: String, val hint: String) {
    TOOLS("Tools", "tools_tab_tools", "Run diagnostics on demand. Results stay on this device."),
    DISCOVERY("Discovery", "tools_tab_discovery", "Inspect and reach devices on your local network.")
}

/**
 * Network tools hub, split into the diagnostics tools and local-network discovery.
 *
 * Each card owns its ViewModel and runs its probes on an IO dispatcher, so switching tabs
 * (or cancelling a running probe) leaves the tunnel untouched.
 */
@Composable
fun ToolsContent(modifier: Modifier = Modifier) {
    var selectedTab by rememberSaveable { mutableStateOf(ToolsTab.TOOLS) }
    val bottomPadding = rememberBottomNavClearancePadding()

    val tracerouteViewModel: TracerouteViewModel = viewModel()
    val pingViewModel: PingViewModel = viewModel()
    val portCheckerViewModel: PortCheckerViewModel = viewModel()
    val connectivityDiagnosticsViewModel: ConnectivityDiagnosticsViewModel = viewModel()
    val lanScannerViewModel: LanScannerViewModel = viewModel()
    val wakeOnLanViewModel: WakeOnLanViewModel = viewModel()
    val captivePortalViewModel: CaptivePortalViewModel = viewModel()
    val bufferbloatViewModel: BufferbloatViewModel = viewModel()

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("tools_screen")
    ) {
        GlassTabs(
            items = ToolsTab.entries.map { tab ->
                GlassTabItem(label = tab.label, testTag = tab.testTag)
            },
            selectedIndex = selectedTab.ordinal,
            onSelect = { index -> selectedTab = ToolsTab.entries[index] },
            variant = GlassTabVariant.TOP_SEGMENTED,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("tools_tab_strip")
        )

        key(selectedTab) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .padding(bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = selectedTab.hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )

                when (selectedTab) {
                    ToolsTab.TOOLS -> {
                        TracerouteCard(viewModel = tracerouteViewModel)
                        PingCard(viewModel = pingViewModel)
                        PortCheckerCard(viewModel = portCheckerViewModel)
                        ConnectivityDiagnosticsCard(viewModel = connectivityDiagnosticsViewModel)
                    }

                    ToolsTab.DISCOVERY -> {
                        LanScannerCard(viewModel = lanScannerViewModel)
                        WakeOnLanCard(viewModel = wakeOnLanViewModel)
                        CaptivePortalCard(viewModel = captivePortalViewModel)
                        BufferbloatCard(viewModel = bufferbloatViewModel)
                    }
                }
            }
        }
    }
}
