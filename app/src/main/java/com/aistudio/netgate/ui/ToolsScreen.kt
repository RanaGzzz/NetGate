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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aistudio.netgate.ui.components.ConnectivityDiagnosticsCard
import com.aistudio.netgate.ui.components.PingCard
import com.aistudio.netgate.ui.components.PortCheckerCard
import com.aistudio.netgate.ui.components.TracerouteCard
import com.aistudio.netgate.ui.components.rememberBottomNavClearancePadding

/**
 * Network tools hub: on-demand diagnostics that never gate the firewall.
 *
 * Each card owns its ViewModel and runs its probes on an IO dispatcher, so switching
 * away from this screen (or cancelling a running probe) leaves the tunnel untouched.
 */
@Composable
fun ToolsContent(modifier: Modifier = Modifier) {
    val tracerouteViewModel: TracerouteViewModel = viewModel()
    val pingViewModel: PingViewModel = viewModel()
    val portCheckerViewModel: PortCheckerViewModel = viewModel()
    val connectivityDiagnosticsViewModel: ConnectivityDiagnosticsViewModel = viewModel()

    val bottomPadding = rememberBottomNavClearancePadding()

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("tools_screen")
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .padding(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Network tools",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Run diagnostics on demand. Results stay on this device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )

        TracerouteCard(viewModel = tracerouteViewModel)
        PingCard(viewModel = pingViewModel)
        PortCheckerCard(viewModel = portCheckerViewModel)
        ConnectivityDiagnosticsCard(viewModel = connectivityDiagnosticsViewModel)
    }
}
