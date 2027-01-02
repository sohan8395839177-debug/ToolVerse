package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Locale

data class ChartSlice(
    val label: String,
    val value: Double,
    val color: Color,
    val valueLabel: String? = null
)

data class StackedBarPoint(
    val label: String,
    val primaryValue: Double,
    val secondaryValue: Double
)

data class BarMetricItem(
    val label: String,
    val value: Double,
    val displayValue: String,
    val color: Color,
    val maxOverride: Double? = null
)

@Composable
fun AnalyticsCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}

@Composable
fun KpiMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    sublabel: String? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!sublabel.isNullOrBlank()) {
                Text(
                    text = sublabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun DonutBreakdownChart(
    slices: List<ChartSlice>,
    centerValue: String,
    centerLabel: String,
    modifier: Modifier = Modifier,
    chartSize: Dp = 132.dp,
    strokeWidth: Dp = 18.dp
) {
    val positiveSlices = slices.filter { it.value > 0.0 }
    val total = positiveSlices.sumOf { it.value }.coerceAtLeast(0.0)
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "donut_progress"
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier.size(chartSize),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(chartSize)) {
                val strokePx = strokeWidth.toPx()
                val pad = strokePx / 2f + 2f
                val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                val topLeft = Offset(pad, pad)
                val stroke = Stroke(width = strokePx, cap = StrokeCap.Butt)

                if (total <= 0.0) {
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke
                    )
                } else {
                    val gap = if (positiveSlices.size > 1) 2.5f else 0f
                    var startAngle = -90f
                    positiveSlices.forEach { slice ->
                        val fullSweep = ((slice.value / total) * 360f).toFloat()
                        val drawSweep = ((fullSweep - gap).coerceAtLeast(1f)) * animProgress
                        drawArc(
                            color = slice.color,
                            startAngle = startAngle,
                            sweepAngle = drawSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = stroke
                        )
                        startAngle += fullSweep
                    }
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 20.dp)
            ) {
                Text(
                    text = centerValue,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = centerLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (positiveSlices.isEmpty()) {
                Text(
                    text = "Enter values to view breakdown.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                positiveSlices.forEach { slice ->
                    val pct = if (total > 0) (slice.value / total * 100.0) else 0.0
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(slice.color)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = slice.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = slice.valueLabel ?: String.format(Locale.US, "%.0f%%", pct),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StackedBarTrendChart(
    points: List<StackedBarPoint>,
    primaryLabel: String,
    primaryColor: Color,
    secondaryLabel: String,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 156.dp,
    valueFormatter: (Double) -> String = { compactFormatNumber(it) }
) {
    if (points.isEmpty()) return
    val sampled = rememberSampledStackedPoints(points, maxBars = 14)
    val maxTotal = sampled.maxOfOrNull { it.primaryValue + it.secondaryValue }?.coerceAtLeast(1.0) ?: 1.0
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "stacked_bar_progress"
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Max: ${valueFormatter(maxTotal)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(label = primaryLabel, color = primaryColor)
                LegendDot(label = secondaryLabel, color = secondaryColor)
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val w = size.width
            val h = size.height
            val bottomPad = 6f
            val usableH = (h - bottomPad - 8f).coerceAtLeast(20f)

            // Reference horizontal grid lines
            listOf(0f, 0.5f, 1f).forEach { frac ->
                val y = h - bottomPad - usableH * frac
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = if (frac == 0f) 2f else 1f
                )
            }

            val slotW = w / sampled.size.coerceAtLeast(1)
            val barW = (slotW * 0.64f).coerceIn(6f, 38f)

            sampled.forEachIndexed { idx, pt ->
                val cx = slotW * idx + (slotW - barW) / 2f
                val pH = ((pt.primaryValue / maxTotal) * usableH * animProgress).toFloat().coerceAtLeast(0f)
                val sH = ((pt.secondaryValue / maxTotal) * usableH * animProgress).toFloat().coerceAtLeast(0f)
                val pTop = h - bottomPad - pH
                val sTop = pTop - sH

                if (pH > 0f) {
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(cx, pTop),
                        size = Size(barW, pH),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
                if (sH > 0f) {
                    drawRoundRect(
                        color = secondaryColor,
                        topLeft = Offset(cx, sTop),
                        size = Size(barW, sH),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = sampled.first().label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (sampled.size >= 3) {
                Text(
                    text = sampled[sampled.size / 2].label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = sampled.last().label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AreaLineChart(
    values: List<Double>,
    labels: List<String>,
    lineColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 144.dp,
    secondaryValues: List<Double>? = null,
    secondaryColor: Color? = null,
    primaryLegend: String? = null,
    secondaryLegend: String? = null,
    valueFormatter: (Double) -> String = { compactFormatNumber(it) }
) {
    if (values.size < 2) return
    val allMax = maxOf(
        values.maxOrNull() ?: 1.0,
        secondaryValues?.maxOrNull() ?: 0.0
    ).coerceAtLeast(1.0)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    val surfaceColor = MaterialTheme.colorScheme.surface

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Peak: ${valueFormatter(allMax)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (primaryLegend != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(label = primaryLegend, color = lineColor)
                    if (secondaryLegend != null && secondaryColor != null) {
                        LegendDot(label = secondaryLegend, color = secondaryColor)
                    }
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val w = size.width
            val h = size.height
            val padY = 12f
            val padX = 8f
            val usableW = (w - padX * 2f).coerceAtLeast(10f)
            val usableH = (h - padY * 2f).coerceAtLeast(10f)

            listOf(0f, 0.5f, 1f).forEach { frac ->
                val y = h - padY - usableH * frac
                drawLine(gridColor, Offset(padX, y), Offset(w - padX, y), strokeWidth = if (frac == 0f) 2f else 1f)
            }

            fun ptAt(idx: Int, total: Int, v: Double): Offset {
                val x = padX + (idx.toFloat() / (total - 1).coerceAtLeast(1)) * usableW
                val y = h - padY - ((v / allMax).toFloat().coerceIn(0f, 1f)) * usableH
                return Offset(x, y)
            }

            // Optional secondary line (e.g., total contributions baseline)
            if (secondaryValues != null && secondaryValues.size >= 2 && secondaryColor != null) {
                val secPath = Path()
                secondaryValues.forEachIndexed { idx, v ->
                    val p = ptAt(idx, secondaryValues.size, v)
                    if (idx == 0) secPath.moveTo(p.x, p.y) else secPath.lineTo(p.x, p.y)
                }
                drawPath(secPath, color = secondaryColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
            }

            // Primary line & soft gradient fill
            val linePath = Path()
            val fillPath = Path()
            values.forEachIndexed { idx, v ->
                val p = ptAt(idx, values.size, v)
                if (idx == 0) {
                    linePath.moveTo(p.x, p.y)
                    fillPath.moveTo(p.x, h - padY)
                    fillPath.lineTo(p.x, p.y)
                } else {
                    linePath.lineTo(p.x, p.y)
                    fillPath.lineTo(p.x, p.y)
                }
            }
            val lastPt = ptAt(values.lastIndex, values.size, values.last())
            fillPath.lineTo(lastPt.x, h - padY)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f)),
                    startY = padY,
                    endY = h - padY
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 5f, cap = StrokeCap.Round)
            )
            // Start & End highlight dots
            val firstPt = ptAt(0, values.size, values.first())
            listOf(firstPt, lastPt).forEach { pt ->
                drawCircle(color = surfaceColor, radius = 8f, center = pt)
                drawCircle(color = lineColor, radius = 5.5f, center = pt)
            }
        }

        if (labels.size >= 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(labels.first(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (labels.size >= 3) {
                    Text(labels[labels.size / 2], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(labels.last(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun HorizontalProgressBars(
    items: List<BarMetricItem>,
    modifier: Modifier = Modifier,
    barHeight: Dp = 10.dp
) {
    if (items.isEmpty()) return
    val fallbackMax = items.maxOfOrNull { it.value }?.coerceAtLeast(1.0) ?: 1.0
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { item ->
            val max = (item.maxOverride ?: fallbackMax).coerceAtLeast(1.0)
            val targetFraction = (item.value / max).toFloat().coerceIn(0f, 1f)
            val animFrac by animateFloatAsState(
                targetValue = targetFraction,
                animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
                label = "hbar_${item.label}"
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = item.displayValue,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = item.color
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                        .clip(RoundedCornerShape(99.dp))
                        .background(trackColor)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animFrac)
                            .height(barHeight)
                            .clip(RoundedCornerShape(99.dp))
                            .background(item.color)
                    )
                }
            }
        }
    }
}

@Composable
fun SpectrumMeterBar(
    fraction: Float,
    segments: List<Pair<String, Color>>,
    modifier: Modifier = Modifier,
    height: Dp = 12.dp
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val markerColor = MaterialTheme.colorScheme.onSurface
    val ringColor = MaterialTheme.colorScheme.surface

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height + 10.dp)
        ) {
            val barH = height.toPx()
            val topY = (size.height - barH) / 2f
            val segW = size.width / segments.size.coerceAtLeast(1)
            segments.forEachIndexed { idx, (_, color) ->
                val x = idx * segW
                val gap = if (idx < segments.lastIndex) 3f else 0f
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, topY),
                    size = Size((segW - gap).coerceAtLeast(2f), barH),
                    cornerRadius = CornerRadius(barH / 2f, barH / 2f)
                )
            }
            val markerX = (clamped * size.width).coerceIn(8f, size.width - 8f)
            drawCircle(color = ringColor, radius = barH * 0.78f, center = Offset(markerX, size.height / 2f))
            drawCircle(color = markerColor, radius = barH * 0.50f, center = Offset(markerX, size.height / 2f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            segments.forEach { (label, _) ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

private fun rememberSampledStackedPoints(points: List<StackedBarPoint>, maxBars: Int): List<StackedBarPoint> {
    if (points.size <= maxBars) return points
    val step = (points.size - 1).toFloat() / (maxBars - 1)
    return (0 until maxBars).map { i ->
        points[(i * step).toInt().coerceIn(0, points.lastIndex)]
    }
}

fun compactFormatNumber(value: Double): String {
    val absVal = kotlin.math.abs(value)
    return when {
        absVal >= 1_000_000 -> String.format(Locale.US, "$%.2fM", value / 1_000_000.0)
        absVal >= 1_000 -> String.format(Locale.US, "$%.1fK", value / 1_000.0)
        else -> String.format(Locale.US, "$%.0f", value)
    }
}
