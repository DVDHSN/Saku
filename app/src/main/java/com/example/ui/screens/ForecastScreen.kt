package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.DateHelpers
import com.example.domain.ForecastConfidence
import com.example.domain.MoneyFormatter
import com.example.ui.SakuUiState
import com.example.ui.components.EditorialCalloutBlock
import com.example.ui.components.EditorialSectionLabel
import com.example.ui.components.HairlineUnderlineTabs
import com.example.ui.components.SakuSurfaceCard
import com.example.ui.theme.FiraCode
import com.example.ui.theme.SakuTheme

@Composable
fun ForecastScreen(
    state: SakuUiState,
    onNavigateTab: (Int) -> Unit
) {
    BackHandler { onNavigateTab(0) }
    val c = SakuTheme.colors
    val currency = state.prefs.currencyCode
    val forecast = state.forecast
    var showAssumptions by remember { mutableStateOf(false) }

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
                    Text(
                        text = DateHelpers.formatMonthLabel(state.selectedMonthKey, long = true),
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textSecondary
                    )
                }
                if (forecast != null) {
                    val confColor = when (forecast.confidence) {
                        ForecastConfidence.HIGH -> c.positive
                        ForecastConfidence.MEDIUM -> c.warning
                        else -> c.info
                    }
                    Text(
                        text = forecast.confidence.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FiraCode,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = androidx.compose.ui.unit.TextUnit(0.8f, androidx.compose.ui.unit.TextUnitType.Sp)
                        ),
                        color = confColor
                    )
                }
            }

            HairlineUnderlineTabs(
                tabs = listOf("Overview", "Spending", "Trends", "Forecast"),
                selectedIndex = 3,
                onSelect = onNavigateTab
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 148.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (forecast == null || !forecast.hasEnoughData) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.TrendingUp,
                                contentDescription = "Insufficient forecast data",
                                tint = c.textSecondary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Not enough history to forecast",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = forecast?.reasonIfInsufficient ?: "Record at least 3 expense entries to unlock deterministic estimates.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    // Hero estimated end-of-month balance
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                EditorialSectionLabel("Est. month-end balance")
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = MoneyFormatter.format(forecast.expectedEndBalanceSen, currency),
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontFamily = FiraCode,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (forecast.expectedEndBalanceSen >= 0L) MaterialTheme.colorScheme.onBackground else c.negative
                                )
                            }
                            TextButton(
                                onClick = { showAssumptions = true },
                                modifier = Modifier.testTag("forecast_assumptions_btn")
                            ) {
                                Icon(Icons.Outlined.Info, contentDescription = "How calculated", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Method", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    if (forecast.cashFlowPressureWarning) {
                        item {
                            EditorialCalloutBlock(accentColor = c.warning) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.WarningAmber, contentDescription = "Cash-flow pressure", tint = c.warning, modifier = Modifier.size(16.dp))
                                    Text("Cash-flow pressure ahead", style = MaterialTheme.typography.labelLarge, color = c.warning)
                                }
                                Text(
                                    "Projected spending and upcoming commitments exceed expected income this month.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary
                                )
                            }
                        }
                    }

                    // Actual vs Estimated split (open hairline rows, no card container)
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(color = c.hairline, thickness = 0.8.dp)
                            Spacer(modifier = Modifier.height(2.dp))
                            EditorialSectionLabel("Actual vs estimated")
                            ForecastMetricRow("Actual spent so far", MoneyFormatter.format(forecast.actualExpenseSen, currency), if (forecast.actualExpenseSen > 0L) c.negative else MaterialTheme.colorScheme.onBackground)
                            ForecastMetricRow("Est. unpaid bills", MoneyFormatter.format(forecast.committedUpcomingBillsSen, currency), c.info)
                            ForecastMetricRow("Est. upcoming subs", MoneyFormatter.format(forecast.committedUpcomingSubsSen, currency), c.info)
                            ForecastMetricRow("Est. variable spend", MoneyFormatter.format(forecast.projectedVariableRemainingSen, currency), c.info)
                            HorizontalDivider(color = c.hairline, thickness = 0.8.dp)
                            ForecastMetricRow("Est. monthly total", MoneyFormatter.format(forecast.expectedTotalExpenseSen, currency), MaterialTheme.colorScheme.onBackground, bold = true)
                            ForecastMetricRow(
                                "Est. monthly savings",
                                MoneyFormatter.format(forecast.expectedSavingsSen, currency, showSign = true),
                                if (forecast.expectedSavingsSen >= 0L) c.positive else c.negative,
                                bold = true
                            )
                            HorizontalDivider(color = c.hairline, thickness = 0.8.dp)
                        }
                    }

                    // Projected Balance Timeline
                    if (forecast.balanceTimeline.size >= 2) {
                        item {
                            SakuSurfaceCard(cornerRadius = 24.dp, elevation = 3.dp) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    EditorialSectionLabel("Projected balance trajectory")
                                    ForecastTimelineChart(
                                        values = forecast.balanceTimeline.map { it.second },
                                        lineColor = if (forecast.cashFlowPressureWarning) c.warning else c.info
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        forecast.balanceTimeline.forEach { (label, balanceSen) ->
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(label, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                                                Text(
                                                    MoneyFormatter.formatCompact(balanceSen, currency),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                                                    color = MaterialTheme.colorScheme.onBackground
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Category projections
                    if (forecast.categoryForecasts.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                HorizontalDivider(color = c.hairline)
                                Spacer(modifier = Modifier.height(4.dp))
                                EditorialSectionLabel("Category estimates")
                            }
                        }
                        items(forecast.categoryForecasts) { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        row.categoryName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        "Actual ${MoneyFormatter.formatCompact(row.actualSpentSen, currency)}" +
                                            if (row.historicalAvgSen > 0L) " · Avg ${MoneyFormatter.formatCompact(row.historicalAvgSen, currency)}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.textSecondary
                                    )
                                }
                                Text(
                                    "Est. ${MoneyFormatter.formatCompact(row.projectedEndSen, currency)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = FiraCode),
                                    color = c.info
                                )
                            }
                            HorizontalDivider(color = c.hairline)
                        }
                    }

                    // Goal completion estimates
                    if (forecast.goalForecasts.isNotEmpty()) {
                        item {
                            EditorialSectionLabel("Goal ETAs")
                        }
                        items(forecast.goalForecasts) { g ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        g.goalName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        "${MoneyFormatter.formatCompact(g.remainingSen, currency)} remaining",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.textSecondary
                                    )
                                }
                                Text(
                                    g.estimatedLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = FiraCode),
                                    color = c.positive
                                )
                            }
                            HorizontalDivider(color = c.hairline)
                        }
                    }
                }
            }
        }
    }

    if (showAssumptions && forecast != null) {
        AlertDialog(
            onDismissRequest = { showAssumptions = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Calculation method", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Deterministic offline model (${forecast.confidence.label}). No AI or external services are used.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                    HorizontalDivider(color = c.hairline)
                    forecast.assumptions.forEach { line ->
                        Text("• $line", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAssumptions = false }) {
                    Text("Close", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}

@Composable
private fun ForecastMetricRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    bold: Boolean = false
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal),
            color = if (bold) MaterialTheme.colorScheme.onSurface else SakuTheme.colors.textSecondary
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = FiraCode,
                fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = valueColor
        )
    }
}

@Composable
private fun ForecastTimelineChart(
    values: List<Long>,
    lineColor: androidx.compose.ui.graphics.Color
) {
    val hairline = SakuTheme.colors.hairline
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
    ) {
        if (values.size < 2) return@Canvas
        val minV = values.minOrNull() ?: 0L
        val maxV = values.maxOrNull() ?: 1L
        val range = (maxV - minV).coerceAtLeast(1L).toFloat()
        val padY = 14f
        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
        val stepX = size.width / (values.size - 1).toFloat()

        drawLine(hairline, Offset(0f, size.height - 2f), Offset(size.width, size.height - 2f), strokeWidth = 1f)

        val points = values.mapIndexed { idx, v ->
            Offset(idx * stepX, padY + usableH * (1f - ((v - minV).toFloat() / range)))
        }
        val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.16f), lineColor.copy(alpha = 0.0f)),
                startY = 0f,
                endY = size.height
            )
        )
        drawPath(linePath, color = lineColor, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash))
        points.forEach { p ->
            drawCircle(lineColor.copy(alpha = 0.22f), radius = 4.5.dp.toPx(), center = p)
            drawCircle(lineColor, radius = 2.6.dp.toPx(), center = p)
        }
    }
}
