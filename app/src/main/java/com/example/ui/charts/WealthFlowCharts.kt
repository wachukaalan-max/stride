package com.example.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.NetWorthPoint
import com.example.model.StrideCurrency
import com.example.model.WealthGraphStyle
import com.example.ui.theme.StrideColors
import com.example.viewmodel.StrideDashboardData
import kotlin.math.max
import kotlin.math.min

@Composable
fun WealthFlowChart(
    data: StrideDashboardData,
    style: WealthGraphStyle,
    modifier: Modifier = Modifier
) {
    val points = rememberChartPoints(data)
    if (points.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(190.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "No wealth history yet",
                    style = MaterialTheme.typography.titleSmall,
                    color = StrideColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Add an account, asset, or transaction to plot your Wealth Flow.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StrideColors.TextMuted
                )
            }
        }
        return
    }

    if (style == WealthGraphStyle.RADIAL_RINGS) {
        ConcentricRingsChart(data = data, modifier = modifier)
        return
    }

    val netValues = points.map { data.toMajorValue(it.netWorthCents) }
    val assetValues = points.map { data.toMajorValue(it.assetsCents) }
    val liabilityValues = points.map { data.toMajorValue(it.liabilitiesCents) }

    val allVals = when (style) {
        WealthGraphStyle.MULTI_GLOW -> netValues + assetValues + liabilityValues
        WealthGraphStyle.WAVE_OVERLAP -> assetValues + netValues
        WealthGraphStyle.NEON_ZIGZAG -> netValues + assetValues
        else -> netValues
    }
    val rawMin = allVals.minOrNull() ?: 0f
    val rawMax = allVals.maxOrNull() ?: 100f
    val padding = ((rawMax - rawMin).coerceAtLeast(10f)) * 0.15f
    val minY = (rawMin - padding).let { if (rawMin >= 0f) max(0f, it) else it }
    val maxY = rawMax + padding
    val range = (maxY - minY).coerceAtLeast(1f)

    val stepLabels = listOf(maxY, minY + range * 0.66f, minY + range * 0.33f, minY)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(185.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .width(56.dp)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                stepLabels.forEach { v ->
                    Text(
                        text = formatAxisCompact(v, data.displayCurrency),
                        style = MaterialTheme.typography.bodySmall,
                        color = StrideColors.TextMuted
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp, horizontal = 6.dp)
            ) {
                val w = size.width
                val h = size.height

                // Horizontal subtle grid lines
                for (i in 0..3) {
                    val y = h * (i / 3f)
                    drawLine(
                        color = Color.White.copy(alpha = 0.06f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                fun xAt(index: Int): Float =
                    if (points.size == 1) w / 2f else (index.toFloat() / (points.size - 1)) * w

                fun yAt(value: Float): Float =
                    h - (((value - minY) / range).coerceIn(0f, 1f) * h)

                when (style) {
                    WealthGraphStyle.GRADIENT_SPLINE -> {
                        val coords = netValues.mapIndexed { i, v -> Offset(xAt(i), yAt(v)) }
                        val strokePath = buildSmoothPath(coords)
                        val fillPath = Path().apply {
                            addPath(strokePath)
                            lineTo(coords.last().x, h)
                            lineTo(coords.first().x, h)
                            close()
                        }
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                listOf(
                                    StrideColors.AccentViolet.copy(alpha = 0.25f),
                                    StrideColors.StrideEmerald.copy(alpha = 0.05f),
                                    Color.Transparent
                                )
                            )
                        )
                        drawPath(
                            path = strokePath,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    StrideColors.InflowCyan,
                                    StrideColors.AccentViolet,
                                    StrideColors.AccentPink,
                                    StrideColors.StrideEmerald
                                )
                            ),
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                        coords.forEach { pt ->
                            drawCircle(color = StrideColors.AmoledBlack, radius = 4.5.dp.toPx(), center = pt)
                            drawCircle(color = StrideColors.StrideEmerald, radius = 3.dp.toPx(), center = pt)
                        }
                    }

                    WealthGraphStyle.WAVE_OVERLAP -> {
                        val c1 = assetValues.mapIndexed { i, v -> Offset(xAt(i), yAt(v)) }
                        val c2 = netValues.mapIndexed { i, v -> Offset(xAt(i), yAt(v)) }
                        drawAreaCurve(c1, StrideColors.InflowCyan)
                        drawAreaCurve(c2, StrideColors.AccentPink)
                    }

                    WealthGraphStyle.MULTI_GLOW -> {
                        drawGlowLine(assetValues.mapIndexed { i, v -> Offset(xAt(i), yAt(v)) }, StrideColors.InflowCyan)
                        drawGlowLine(netValues.mapIndexed { i, v -> Offset(xAt(i), yAt(v)) }, StrideColors.StrideEmerald)
                        drawGlowLine(liabilityValues.mapIndexed { i, v -> Offset(xAt(i), yAt(v)) }, StrideColors.WarningAmber)
                    }

                    WealthGraphStyle.STACKED_CAPSULE -> {
                        val barCount = points.size.coerceAtLeast(1)
                        val slotW = w / barCount
                        val barW = min(slotW * 0.56f, 22.dp.toPx())
                        points.forEachIndexed { idx, _ ->
                            val cx = idx * slotW + (slotW - barW) / 2f
                            val netTop = yAt(netValues[idx])
                            val assetTop = yAt(assetValues[idx])
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    listOf(StrideColors.AccentViolet, StrideColors.AccentViolet.copy(alpha = 0.35f))
                                ),
                                topLeft = Offset(cx, assetTop),
                                size = Size(barW, (h - assetTop).coerceAtLeast(4f)),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                            )
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    listOf(StrideColors.StrideEmerald, StrideColors.StrideEmerald.copy(alpha = 0.45f))
                                ),
                                topLeft = Offset(cx, netTop),
                                size = Size(barW, (h - netTop).coerceAtLeast(4f)),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                            )
                        }
                    }

                    WealthGraphStyle.NEON_ZIGZAG -> {
                        val cNet = netValues.mapIndexed { i, v -> Offset(xAt(i), yAt(v)) }
                        val cAst = assetValues.mapIndexed { i, v -> Offset(xAt(i), yAt(v)) }
                        drawLinearPulse(cAst, StrideColors.AccentOrange)
                        drawLinearPulse(cNet, StrideColors.StrideEmerald)
                    }

                    WealthGraphStyle.RADIAL_RINGS -> Unit
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 56.dp, end = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val labelsToShow = if (points.size <= 6) {
                points.map { it.label }
            } else {
                listOf(
                    points.first().label,
                    points[points.size / 3].label,
                    points[(points.size * 2) / 3].label,
                    points.last().label
                )
            }
            labelsToShow.forEach { lbl ->
                Text(
                    text = lbl,
                    style = MaterialTheme.typography.bodySmall,
                    color = StrideColors.TextMuted
                )
            }
        }
    }
}

@Composable
private fun ConcentricRingsChart(
    data: StrideDashboardData,
    modifier: Modifier = Modifier
) {
    val savingsPct = (data.savingsRatePercent / 30.0).toFloat().coerceIn(0.05f, 1f)
    val goalsPct = (data.activeGoalsAvgPercent / 100f).coerceIn(0.05f, 1f)
    val lifePct = (data.overallLifeScore / 100f).coerceIn(0.05f, 1f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(190.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                val diameter = min(size.width, size.height)
                val center = Offset(size.width / 2f, size.height / 2f)
                val rings = listOf(
                    Triple(diameter * 0.92f, lifePct, StrideColors.StrideEmerald),
                    Triple(diameter * 0.68f, goalsPct, StrideColors.InflowCyan),
                    Triple(diameter * 0.44f, savingsPct, StrideColors.WarningAmber)
                )
                val strokeW = 11.dp.toPx()
                rings.forEach { (d, progress, color) ->
                    val topLeft = Offset(center.x - d / 2f, center.y - d / 2f)
                    val sz = Size(d, d)
                    drawArc(
                        color = Color.White.copy(alpha = 0.08f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = sz,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = color,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = sz,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }
            }
            Text(
                text = "${data.overallLifeScore}%",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = StrideColors.TextPrimary
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RingLegendRow("Life Score", "${data.overallLifeScore}%", StrideColors.StrideEmerald)
            RingLegendRow("Goals Avg", "${data.activeGoalsAvgPercent}%", StrideColors.InflowCyan)
            RingLegendRow("Savings Pace", "${data.savingsRatePercent.toInt()}%", StrideColors.WarningAmber)
        }
    }
}

@Composable
private fun RingLegendRow(label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(10.dp)
                .height(10.dp)
                .background(color, shape = androidx.compose.foundation.shape.CircleShape)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(label, style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
            Text(value, style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAreaCurve(
    coords: List<Offset>,
    color: Color
) {
    if (coords.isEmpty()) return
    val strokePath = buildSmoothPath(coords)
    val fillPath = Path().apply {
        addPath(strokePath)
        lineTo(coords.last().x, size.height)
        lineTo(coords.first().x, size.height)
        close()
    }
    drawPath(
        path = fillPath,
        brush = Brush.verticalGradient(
            listOf(color.copy(alpha = 0.28f), Color.Transparent)
        )
    )
    drawPath(
        path = strokePath,
        color = color,
        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGlowLine(
    coords: List<Offset>,
    color: Color
) {
    if (coords.isEmpty()) return
    val path = buildSmoothPath(coords)
    drawPath(
        path = path,
        color = color.copy(alpha = 0.24f),
        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
    )
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLinearPulse(
    coords: List<Offset>,
    color: Color
) {
    if (coords.isEmpty()) return
    val path = Path().apply {
        moveTo(coords.first().x, coords.first().y)
        for (i in 1 until coords.size) {
            lineTo(coords[i].x, coords[i].y)
        }
    }
    drawPath(
        path = path,
        color = color.copy(alpha = 0.22f),
        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = 2.5.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = PathEffect.cornerPathEffect(4.dp.toPx())
        )
    )
    coords.forEach { pt ->
        drawCircle(color = color, radius = 3.2.dp.toPx(), center = pt)
    }
}

private fun buildSmoothPath(coords: List<Offset>): Path {
    val path = Path()
    if (coords.isEmpty()) return path
    path.moveTo(coords.first().x, coords.first().y)
    if (coords.size == 1) {
        path.lineTo(coords.first().x + 1f, coords.first().y)
        return path
    }
    for (i in 0 until coords.size - 1) {
        val p0 = coords[i]
        val p1 = coords[i + 1]
        val cx = (p0.x + p1.x) / 2f
        path.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
    }
    return path
}

private fun rememberChartPoints(data: StrideDashboardData): List<NetWorthPoint> {
    if (data.netWorthHistory.isNotEmpty()) {
        val list = data.netWorthHistory.toMutableList()
        if (list.size == 1) {
            list.add(
                list.first().copy(
                    label = "Now",
                    assetsCents = data.totalAssetsCents,
                    liabilitiesCents = data.totalLiabilitiesCents,
                    netWorthCents = data.netWorthCents
                )
            )
        }
        return list
    }
    if (data.totalAssetsCents == 0L && data.totalLiabilitiesCents == 0L) return emptyList()
    return listOf(
        NetWorthPoint(
            label = "Start",
            assetsCents = data.totalAssetsCents,
            liabilitiesCents = data.totalLiabilitiesCents,
            netWorthCents = data.netWorthCents
        ),
        NetWorthPoint(
            label = "Now",
            assetsCents = data.totalAssetsCents,
            liabilitiesCents = data.totalLiabilitiesCents,
            netWorthCents = data.netWorthCents
        )
    )
}

private fun formatAxisCompact(majorVal: Float, currency: StrideCurrency): String {
    val absVal = kotlin.math.abs(majorVal)
    return when {
        absVal >= 1_000_000f -> String.format(java.util.Locale.US, "%s%.1fM", currency.symbol, majorVal / 1_000_000f)
        absVal >= 1_000f -> String.format(java.util.Locale.US, "%s%.0fK", currency.symbol, majorVal / 1_000f)
        else -> String.format(java.util.Locale.US, "%s%.0f", currency.symbol, majorVal)
    }
}
