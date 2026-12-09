package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.data.LiveWallpaperStyle
import com.example.data.WallpaperPreferenceStore
import com.example.ui.theme.StrideColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private data class WaterDropletSource(
    val xFrac: Float,
    val yFrac: Float,
    val phaseOffset: Float,
    val speedMultiplier: Float,
    val maxRadiusFrac: Float,
    val tint: Color
)

@Composable
fun AmoledWavesBackground(
    modifier: Modifier = Modifier,
    overrideStyle: LiveWallpaperStyle? = null
) {
    val context = LocalContext.current
    WallpaperPreferenceStore.ensureInitialized(context)
    val storedStyle by WallpaperPreferenceStore.styleFlow.collectAsStateWithLifecycle()
    val activeStyle = overrideStyle ?: storedStyle

    when (activeStyle) {
        LiveWallpaperStyle.EMERALD_M240I -> EmeraldBmwWallpaper(modifier = modifier)
        LiveWallpaperStyle.WATER_RIPPLES -> StillWaterRipplesWallpaper(modifier = modifier)
        LiveWallpaperStyle.AURORA_SILK -> AuroraSilkWallpaper(modifier = modifier)
        LiveWallpaperStyle.LIQUID_ORBS -> BioluminescentOrbsWallpaper(modifier = modifier)
        LiveWallpaperStyle.CHRONO_HORIZON -> ChronoHorizonWallpaper(modifier = modifier)
    }
}

@Composable
private fun EmeraldBmwWallpaper(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "bmw_emerald_live")
    val pulseProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_progress"
    )
    val shimmerPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_phase"
    )

    Box(modifier = modifier.fillMaxSize().background(StrideColors.AmoledBlack)) {
        // High-res metallic emerald green BMW M240i photo
        Image(
            painter = painterResource(id = R.drawable.img_emerald_bmw),
            contentDescription = "Emerald Green BMW M240i Wallpaper",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        // Live Animated Canvas: Dynamic lighting, caustics, and subtle floating emerald particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // 1. Top status bar darkening gradient (ensures battery/time and top header are crisp)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xF0050505),
                        Color(0xB3050505),
                        Color(0x59050505),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = h * 0.28f
                )
            )

            // 2. Bottom navigation / dock darkening gradient (ensures curved glass floating dock is pristine)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0x66050505),
                        Color(0xCC050505),
                        Color(0xF5050505)
                    ),
                    startY = h * 0.65f,
                    endY = h
                )
            )

            // 3. Ambient emerald caustics across the kidney grilles & hood
            val breathingGlow = (sin(shimmerPhase) * 0.5f + 0.5f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        StrideColors.StrideEmerald.copy(alpha = 0.16f + 0.10f * breathingGlow),
                        StrideColors.StrideMint.copy(alpha = 0.06f * breathingGlow),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.48f, h * 0.52f),
                    radius = w * 0.60f
                ),
                radius = w * 0.60f,
                center = Offset(w * 0.48f, h * 0.52f)
            )

            // 4. Subtle sweeping sheen highlight across the sculpted metallic green hood
            val sheenY = h * (0.15f + 0.45f * pulseProgress)
            val sheenAlpha = (sin(pulseProgress * PI.toFloat())).coerceIn(0f, 1f) * 0.14f
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        StrideColors.StrideMint.copy(alpha = sheenAlpha),
                        StrideColors.StrideEmerald.copy(alpha = sheenAlpha * 1.5f),
                        Color.Transparent
                    ),
                    start = Offset(w * 0.1f, sheenY - h * 0.06f),
                    end = Offset(w * 0.9f, sheenY + h * 0.06f)
                ),
                start = Offset(w * 0.1f, sheenY - h * 0.06f),
                end = Offset(w * 0.9f, sheenY + h * 0.06f),
                strokeWidth = 3.5.dp.toPx()
            )

            // 5. Floating ambient emerald light motes
            val motes = listOf(
                Triple(0.25f, 0.38f, 0.0f),
                Triple(0.72f, 0.44f, 1.8f),
                Triple(0.40f, 0.62f, 3.2f),
                Triple(0.80f, 0.68f, 4.6f),
                Triple(0.18f, 0.58f, 2.5f)
            )
            motes.forEach { (xFrac, yFrac, phase) ->
                val moteY = (yFrac - ((pulseProgress + phase / (2f * PI.toFloat())) % 1f) * 0.18f) * h
                val moteX = (xFrac + sin(pulseProgress * 2f * PI.toFloat() + phase) * 0.025f) * w
                val moteAlpha = (sin((pulseProgress * 2f * PI.toFloat() + phase)) * 0.5f + 0.5f) * 0.35f
                drawCircle(
                    color = StrideColors.StrideEmerald.copy(alpha = moteAlpha),
                    radius = 2.dp.toPx(),
                    center = Offset(moteX, moteY)
                )
            }
        }
    }
}

@Composable
private fun StillWaterRipplesWallpaper(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "still_water_ripples")
    val masterProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple_clock"
    )
    val swellPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 11000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "water_swell"
    )

    val droplets = listOf(
        WaterDropletSource(0.76f, 0.20f, 0.00f, 2f, 0.68f, StrideColors.StrideEmerald),
        WaterDropletSource(0.24f, 0.44f, 0.34f, 2f, 0.62f, StrideColors.InflowCyan),
        WaterDropletSource(0.64f, 0.74f, 0.61f, 2f, 0.72f, StrideColors.StrideEmerald),
        WaterDropletSource(0.32f, 0.16f, 0.78f, 3f, 0.48f, StrideColors.StrideMint),
        WaterDropletSource(0.82f, 0.56f, 0.16f, 3f, 0.50f, StrideColors.InflowCyan)
    )

    Canvas(modifier = modifier.fillMaxSize().background(StrideColors.AmoledBlack)) {
        val w = size.width
        val h = size.height
        val minDim = minOf(w, h)

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF071A11).copy(alpha = 0.75f),
                    Color(0xFF040B08).copy(alpha = 0.65f),
                    StrideColors.AmoledBlack
                ),
                center = Offset(w * 0.55f, h * 0.38f),
                radius = maxOf(w, h) * 0.9f
            )
        )

        val swellConfigs = listOf(
            Triple(0.30f, 0.055f, 0.0f),
            Triple(0.58f, 0.070f, 2.1f),
            Triple(0.82f, 0.045f, 4.2f)
        )
        swellConfigs.forEachIndexed { idx, (baseYFrac, alpha, offsetPhase) ->
            val path = Path()
            val baseY = h * baseYFrac
            val amp = h * (0.032f + idx * 0.008f)
            path.moveTo(0f, h)
            path.lineTo(0f, baseY)
            val steps = 32
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val x = w * t
                val y = baseY +
                    sin(t * 2.4f * PI.toFloat() + swellPhase + offsetPhase) * amp +
                    sin(t * 4.5f * PI.toFloat() - swellPhase * 0.7f) * (amp * 0.28f)
                path.lineTo(x, y)
            }
            path.lineTo(w, h)
            path.close()

            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        StrideColors.StrideEmerald.copy(alpha = alpha),
                        Color(0xFF061B14).copy(alpha = alpha * 0.65f),
                        Color.Transparent
                    ),
                    startY = baseY - amp,
                    endY = h
                )
            )
        }

        val ringOffsets = listOf(0f, 0.085f, 0.185f, 0.30f)

        droplets.forEach { drop ->
            val cycleP = ((masterProgress * drop.speedMultiplier) + drop.phaseOffset) % 1f
            val center = Offset(w * drop.xFrac, h * drop.yFrac)
            val maxR = minDim * drop.maxRadiusFrac

            if (cycleP < 0.14f) {
                val impactAlpha = (1f - cycleP / 0.14f) * 0.34f
                val impactRadius = (8.dp.toPx() + cycleP * 110.dp.toPx())
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            StrideColors.StrideMint.copy(alpha = impactAlpha),
                            drop.tint.copy(alpha = impactAlpha * 0.45f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = impactRadius
                    ),
                    radius = impactRadius,
                    center = center
                )
            }

            ringOffsets.forEachIndexed { ringIdx, delay ->
                val ringP = cycleP - delay
                if (ringP in 0.001f..0.98f) {
                    val eased = 1f - (1f - ringP).pow(2.1f)
                    val radius = (6.dp.toPx() + maxR * eased)
                    val fadeEnvelope = sin(ringP * PI.toFloat()).pow(0.85f)
                    val ringAttenuation = 1f - (ringIdx * 0.18f)
                    val crestAlpha = (0.30f * fadeEnvelope * ringAttenuation).coerceIn(0f, 0.38f)

                    if (crestAlpha > 0.005f) {
                        val crestWidth = ((3.4f - ringIdx * 0.55f) * (1f - ringP * 0.45f)).dp.toPx()
                        drawCircle(
                            color = Color(0xFF020705).copy(alpha = crestAlpha * 0.85f),
                            radius = (radius - crestWidth * 1.15f).coerceAtLeast(2f),
                            center = center,
                            style = Stroke(width = crestWidth * 1.6f)
                        )
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    drop.tint.copy(alpha = crestAlpha * 0.95f),
                                    StrideColors.StrideMint.copy(alpha = crestAlpha * 1.15f),
                                    drop.tint.copy(alpha = crestAlpha * 0.45f),
                                    StrideColors.InflowCyan.copy(alpha = crestAlpha * 0.7f),
                                    drop.tint.copy(alpha = crestAlpha * 0.95f)
                                ),
                                center = center
                            ),
                            radius = radius,
                            center = center,
                            style = Stroke(width = crestWidth)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuroraSilkWallpaper(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "aurora_silk")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_phase"
    )
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_drift"
    )

    Canvas(modifier = modifier.fillMaxSize().background(StrideColors.AmoledBlack)) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF092319).copy(alpha = 0.85f),
                    Color(0xFF07131E).copy(alpha = 0.65f),
                    StrideColors.AmoledBlack
                ),
                center = Offset(w * (0.4f + 0.15f * sin(phase)), h * 0.28f),
                radius = maxOf(w, h) * 0.95f
            )
        )

        val ribbons = listOf(
            Triple(0.24f, StrideColors.StrideEmerald, 0.0f),
            Triple(0.42f, StrideColors.InflowCyan, 1.55f),
            Triple(0.62f, StrideColors.StrideMint, 3.1f),
            Triple(0.78f, StrideColors.AccentViolet, 4.4f)
        )
        ribbons.forEachIndexed { idx, (yCenterFrac, color, offset) ->
            val path = Path()
            val yCenter = h * yCenterFrac
            val amp = h * (0.06f + idx * 0.015f)
            val thickness = h * (0.14f + idx * 0.02f)

            path.moveTo(0f, yCenter + thickness)
            val steps = 36
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val yTop = yCenter +
                    sin(t * 2.2f * PI.toFloat() + phase + offset) * amp +
                    cos(t * 3.8f * PI.toFloat() - phase * 0.6f) * (amp * 0.35f)
                path.lineTo(w * t, yTop)
            }
            for (i in steps downTo 0) {
                val t = i.toFloat() / steps
                val yBottom = yCenter + thickness +
                    sin(t * 2.0f * PI.toFloat() + phase * 1.1f + offset + 0.8f) * (amp * 0.8f)
                path.lineTo(w * t, yBottom)
            }
            path.close()

            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(
                        color.copy(alpha = 0.02f),
                        color.copy(alpha = 0.16f),
                        StrideColors.StrideMint.copy(alpha = 0.10f),
                        color.copy(alpha = 0.02f)
                    ),
                    start = Offset(0f, yCenter - amp),
                    end = Offset(w, yCenter + thickness)
                )
            )
        }

        for (i in 0 until 24) {
            val seed = i * 0.37f
            val xFrac = ((seed * 1.73f + drift * (0.18f + (i % 3) * 0.06f)) % 1f)
            val yFrac = ((seed * 2.41f + (1f - drift * 0.25f) + 1f) % 1f)
            val pulse = 0.22f + 0.45f * (0.5f + 0.5f * sin(phase * 2f + i))
            val radius = (1.5f + (i % 3) * 1.1f).dp.toPx()
            val moteColor = when (i % 3) {
                0 -> StrideColors.StrideMint
                1 -> StrideColors.InflowCyan
                else -> StrideColors.StrideEmerald
            }
            drawCircle(
                color = moteColor.copy(alpha = pulse),
                radius = radius,
                center = Offset(w * xFrac, h * yFrac)
            )
        }
    }
}

@Composable
private fun BioluminescentOrbsWallpaper(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "liquid_orbs")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_orbit"
    )

    Canvas(modifier = modifier.fillMaxSize().background(StrideColors.AmoledBlack)) {
        val w = size.width
        val h = size.height
        val minDim = minOf(w, h)

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF04140D),
                    StrideColors.AmoledBlack,
                    Color(0xFF061118)
                )
            )
        )

        val orbSpecs = listOf(
            Triple(0.28f, 0.26f, StrideColors.StrideEmerald),
            Triple(0.75f, 0.34f, StrideColors.InflowCyan),
            Triple(0.42f, 0.66f, StrideColors.StrideMint),
            Triple(0.78f, 0.78f, StrideColors.AccentViolet),
            Triple(0.18f, 0.82f, StrideColors.StrideEmerald)
        )
        orbSpecs.forEachIndexed { idx, (baseX, baseY, color) ->
            val phase = angle + idx * 1.25f
            val cx = w * baseX + cos(phase) * minDim * 0.09f
            val cy = h * baseY + sin(phase * 1.2f) * minDim * 0.08f
            val radius = minDim * (0.28f + (idx % 3) * 0.06f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        color.copy(alpha = 0.24f),
                        color.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = radius
                ),
                radius = radius,
                center = Offset(cx, cy)
            )

            // Meniscus glass rim around orb
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        color.copy(alpha = 0.28f),
                        Color.Transparent,
                        StrideColors.StrideMint.copy(alpha = 0.22f),
                        Color.Transparent,
                        color.copy(alpha = 0.28f)
                    ),
                    center = Offset(cx, cy)
                ),
                radius = radius * 0.68f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.6.dp.toPx())
            )
        }
    }
}

@Composable
private fun ChronoHorizonWallpaper(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "chrono_horizon")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "chrono_phase"
    )
    val rise by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "chrono_rise"
    )

    Canvas(modifier = modifier.fillMaxSize().background(StrideColors.AmoledBlack)) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF0A2A1C).copy(alpha = 0.85f),
                    Color(0xFF040B08),
                    StrideColors.AmoledBlack
                ),
                center = Offset(w * 0.5f, h * 0.45f),
                radius = maxOf(w, h) * 0.75f
            )
        )

        // Concentric telemetry arcs centered around upper-middle horizon
        val horizonCenter = Offset(w * 0.5f, h * 0.44f)
        for (ring in 1..6) {
            val r = minOf(w, h) * (0.14f * ring) + sin(phase + ring) * 6.dp.toPx()
            drawCircle(
                color = StrideColors.StrideEmerald.copy(alpha = (0.14f - ring * 0.018f).coerceAtLeast(0.03f)),
                radius = r,
                center = horizonCenter,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Dual glowing horizon wave strings
        for (lineIdx in 0..4) {
            val path = Path()
            val yBase = h * (0.46f + lineIdx * 0.085f)
            val amp = h * (0.025f + lineIdx * 0.006f)
            val steps = 40
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val y = yBase + sin(t * 3f * PI.toFloat() + phase + lineIdx * 0.7f) * amp
                if (i == 0) path.moveTo(0f, y) else path.lineTo(w * t, y)
            }
            drawPath(
                path = path,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        if (lineIdx % 2 == 0) StrideColors.StrideEmerald.copy(alpha = 0.28f)
                        else StrideColors.InflowCyan.copy(alpha = 0.24f),
                        StrideColors.StrideMint.copy(alpha = 0.30f),
                        Color.Transparent
                    )
                ),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        // Rising starlight motes
        for (i in 0 until 20) {
            val xFrac = ((i * 0.19f + 0.07f) % 1f)
            val yFrac = ((1f - ((rise + i * 0.13f) % 1f)))
            val alpha = sin(yFrac * PI.toFloat()).coerceIn(0f, 1f) * 0.55f
            drawCircle(
                color = if (i % 2 == 0) StrideColors.StrideMint.copy(alpha = alpha) else StrideColors.InflowCyan.copy(alpha = alpha),
                radius = (1.4f + (i % 3) * 0.7f).dp.toPx(),
                center = Offset(w * xFrac, h * yFrac)
            )
        }
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    highlightBorder: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (highlightBorder) {
        Brush.linearGradient(
            colors = listOf(
                StrideColors.StrideMint.copy(alpha = 0.65f),
                StrideColors.StrideEmerald.copy(alpha = 0.52f),
                StrideColors.GlassBorderSubtle,
                StrideColors.StrideEmerald.copy(alpha = 0.32f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                StrideColors.GlassBorderTop,
                StrideColors.GlassBorderSubtle,
                StrideColors.GlassEmeraldRim,
                StrideColors.GlassBorderSubtle
            )
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        StrideColors.GlassCardTop,
                        Color(0x54111D17),
                        StrideColors.GlassCardBottom
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 1000f)
                )
            )
            .drawWithContent {
                drawContent()
                val rPx = cornerRadius.toPx()
                // Top curved liquid-glass specular sheen
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            StrideColors.GlassSpecularSheen,
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.32f
                    ),
                    topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                    size = Size(
                        width = (size.width - 2.dp.toPx()).coerceAtLeast(0f),
                        height = (size.height * 0.34f).coerceAtLeast(0f)
                    ),
                    cornerRadius = CornerRadius(rPx, rPx)
                )
            }
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content
    )
}

@Composable
fun LiquidSubCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    borderColor: Color = Color(0x28FFFFFF),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        StrideColors.GlassSubTop,
                        StrideColors.GlassSubBottom
                    )
                )
            )
            .drawWithContent {
                drawContent()
                val rPx = cornerRadius.toPx()
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0x16FFFFFF),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.38f
                    ),
                    topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
                    size = Size(
                        width = (size.width - 1.dp.toPx()).coerceAtLeast(0f),
                        height = (size.height * 0.4f).coerceAtLeast(0f)
                    ),
                    cornerRadius = CornerRadius(rPx, rPx)
                )
            }
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        borderColor,
                        borderColor.copy(alpha = borderColor.alpha * 0.45f)
                    )
                ),
                shape = shape
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content
    )
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    backgroundColor: Color = color.copy(alpha = 0.16f)
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(backgroundColor)
            .border(1.dp, color.copy(alpha = 0.34f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}
