package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.data.model.DailyTrendPoint
import com.example.data.model.HourlyUsagePoint
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurfaceElevated
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.util.TimeFormatters
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Dual-accent neon radial HUD gauge displaying screen time against the target budget.
 */
@Composable
fun RadialScreenTimeGauge(
    durationMs: Long,
    goalMs: Long,
    caption: String,
    goalCaption: String,
    modifier: Modifier = Modifier,
    diameter: Dp = 208.dp
) {
    val rawRatio = if (goalMs > 0L) durationMs.toFloat() / goalMs.toFloat() else 0f
    val clampedRatio = rawRatio.coerceIn(0f, 1f)
    val animatedRatio by animateFloatAsState(
        targetValue = clampedRatio,
        animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
        label = "radial_gauge_ratio"
    )
    val overBudget = rawRatio > 1f
    val pct = (rawRatio * 100f).roundToInt()

    val arcColors = if (overBudget) {
        listOf(ElectricPurple, SignalAmber, CrimsonAlert)
    } else {
        listOf(DeepPurple, ElectricPurple, HyperCyan, CyanGlow)
    }
    val headColor = if (overBudget) CrimsonAlert else CyanGlow

    Box(
        modifier = modifier.size(diameter),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 15.dp.toPx()
            val tickInset = 4.dp.toPx()
            val arcInset = strokePx + 10.dp.toPx()
            val arcSize = Size(size.width - arcInset * 2f, size.height - arcInset * 2f)
            val topLeft = Offset(arcInset, arcInset)
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRadius = (minOf(size.width, size.height) / 2f) - tickInset

            val startAngle = 140f
            val totalSweep = 260f

            // Outer precision telemetry tick ring
            val tickCount = 32
            for (i in 0..tickCount) {
                val frac = i.toFloat() / tickCount
                val angleDeg = startAngle + totalSweep * frac
                val angleRad = angleDeg * (PI / 180.0)
                val isMajor = i % 4 == 0
                val innerR = outerRadius - if (isMajor) 7.dp.toPx() else 3.5.dp.toPx()
                val startPt = Offset(
                    center.x + (innerR * cos(angleRad)).toFloat(),
                    center.y + (innerR * sin(angleRad)).toFloat()
                )
                val endPt = Offset(
                    center.x + (outerRadius * cos(angleRad)).toFloat(),
                    center.y + (outerRadius * sin(angleRad)).toFloat()
                )
                val lit = frac <= animatedRatio && animatedRatio > 0f
                drawLine(
                    color = when {
                        lit && overBudget -> CrimsonAlert.copy(alpha = 0.85f)
                        lit -> HyperCyan.copy(alpha = if (isMajor) 0.9f else 0.55f)
                        else -> CardBorder.copy(alpha = if (isMajor) 0.95f else 0.45f)
                    },
                    start = startPt,
                    end = endPt,
                    strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Unfilled arc track
            drawArc(
                color = CardSurfaceElevated,
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Active glowing sweep arc
            if (animatedRatio > 0.003f) {
                val sweep = totalSweep * animatedRatio
                val brush = Brush.linearGradient(
                    colors = arcColors,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, 0f)
                )
                // Ambient bloom halo
                drawArc(
                    brush = brush,
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    alpha = 0.22f,
                    style = Stroke(width = strokePx + 10.dp.toPx(), cap = StrokeCap.Round)
                )
                // Main crisp neon arc
                drawArc(
                    brush = brush,
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                // Glowing node tip at arc end
                val headAngleRad = (startAngle + sweep) * (PI / 180.0)
                val arcRadius = arcSize.width / 2f
                val headOffset = Offset(
                    center.x + (arcRadius * cos(headAngleRad)).toFloat(),
                    center.y + (arcRadius * sin(headAngleRad)).toFloat()
                )
                drawCircle(
                    color = headColor.copy(alpha = 0.36f),
                    radius = strokePx * 0.68f,
                    center = headOffset
                )
                drawCircle(
                    color = Color.White,
                    radius = strokePx * 0.24f,
                    center = headOffset
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 26.dp)
        ) {
            Text(
                text = caption.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1
            )
            Text(
                text = TimeFormatters.formatDurationHoursMinutes(durationMs),
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
            StatusPill(
                text = "$pct% · $goalCaption",
                containerColor = if (overBudget) CrimsonAlert.copy(alpha = 0.16f) else CardSurfaceElevated,
                contentColor = if (overBudget) CrimsonAlert else HyperCyan
            )
        }
    }
}

/**
 * Interactive 24-hour vertical neon bar chart for daily usage intensity.
 */
@Composable
fun HourlyBarChart(
    points: List<HourlyUsagePoint>,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 152.dp
) {
    val safePoints = remember(points) {
        if (points.size == 24) points
        else (0..23).map { h -> points.firstOrNull { it.hour == h } ?: HourlyUsagePoint(h, 0L, 0) }
    }
    var selectedHour by remember(safePoints) {
        val peak = safePoints.maxByOrNull { it.durationMs }
        mutableIntStateOf(if (peak != null && peak.durationMs > 0L) peak.hour else -1)
    }
    val maxMs = remember(safePoints) { (safePoints.maxOfOrNull { it.durationMs } ?: 0L).coerceAtLeast(60_000L) }
    val selectedPoint = safePoints.getOrNull(selectedHour)

    Column(modifier = modifier.fillMaxWidth()) {
        ChartReadoutRow(
            leftText = if (selectedPoint != null) {
                buildString {
                    append(TimeFormatters.formatHourBand(selectedPoint.hour))
                    if (!selectedPoint.topAppName.isNullOrBlank()) {
                        append(" · ")
                        append(selectedPoint.topAppName)
                    }
                }
            } else {
                "Tap any hour bar to inspect"
            },
            rightText = if (selectedPoint != null) {
                "${TimeFormatters.formatDurationHoursMinutes(selectedPoint.durationMs)} (${selectedPoint.sessionCount})"
            } else {
                "Peak ${TimeFormatters.formatDurationHoursMinutes(safePoints.maxOfOrNull { it.durationMs } ?: 0L)}"
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .pointerInput(safePoints) {
                    detectTapGestures { offset ->
                        val index = ((offset.x / size.width.coerceAtLeast(1)) * 24f)
                            .toInt()
                            .coerceIn(0, 23)
                        selectedHour = if (selectedHour == index) -1 else index
                    }
                }
        ) {
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { level ->
                val y = size.height * (1f - level)
                drawLine(
                    color = CardBorder.copy(alpha = 0.55f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (level == 1f) null else dashEffect
                )
            }

            val slotWidth = size.width / 24f
            val barWidth = (slotWidth * 0.58f).coerceAtLeast(3.dp.toPx())
            val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

            safePoints.forEachIndexed { index, point ->
                val ratio = (point.durationMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                val barHeight = if (point.durationMs > 0L) (size.height * ratio).coerceAtLeast(4.dp.toPx()) else 2.dp.toPx()
                val left = index * slotWidth + (slotWidth - barWidth) / 2f
                val top = size.height - barHeight
                val isSelected = index == selectedHour

                val brush = when {
                    point.durationMs <= 0L -> Brush.verticalGradient(listOf(CardSurfaceElevated, CardSurfaceElevated))
                    isSelected -> Brush.verticalGradient(listOf(Color.White, CyanGlow, ElectricPurple))
                    ratio > 0.65f -> Brush.verticalGradient(listOf(HyperCyan, ElectricPurple))
                    else -> Brush.verticalGradient(listOf(NeonViolet.copy(alpha = 0.85f), DeepPurple))
                }

                if (isSelected && point.durationMs > 0L) {
                    drawRoundRect(
                        color = HyperCyan.copy(alpha = 0.16f),
                        topLeft = Offset(index * slotWidth, 0f),
                        size = Size(slotWidth, size.height),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }

                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = radius
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf(0, 4, 8, 12, 16, 20, 23).forEach { hour ->
                Text(
                    text = TimeFormatters.formatHourShort(hour),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selectedHour == hour) HyperCyan else TextMuted
                )
            }
        }
    }
}

/**
 * Interactive daily rounded bar chart (supports 7-day weekly dashboard and 14-day app detail).
 */
@Composable
fun DailyBarChart(
    points: List<DailyTrendPoint>,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 158.dp
) {
    if (points.isEmpty()) return
    var selectedIndex by remember(points) { mutableIntStateOf(points.lastIndex) }
    val clampedIndex = selectedIndex.coerceIn(0, points.lastIndex)
    val selected = points[clampedIndex]
    val maxMs = remember(points) { (points.maxOfOrNull { it.durationMs } ?: 0L).coerceAtLeast(60_000L) }
    val avgMs = remember(points) {
        if (points.isEmpty()) 0L else points.sumOf { it.durationMs } / points.size
    }
    val labelStep = if (points.size > 10) 2 else 1

    Column(modifier = modifier.fillMaxWidth()) {
        ChartReadoutRow(
            leftText = "${selected.detailLabel} · ${TimeFormatters.formatOpensLabel(selected.launchCount)}",
            rightText = TimeFormatters.formatDurationHoursMinutes(selected.durationMs)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val idx = ((offset.x / size.width.coerceAtLeast(1)) * points.size)
                            .toInt()
                            .coerceIn(0, points.lastIndex)
                        selectedIndex = idx
                    }
                }
        ) {
            val gridDash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            listOf(0.5f, 1f).forEach { level ->
                val y = size.height * (1f - level)
                drawLine(
                    color = CardBorder.copy(alpha = 0.55f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = gridDash
                )
            }

            val slotWidth = size.width / points.size
            val barWidth = (slotWidth * if (points.size <= 7) 0.48f else 0.58f)
                .coerceIn(6.dp.toPx(), 28.dp.toPx())
            val corner = CornerRadius(7.dp.toPx(), 7.dp.toPx())

            points.forEachIndexed { index, point ->
                val ratio = (point.durationMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                val barHeight = if (point.durationMs > 0L) (size.height * ratio).coerceAtLeast(6.dp.toPx()) else 3.dp.toPx()
                val left = index * slotWidth + (slotWidth - barWidth) / 2f
                val top = size.height - barHeight
                val isSelected = index == clampedIndex

                if (isSelected) {
                    drawRoundRect(
                        color = ElectricPurple.copy(alpha = 0.14f),
                        topLeft = Offset(left - 4.dp.toPx(), 0f),
                        size = Size(barWidth + 8.dp.toPx(), size.height),
                        cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                    )
                }

                val brush = when {
                    point.durationMs <= 0L -> Brush.verticalGradient(listOf(CardSurfaceElevated, CardSurfaceElevated))
                    isSelected -> Brush.verticalGradient(listOf(HyperCyan, ElectricPurple))
                    else -> Brush.verticalGradient(listOf(NeonViolet.copy(alpha = 0.65f), DeepPurple.copy(alpha = 0.8f)))
                }

                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = corner
                )
            }

            if (avgMs > 0L) {
                val avgY = size.height * (1f - (avgMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f))
                drawLine(
                    color = HyperCyan.copy(alpha = 0.72f),
                    start = Offset(0f, avgY),
                    end = Offset(size.width, avgY),
                    strokeWidth = 1.3.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEachIndexed { index, point ->
                val show = index % labelStep == 0 || index == points.lastIndex
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    if (show) {
                        Text(
                            text = point.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (index == clampedIndex) HyperCyan else TextMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        if (avgMs > 0L) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Dashed line: daily avg ${TimeFormatters.formatDurationHoursMinutes(avgMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}

/**
 * Interactive 30-day area telemetry line chart for monthly trends.
 */
@Composable
fun MonthlyAreaChart(
    points: List<DailyTrendPoint>,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 158.dp
) {
    if (points.isEmpty()) return
    var selectedIndex by remember(points) { mutableIntStateOf(points.lastIndex) }
    val clampedIndex = selectedIndex.coerceIn(0, points.lastIndex)
    val selected = points[clampedIndex]
    val maxMs = remember(points) { (points.maxOfOrNull { it.durationMs } ?: 0L).coerceAtLeast(60_000L) }
    val avgMs = remember(points) { points.sumOf { it.durationMs } / points.size }

    Column(modifier = modifier.fillMaxWidth()) {
        ChartReadoutRow(
            leftText = "${selected.detailLabel} · ${TimeFormatters.formatOpensLabel(selected.launchCount)}",
            rightText = TimeFormatters.formatDurationHoursMinutes(selected.durationMs)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        selectedIndex = (ratio * points.lastIndex).roundToInt().coerceIn(0, points.lastIndex)
                    }
                }
        ) {
            val topPad = 8.dp.toPx()
            val bottomPad = 4.dp.toPx()
            val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
            val stepX = if (points.size > 1) size.width / (points.size - 1) else size.width

            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            listOf(0.5f, 1f).forEach { lvl ->
                val y = topPad + usableH * (1f - lvl)
                drawLine(
                    color = CardBorder.copy(alpha = 0.5f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dash
                )
            }

            val coords = points.mapIndexed { idx, pt ->
                val x = idx * stepX
                val ratio = (pt.durationMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                val y = topPad + usableH * (1f - ratio)
                Offset(x, y)
            }

            val linePath = Path().apply {
                coords.forEachIndexed { idx, pt ->
                    if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                }
            }

            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, size.height)
                lineTo(coords.first().x, size.height)
                close()
            }

            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        ElectricPurple.copy(alpha = 0.42f),
                        HyperCyan.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    startY = topPad,
                    endY = size.height
                )
            )

            drawPath(
                path = linePath,
                brush = Brush.horizontalGradient(listOf(ElectricPurple, HyperCyan)),
                style = Stroke(
                    width = 2.4.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            if (avgMs > 0L) {
                val avgY = topPad + usableH * (1f - (avgMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f))
                drawLine(
                    color = NeonViolet.copy(alpha = 0.65f),
                    start = Offset(0f, avgY),
                    end = Offset(size.width, avgY),
                    strokeWidth = 1.1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                )
            }

            val focus = coords[clampedIndex]
            drawLine(
                color = HyperCyan.copy(alpha = 0.55f),
                start = Offset(focus.x, topPad),
                end = Offset(focus.x, size.height),
                strokeWidth = 1.2.dp.toPx()
            )
            drawCircle(
                color = HyperCyan.copy(alpha = 0.28f),
                radius = 9.dp.toPx(),
                center = focus
            )
            drawCircle(
                color = HyperCyan,
                radius = 4.5.dp.toPx(),
                center = focus
            )
            drawCircle(
                color = Color.White,
                radius = 2.dp.toPx(),
                center = focus
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        val tickIndices = listOf(0, points.lastIndex / 3, (points.lastIndex * 2) / 3, points.lastIndex).distinct()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            tickIndices.forEach { idx ->
                Text(
                    text = points[idx].detailLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (idx == clampedIndex) HyperCyan else TextMuted
                )
            }
        }
    }
}

/**
 * Interactive 24-hour horizontal heat strip highlighting active hours of a day.
 */
@Composable
fun HourlyActivityStrip(
    points: List<HourlyUsagePoint>,
    selectedHour: Int?,
    onHourTap: ((Int) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val safePoints = remember(points) {
        if (points.size == 24) points
        else (0..23).map { h -> points.firstOrNull { it.hour == h } ?: HourlyUsagePoint(h, 0L, 0) }
    }
    val maxMs = remember(safePoints) { (safePoints.maxOfOrNull { it.durationMs } ?: 0L).coerceAtLeast(60_000L) }

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(CardSurfaceElevated)
                .then(
                    if (onHourTap != null) {
                        Modifier.pointerInput(safePoints) {
                            detectTapGestures { offset ->
                                val hour = ((offset.x / size.width.coerceAtLeast(1)) * 24f)
                                    .toInt()
                                    .coerceIn(0, 23)
                                onHourTap(hour)
                            }
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            val gap = 2.dp.toPx()
            val cellWidth = (size.width - gap * 25f) / 24f
            safePoints.forEachIndexed { idx, pt ->
                val ratio = (pt.durationMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                val left = gap + idx * (cellWidth + gap)
                val color = when {
                    pt.durationMs <= 0L -> CardBorder.copy(alpha = 0.35f)
                    ratio > 0.65f -> HyperCyan
                    ratio > 0.30f -> ElectricPurple
                    else -> NeonViolet.copy(alpha = 0.55f)
                }
                val isSelected = selectedHour == idx
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, if (isSelected) 2.dp.toPx() else 4.dp.toPx()),
                    size = Size(cellWidth.coerceAtLeast(2f), size.height - if (isSelected) 4.dp.toPx() else 8.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
                if (isSelected) {
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(left, 2.dp.toPx()),
                        size = Size(cellWidth.coerceAtLeast(2f), size.height - 4.dp.toPx()),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf(0, 6, 12, 18, 23).forEach { h ->
                Text(
                    text = TimeFormatters.formatHourShort(h),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selectedHour == h) HyperCyan else TextMuted
                )
            }
        }
    }
}

@Composable
private fun ChartReadoutRow(
    leftText: String,
    rightText: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CardSurfaceElevated.copy(alpha = 0.72f))
            .border(0.75.dp, CardBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = leftText,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = rightText,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = HyperCyan,
            maxLines = 1,
            softWrap = false
        )
    }
}
