package com.aistudio.netgate.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import kotlinx.coroutines.delay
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
    DISCOVERY("Discovery", "tools_tab_discovery", "Inspect and reach devices on your local network."),
    DIAGNOSTICS("Diagnostics", "tools_tab_diagnostics", "Centralized diagnostic evidence.")
}

/**
 * Network tools hub, split into the diagnostics tools and local-network discovery.
 *
 * Each card owns its ViewModel and runs its probes on an IO dispatcher, so switching tabs
 * (or cancelling a running probe) leaves the tunnel untouched.
 */
@Composable
fun ToolsContent(modifier: Modifier = Modifier, onOpenFeature: (com.aistudio.netgate.diagnostics.DiagnosticEvidenceSource) -> Unit = {}) {
    var selectedTab by rememberSaveable { mutableStateOf(ToolsTab.TOOLS) }
    val bottomPadding = rememberBottomNavClearancePadding()
    val reducedMotion = LocalReducedMotion.current
    val cardVisibility = remember { List(4) { mutableStateOf(false) } }
    LaunchedEffect(selectedTab, reducedMotion) {
        if (reducedMotion) {
            cardVisibility.forEach { it.value = true }
        } else {
            cardVisibility.forEach { it.value = false }
            cardVisibility.forEachIndexed { index, state ->
                delay(index * 45L)
                state.value = true
            }
        }
    }
    val cardEnter = if (reducedMotion) {
        EnterTransition.None
    } else {
        fadeIn(MotionTokens.cleanTween(120)) +
            slideInVertically(
                animationSpec = MotionTokens.emphasisSpring(
                    damping = 0.82f,
                    stiffness = 360f,
                    isReducedMotion = reducedMotion
                ),
                initialOffsetY = { it / 12 }
            )
    }

    val tracerouteViewModel: TracerouteViewModel = viewModel()
    val pingViewModel: PingViewModel = viewModel()
    val portCheckerViewModel: PortCheckerViewModel = viewModel()
    val connectivityDiagnosticsViewModel: ConnectivityDiagnosticsViewModel = viewModel()
    val diagnosticsEvidenceViewModel: DiagnosticsEvidenceViewModel = viewModel()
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
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("tools_tab_strip")
        )

        key(selectedTab) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp)
                    .padding(bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedTab) {
                    ToolsTab.TOOLS -> {
                        AnimatedVisibility(visible = cardVisibility[0].value, enter = cardEnter) {
                            TracerouteCard(viewModel = tracerouteViewModel)
                        }
                        AnimatedVisibility(visible = cardVisibility[1].value, enter = cardEnter) {
                            PingCard(viewModel = pingViewModel)
                        }
                        AnimatedVisibility(visible = cardVisibility[2].value, enter = cardEnter) {
                            PortCheckerCard(viewModel = portCheckerViewModel)
                        }
                        AnimatedVisibility(visible = cardVisibility[3].value, enter = cardEnter) {
                            ConnectivityDiagnosticsCard(viewModel = connectivityDiagnosticsViewModel)
                        }
                    }

                    ToolsTab.DISCOVERY -> {
                        AnimatedVisibility(visible = cardVisibility[0].value, enter = cardEnter) {
                            LanScannerCard(viewModel = lanScannerViewModel)
                        }
                        AnimatedVisibility(visible = cardVisibility[1].value, enter = cardEnter) {
                            WakeOnLanCard(viewModel = wakeOnLanViewModel)
                        }
                        AnimatedVisibility(visible = cardVisibility[2].value, enter = cardEnter) {
                            CaptivePortalCard(viewModel = captivePortalViewModel)
                        }
                        AnimatedVisibility(visible = cardVisibility[3].value, enter = cardEnter) {
                            BufferbloatCard(viewModel = bufferbloatViewModel)
                        }
                    }

                    ToolsTab.DIAGNOSTICS -> {
                        DiagnosticsContent(
                            modifier = Modifier.fillMaxSize(),
                            onOpenFeature = onOpenFeature,
                            evidenceViewModel = diagnosticsEvidenceViewModel
                        )
                    }
                }
            }
        }
    }
}
