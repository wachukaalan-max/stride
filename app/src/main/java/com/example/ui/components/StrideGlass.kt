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
import com.example.ui.theme.StrideColors
import kotlin.math.PI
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
fun AmoledWavesBackground(modifier: Modifier = Modifier) {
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

        // Deep abyssal still-water ambient glow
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

        // Gentle deep water caustic swells beneath the surface ripples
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

        // Expanding concentric water droplet ripples on calm water
        val ringOffsets = listOf(0f, 0.085f, 0.185f, 0.30f)

        droplets.forEach { drop ->
            val cycleP = ((masterProgress * drop.speedMultiplier) + drop.phaseOffset) % 1f
            val center = Offset(w * drop.xFrac, h * drop.yFrac)
            val maxR = minDim * drop.maxRadiusFrac

            // Initial water droplet splash bloom right at impact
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

            // Concentric capillary wave train radiating outward
            ringOffsets.forEachIndexed { ringIdx, delay ->
                val ringP = cycleP - delay
                if (ringP in 0.001f..0.98f) {
                    // Natural deceleration as wave spreads across still water
                    val eased = 1f - (1f - ringP).pow(2.1f)
                    val radius = (6.dp.toPx() + maxR * eased)
                    val fadeEnvelope = sin(ringP * PI.toFloat()).pow(0.85f)
                    val ringAttenuation = 1f - (ringIdx * 0.18f)
                    val crestAlpha = (0.30f * fadeEnvelope * ringAttenuation).coerceIn(0f, 0.38f)

                    if (crestAlpha > 0.005f) {
                        val crestWidth = ((3.4f - ringIdx * 0.55f) * (1f - ringP * 0.45f)).dp.toPx()
                        // Subtle dark water trough just inside crest for liquid depth
                        drawCircle(
                            color = Color(0xFF020705).copy(alpha = crestAlpha * 0.85f),
                            radius = (radius - crestWidth * 1.15f).coerceAtLeast(2f),
                            center = center,
                            style = Stroke(width = crestWidth * 1.6f)
                        )
                        // Luminous specular water wave crest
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
