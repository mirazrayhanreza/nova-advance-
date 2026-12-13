package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NovaDarkColorScheme = darkColorScheme(
    primary = NovaCyan,
    onPrimary = NovaObsidian,
    primaryContainer = NovaCyanContainer,
    onPrimaryContainer = NovaCyanSoft,
    secondary = NovaVioletBright,
    onSecondary = NovaObsidian,
    secondaryContainer = NovaVioletContainer,
    onSecondaryContainer = NovaTextPrimary,
    tertiary = NovaEmerald,
    onTertiary = NovaObsidian,
    background = NovaObsidian,
    onBackground = NovaTextPrimary,
    surface = NovaNavySurface,
    onSurface = NovaTextPrimary,
    surfaceVariant = NovaCardSurface,
    onSurfaceVariant = NovaTextSecondary,
    surfaceContainerLow = NovaNavySurface,
    surfaceContainer = NovaCardSurface,
    surfaceContainerHigh = NovaCardElevated,
    outline = NovaBorderGlow,
    outlineVariant = NovaBorderGlow.copy(alpha = 0.5f),
    error = NovaCrimson,
    onError = NovaTextPrimary
)

val NovaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NovaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NovaDarkColorScheme,
        typography = NovaTypography,
        shapes = NovaShapes,
        content = content
    )
}
