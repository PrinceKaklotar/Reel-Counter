package com.prince.reelcounter.ui.screens.onboarding

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.prince.reelcounter.ui.theme.AccentIndigo
import com.prince.reelcounter.ui.theme.AccentTeal
import com.prince.reelcounter.ui.theme.ObsidianBackground
import com.prince.reelcounter.ui.theme.ObsidianSurfaceContainer
import com.prince.reelcounter.ui.theme.ObsidianSurfaceContainerHigh
import com.prince.reelcounter.ui.theme.TextPrimary
import kotlin.math.PI
import kotlin.math.sin

/**
 * Custom animated dark-obsidian centerpiece combining a luminous awareness eye
 * and a minimalist glowing hourglass emblem.
 */
@Composable
fun WelcomeArtwork(
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "welcome_artwork")

    val glowPulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    val ringRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_rotation"
    )

    val blinkCycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "blink_cycle"
    )

    val sandCycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sand_cycle"
    )

    val eyeOpenness = computeEyeOpenness(blinkCycle)

    Box(
        modifier = modifier.size(220.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.44f)
            val baseRadius = size.minDimension * 0.42f

            // Ambient radial glow behind the eye
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AccentIndigo.copy(alpha = 0.28f + 0.12f * glowPulse),
                        AccentTeal.copy(alpha = 0.12f + 0.06f * glowPulse),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * (1.28f + 0.10f * glowPulse)
                ),
                center = center,
                radius = baseRadius * (1.28f + 0.10f * glowPulse)
            )

            // Slowly rotating subtle orbital awareness ring
            rotate(degrees = ringRotation, pivot = center) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            AccentIndigo.copy(alpha = 0.36f),
                            AccentTeal.copy(alpha = 0.20f),
                            Color.Transparent,
                            AccentIndigo.copy(alpha = 0.28f)
                        ),
                        center = center
                    ),
                    radius = baseRadius * 0.96f,
                    center = center,
                    style = Stroke(
                        width = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f), 0f)
                    )
                )
            }

            // Minimalist glowing eye in the center
            drawGlowingEye(
                center = center,
                halfWidth = baseRadius * 0.72f,
                maxHalfHeight = baseRadius * 0.41f,
                openness = eyeOpenness,
                glowPulse = glowPulse
            )

            // Subtle floating hourglass emblem anchored below-right of the orbital ring
            val badgeCenter = Offset(
                x = center.x + baseRadius * 0.58f,
                y = center.y + baseRadius * 0.64f - (2.dp.toPx() * sin(glowPulse * PI.toFloat()))
            )
            drawHourglassBadge(
                center = badgeCenter,
                radius = baseRadius * 0.29f,
                sandCycle = sandCycle,
                glowPulse = glowPulse
            )
        }
    }
}

private fun DrawScope.drawGlowingEye(
    center: Offset,
    halfWidth: Float,
    maxHalfHeight: Float,
    openness: Float,
    glowPulse: Float
) {
    val activeHalfHeight = (maxHalfHeight * openness).coerceAtLeast(2.dp.toPx())
    val controlOffset = activeHalfHeight * 1.15f

    val eyeOutlinePath = Path().apply {
        moveTo(center.x - halfWidth, center.y)
        cubicTo(
            center.x - halfWidth * 0.42f,
            center.y - controlOffset,
            center.x + halfWidth * 0.42f,
            center.y - controlOffset,
            center.x + halfWidth,
            center.y
        )
        cubicTo(
            center.x + halfWidth * 0.42f,
            center.y + controlOffset,
            center.x - halfWidth * 0.42f,
            center.y + controlOffset,
            center.x - halfWidth,
            center.y
        )
        close()
    }

    // Soft dark obsidian base inside the sclera for dramatic contrast
    drawPath(
        path = eyeOutlinePath,
        brush = Brush.radialGradient(
            colors = listOf(
                ObsidianSurfaceContainerHigh,
                ObsidianSurfaceContainer,
                ObsidianBackground
            ),
            center = center,
            radius = halfWidth * 1.05f
        )
    )

    clipPath(eyeOutlinePath) {
        val irisRadius = maxHalfHeight * 0.78f
        val gazeShiftX = sin(glowPulse * PI.toFloat()) * (maxHalfHeight * 0.06f)
        val irisCenter = Offset(center.x + gazeShiftX, center.y)

        // Sclera luminance sheen
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    TextPrimary.copy(alpha = 0.22f),
                    AccentIndigo.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = center,
                radius = halfWidth
            ),
            center = center,
            radius = halfWidth
        )

        // Glowing iris outer aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    AccentTeal.copy(alpha = 0.92f),
                    AccentIndigo.copy(alpha = 0.85f),
                    AccentIndigo.copy(alpha = 0.15f)
                ),
                center = irisCenter,
                radius = irisRadius
            ),
            center = irisCenter,
            radius = irisRadius
        )

        // Luminous iris inner ring
        drawCircle(
            color = AccentTeal.copy(alpha = 0.65f + 0.20f * glowPulse),
            radius = irisRadius * 0.72f,
            center = irisCenter,
            style = Stroke(width = 1.6.dp.toPx())
        )

        // Deep obsidian pupil
        drawCircle(
            color = ObsidianBackground,
            radius = irisRadius * 0.45f,
            center = irisCenter
        )

        // Crisp specular catchlights
        drawCircle(
            color = Color.White.copy(alpha = 0.92f),
            radius = irisRadius * 0.14f,
            center = Offset(
                irisCenter.x - irisRadius * 0.24f,
                irisCenter.y - irisRadius * 0.24f
            )
        )
        drawCircle(
            color = AccentTeal.copy(alpha = 0.75f),
            radius = irisRadius * 0.07f,
            center = Offset(
                irisCenter.x + irisRadius * 0.22f,
                irisCenter.y + irisRadius * 0.20f
            )
        )
    }

    // Luminous contour glow around the eye
    drawPath(
        path = eyeOutlinePath,
        brush = Brush.linearGradient(
            colors = listOf(AccentIndigo, AccentTeal, AccentIndigo),
            start = Offset(center.x - halfWidth, center.y),
            end = Offset(center.x + halfWidth, center.y)
        ),
        style = Stroke(
            width = 2.4.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}

private fun DrawScope.drawHourglassBadge(
    center: Offset,
    radius: Float,
    sandCycle: Float,
    glowPulse: Float
) {
    // Glass obsidian badge container
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(ObsidianSurfaceContainerHigh, ObsidianSurfaceContainer),
            center = center,
            radius = radius
        ),
        center = center,
        radius = radius
    )
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                AccentTeal.copy(alpha = 0.75f),
                AccentIndigo.copy(alpha = 0.55f)
            ),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius)
        ),
        radius = radius,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )

    val glassHalfW = radius * 0.38f
    val glassHalfH = radius * 0.50f
    val topY = center.y - glassHalfH
    val bottomY = center.y + glassHalfH
    val neckOffset = radius * 0.06f

    // Hourglass outline bulbs
    val framePath = Path().apply {
        moveTo(center.x - glassHalfW, topY)
        lineTo(center.x + glassHalfW, topY)
        cubicTo(
            center.x + glassHalfW,
            center.y - glassHalfH * 0.25f,
            center.x + neckOffset,
            center.y - glassHalfH * 0.14f,
            center.x + neckOffset,
            center.y
        )
        cubicTo(
            center.x + neckOffset,
            center.y + glassHalfH * 0.14f,
            center.x + glassHalfW,
            center.y + glassHalfH * 0.25f,
            center.x + glassHalfW,
            bottomY
        )
        lineTo(center.x - glassHalfW, bottomY)
        cubicTo(
            center.x - glassHalfW,
            center.y + glassHalfH * 0.25f,
            center.x - neckOffset,
            center.y + glassHalfH * 0.14f,
            center.x - neckOffset,
            center.y
        )
        cubicTo(
            center.x - neckOffset,
            center.y - glassHalfH * 0.14f,
            center.x - glassHalfW,
            center.y - glassHalfH * 0.25f,
            center.x - glassHalfW,
            topY
        )
        close()
    }

    // Subtle animated sand inside top and bottom bulbs
    val sandFlow = 0.25f + 0.50f * sandCycle
    clipPath(framePath) {
        val topSandTop = topY + glassHalfH * (0.28f + 0.45f * sandFlow)
        drawRect(
            color = AccentIndigo.copy(alpha = 0.55f + 0.15f * glowPulse),
            topLeft = Offset(center.x - glassHalfW, topSandTop),
            size = Size(glassHalfW * 2f, center.y - topSandTop)
        )

        val bottomSandTop = bottomY - glassHalfH * (0.22f + 0.48f * sandFlow)
        drawRect(
            color = AccentTeal.copy(alpha = 0.72f),
            topLeft = Offset(center.x - glassHalfW, bottomSandTop),
            size = Size(glassHalfW * 2f, bottomY - bottomSandTop)
        )
    }

    // Falling sand stream & shimmering particle
    drawLine(
        color = AccentTeal.copy(alpha = 0.85f),
        start = Offset(center.x, center.y),
        end = Offset(center.x, bottomY - glassHalfH * 0.18f),
        strokeWidth = 1.4.dp.toPx(),
        cap = StrokeCap.Round
    )
    val dropY = center.y + (bottomY - center.y) * ((sandCycle * 2f) % 1f) * 0.78f
    drawCircle(
        color = TextPrimary.copy(alpha = 0.9f),
        radius = 1.3.dp.toPx(),
        center = Offset(center.x, dropY)
    )

    // Crisp hourglass contour & caps
    drawPath(
        path = framePath,
        color = TextPrimary.copy(alpha = 0.85f),
        style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round)
    )
    val capExtra = radius * 0.08f
    drawLine(
        color = AccentTeal,
        start = Offset(center.x - glassHalfW - capExtra, topY),
        end = Offset(center.x + glassHalfW + capExtra, topY),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawLine(
        color = AccentTeal,
        start = Offset(center.x - glassHalfW - capExtra, bottomY),
        end = Offset(center.x + glassHalfW + capExtra, bottomY),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
    )
}

private fun computeEyeOpenness(cycle: Float): Float {
    // Keep the eye calmly open most of the time, with one gentle blink near the end of each cycle.
    return when {
        cycle < 0.86f -> 1f
        cycle < 0.93f -> {
            val t = (cycle - 0.86f) / 0.07f
            1f - 0.88f * t
        }
        else -> {
            val t = (cycle - 0.93f) / 0.07f
            0.12f + 0.88f * t
        }
    }
}
