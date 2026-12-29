package com.aistudio.netgate.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.rotate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.ui.components.IconsaxTwoToneIcon
import io.eyram.iconsax.R as IconsaxR
import com.aistudio.netgate.ui.components.FrostedSurface
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.LocalReducedMotion

private fun categoryIconRes(category: String): Int? = when (category) {
    "Ad and tracker blocking" -> IconsaxR.drawable.twotone_shield
    "Custom rules and filter lists" -> IconsaxR.drawable.twotone_filter
    "Per-app protection" -> IconsaxR.drawable.twotone_android
    "DNS protection" -> IconsaxR.drawable.twotone_global_search
    "SNI protection" -> IconsaxR.drawable.twotone_lock
    "Family protection" -> IconsaxR.drawable.twotone_people
    else -> null
}

private fun scenarioEvidenceTypeLabel(scenario: ProtectionTestScenario): String = when {
    !scenario.executable -> "Unavailable"
    scenario.id == "family_policy_readiness" -> "Readiness"
    else -> "Synthetic"
}

@Composable
private fun evidenceTypeColor(label: String): androidx.compose.ui.graphics.Color = when (label) {
    "Synthetic" -> MaterialTheme.colorScheme.onSurfaceVariant
    "Readiness" -> WarningAmber
    "Live" -> EmeraldPrimary
    "Unavailable" -> BlockedRed
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun capabilityLabel(capability: ProtectionTestCapability): String = when (capability) {
    ProtectionTestCapability.RUNNABLE_IN_APP -> "Runnable in app"
    ProtectionTestCapability.SAFE_SYNTHETIC_ONLY -> "Synthetic only"
    ProtectionTestCapability.REQUIRES_LIVE_TRAFFIC -> "Needs live traffic"
    ProtectionTestCapability.REQUIRES_VPN_PERMISSION -> "Needs VPN permission"
    ProtectionTestCapability.REQUIRES_USER_APPROVAL -> "Needs user approval"
    ProtectionTestCapability.TEST_HARNESS_ONLY -> "Test harness only"
    ProtectionTestCapability.UNSUPPORTED -> "Unsupported"
}

@Composable
private fun statusColor(label: String): androidx.compose.ui.graphics.Color = when (label) {
    "Passed", "Active", "Running", "Configured" -> EmeraldPrimary
    "Failed", "Not running", "Off", "Error" -> BlockedRed
    "Inconclusive", "Needs live traffic", "Needs VPN permission", "Needs user approval", "Test harness only", "Blocked by precondition" -> WarningAmber
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun ProtectionTestCenterContent(
    state: ProtectionTestCenterUiState,
    onRunScenario: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    var collapsedCategories by rememberSaveable { mutableStateOf(setOf<String>()) }
    var collapsedScenarios by rememberSaveable { mutableStateOf(setOf<String>()) }
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("protection_test_center"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Protection Test Center",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedButton(onClick = onBack, modifier = Modifier.testTag("test_center_back")) {
                    Text("Back")
                }
            }
            Text(
                text = "Check readiness and understand which protection checks can run in this build.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            FrostedSurface(
                shape = RoundedCornerShape(20.dp),
                borderAccent = WifiAccent.copy(alpha = 0.24f),
                modifier = Modifier.fillMaxWidth().testTag("test_center_overview")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Protection test overview",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val total = state.scenarios.size
                    val executable = state.scenarios.count { it.executable }
                    val unavailable = total - executable
                    val synthetic = state.scenarios.count { it.executable && it.id != "family_policy_readiness" }
                    val readiness = state.scenarios.count { it.executable && it.id == "family_policy_readiness" }
                    ReadinessRow("Total scenarios", "$total catalog scenarios", testTag = "overview_total")
                    ReadinessRow("Executable", "$executable runnable in app", testTag = "overview_executable")
                    ReadinessRow("Unavailable", "$unavailable cannot currently run", testTag = "overview_unavailable")
                    ReadinessRow("Synthetic evidence", "$synthetic simulated decisions/parsers", testTag = "overview_synthetic")
                    ReadinessRow("Readiness evidence", "$readiness configuration checks", testTag = "overview_readiness")
                    Text(
                        text = "No live evidence exists in this build. Synthetic results are simulated decisions. Readiness checks read current configuration. Catalog availability is not a completed test result.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Execution is session-only. No persistent test history is stored.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            FrostedSurface(
                shape = RoundedCornerShape(20.dp),
                borderAccent = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                modifier = Modifier.fillMaxWidth().testTag("test_center_readiness")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Protection readiness",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ReadinessRow(
                        "VPN",
                        if (state.readiness.vpnRunning) "Running" else "Not running",
                        testTag = "readiness_vpn"
                    )
                    ReadinessRow(
                        "AdBlock engine",
                        when {
                            state.readiness.adBlockActive -> "Active"
                            state.readiness.adBlockConfigured -> "Configured"
                            else -> "Off"
                        },
                        testTag = "readiness_adblock"
                    )
                    ReadinessRow(
                        "Filter lists",
                        "${state.readiness.filterListsEnabled} of ${state.readiness.filterListsAvailable} enabled",
                        testTag = "readiness_filter_lists"
                    )
                    ReadinessRow(
                        "Family protection",
                        if (state.readiness.familyProtectionConfigured) "Configured" else "Off",
                        testTag = "readiness_family"
                    )
                    ReadinessRow(
                        "Custom rules",
                        "${state.readiness.customRulesCount} configured",
                        testTag = "readiness_custom_rules"
                    )
                    ReadinessRow(
                        "Exact attribution",
                        "Not scored",
                        testTag = "readiness_attribution"
                    )
                }
            }
        }

        if (state.isRunning) {
            item {
                FrostedSurface(
                    shape = RoundedCornerShape(20.dp),
                    borderAccent = WarningAmber.copy(alpha = 0.30f),
                    modifier = Modifier.fillMaxWidth().testTag("test_center_progress")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = state.progressLabel ?: "Running test...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Test categories",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("test_center_catalog")
            )
        }

        if (state.scenarios.isEmpty()) {
            item {
                Text(
                    text = "No tests are available yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("test_center_empty_catalog")
                )
            }
        } else {
            items(state.scenarios.groupBy { it.category }.toList()) { (category, scenarios) ->
                val isCollapsed = category in collapsedCategories
                val executableCount = scenarios.count { it.executable }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { 
                                collapsedCategories = if (isCollapsed) collapsedCategories - category else collapsedCategories + category
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val iconRes = categoryIconRes(category)
                        if (iconRes != null) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = iconRes),
                                contentDescription = category,
                                primaryColor = WifiAccent,
                                secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                iconSize = 16.dp
                            )
                        }
                        Text(
                            text = category,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${scenarios.size} (${executableCount} runnable)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_down),
                            contentDescription = if (isCollapsed) "Expand" else "Collapse",
                            primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            iconSize = 14.dp,
                            modifier = Modifier.rotate(if (isCollapsed) 0f else 180f)
                        )
                    }
                    AnimatedVisibility(
                        visible = !isCollapsed,
                        enter = if (reducedMotion) fadeIn() else fadeIn() + expandVertically(),
                        exit = if (reducedMotion) fadeOut() else fadeOut() + shrinkVertically()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            scenarios.forEach { scenario ->
                                ScenarioCard(
                                    scenario = scenario,
                                    isRunning = state.isRunning,
                                    isDetailsCollapsed = scenario.id in collapsedScenarios,
                                    onToggleDetails = {
                                        collapsedScenarios = if (scenario.id in collapsedScenarios) collapsedScenarios - scenario.id else collapsedScenarios + scenario.id
                                    },
                                    onRun = { onRunScenario(scenario.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            FrostedSurface(
                shape = RoundedCornerShape(20.dp),
                borderAccent = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                modifier = Modifier.fillMaxWidth().testTag("test_center_results")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Results and evidence",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (state.scenarios.isEmpty()) {
                        Text(
                            text = "No test catalog is available.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (state.results.isEmpty()) {
                        Text(
                            text = "No tests have been run yet. Test history is session-only and no persistent history is stored.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("test_center_empty_results")
                        )
                    } else {
                        val executed = state.results
                        val passedCount = executed.count { it.result == ProtectionTestResult.PASSED }
                        val failedCount = executed.count { it.result == ProtectionTestResult.FAILED }
                        val unsupportedCount = executed.count { it.result == ProtectionTestResult.UNSUPPORTED }
                        val inconclusiveCount = executed.count { it.result == ProtectionTestResult.INCONCLUSIVE }
                        val otherCount = executed.size - passedCount - failedCount - unsupportedCount - inconclusiveCount
                        Text(
                            text = "Session results: ${executed.size} executed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val total = executed.size.coerceAtLeast(1)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                        ) {
                            val segments = listOf(
                                passedCount to EmeraldPrimary,
                                failedCount to BlockedRed,
                                unsupportedCount to WarningAmber,
                                inconclusiveCount to MaterialTheme.colorScheme.onSurfaceVariant,
                                otherCount to MaterialTheme.colorScheme.outline
                            )
                            segments.forEach { (count, color) ->
                                if (count > 0) {
                                    Box(
                                        modifier = Modifier
                                            .weight(count.toFloat())
                                            .height(8.dp)
                                            .background(color)
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ResultLegend("Passed", passedCount, EmeraldPrimary)
                            ResultLegend("Failed", failedCount, BlockedRed)
                            ResultLegend("Unsupported", unsupportedCount, WarningAmber)
                            ResultLegend("Inconclusive", inconclusiveCount, MaterialTheme.colorScheme.onSurfaceVariant)
                            if (otherCount > 0) ResultLegend("Other", otherCount, MaterialTheme.colorScheme.outline)
                        }
                        val syntheticCount = executed.count { it.evidence.isSynthetic }
                        val readinessCount = executed.count { it.evidence.type == ProtectionTestEvidenceType.CONFIGURATION_READINESS }
                        val liveCount = executed.count { it.evidence.type == ProtectionTestEvidenceType.LIVE_OBSERVATION || it.evidence.type == ProtectionTestEvidenceType.INDEPENDENT_CONFIRMATION }
                        Text(
                            text = "Evidence: $syntheticCount synthetic, $readinessCount readiness, $liveCount live",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val byCategory = executed.groupBy { it.category }
                        byCategory.forEach { (cat, items) ->
                            Text(
                                text = "$cat: ${items.size} executed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        state.results.forEach { scenario ->
                            ResultRow(scenario)
                        }
                    }
                    Text(
                        text = "A blocked policy decision is not confirmed prevention. WRITE_ACCEPTED means a local write succeeded, not that remote delivery stopped. Unsupported and inconclusive results never count as passed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadinessRow(label: String, value: String, testTag: String) {
    val color = statusColor(value)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            shape = CircleShape,
            color = color.copy(alpha = 0.12f),
            border = BorderStroke(0.7.dp, color.copy(alpha = 0.32f)),
            modifier = Modifier.testTag(testTag)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun ScenarioCard(
    scenario: ProtectionTestScenario,
    isRunning: Boolean,
    isDetailsCollapsed: Boolean,
    onToggleDetails: () -> Unit,
    onRun: () -> Unit
) {
    val resultColor = statusColor(protectionTestResultLabel(scenario.result))
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth().testTag("test_scenario_${scenario.id}")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = scenario.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = resultColor.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = protectionTestResultLabel(scenario.result),
                        style = MaterialTheme.typography.labelSmall,
                        color = resultColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = capabilityLabel(scenario.capability),
                style = MaterialTheme.typography.labelSmall,
                color = statusColor(capabilityLabel(scenario.capability))
            )
            val evidenceTypeLabel = scenarioEvidenceTypeLabel(scenario)
            Text(
                text = "Evidence type: $evidenceTypeLabel",
                style = MaterialTheme.typography.labelSmall,
                color = evidenceTypeColor(evidenceTypeLabel)
            )
            Text(
                text = scenario.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Limitation: ${scenario.limitation}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val reducedMotion = LocalReducedMotion.current
            TextButton(onClick = onToggleDetails) {
                Text(if (isDetailsCollapsed) "Show details" else "Hide details")
            }
            AnimatedVisibility(
                visible = !isDetailsCollapsed,
                enter = if (reducedMotion) fadeIn() else fadeIn() + expandVertically(),
                exit = if (reducedMotion) fadeOut() else fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Expected: ${scenario.expectedOutcome}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Technical evidence",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
            if (scenario.actualObservation != null) {
                Text(
                    text = "Observed: ${scenario.actualObservation}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (scenario.reason != null) {
                Text(
                    text = "Reason: ${scenario.reason}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (scenario.evidence.hasDetails) {
                Text(
                    text = "Evidence: ${protectionTestEvidenceLabel(scenario.evidence.type)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = protectionTestEvidenceNote(scenario.evidence),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (scenario.evidence.tested.isNotBlank()) {
                    Text(
                        text = "Tested: ${scenario.evidence.tested}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (scenario.evidence.collected.isNotBlank()) {
                    Text(
                        text = "Collected: ${scenario.evidence.collected}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (scenario.evidence.canEstablish.isNotBlank()) {
                    Text(
                        text = "Can establish: ${scenario.evidence.canEstablish}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (scenario.evidence.cannotEstablish.isNotBlank()) {
                    Text(
                        text = "Cannot establish: ${scenario.evidence.cannotEstablish}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (scenario.evidence.explanation != null) {
                    Text(
                        text = "Evidence note: ${scenario.evidence.explanation}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
                }
            }
            Button(
                onClick = onRun,
                enabled = scenario.executable && !isRunning,
                modifier = Modifier.testTag("run_test_${scenario.id}")
            ) {
                Text(if (scenario.executable) "Run test" else "Not executable in app")
            }
        }
    }
}

@Composable
private fun ResultLegend(label: String, count: Int, color: androidx.compose.ui.graphics.Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Text(
            text = "$label $count",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ResultRow(scenario: ProtectionTestScenario) {
    val color = statusColor(protectionTestResultLabel(scenario.result))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = scenario.title,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = protectionTestResultLabel(scenario.result),
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}
