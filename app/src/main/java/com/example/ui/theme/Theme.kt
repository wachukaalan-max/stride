package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StrideDarkColorScheme = darkColorScheme(
    primary = StrideColors.StrideEmerald,
    onPrimary = StrideColors.AmoledBlack,
    primaryContainer = StrideColors.StrideDim,
    onPrimaryContainer = StrideColors.StrideMint,
    secondary = StrideColors.InflowCyan,
    onSecondary = StrideColors.AmoledBlack,
    tertiary = StrideColors.WarningAmber,
    onTertiary = StrideColors.AmoledBlack,
    background = StrideColors.AmoledBlack,
    onBackground = StrideColors.TextPrimary,
    surface = StrideColors.SurfaceDark,
    onSurface = StrideColors.TextPrimary,
    surfaceVariant = StrideColors.SurfaceElevated,
    onSurfaceVariant = StrideColors.TextSecondary,
    outline = StrideColors.GlassBorderSubtle,
    error = StrideColors.AlertCoral,
    onError = StrideColors.AmoledBlack
)

private val StrideShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun StrideTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = StrideDarkColorScheme,
        typography = StrideTypography,
        shapes = StrideShapes,
        content = content
    )
}
