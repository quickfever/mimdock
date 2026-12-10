package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AppleGlassLightColorScheme = lightColorScheme(
    primary = AppleBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDEEFF),
    onPrimaryContainer = AppleBlueDeep,
    secondary = AppleIndigo,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8E7FF),
    onSecondaryContainer = InkPrimary,
    tertiary = EmeraldReady,
    onTertiary = Color.White,
    background = PorcelainCanvas,
    onBackground = InkPrimary,
    surface = FrostedWhiteSurface,
    onSurface = InkPrimary,
    surfaceVariant = IceMistCanvas,
    onSurfaceVariant = InkSecondary,
    outline = GlassHairlineStroke,
    outlineVariant = GlassSpecularRim,
    error = CoralAlert,
    onError = Color.White
)

@Composable
fun FlowDockTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AppleGlassLightColorScheme,
        typography = FlowDockTypography,
        content = content
    )
}
