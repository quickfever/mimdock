package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.example.ui.theme.IceMistCanvas
import com.example.ui.theme.PearlLavenderMist
import com.example.ui.theme.PorcelainCanvas
import com.example.ui.theme.SoftAquaWave
import com.example.ui.theme.SoftLilacWave
import com.example.ui.theme.SoftSkyWave
import kotlin.math.PI
import kotlin.math.sin

/**
 * Airy Apple-inspired pearlescent frosted backdrop with gentle drifting pastel sky, aqua,
 * and lavender light ribbons that make translucent white glass panels shine.
 */
@Composable
fun AppleGlassBackground(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "apple_glass_drift")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "glass_wave_phase"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val driftA = sin(phase) * h * 0.018f
        val driftB = sin(phase + 1.9f) * h * 0.022f

        // Bright pearlescent porcelain base gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(PorcelainCanvas, IceMistCanvas, PearlLavenderMist)
            )
        )

        // Upper-right luminous sky bloom
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    SoftSkyWave.copy(alpha = 0.78f),
                    Color.Transparent
                ),
                center = Offset(w * 0.88f, h * 0.14f + driftA),
                radius = w * 0.75f
            )
        )

        // Soft drifting pastel lilac glass ribbon
        val wave1 = Path().apply {
            moveTo(0f, h * 0.36f + driftA)
            cubicTo(
                w * 0.30f, h * 0.46f - driftB,
                w * 0.65f, h * 0.28f + driftA,
                w, h * 0.38f - driftA
            )
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = wave1,
            brush = Brush.linearGradient(
                colors = listOf(
                    SoftLilacWave.copy(alpha = 0.52f),
                    Color.White.copy(alpha = 0.45f),
                    SoftAquaWave.copy(alpha = 0.42f)
                ),
                start = Offset(0f, h * 0.30f),
                end = Offset(w, h * 0.75f)
            )
        )

        // Lower pearl-aqua refraction swell highlighting the frosted bottom/right dock
        val wave2 = Path().apply {
            moveTo(0f, h * 0.72f - driftB)
            cubicTo(
                w * 0.32f, h * 0.62f + driftA,
                w * 0.68f, h * 0.78f - driftA,
                w, h * 0.64f + driftB
            )
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = wave2,
            brush = Brush.linearGradient(
                colors = listOf(
                    SoftSkyWave.copy(alpha = 0.55f),
                    SoftAquaWave.copy(alpha = 0.48f),
                    PorcelainCanvas.copy(alpha = 0.85f)
                ),
                start = Offset(w * 0.9f, h * 0.62f),
                end = Offset(w * 0.1f, h)
            )
        )

        // Soft bottom-right radiance behind the thumb rail / dock
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF93C5FD).copy(alpha = 0.26f),
                    Color.Transparent
                ),
                center = Offset(w * 0.82f, h * 0.88f),
                radius = w * 0.62f
            )
        )
    }
}
