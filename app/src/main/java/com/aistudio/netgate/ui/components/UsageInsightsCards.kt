package com.aistudio.netgate.ui.components

import io.eyram.iconsax.R as IconsaxR
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.DailyTrafficHistoryPoint
import com.aistudio.netgate.data.model.DataUsageSummary
import com.aistudio.netgate.data.model.HistoricalUsageTotals
import com.aistudio.netgate.data.model.UsageChartMode
import com.aistudio.netgate.data.model.UsageFilterCategory
import com.aistudio.netgate.data.model.UsageTimeRange
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme

/**
 * Merged Usage Overview insights stack combining time-range & sync controls,
 * Sent vs. Received summary, and Historical Traffic history.
 */
@Composable
fun TrafficInsightsCard(
    summary: DataUsageSummary,
    selectedRange: UsageTimeRange,
    isSyncing: Boolean,
    hasUsageAccess: Boolean,
    dailyHistory: List<DailyTrafficHistoryPoint>,
    historicalTotals: HistoricalUsageTotals,
    onSelectRange: (UsageTimeRange) -> Unit,
    onRefresh: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("traffic_insights_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FrostedSurface(
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UsageTimeRange.entries.forEach { range ->
                        val isSelected = range == selectedRange
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.90f)
                            } else if (isDark) {
                                Color.White.copy(alpha = 0.08f)
                            } else {
                                Color.White.copy(alpha = 0.65f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.30f)
                                }
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .semantics { selected = isSelected }
                                .clickable(role = Role.RadioButton) { onSelectRange(range) }
                                .testTag("usage_range_${range.name.lowercase()}")
                        ) {
                            Text(
                                text = range.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = onRefresh,
                    enabled = !isSyncing,
                    modifier = Modifier.testTag("sync_usage_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                            contentDescription = if (hasUsageAccess) "Refresh usage stats" else "Check usage access",
                            iconSize = 20.dp,
                            primaryColor = MaterialTheme.colorScheme.primary,
                            secondaryColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        SentReceivedSummaryCard(
            summary = summary,
            periodLabel = selectedRange.label
        )

        HistoricalTrafficChartCard(
            dailyHistory = dailyHistory,
            historicalTotals = historicalTotals,
            onClearHistory = onClearHistory
        )
    }
}

/**
 * Firewall Traffic breakdown card delegating to BlockedVsAllowedBarChart.
 */
@Composable
fun FirewallTrafficCard(
    summary: DataUsageSummary,
    chartMode: UsageChartMode,
    selectedCategory: UsageFilterCategory,
    periodLabel: String,
    onChartModeChange: (UsageChartMode) -> Unit,
    onSelectCategory: (UsageFilterCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    BlockedVsAllowedBarChart(
        summary = summary,
        chartMode = chartMode,
        selectedCategory = selectedCategory,
        periodLabel = periodLabel,
        onChartModeChange = onChartModeChange,
        onSelectCategory = onSelectCategory,
        modifier = modifier
    )
}
