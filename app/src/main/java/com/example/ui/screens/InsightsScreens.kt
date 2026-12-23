package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TransactionType
import com.example.domain.CategorySpendRow
import com.example.domain.DateHelpers
import com.example.domain.FinancialObservation
import com.example.domain.MoneyFormatter
import com.example.ui.SakuUiState
import com.example.ui.components.CashFlowBarOverlayChart
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.DualTrendSplineChart
import com.example.ui.components.EditorialCalloutBlock
import com.example.ui.components.EditorialSectionLabel
import com.example.ui.components.HairlineUnderlineTabs
import com.example.ui.components.SakuCategoryBadge
import com.example.ui.components.SakuIcons
import com.example.ui.components.SakuSurfaceCard
import com.example.ui.theme.FiraCode
import com.example.ui.theme.SakuTheme
import java.util.Locale
import kotlin.math.abs

@Composable
private fun InsightsHeader(
    monthKey: String,
    healthScore: Int?,
    activeTab: Int,
    onShiftMonth: (Int) -> Unit,
    onTabSelected: (Int) -> Unit
) {
    val c = SakuTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Insights",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { onShiftMonth(-1) },
                        modifier = Modifier.testTag("insights_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = "Previous month",
                            tint = c.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = DateHelpers.formatMonthLabel(monthKey, long = true),
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textSecondary
                    )
                    IconButton(
                        onClick = { onShiftMonth(1) },
                        modifier = Modifier.testTag("insights_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Next month",
                            tint = c.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (healthScore != null) {
                val scoreColor = when {
                    healthScore >= 75 -> c.positive
                    healthScore >= 45 -> c.warning
                    else -> c.negative
                }
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "$healthScore",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = FiraCode,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = scoreColor
                    )
                    Text(
                        text = "/100",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                        color = c.textSecondary,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }
        }

        HairlineUnderlineTabs(
            tabs = listOf("Overview", "Spending", "Trends", "Forecast"),
            selectedIndex = activeTab,
            onSelect = onTabSelected
        )
    }
}

@Composable
private fun InsightCalloutRow(
    observation: FinancialObservation,
    onClick: () -> Unit
) {
    val c = SakuTheme.colors
    val stripColor = when (observation.tone) {
        "positive" -> c.positive
        "warning" -> c.warning
        "negative" -> c.negative
        else -> c.textSecondary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .height(IntrinsicSize.Min)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(1.5.dp)
                .fillMaxHeight()
                .background(stripColor)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = observation.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = observation.metricLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FiraCode,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = stripColor
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = observation.body,
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "Calculation details →",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = c.textSecondary
            )
        }
    }
}

/**
 * Screen 10 — Insights & Financial Health Overview
 */
@Composable
fun InsightsOverviewScreen(
    state: SakuUiState,
    onShiftMonth: (Int) -> Unit,
    onNavigateTab: (Int) -> Unit,
    onOpenAddTransaction: () -> Unit
) {
    val c = SakuTheme.colors
    val currency = state.prefs.currencyCode
    val health = state.healthScore
    var selectedObs by remember { mutableStateOf<FinancialObservation?>(null) }
    var showHealthDetail by remember { mutableStateOf(false) }

    val prevSeries = state.fourMonthSeries
    val prevPoint = if (prevSeries.size >= 2) prevSeries[prevSeries.size - 2] else null
    val prevRate = if (prevPoint != null && prevPoint.incomeSen > 0L) {
        (prevPoint.netSen.toDouble() / prevPoint.incomeSen.toDouble()) * 100.0
    } else null
    val curRate = health?.savingsRatePercent ?: 0.0
    val rateDelta = if (prevRate != null) curRate - prevRate else null

    val hasAnyActivity = state.monthIncomeSen > 0L || state.monthExpenseSen > 0L

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            InsightsHeader(
                monthKey = state.selectedMonthKey,
                healthScore = health?.totalScore,
                activeTab = 0,
                onShiftMonth = onShiftMonth,
                onTabSelected = onNavigateTab
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 148.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                if (!hasAnyActivity) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BarChart,
                                contentDescription = "No data yet",
                                tint = c.textSecondary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "No cash-flow data for ${DateHelpers.formatMonthLabel(state.selectedMonthKey)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Add income or expenses to see your savings rate and pace.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            TextButton(
                                onClick = onOpenAddTransaction,
                                modifier = Modifier.testTag("insights_add_entry_button")
                            ) {
                                Text("Add transaction", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                } else {
                    // 1. One Primary Financial Metric
                    item {
                        val rateColor = when {
                            curRate >= 20.0 -> c.positive
                            curRate >= 0.0 -> c.warning
                            else -> c.negative
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                EditorialSectionLabel("Savings rate")
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", curRate)}%",
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontFamily = FiraCode,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = rateColor,
                                    maxLines = 1
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = MoneyFormatter.format(state.monthNetSen, currency, includeDecimals = false, showSign = true),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = FiraCode,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (state.monthNetSen >= 0L) c.positive else c.negative,
                                    maxLines = 1
                                )
                                if (rateDelta != null) {
                                    Text(
                                        text = "${if (rateDelta >= 0) "+" else ""}${String.format(Locale.US, "%.1f", rateDelta)} pts vs prev",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                                        color = if (rateDelta >= 0) c.positive else c.warning,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // 2. Signature Cash Flow Chart Card (Income sage, Expense terracotta, Savings slate mist)
                    item {
                        SakuSurfaceCard(cornerRadius = 24.dp, elevation = 3.dp, contentPadding = 20.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EditorialSectionLabel("Cash flow")
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    LegendDot("In", c.positive)
                                    LegendDot("Out", c.negative)
                                    LegendDot("Net", c.info)
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            CashFlowBarOverlayChart(
                                incomeSeries = state.fourMonthSeries.map { it.incomeSen },
                                expenseSeries = state.fourMonthSeries.map { it.expenseSen }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceAround
                            ) {
                                state.fourMonthSeries.forEachIndexed { idx, pt ->
                                    Text(
                                        text = pt.label.uppercase(Locale.US),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FiraCode,
                                            fontWeight = if (idx == state.fourMonthSeries.lastIndex) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = if (idx == state.fourMonthSeries.lastIndex) MaterialTheme.colorScheme.onSurface else c.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    // 3. One Short Explanation (warm surface left-accent callout)
                    if (state.observations.isNotEmpty()) {
                        item {
                            val obs = state.observations.first()
                            val stripColor = when (obs.tone) {
                                "positive" -> c.positive
                                "warning" -> c.warning
                                "negative" -> c.negative
                                else -> c.info
                            }
                            EditorialCalloutBlock(
                                accentColor = stripColor,
                                modifier = Modifier.clickable { selectedObs = obs }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = obs.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = obs.metricLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode, fontWeight = FontWeight.SemiBold),
                                        color = stripColor
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = obs.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary
                                )
                            }
                        }
                    }

                    // 4. Progressive Disclosure Drill-down Rows
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            InsightsDrilldownRow(
                                icon = Icons.Outlined.PieChart,
                                iconTint = c.negative,
                                badgeBg = c.negativeTint,
                                title = "Spending breakdown",
                                trailing = MoneyFormatter.formatCompact(state.monthExpenseSen, currency),
                                trailingColor = if (state.monthExpenseSen > 0L) c.negative else c.textSecondary,
                                onClick = { onNavigateTab(1) }
                            )
                            HorizontalDivider(color = c.hairline.copy(alpha = 0.65f), thickness = 0.6.dp, modifier = Modifier.padding(start = 52.dp))

                            if (health != null) {
                                val scoreColor = when {
                                    health.totalScore >= 75 -> c.positive
                                    health.totalScore >= 45 -> c.warning
                                    else -> c.negative
                                }
                                val scoreBg = when {
                                    health.totalScore >= 75 -> c.accentTint
                                    health.totalScore >= 45 -> c.warningTint
                                    else -> c.negativeTint
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showHealthDetail = !showHealthDetail }
                                        .padding(vertical = 12.dp, horizontal = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        SakuCategoryBadge(
                                            icon = Icons.Outlined.Shield,
                                            tint = scoreColor,
                                            containerColor = scoreBg,
                                            contentDescription = "Financial health",
                                            size = 38.dp,
                                            iconSize = 18.dp
                                        )
                                        Text(
                                            "Financial health",
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            "${health.totalScore}/100 · ${health.label}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FiraCode, fontWeight = FontWeight.SemiBold),
                                            color = scoreColor
                                        )
                                        Icon(
                                            if (showHealthDetail) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                            contentDescription = "Toggle financial health details",
                                            tint = c.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                AnimatedVisibility(visible = showHealthDetail) {
                                    SakuSurfaceCard(
                                        cornerRadius = 18.dp,
                                        elevation = 1.dp,
                                        contentPadding = 16.dp,
                                        modifier = Modifier.padding(bottom = 12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            CircularProgressRing(
                                                progress = health.totalScore / 100f,
                                                ringColor = scoreColor,
                                                label = "${health.totalScore}",
                                                subLabel = "/ 100",
                                                size = 64.dp,
                                                strokeWidth = 6.dp
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = health.label,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${health.healthyCount} of 4 indicators meet target.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = c.textSecondary
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            IndicatorCell(
                                                label = "Savings rate",
                                                value = "${String.format(Locale.US, "%.1f", health.savingsRatePercent)}%",
                                                hint = "Target ≥ 20%",
                                                ok = health.savingsRatePercent >= 20.0,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IndicatorCell(
                                                label = "Cash flow",
                                                value = MoneyFormatter.formatCompact(health.surplusSen, currency, showSign = true),
                                                hint = if (health.surplusSen >= 0L) "Surplus" else "Deficit",
                                                ok = health.surplusSen >= 0L,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            IndicatorCell(
                                                label = "Budgets",
                                                value = if (health.budgetsTotal > 0) "${health.budgetsOnTrack}/${health.budgetsTotal}" else "—",
                                                hint = if (health.budgetsTotal > 0) "Within limit" else "No budgets",
                                                ok = health.budgetsTotal == 0 || health.budgetsOnTrack == health.budgetsTotal,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IndicatorCell(
                                                label = "Runway",
                                                value = "${String.format(Locale.US, "%.1f", health.emergencyMonths)} mo",
                                                hint = "Target ≥ 3.0 mo",
                                                ok = health.emergencyMonths >= 3.0,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = c.hairline.copy(alpha = 0.65f), thickness = 0.6.dp, modifier = Modifier.padding(start = 52.dp))
                            }

                            InsightsDrilldownRow(
                                icon = Icons.Outlined.ShowChart,
                                iconTint = c.positive,
                                badgeBg = c.accentTint,
                                title = "Trends",
                                trailing = "4–6 mo",
                                trailingColor = c.textSecondary,
                                onClick = { onNavigateTab(2) }
                            )
                            HorizontalDivider(color = c.hairline.copy(alpha = 0.65f), thickness = 0.6.dp, modifier = Modifier.padding(start = 52.dp))

                            val fc = state.forecast
                            InsightsDrilldownRow(
                                icon = Icons.Outlined.TrendingUp,
                                iconTint = c.info,
                                badgeBg = c.infoTint,
                                title = "Forecast",
                                trailing = if (fc != null && fc.hasEnoughData) MoneyFormatter.formatCompact(fc.expectedEndBalanceSen, currency) else "—",
                                trailingColor = if (fc?.cashFlowPressureWarning == true) c.warning else c.info,
                                onClick = { onNavigateTab(3) }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedObs?.let { obs ->
        AlertDialog(
            onDismissRequest = { selectedObs = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = obs.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(obs.body, style = MaterialTheme.typography.bodyMedium)
                    HorizontalDivider(color = c.hairline)
                    EditorialSectionLabel("How this was calculated")
                    Text(obs.explanation, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedObs = null }) {
                    Text("Close", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}

/**
 * Screen 11 — Spending Analysis (Daily heatmap calendar, categories, top merchants)
 */
@Composable
fun SpendingAnalysisScreen(
    state: SakuUiState,
    onShiftMonth: (Int) -> Unit,
    onNavigateTab: (Int) -> Unit,
    onOpenTransaction: (Long) -> Unit
) {
    BackHandler { onNavigateTab(0) }
    val c = SakuTheme.colors
    val currency = state.prefs.currencyCode
    val daysInMonth = DateHelpers.daysInMonth(state.selectedMonthKey)
    val startOffset = DateHelpers.firstWeekdayOffsetMonday(state.selectedMonthKey)
    val maxDaySpend = (state.dailyHeatmap.values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    var selectedDay by remember(state.selectedMonthKey) { mutableStateOf<Int?>(null) }

    val (mStart, mEnd) = remember(state.selectedMonthKey) { DateHelpers.monthRangeMillis(state.selectedMonthKey) }
    val monthExpenses = remember(state.transactions, state.selectedMonthKey) {
        state.transactions.filter { it.type == TransactionType.EXPENSE && it.timestamp in mStart..mEnd }
    }
    val elapsedDays = DateHelpers.elapsedDaysInMonth(state.selectedMonthKey).coerceAtLeast(1)
    val dailyAvg = state.monthExpenseSen / elapsedDays.toLong()
    val spendDaysCount = state.dailyHeatmap.count { it.value > 0L }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            InsightsHeader(
                monthKey = state.selectedMonthKey,
                healthScore = state.healthScore?.totalScore,
                activeTab = 1,
                onShiftMonth = onShiftMonth,
                onTabSelected = onNavigateTab
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 148.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // KPI Split
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            EditorialSectionLabel("Daily average")
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = MoneyFormatter.format(dailyAvg, currency),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = FiraCode,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            EditorialSectionLabel("Spend frequency")
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$spendDaysCount days · ${monthExpenses.size} tx",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FiraCode,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }

                // Open Spending Calendar Heatmap (no card wrapper, sharp monochrome intensity grid)
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HorizontalDivider(color = c.hairline, thickness = 0.8.dp)
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EditorialSectionLabel("Spending calendar")
                            Text(
                                text = "Tap day to inspect",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textSecondary
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                                Text(
                                    text = d,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        val totalCells = startOffset + daysInMonth
                        val rows = (totalCells + 6) / 7
                        val onBg = MaterialTheme.colorScheme.onBackground
                        val bg = MaterialTheme.colorScheme.background
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (r in 0 until rows) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    for (col in 0..6) {
                                        val cellIdx = r * 7 + col
                                        val dayNum = cellIdx - startOffset + 1
                                        if (dayNum in 1..daysInMonth) {
                                            val daySpend = state.dailyHeatmap[dayNum] ?: 0L
                                            val intensity = if (daySpend > 0L) (daySpend.toFloat() / maxDaySpend.toFloat()).coerceIn(0.15f, 1f) else 0f
                                            val isSelected = selectedDay == dayNum
                                            val cellColor = when {
                                                daySpend == 0L -> c.surfaceElevated.copy(alpha = 0.7f)
                                                intensity > 0.72f -> c.negative
                                                intensity > 0.42f -> c.warning
                                                else -> c.warningTint
                                            }
                                            val labelColor = when {
                                                daySpend == 0L -> c.textSecondary
                                                intensity > 0.72f -> c.onNegative
                                                intensity > 0.42f -> c.onWarning
                                                else -> c.onWarningTint
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(36.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(cellColor)
                                                    .border(
                                                        width = if (isSelected) 2.dp else 0.dp,
                                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .clickable {
                                                        selectedDay = if (isSelected) null else dayNum
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = FiraCode,
                                                        fontWeight = if (daySpend > 0L) FontWeight.SemiBold else FontWeight.Normal
                                                    ),
                                                    color = labelColor
                                                )
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        selectedDay?.let { day ->
                            val dayAmt = state.dailyHeatmap[day] ?: 0L
                            val dayTxs = monthExpenses.filter { DateHelpers.dayOfMonth(it.timestamp) == day }
                            HorizontalDivider(color = c.hairline, modifier = Modifier.padding(top = 6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Day $day · ${dayTxs.size} expense(s)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = MoneyFormatter.format(dayAmt, currency),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FiraCode),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            dayTxs.forEach { tx ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clickable { onOpenTransaction(tx.id) }
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = tx.merchant.ifBlank { "Expense" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = MoneyFormatter.format(tx.amountSen, currency),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FiraCode),
                                        color = c.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Category Breakdown
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EditorialSectionLabel("By category")
                        if (state.categoryBreakdown.isEmpty()) {
                            Text(
                                text = "No categorized expenses this month.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                        } else {
                            state.categoryBreakdown.forEachIndexed { idx, row ->
                                CategoryBreakdownRow(
                                    row = row,
                                    accentColor = segmentColor(idx, row.colorKey),
                                    currency = currency
                                )
                            }
                        }
                    }
                }

                item { HorizontalDivider(color = c.hairline, thickness = 1.dp) }

                // Top Merchants
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        EditorialSectionLabel("Top merchants")
                        Spacer(modifier = Modifier.height(6.dp))
                        if (state.topMerchants.isEmpty()) {
                            Text(
                                text = "No merchant entries yet this month.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                        } else {
                            state.topMerchants.forEachIndexed { idx, m ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FiraCode),
                                            color = c.textSecondary,
                                            modifier = Modifier.width(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = m.merchant,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${m.count} ${if (m.count == 1) "entry" else "entries"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.textSecondary
                                            )
                                        }
                                    }
                                    Text(
                                        text = MoneyFormatter.format(m.totalSen, currency),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = FiraCode,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                if (idx < state.topMerchants.lastIndex) {
                                    HorizontalDivider(color = c.hairline.copy(alpha = 0.65f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryBreakdownRow(
    row: CategorySpendRow,
    accentColor: Color,
    currency: String
) {
    val c = SakuTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = SakuIcons.forCategory(row.iconKey),
                    contentDescription = row.name,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = row.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${row.sharePercent}%",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                color = c.textSecondary
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = MoneyFormatter.format(row.amountSen, currency),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FiraCode,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(c.hairline)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((row.sharePercent / 100f).coerceIn(0.02f, 1f))
                    .fillMaxHeight()
                    .background(accentColor)
            )
        }
    }
}

/**
 * Screen 12 — Trends & Month-over-Month Comparisons
 */
@Composable
fun TrendsScreen(
    state: SakuUiState,
    onShiftMonth: (Int) -> Unit,
    onNavigateTab: (Int) -> Unit
) {
    BackHandler { onNavigateTab(0) }
    val c = SakuTheme.colors
    val currency = state.prefs.currencyCode
    var rangeMode by remember { mutableIntStateOf(1) } // 0 = 4M, 1 = 6M

    val series = if (rangeMode == 0) state.fourMonthSeries else state.sixMonthSeries
    val avgIncome = if (series.isNotEmpty()) series.sumOf { it.incomeSen } / series.size.toLong() else 0L
    val avgExpense = if (series.isNotEmpty()) series.sumOf { it.expenseSen } / series.size.toLong() else 0L
    val avgNet = avgIncome - avgExpense

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            InsightsHeader(
                monthKey = state.selectedMonthKey,
                healthScore = state.healthScore?.totalScore,
                activeTab = 2,
                onShiftMonth = onShiftMonth,
                onTabSelected = onNavigateTab
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 148.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Range toggle
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EditorialSectionLabel("Income vs expenses")
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            listOf("4M", "6M").forEachIndexed { idx, label ->
                                val active = rangeMode == idx
                                Column(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { rangeMode = idx }
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FiraCode,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = if (active) MaterialTheme.colorScheme.onBackground else c.textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(18.dp)
                                            .height(1.5.dp)
                                            .background(if (active) MaterialTheme.colorScheme.onBackground else Color.Transparent)
                                    )
                                }
                            }
                        }
                    }
                }

                // Dual Trend Spline Chart Card
                item {
                    SakuSurfaceCard(cornerRadius = 24.dp, elevation = 3.dp, contentPadding = 20.dp) {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            LegendDot("Income", c.positive)
                            LegendDot("Expenses", c.negative)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        DualTrendSplineChart(
                            incomeSeries = series.map { it.incomeSen },
                            expenseSeries = series.map { it.expenseSen }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            series.forEach { pt ->
                                Text(
                                    text = pt.label.uppercase(Locale.US),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                                    color = c.textSecondary
                                )
                            }
                        }
                    }
                }

                // Trajectory Left-Accent Callout
                item {
                    val stripColor = if (avgNet >= 0L) c.positive else c.negative
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(1.5.dp)
                                .fillMaxHeight()
                                .background(stripColor)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = if (avgNet >= 0L) "Positive net trajectory" else "Negative average net flow",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Across ${series.size} months you averaged ${MoneyFormatter.format(avgIncome, currency)} income and ${MoneyFormatter.format(avgExpense, currency)} expenses (${MoneyFormatter.format(avgNet, currency, showSign = true)}/mo net).",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                        }
                    }
                }

                item { HorizontalDivider(color = c.hairline, thickness = 1.dp) }

                // Category changes vs previous month
                item {
                    EditorialSectionLabel("Category changes vs prev month")
                }

                if (state.categoryBreakdown.isEmpty()) {
                    item {
                        Text(
                            text = "Record expenses across consecutive months to see category-level percentage shifts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                    }
                } else {
                    items(state.categoryBreakdown, key = { it.categoryId ?: -1L }) { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "${MoneyFormatter.format(row.amountSen, currency)} vs ${MoneyFormatter.format(row.previousAmountSen, currency)} prev",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                                    color = c.textSecondary
                                )
                            }
                            val delta = row.deltaPercent
                            val badgeText = when {
                                delta == null -> "New"
                                abs(delta) < 0.5 -> "0.0%"
                                else -> "${if (delta > 0) "+" else ""}${String.format(Locale.US, "%.1f", delta)}%"
                            }
                            val badgeColor = when {
                                delta == null -> c.textSecondary
                                delta > 5.0 -> c.negative
                                delta < -5.0 -> c.positive
                                else -> c.textSecondary
                            }
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = FiraCode,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = badgeColor
                            )
                        }
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.65f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SakuTheme.colors.textSecondary
        )
    }
}

@Composable
private fun IndicatorCell(
    label: String,
    value: String,
    hint: String,
    ok: Boolean,
    modifier: Modifier = Modifier
) {
    val c = SakuTheme.colors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (ok) c.positive else c.warning)
            )
            Text(
                text = label.uppercase(Locale.US),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = c.textSecondary
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FiraCode,
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = hint,
            style = MaterialTheme.typography.labelSmall,
            color = c.textSecondary
        )
    }
}

@Composable
private fun InsightsDrilldownRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    badgeBg: Color,
    title: String,
    trailing: String,
    trailingColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SakuCategoryBadge(
                icon = icon,
                tint = iconTint,
                containerColor = badgeBg,
                contentDescription = title,
                size = 38.dp,
                iconSize = 18.dp
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = FiraCode, fontWeight = FontWeight.SemiBold),
                color = trailingColor
            )
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = title,
                tint = SakuTheme.colors.textSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun segmentColor(index: Int, colorKey: String): Color {
    val c = SakuTheme.colors
    return when (index % 5) {
        0 -> c.negative
        1 -> c.warning
        2 -> c.info
        3 -> c.positive
        else -> c.textSecondary
    }
}

