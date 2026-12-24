package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SakuTheme
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Tactile warm circular progress ring with rounded stroke caps.
 */
@Composable
fun CircularProgressRing(
    progress: Float,
    ringColor: Color,
    label: String,
    subLabel: String? = null,
    size: Dp = 56.dp,
    strokeWidth: Dp = 5.dp,
    modifier: Modifier = Modifier
) {
    val trackColor = SakuTheme.colors.surfaceElevated
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (clamped > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = clamped * 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (size >= 60.dp) 16.sp else 11.sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            if (subLabel != null) {
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = SakuTheme.colors.textSecondary
                )
            }
        }
    }
}

/**
 * Signature Warm Minimalist Spending Pace Chart:
 * Smooth terracotta spending curve over a soft vertical fade wash,
 * dashed slate-mist historical benchmark, dashed projection tail, and glowing active node.
 */
@Composable
fun SpendingPaceChart(
    actualSeries: List<Long>,
    previousSeries: List<Long>,
    projectedEndSen: Long?,
    totalDays: Int,
    onDayScrub: ((dayIndex: Int, valueSen: Long) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val expenseColor = SakuTheme.colors.negative
    val historyColor = SakuTheme.colors.info
    val bg = MaterialTheme.colorScheme.background
    val hairline = SakuTheme.colors.hairline
    var selectedIdx by remember(actualSeries) { mutableStateOf(actualSeries.lastIndex.coerceAtLeast(0)) }

    val maxVal = max(
        max(actualSeries.maxOrNull() ?: 0L, previousSeries.maxOrNull() ?: 0L),
        max(projectedEndSen ?: 0L, 100_00L)
    ).toFloat()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(144.dp)
            .pointerInput(actualSeries) {
                detectTapGestures { offset ->
                    if (actualSeries.isNotEmpty()) {
                        val idx = ((offset.x / size.width) * (totalDays - 1).coerceAtLeast(1))
                            .roundToInt()
                            .coerceIn(0, actualSeries.lastIndex)
                        selectedIdx = idx
                        onDayScrub?.invoke(idx, actualSeries[idx])
                    }
                }
            }
            .pointerInput(actualSeries) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (actualSeries.isNotEmpty()) {
                        val idx = ((change.position.x / size.width) * (totalDays - 1).coerceAtLeast(1))
                            .roundToInt()
                            .coerceIn(0, actualSeries.lastIndex)
                        selectedIdx = idx
                        onDayScrub?.invoke(idx, actualSeries[idx])
                    }
                }
            }
    ) {
        val leftPad = 2.dp.toPx()
        val rightPad = 6.dp.toPx()
        val topPad = 12.dp.toPx()
        val bottomPad = 8.dp.toPx()
        val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val baseY = topPad + chartH
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

        // Single whisper-thin horizontal guide + crisp baseline
        drawLine(
            color = hairline.copy(alpha = 0.42f),
            start = Offset(leftPad, topPad + chartH * 0.5f),
            end = Offset(size.width - rightPad, topPad + chartH * 0.5f),
            strokeWidth = 0.6.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 7f), 0f)
        )
        drawLine(
            color = hairline.copy(alpha = 0.85f),
            start = Offset(leftPad, baseY),
            end = Offset(size.width - rightPad, baseY),
            strokeWidth = 0.7.dp.toPx()
        )

        val steps = (totalDays - 1).coerceAtLeast(1).toFloat()
        fun xFor(idx: Int): Float = leftPad + (idx / steps).coerceIn(0f, 1f) * chartW
        fun yFor(value: Long): Float = baseY - (value.toFloat() / maxVal).coerceIn(0f, 1f) * chartH

        // Historical comparison curve (subtle dashed slate mist)
        if (previousSeries.size >= 2) {
            val prevPath = buildLinearOrSmoothPath(previousSeries.mapIndexed { i, v -> Offset(xFor(i), yFor(v)) })
            drawPath(
                path = prevPath,
                color = historyColor.copy(alpha = 0.45f),
                style = Stroke(width = 1.25.dp.toPx(), pathEffect = dashEffect, cap = StrokeCap.Round)
            )
        }

        // Projected continuation tail
        if (actualSeries.isNotEmpty() && projectedEndSen != null && actualSeries.lastIndex < totalDays - 1) {
            val startPt = Offset(xFor(actualSeries.lastIndex), yFor(actualSeries.last()))
            val endPt = Offset(xFor(totalDays - 1), yFor(projectedEndSen))
            drawLine(
                color = expenseColor.copy(alpha = 0.40f),
                start = startPt,
                end = endPt,
                strokeWidth = 1.4.dp.toPx(),
                pathEffect = dashEffect,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = expenseColor.copy(alpha = 0.55f),
                radius = 2.5.dp.toPx(),
                center = endPt
            )
        }

        // Actual smooth curve + delicate vertical wash
        if (actualSeries.size >= 2) {
            val points = actualSeries.mapIndexed { i, v -> Offset(xFor(i), yFor(v)) }
            val linePath = buildLinearOrSmoothPath(points)
            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(points.last().x, baseY)
                lineTo(points.first().x, baseY)
                close()
            }
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(expenseColor.copy(alpha = 0.14f), Color.Transparent),
                    startY = topPad,
                    endY = baseY
                )
            )
            drawPath(
                path = linePath,
                color = expenseColor,
                style = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Crisp hairline cursor + refined ring node at active point
        if (actualSeries.isNotEmpty()) {
            val safeIdx = selectedIdx.coerceIn(0, actualSeries.lastIndex)
            val activeX = xFor(safeIdx)
            val activeY = yFor(actualSeries[safeIdx])
            drawLine(
                color = hairline.copy(alpha = 0.7f),
                start = Offset(activeX, topPad),
                end = Offset(activeX, baseY),
                strokeWidth = 0.7.dp.toPx()
            )
            drawCircle(color = expenseColor.copy(alpha = 0.16f), radius = 8.dp.toPx(), center = Offset(activeX, activeY))
            drawCircle(color = bg, radius = 4.5.dp.toPx(), center = Offset(activeX, activeY))
            drawCircle(color = expenseColor, radius = 3.dp.toPx(), center = Offset(activeX, activeY))
        }
    }
}

/**
 * Rounded-cap 4-month Income (sage green) vs Expense (terracotta) bars
 * with a subtle slate-mist net savings indicator dot series.
 */
@Composable
fun CashFlowBarOverlayChart(
    incomeSeries: List<Long>,
    expenseSeries: List<Long>,
    modifier: Modifier = Modifier
) {
    val positive = SakuTheme.colors.positive
    val negative = SakuTheme.colors.negative
    val info = SakuTheme.colors.info
    val hairline = SakuTheme.colors.hairline

    val count = max(incomeSeries.size, expenseSeries.size).coerceAtLeast(1)
    val maxVal = max(
        max(incomeSeries.maxOrNull() ?: 0L, expenseSeries.maxOrNull() ?: 0L),
        100_00L
    ).toFloat()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(156.dp)
    ) {
        val topPad = 14.dp.toPx()
        val bottomPad = 6.dp.toPx()
        val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val baseY = topPad + chartH

        drawLine(
            color = hairline.copy(alpha = 0.55f),
            start = Offset(0f, topPad + chartH * 0.5f),
            end = Offset(size.width, topPad + chartH * 0.5f),
            strokeWidth = 0.8.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f)
        )
        drawLine(hairline, Offset(0f, baseY), Offset(size.width, baseY), 1.dp.toPx())

        val slotW = size.width / count.toFloat()
        val barW = (slotW * 0.19f).coerceIn(8.dp.toPx(), 18.dp.toPx())
        val gap = 5.dp.toPx()
        val radius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
        val netPts = mutableListOf<Offset>()

        for (i in 0 until count) {
            val inc = incomeSeries.getOrElse(i) { 0L }
            val exp = expenseSeries.getOrElse(i) { 0L }
            val isLast = i == count - 1
            val cx = slotW * i + slotW / 2f

            val incH = ((inc.toFloat() / maxVal).coerceIn(0f, 1f) * chartH).coerceAtLeast(4.dp.toPx())
            val expH = ((exp.toFloat() / maxVal).coerceIn(0f, 1f) * chartH).coerceAtLeast(4.dp.toPx())

            drawRoundRect(
                color = if (isLast) positive else positive.copy(alpha = 0.45f),
                topLeft = Offset(cx - barW - gap / 2f, baseY - incH),
                size = Size(barW, incH),
                cornerRadius = radius
            )
            drawRoundRect(
                color = if (isLast) negative else negative.copy(alpha = 0.45f),
                topLeft = Offset(cx + gap / 2f, baseY - expH),
                size = Size(barW, expH),
                cornerRadius = radius
            )
            val net = (inc - exp).coerceAtLeast(0L)
            if (inc > 0L || exp > 0L) {
                val netY = baseY - (net.toFloat() / maxVal).coerceIn(0f, 1f) * chartH
                netPts.add(Offset(cx, netY))
            }
        }

        if (netPts.size >= 2) {
            val netPath = buildLinearOrSmoothPath(netPts)
            drawPath(
                path = netPath,
                color = info.copy(alpha = 0.72f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f))
            )
            netPts.forEachIndexed { idx, pt ->
                drawCircle(
                    color = info,
                    radius = if (idx == netPts.lastIndex) 4.dp.toPx() else 2.5.dp.toPx(),
                    center = pt
                )
            }
        }
    }
}

/**
 * Dual-line trend chart with gentle vertical gradient washes:
 * Sage green (income) vs Warm terracotta (expenses).
 */
@Composable
fun DualTrendSplineChart(
    incomeSeries: List<Long>,
    expenseSeries: List<Long>,
    modifier: Modifier = Modifier
) {
    val positive = SakuTheme.colors.positive
    val negative = SakuTheme.colors.negative
    val bg = MaterialTheme.colorScheme.surface
    val hairline = SakuTheme.colors.hairline

    val count = max(incomeSeries.size, expenseSeries.size).coerceAtLeast(2)
    val maxVal = max(
        max(incomeSeries.maxOrNull() ?: 0L, expenseSeries.maxOrNull() ?: 0L),
        100_00L
    ).toFloat()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(156.dp)
    ) {
        val topPad = 14.dp.toPx()
        val bottomPad = 8.dp.toPx()
        val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val baseY = topPad + chartH

        drawLine(
            color = hairline.copy(alpha = 0.55f),
            start = Offset(0f, topPad + chartH * 0.5f),
            end = Offset(size.width, topPad + chartH * 0.5f),
            strokeWidth = 0.8.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f)
        )
        drawLine(hairline, Offset(0f, baseY), Offset(size.width, baseY), 1.dp.toPx())

        val stepX = size.width / (count - 1).toFloat()
        fun pt(i: Int, v: Long) = Offset(i * stepX, baseY - (v.toFloat() / maxVal).coerceIn(0f, 1f) * chartH)

        if (incomeSeries.size >= 2) {
            val incPts = incomeSeries.mapIndexed { i, v -> pt(i, v) }
            val incPath = buildLinearOrSmoothPath(incPts)
            val incArea = Path().apply {
                addPath(incPath)
                lineTo(incPts.last().x, baseY)
                lineTo(incPts.first().x, baseY)
                close()
            }
            drawPath(
                incArea,
                brush = Brush.verticalGradient(listOf(positive.copy(alpha = 0.16f), Color.Transparent), topPad, baseY)
            )
            drawPath(incPath, positive, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
            drawCircle(positive.copy(alpha = 0.22f), 8.dp.toPx(), incPts.last())
            drawCircle(bg, 4.5.dp.toPx(), incPts.last())
            drawCircle(positive, 3.2.dp.toPx(), incPts.last())
        }

        if (expenseSeries.size >= 2) {
            val expPts = expenseSeries.mapIndexed { i, v -> pt(i, v) }
            val expPath = buildLinearOrSmoothPath(expPts)
            val expArea = Path().apply {
                addPath(expPath)
                lineTo(expPts.last().x, baseY)
                lineTo(expPts.first().x, baseY)
                close()
            }
            drawPath(
                expArea,
                brush = Brush.verticalGradient(listOf(negative.copy(alpha = 0.14f), Color.Transparent), topPad, baseY)
            )
            drawPath(expPath, negative, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
            drawCircle(negative.copy(alpha = 0.20f), 7.5.dp.toPx(), expPts.last())
            drawCircle(bg, 4.5.dp.toPx(), expPts.last())
            drawCircle(negative, 3.2.dp.toPx(), expPts.last())
        }
    }
}

/**
 * Tactile 30-day balance sparkline with delicate vertical area wash.
 */
@Composable
fun BalanceSparklineChart(
    values: List<Long>,
    modifier: Modifier = Modifier,
    lineColor: Color = SakuTheme.colors.positive
) {
    val hairline = SakuTheme.colors.hairline
    val bg = MaterialTheme.colorScheme.background

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(82.dp)
    ) {
        val baseY = size.height - 6.dp.toPx()
        drawLine(hairline, Offset(0f, baseY), Offset(size.width, baseY), 0.8.dp.toPx())
        if (values.size < 2) return@Canvas
        val minV = values.minOrNull() ?: 0L
        val maxV = values.maxOrNull() ?: 1L
        val span = (maxV - minV).coerceAtLeast(1L).toFloat()
        val topPad = 10.dp.toPx()
        val h = (baseY - topPad - 4.dp.toPx()).coerceAtLeast(1f)
        val step = size.width / (values.size - 1).toFloat()
        val pts = values.mapIndexed { i, v ->
            Offset(i * step, topPad + h - ((v - minV).toFloat() / span) * h)
        }
        val path = buildLinearOrSmoothPath(pts)
        val area = Path().apply {
            addPath(path)
            lineTo(pts.last().x, baseY)
            lineTo(pts.first().x, baseY)
            close()
        }
        drawPath(
            area,
            brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.20f), Color.Transparent), topPad, baseY)
        )
        drawPath(path, lineColor, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(lineColor.copy(alpha = 0.20f), 8.dp.toPx(), pts.last())
        drawCircle(bg, 4.5.dp.toPx(), pts.last())
        drawCircle(lineColor, 3.2.dp.toPx(), pts.last())
    }
}

private fun buildLinearOrSmoothPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    for (i in 1 until points.size) {
        val prev = points[i - 1]
        val curr = points[i]
        val ctrlX = (prev.x + curr.x) / 2f
        path.cubicTo(ctrlX, prev.y, ctrlX, curr.y, curr.x, curr.y)
    }
    return path
}
