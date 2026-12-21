package com.example.voiceassistant.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

enum class OrbMode { IDLE, LISTENING, THINKING, SPEAKING }

/**
 * Futuristic AI orb. It reacts to the assistant state with pulse, orbit, and glow changes.
 * The animation is light: one transition with a few float values.
 */
@Composable
fun ArcOrb(
    mode: OrbMode,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val transition = rememberInfiniteTransition(label = "arc_orb")
    val pulse by transition.animateFloat(
        initialValue = 0.93f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mode) {
                    OrbMode.IDLE -> 2800
                    OrbMode.LISTENING -> 900
                    OrbMode.THINKING -> 1300
                    OrbMode.SPEAKING -> 700
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6500, easing = LinearEasing)
        ),
        label = "rotation"
    )
    val glow by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow"
    )

    val deepColor = when (mode) {
        OrbMode.IDLE -> Color(0xFF4C1D95)
        OrbMode.LISTENING -> Color(0xFF6D28D9)
        OrbMode.THINKING -> Color(0xFF1D4ED8)
        OrbMode.SPEAKING -> Color(0xFF9D174D)
    }
    val brightColor = when (mode) {
        OrbMode.IDLE -> Color(0xFFA78BFA)
        OrbMode.LISTENING -> Color(0xFFC4B5FD)
        OrbMode.THINKING -> Color(0xFF67E8F9)
        OrbMode.SPEAKING -> Color(0xFFF0ABFC)
    }

    Box(
        modifier = modifier.size(236.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f

            // Outer glow.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(brightColor.copy(alpha = glow * 0.38f), Color.Transparent),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            // Thin orbit ring.
            val orbitRadius = radius * 0.82f
            drawCircle(
                color = brightColor.copy(alpha = 0.22f),
                radius = orbitRadius,
                center = center,
                style = Stroke(width = 2f)
            )

            // Three small orbiting dots.
            for (index in 0 until 3) {
                val angle = Math.toRadians((rotation + index * 120.0))
                val x = center.x + (orbitRadius * cos(angle)).toFloat()
                val y = center.y + (orbitRadius * sin(angle)).toFloat()
                drawCircle(
                    color = brightColor.copy(alpha = 0.85f),
                    radius = radius * 0.045f * pulse,
                    center = Offset(x, y)
                )
            }

            // Core sphere.
            val coreRadius = radius * 0.55f * pulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(brightColor, deepColor, Color(0xFF0B0814)),
                    center = Offset(center.x - radius * 0.12f, center.y - radius * 0.12f),
                    radius = coreRadius * 1.7f
                ),
                radius = coreRadius,
                center = center
            )

            // Small highlight.
            drawCircle(
                color = Color.White.copy(alpha = 0.30f),
                radius = coreRadius * 0.28f,
                center = Offset(center.x - radius * 0.18f, center.y - radius * 0.18f)
            )
        }

        if (onClick != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick
                    )
            )
        }
    }
}
