package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.toClipEntry
import kotlinx.coroutines.launch
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.selftest.SelfTestChecks
import com.aistudio.netgate.selftest.SelfTestReport
import com.aistudio.netgate.selftest.SelfTestViewModel
import com.aistudio.netgate.selftest.TestResult
import com.aistudio.netgate.selftest.TestStatus
import com.aistudio.netgate.selftest.TestSummary

/**
 * In-app self-test sheet: runs the engine suite, streams results grouped by category and exports a
 * redacted report through the app's FileProvider.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelfTestSheet(
    viewModel: SelfTestViewModel,
    speedTestInProgress: Boolean,
    initialGroup: String? = null,
    onOpenLogs: (com.aistudio.netgate.data.model.VpnDpiLogCategory) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val results by viewModel.results.collectAsStateWithLifecycle()
    val isRunning by viewModel.isRunning.collectAsStateWithLifecycle()
    val includeActive by viewModel.includeActive.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val summary = remember(results) { TestSummary.of(results) }
    LaunchedEffect(initialGroup) {
        if (initialGroup != null && results.isEmpty()) {
            viewModel.runGroup(initialGroup, speedTestInProgress)
        }
    }
    val firstFailingGroup = remember(results) { results.firstOrNull { it.isFailing }?.group }
    val logCategory = when (firstFailingGroup) {
        "DPI bypass" -> com.aistudio.netgate.data.model.VpnDpiLogCategory.DPI_BYPASS
        "VPN Guard" -> com.aistudio.netgate.data.model.VpnDpiLogCategory.VPN_GUARD
        "Service & network", "Firewall" -> com.aistudio.netgate.data.model.VpnDpiLogCategory.VPN_TUNNEL
        else -> com.aistudio.netgate.data.model.VpnDpiLogCategory.ALL
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = frostedSheetScrimColor(),
        tonalElevation = 0.dp,
        dragHandle = null
    ) {
        FrostedSheetContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .testTag("self_test_sheet")
            ) {
                FrostedSheetDragHandle()

                Text(
                    text = "Self-test",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Exercises the real policy, DNS, DPI, firewall and VPN Guard engines",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = { viewModel.runAll(speedTestInProgress) },
                    enabled = !isRunning && !speedTestInProgress,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("self_test_run_button")
                ) {
                    IconsaxTwoToneIcon(imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_play), contentDescription = null, primaryColor = MaterialTheme.colorScheme.onSurface, secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), iconSize = 20.dp, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isRunning -> "Running tests…"
                            speedTestInProgress -> "Speed test in progress"
                            else -> "Run all tests"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isRunning) { viewModel.setIncludeActive(!includeActive) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = includeActive,
                        onCheckedChange = { if (!isRunning) viewModel.setIncludeActive(it) },
                        enabled = !isRunning,
                        modifier = Modifier.testTag("self_test_include_active")
                    )
                    Text(
                        text = "Include active tests (may briefly interrupt connection)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isRunning) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { viewModel.cancel() },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("self_test_cancel_button")
                    ) {
                        IconsaxTwoToneIcon(imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle), contentDescription = null, primaryColor = MaterialTheme.colorScheme.onSurface, secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), iconSize = 16.dp, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cancel", style = MaterialTheme.typography.labelMedium)
                    }
                }

                statusMessage?.let { message ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (results.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    SelfTestSummaryBar(summary)
                }

                for ((group, groupResults) in results.groupBy { it.group }) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = group,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedButton(
                            onClick = { viewModel.runGroup(group, speedTestInProgress) },
                            enabled = !isRunning && !speedTestInProgress,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            IconsaxTwoToneIcon(imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_play), contentDescription = null, primaryColor = MaterialTheme.colorScheme.onSurface, secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), iconSize = 14.dp, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Run group", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (group == SelfTestChecks.GROUP_PERMISSIONS) {
                                LocationAccessPermissionItem(
                                    modifier = Modifier.testTag("selftest_location_access_item")
                                )
                                SettingsCardDivider()
                            }
                            groupResults.forEachIndexed { index, result ->
                                SelfTestResultRow(result, viewModel, speedTestInProgress, isRunning)
                                if (index != groupResults.lastIndex) SettingsCardDivider()
                            }
                        }
                    }
                }

                if (results.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { onOpenLogs(logCategory) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("self_test_view_logs")
                    ) {
                        Text("View diagnostic logs", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                coroutineScope.launch {
                                    clipboard.setClipEntry(
                                        android.content.ClipData.newPlainText("Failures", viewModel.failuresOnlyText()).toClipEntry()
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("self_test_copy_failures")
                        ) {
                            Icon(
                                ImageVector.vectorResource(id = IconsaxR.drawable.twotone_copy),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy failures", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.writeReportToCache()?.let { report ->
                                    runCatching {
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            report
                                        )
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/markdown"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_SUBJECT, "NetGate Self-Test Report")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        val chooser = Intent.createChooser(shareIntent, "Export NetGate Self-Test")
                                            .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                        context.startActivity(chooser)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("self_test_export_button")
                        ) {
                            IconsaxTwoToneIcon(imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_share), contentDescription = null, primaryColor = MaterialTheme.colorScheme.onSurface, secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), iconSize = 16.dp, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export report", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Reports contain app/build/device details, status counts and redacted log " +
                        "lines only — no domains, IP addresses or other apps' package names.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SelfTestSummaryBar(summary: TestSummary) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("self_test_summary")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${summary.total} tests",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SummaryCount("Pass", summary.pass, EmeraldPrimary)
                SummaryCount("Fail", summary.fail, BlockedRed)
                SummaryCount("Warn", summary.warn, WarningAmber)
                SummaryCount("Skip", summary.skip, WifiAccent)
            }
        }
    }
}

@Composable
private fun SummaryCount(label: String, count: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SelfTestResultRow(result: TestResult, viewModel: SelfTestViewModel, speedTestInProgress: Boolean, isRunning: Boolean) {
    var expanded by remember(result.id) { mutableStateOf(false) }
    val accent = statusColor(result.status)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = result.detail != null) { expanded = !expanded }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconsaxTwoToneIcon(
                imageVector = statusIcon(result.status),
                contentDescription = SelfTestReport.statusLabel(result.status),
                iconSize = 18.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${result.message} • ${result.durationMs} ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                result.description?.let { description ->
                    Text(
                        text = description,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (result.startedAtMs > 0L) {
                    Text(
                        text = "Started ${java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date(result.startedAtMs))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                result.recommendation?.let { recommendation ->
                    Text(
                        text = "Recommended: $recommendation",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber
                    )
                }
            }
            Text(
                text = SelfTestReport.statusLabel(result.status),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(
                onClick = { viewModel.runTest(result.id, speedTestInProgress) },
                enabled = !isRunning && !speedTestInProgress,
                modifier = Modifier.size(28.dp)
            ) {
                IconsaxTwoToneIcon(imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_play), contentDescription = "Run ${result.name}", primaryColor = MaterialTheme.colorScheme.onSurface, secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), iconSize = 16.dp, modifier = Modifier.size(16.dp))
            }
        }
        if (expanded) {
            result.detail?.let { detail ->
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(6.dp)
                    ) {
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

private fun statusColor(status: TestStatus): Color = when (status) {
    TestStatus.PASS -> EmeraldPrimary
    TestStatus.FAIL -> BlockedRed
    TestStatus.WARN -> WarningAmber
    TestStatus.SKIP -> WifiAccent
    TestStatus.NOT_SUPPORTED -> WifiAccent
    TestStatus.RUNNING -> WarningAmber
}

@Composable
private fun statusIcon(status: TestStatus): ImageVector = when (status) {
    TestStatus.PASS -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle)
    TestStatus.FAIL -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_danger)
    TestStatus.WARN -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_warning_2)
    TestStatus.SKIP -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle)
    TestStatus.NOT_SUPPORTED -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle)
    TestStatus.RUNNING -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_play)
}
