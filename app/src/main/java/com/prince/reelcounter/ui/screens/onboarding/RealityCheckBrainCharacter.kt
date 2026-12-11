package com.prince.reelcounter.ui.screens.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.prince.reelcounter.ui.theme.BrandBlue
import com.prince.reelcounter.ui.theme.BrandPink
import com.prince.reelcounter.ui.theme.BrandPurple
import com.prince.reelcounter.ui.theme.BrandViolet
import com.prince.reelcounter.ui.theme.ObsidianBackground
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Distinct emotional and storytelling expressions for the Reality Check brain mascot.
 */
enum class RealityCheckBrainMood {
    CURIOUS_HAPPY,
    SURPRISED,
    THOUGHTFUL,
    SLEEPY,
    ENERGETIC_CONFIDENT,
    ESCAPING_LOOP
}

/**
 * Expressive, animated 3D-style brain character rendered natively in Compose [Canvas],
 * matching ReelCounter's signature purple-violet brain silhouette and cortical fold aesthetic.
 */
@Composable
fun RealityCheckBrainCharacter(
    mood: RealityCheckBrainMood,
    modifier: Modifier = Modifier,
    size: Dp = 176.dp,
    energyLevel: Float = 1f
) {
    val transition = rememberInfiniteTransition(label = "reality_check_brain")

    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "brain_phase"
    )

    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "brain_pulse"
    )

    val targetAuraColor = when (mood) {
        RealityCheckBrainMood.CURIOUS_HAPPY -> BrandViolet
        RealityCheckBrainMood.SURPRISED -> BrandPink
        RealityCheckBrainMood.THOUGHTFUL -> BrandViolet
        RealityCheckBrainMood.SLEEPY -> BrandBlue
        RealityCheckBrainMood.ENERGETIC_CONFIDENT -> BrandBlue
        RealityCheckBrainMood.ESCAPING_LOOP -> BrandBlue
    }
    val auraColor by animateColorAsState(
        targetValue = targetAuraColor,
        animationSpec = tween(durationMillis = 500),
        label = "aura_color"
    )

    val targetAccentColor = when (mood) {
        RealityCheckBrainMood.SURPRISED -> Color(0xFFF43F5E)
        RealityCheckBrainMood.SLEEPY -> Color(0xFF818CF8)
        RealityCheckBrainMood.ENERGETIC_CONFIDENT,
        RealityCheckBrainMood.ESCAPING_LOOP -> BrandViolet
        else -> BrandPink
    }
    val accentColor by animateColorAsState(
        targetValue = targetAccentColor,
        animationSpec = tween(durationMillis = 500),
        label = "accent_color"
    )

    val animatedEnergy by animateFloatAsState(
        targetValue = energyLevel.coerceIn(0.4f, 1.3f),
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "energy_level"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val minDim = minOf(w, h)
            val breath = sin(phase * 2f * PI.toFloat())

            val bobAmplitude = when (mood) {
                RealityCheckBrainMood.SLEEPY -> minDim * 0.012f
                RealityCheckBrainMood.SURPRISED -> minDim * 0.024f
                RealityCheckBrainMood.ESCAPING_LOOP -> minDim * 0.028f
                else -> minDim * 0.018f
            }
            val bobY = -breath * bobAmplitude
            val scale = when (mood) {
                RealityCheckBrainMood.SURPRISED -> 1.03f + 0.022f * pulse
                RealityCheckBrainMood.SLEEPY -> 0.98f + 0.012f * breath
                RealityCheckBrainMood.ESCAPING_LOOP -> 1.02f + 0.02f * pulse
                else -> 1f + 0.018f * breath
            }

            val cx = w * 0.5f
            val cy = when (mood) {
                RealityCheckBrainMood.ESCAPING_LOOP -> h * 0.44f + bobY
                else -> h * 0.47f + bobY
            }
            val r = minDim * 0.34f * scale

            // 1. Ambient volumetric radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        auraColor.copy(alpha = (0.34f + 0.10f * pulse) * animatedEnergy.coerceAtMost(1.1f)),
                        accentColor.copy(alpha = 0.16f + 0.06f * pulse),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = minDim * 0.50f
                ),
                center = Offset(cx, cy),
                radius = minDim * 0.50f
            )

            // 2. Grounding 3D floating shadow beneath the brain
            val shadowScale = (1f - (bobY / minDim) * 2.5f).coerceIn(0.72f, 1.15f)
            val shadowCenterY = h * 0.87f
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.55f),
                        auraColor.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(cx, shadowCenterY),
                    radius = r * 1.1f * shadowScale
                ),
                topLeft = Offset(cx - r * 0.95f * shadowScale, shadowCenterY - r * 0.18f),
                size = Size(r * 1.90f * shadowScale, r * 0.36f)
            )

            // 3. Mood-specific background rings / escaping scroll loop
            drawMoodBackdrop(
                mood = mood,
                cx = cx,
                cy = cy,
                r = r,
                minDim = minDim,
                phase = phase,
                pulse = pulse,
                auraColor = auraColor,
                accentColor = accentColor,
                energy = animatedEnergy
            )

            // 4. Sculpted 3D-style brain silhouette
            val brainPath = buildBrainSilhouettePath(cx, cy, r)

            // Deep volumetric drop-glow behind silhouette
            drawPath(
                path = brainPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF281252),
                        BrandPurple,
                        accentColor
                    ),
                    start = Offset(cx - r, cy - r),
                    end = Offset(cx + r, cy + r)
                )
            )

            // Clipped 3D lighting: top-left specular dome, bottom-right rim reflection, cortical folds
            clipPath(brainPath) {
                // Upper-left 3D specular highlight
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f),
                            BrandViolet.copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(cx - r * 0.38f, cy - r * 0.42f),
                        radius = r * 0.95f
                    ),
                    center = Offset(cx - r * 0.38f, cy - r * 0.42f),
                    radius = r * 0.95f
                )

                // Lower-right cool cyan/pink rim light for 3D depth
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            auraColor.copy(alpha = 0.32f),
                            Color.Transparent
                        ),
                        center = Offset(cx + r * 0.65f, cy + r * 0.55f),
                        radius = r * 0.85f
                    ),
                    center = Offset(cx + r * 0.65f, cy + r * 0.55f),
                    radius = r * 0.85f
                )

                // Soft underside core shadow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF0A051A).copy(alpha = 0.42f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy + r * 0.85f),
                        radius = r * 0.9f
                    ),
                    center = Offset(cx, cy + r * 0.85f),
                    radius = r * 0.9f
                )

                drawBrainFolds(cx, cy, r, minDim)
            }

            // Luminous 3D rim border
            drawPath(
                path = brainPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFE9D5FF),
                        BrandViolet,
                        auraColor
                    ),
                    start = Offset(cx - r, cy - r),
                    end = Offset(cx + r, cy + r)
                ),
                style = Stroke(
                    width = (minDim * 0.022f).coerceAtLeast(2.dp.toPx()),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // 5. Cheek blush & expressive facial features
            drawBrainFace(
                mood = mood,
                cx = cx,
                cy = cy,
                r = r,
                minDim = minDim,
                phase = phase,
                pulse = pulse
            )

            // 6. Foreground mood particles (Zzz strokes, sparkles, shock sparks, speed trails)
            drawMoodForegroundAccents(
                mood = mood,
                cx = cx,
                cy = cy,
                r = r,
                minDim = minDim,
                phase = phase,
                pulse = pulse,
                auraColor = auraColor,
                energy = animatedEnergy
            )
        }
    }
}

private fun buildBrainSilhouettePath(cx: Float, cy: Float, r: Float): Path {
    return Path().apply {
        moveTo(cx, cy - r * 0.72f)
        cubicTo(
            cx - r * 0.36f, cy - r * 0.96f,
            cx - r * 0.96f, cy - r * 0.72f,
            cx - r * 0.96f, cy - r * 0.20f
        )
        cubicTo(
            cx - r * 1.08f, cy + r * 0.08f,
            cx - r * 0.96f, cy + r * 0.56f,
            cx - r * 0.56f, cy + r * 0.70f
        )
        cubicTo(
            cx - r * 0.34f, cy + r * 0.80f,
            cx - r * 0.14f, cy + r * 0.76f,
            cx, cy + r * 0.64f
        )
        cubicTo(
            cx + r * 0.14f, cy + r * 0.76f,
            cx + r * 0.34f, cy + r * 0.80f,
            cx + r * 0.56f, cy + r * 0.70f
        )
        cubicTo(
            cx + r * 0.96f, cy + r * 0.56f,
            cx + r * 1.08f, cy + r * 0.08f,
            cx + r * 0.96f, cy - r * 0.20f
        )
        cubicTo(
            cx + r * 0.96f, cy - r * 0.72f,
            cx + r * 0.36f, cy - r * 0.96f,
            cx, cy - r * 0.72f
        )
        close()
    }
}

private fun DrawScope.drawBrainFolds(cx: Float, cy: Float, r: Float, minDim: Float) {
    val strokeW = (minDim * 0.015f).coerceAtLeast(1.4.dp.toPx())
    val foldColor = Color(0xFFF5D0FE).copy(alpha = 0.42f)

    // Central medial fissure
    drawPath(
        path = Path().apply {
            moveTo(cx, cy - r * 0.72f)
            quadraticTo(cx - r * 0.04f, cy - r * 0.52f, cx, cy - r * 0.33f)
        },
        color = foldColor,
        style = Stroke(width = strokeW, cap = StrokeCap.Round)
    )

    // Left frontal gyrus
    drawPath(
        path = Path().apply {
            moveTo(cx - r * 0.58f, cy - r * 0.64f)
            cubicTo(
                cx - r * 0.32f, cy - r * 0.54f,
                cx - r * 0.36f, cy - r * 0.32f,
                cx - r * 0.66f, cy - r * 0.34f
            )
        },
        color = foldColor,
        style = Stroke(width = strokeW, cap = StrokeCap.Round)
    )

    // Right frontal gyrus
    drawPath(
        path = Path().apply {
            moveTo(cx + r * 0.58f, cy - r * 0.64f)
            cubicTo(
                cx + r * 0.32f, cy - r * 0.54f,
                cx + r * 0.36f, cy - r * 0.32f,
                cx + r * 0.66f, cy - r * 0.34f
            )
        },
        color = foldColor,
        style = Stroke(width = strokeW, cap = StrokeCap.Round)
    )

    // Side temporal folds
    drawPath(
        path = Path().apply {
            moveTo(cx - r * 0.88f, cy - r * 0.06f)
            quadraticTo(cx - r * 0.66f, cy - r * 0.14f, cx - r * 0.64f, cy + r * 0.04f)
        },
        color = foldColor,
        style = Stroke(width = strokeW, cap = StrokeCap.Round)
    )

    drawPath(
        path = Path().apply {
            moveTo(cx + r * 0.88f, cy - r * 0.06f)
            quadraticTo(cx + r * 0.66f, cy - r * 0.14f, cx + r * 0.64f, cy + r * 0.04f)
        },
        color = foldColor,
        style = Stroke(width = strokeW, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawMoodBackdrop(
    mood: RealityCheckBrainMood,
    cx: Float,
    cy: Float,
    r: Float,
    minDim: Float,
    phase: Float,
    pulse: Float,
    auraColor: Color,
    accentColor: Color,
    energy: Float
) {
    when (mood) {
        RealityCheckBrainMood.CURIOUS_HAPPY -> {
            rotate(degrees = phase * 360f, pivot = Offset(cx, cy)) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            BrandViolet.copy(alpha = 0.45f),
                            BrandBlue.copy(alpha = 0.25f),
                            Color.Transparent,
                            BrandPink.copy(alpha = 0.35f)
                        ),
                        center = Offset(cx, cy)
                    ),
                    radius = r * 1.28f,
                    center = Offset(cx, cy),
                    style = Stroke(
                        width = 1.6.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
                    )
                )
            }
        }
        RealityCheckBrainMood.SURPRISED -> {
            val ringProgress = (phase * 2f) % 1f
            val ringRadius = r * (1.05f + 0.45f * ringProgress)
            drawCircle(
                color = accentColor.copy(alpha = (1f - ringProgress) * 0.55f),
                radius = ringRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx())
            )
            val ring2Progress = ((phase * 2f) + 0.5f) % 1f
            drawCircle(
                color = BrandBlue.copy(alpha = (1f - ring2Progress) * 0.45f),
                radius = r * (1.05f + 0.45f * ring2Progress),
                center = Offset(cx, cy),
                style = Stroke(width = 1.6.dp.toPx())
            )
        }
        RealityCheckBrainMood.THOUGHTFUL -> {
            rotate(degrees = -phase * 360f, pivot = Offset(cx, cy)) {
                drawCircle(
                    color = BrandViolet.copy(alpha = 0.28f),
                    radius = r * 1.30f,
                    center = Offset(cx, cy),
                    style = Stroke(
                        width = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 14f), 0f)
                    )
                )
            }
        }
        RealityCheckBrainMood.SLEEPY -> {
            drawCircle(
                color = BrandBlue.copy(alpha = 0.16f + 0.08f * pulse),
                radius = r * 1.25f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.4.dp.toPx())
            )
        }
        RealityCheckBrainMood.ENERGETIC_CONFIDENT -> {
            rotate(degrees = phase * 360f, pivot = Offset(cx, cy)) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            BrandBlue.copy(alpha = 0.75f * energy.coerceAtMost(1f)),
                            BrandViolet.copy(alpha = 0.45f),
                            Color.Transparent,
                            BrandBlue.copy(alpha = 0.6f)
                        ),
                        center = Offset(cx, cy)
                    ),
                    startAngle = 0f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 1.28f, cy - r * 1.28f),
                    size = Size(r * 2.56f, r * 2.56f),
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
        RealityCheckBrainMood.ESCAPING_LOOP -> {
            // Broken scroll-loop rings fading beneath the rising brain
            val loopCenterY = cy + r * 0.85f
            val loopW = r * 1.28f
            val loopH = r * 0.42f
            drawArc(
                color = BrandPink.copy(alpha = 0.38f),
                startAngle = 25f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(cx - loopW, loopCenterY - loopH),
                size = Size(loopW * 2f, loopH * 2f),
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )
            )
            drawArc(
                color = BrandViolet.copy(alpha = 0.35f),
                startAngle = 200f,
                sweepAngle = 135f,
                useCenter = false,
                topLeft = Offset(cx - loopW * 0.82f, loopCenterY - loopH * 0.8f),
                size = Size(loopW * 1.64f, loopH * 1.6f),
                style = Stroke(
                    width = 1.8.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                )
            )
            // Heroic radiant halo behind rising brain
            drawCircle(
                color = auraColor.copy(alpha = 0.35f + 0.15f * pulse),
                radius = r * 1.24f,
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}

private fun DrawScope.drawBrainFace(
    mood: RealityCheckBrainMood,
    cx: Float,
    cy: Float,
    r: Float,
    minDim: Float,
    phase: Float,
    pulse: Float
) {
    val eyeOffsetX = r * 0.33f
    val eyeCenterY = cy + r * 0.04f
    val eyeRadius = r * when (mood) {
        RealityCheckBrainMood.SURPRISED -> 0.21f
        else -> 0.175f
    }

    // Soft cheek blush for positive/sleepy moods
    if (mood == RealityCheckBrainMood.CURIOUS_HAPPY ||
        mood == RealityCheckBrainMood.SLEEPY ||
        mood == RealityCheckBrainMood.ENERGETIC_CONFIDENT ||
        mood == RealityCheckBrainMood.ESCAPING_LOOP
    ) {
        val blushAlpha = if (mood == RealityCheckBrainMood.SLEEPY) 0.28f else 0.38f
        val rx = r * 0.14f
        val ry = r * 0.075f
        val cheekY = cy + r * 0.26f
        drawOval(
            color = BrandPink.copy(alpha = blushAlpha),
            topLeft = Offset(cx - r * 0.56f - rx, cheekY - ry),
            size = Size(rx * 2f, ry * 2f)
        )
        drawOval(
            color = BrandPink.copy(alpha = blushAlpha),
            topLeft = Offset(cx + r * 0.56f - rx, cheekY - ry),
            size = Size(rx * 2f, ry * 2f)
        )
    }

    // Natural blinking window
    val blink = if (mood == RealityCheckBrainMood.SURPRISED) {
        0f
    } else if (phase in 0.88f..0.96f) {
        sin(((phase - 0.88f) / 0.08f) * PI.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val openScale = (1f - blink).coerceAtLeast(0.10f)

    // Draw Left & Right Eyes
    listOf(cx - eyeOffsetX, cx + eyeOffsetX).forEach { ex ->
        if (mood == RealityCheckBrainMood.SLEEPY) {
            // Calm closed/drooping sleepy arc eyes
            val strokeW = (minDim * 0.020f).coerceAtLeast(1.8.dp.toPx())
            drawArc(
                color = Color(0xFFE0E7FF),
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(ex - eyeRadius, eyeCenterY - eyeRadius * 0.45f),
                size = Size(eyeRadius * 2f, eyeRadius * 1.15f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
        } else {
            val halfH = eyeRadius * openScale
            val eyeOval = Rect(ex - eyeRadius, eyeCenterY - halfH, ex + eyeRadius, eyeCenterY + halfH)
            val eyePath = Path().apply { addOval(eyeOval) }

            clipPath(eyePath) {
                drawOval(
                    color = Color(0xFFF8FAFC),
                    topLeft = Offset(eyeOval.left, eyeOval.top),
                    size = Size(eyeOval.width, eyeOval.height)
                )

                val gazeOffsetX = when (mood) {
                    RealityCheckBrainMood.THOUGHTFUL -> eyeRadius * (0.22f + 0.08f * sin(phase * 2f * PI.toFloat()))
                    RealityCheckBrainMood.CURIOUS_HAPPY -> eyeRadius * 0.06f * sin(phase * 2f * PI.toFloat())
                    else -> 0f
                }
                val gazeOffsetY = when (mood) {
                    RealityCheckBrainMood.THOUGHTFUL -> -eyeRadius * 0.18f
                    else -> 0f
                }
                val pupilRadius = eyeRadius * when (mood) {
                    RealityCheckBrainMood.SURPRISED -> 0.46f
                    RealityCheckBrainMood.ENERGETIC_CONFIDENT,
                    RealityCheckBrainMood.ESCAPING_LOOP -> 0.64f
                    else -> 0.60f
                }

                drawCircle(
                    color = ObsidianBackground,
                    radius = pupilRadius,
                    center = Offset(ex + gazeOffsetX, eyeCenterY + gazeOffsetY)
                )

                if (openScale > 0.28f) {
                    drawCircle(
                        color = Color.White,
                        radius = pupilRadius * 0.34f,
                        center = Offset(
                            ex + gazeOffsetX - pupilRadius * 0.32f,
                            eyeCenterY + gazeOffsetY - pupilRadius * 0.32f
                        )
                    )
                    drawCircle(
                        color = BrandBlue.copy(alpha = 0.85f),
                        radius = pupilRadius * 0.16f,
                        center = Offset(
                            ex + gazeOffsetX + pupilRadius * 0.32f,
                            eyeCenterY + gazeOffsetY + pupilRadius * 0.28f
                        )
                    )
                }
            }
        }
    }

    // Draw Brows
    val browY = cy - r * 0.20f
    val browHalfW = r * 0.16f
    val browStroke = (minDim * 0.018f).coerceAtLeast(1.6.dp.toPx())
    val browColor = Color(0xFFF5D0FE)

    when (mood) {
        RealityCheckBrainMood.CURIOUS_HAPPY -> {
            // Left slightly raised curious brow, right gentle curve
            drawArc(
                color = browColor,
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(cx - eyeOffsetX - browHalfW, browY - r * 0.09f),
                size = Size(browHalfW * 2f, r * 0.14f),
                style = Stroke(width = browStroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = browColor,
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(cx + eyeOffsetX - browHalfW, browY - r * 0.04f),
                size = Size(browHalfW * 2f, r * 0.14f),
                style = Stroke(width = browStroke, cap = StrokeCap.Round)
            )
        }
        RealityCheckBrainMood.SURPRISED -> {
            val lift = r * 0.04f * pulse
            listOf(cx - eyeOffsetX, cx + eyeOffsetX).forEach { bx ->
                drawArc(
                    color = Color(0xFFFDE68A),
                    startAngle = 195f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(bx - browHalfW, browY - r * 0.14f - lift),
                    size = Size(browHalfW * 2f, r * 0.18f),
                    style = Stroke(width = browStroke, cap = StrokeCap.Round)
                )
            }
        }
        RealityCheckBrainMood.THOUGHTFUL -> {
            // One raised brow, one flat thoughtful brow
            drawArc(
                color = browColor,
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(cx - eyeOffsetX - browHalfW, browY - r * 0.08f),
                size = Size(browHalfW * 2f, r * 0.14f),
                style = Stroke(width = browStroke, cap = StrokeCap.Round)
            )
            drawLine(
                color = browColor,
                start = Offset(cx + eyeOffsetX - browHalfW, browY + r * 0.02f),
                end = Offset(cx + eyeOffsetX + browHalfW, browY + r * 0.02f),
                strokeWidth = browStroke,
                cap = StrokeCap.Round
            )
        }
        RealityCheckBrainMood.SLEEPY -> {
            // Soft relaxed brows
            listOf(cx - eyeOffsetX, cx + eyeOffsetX).forEach { bx ->
                drawArc(
                    color = Color(0xFFC7D2FE),
                    startAngle = 205f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = Offset(bx - browHalfW, browY + r * 0.01f),
                    size = Size(browHalfW * 2f, r * 0.10f),
                    style = Stroke(width = browStroke * 0.9f, cap = StrokeCap.Round)
                )
            }
        }
        RealityCheckBrainMood.ENERGETIC_CONFIDENT,
        RealityCheckBrainMood.ESCAPING_LOOP -> {
            // Determined confident brows
            drawLine(
                color = Color(0xFFE0F2FE),
                start = Offset(cx - eyeOffsetX - browHalfW, browY - r * 0.04f),
                end = Offset(cx - eyeOffsetX + browHalfW, browY + r * 0.03f),
                strokeWidth = browStroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFE0F2FE),
                start = Offset(cx + eyeOffsetX - browHalfW, browY + r * 0.03f),
                end = Offset(cx + eyeOffsetX + browHalfW, browY - r * 0.04f),
                strokeWidth = browStroke,
                cap = StrokeCap.Round
            )
        }
    }

    // Draw Mouth
    val mouthY = cy + r * 0.38f
    val mouthHalfW = r * 0.22f
    val mouthStroke = (minDim * 0.020f).coerceAtLeast(1.8.dp.toPx())
    val mouthColor = Color(0xFFFCE7F3)

    when (mood) {
        RealityCheckBrainMood.CURIOUS_HAPPY -> {
            drawPath(
                path = Path().apply {
                    moveTo(cx - mouthHalfW, mouthY - r * 0.02f)
                    quadraticTo(cx, mouthY + r * 0.18f, cx + mouthHalfW, mouthY - r * 0.02f)
                },
                color = mouthColor,
                style = Stroke(width = mouthStroke, cap = StrokeCap.Round)
            )
        }
        RealityCheckBrainMood.SURPRISED -> {
            val ovalW = mouthHalfW * (0.48f + 0.08f * pulse)
            val ovalH = r * (0.14f + 0.03f * pulse)
            drawOval(
                color = ObsidianBackground.copy(alpha = 0.7f),
                topLeft = Offset(cx - ovalW, mouthY - ovalH * 0.4f),
                size = Size(ovalW * 2f, ovalH * 1.4f)
            )
            drawOval(
                color = mouthColor,
                topLeft = Offset(cx - ovalW, mouthY - ovalH * 0.4f),
                size = Size(ovalW * 2f, ovalH * 1.4f),
                style = Stroke(width = mouthStroke)
            )
        }
        RealityCheckBrainMood.THOUGHTFUL -> {
            drawPath(
                path = Path().apply {
                    moveTo(cx - mouthHalfW * 0.65f, mouthY + r * 0.04f)
                    quadraticTo(cx, mouthY + r * 0.01f, cx + mouthHalfW * 0.65f, mouthY + r * 0.05f)
                },
                color = mouthColor,
                style = Stroke(width = mouthStroke, cap = StrokeCap.Round)
            )
        }
        RealityCheckBrainMood.SLEEPY -> {
            drawPath(
                path = Path().apply {
                    moveTo(cx - mouthHalfW * 0.65f, mouthY)
                    quadraticTo(cx, mouthY + r * 0.11f, cx + mouthHalfW * 0.65f, mouthY)
                },
                color = Color(0xFFE0E7FF),
                style = Stroke(width = mouthStroke * 0.9f, cap = StrokeCap.Round)
            )
        }
        RealityCheckBrainMood.ENERGETIC_CONFIDENT,
        RealityCheckBrainMood.ESCAPING_LOOP -> {
            // Confident radiant grin
            drawPath(
                path = Path().apply {
                    moveTo(cx - mouthHalfW * 1.05f, mouthY - r * 0.04f)
                    quadraticTo(cx, mouthY + r * 0.24f, cx + mouthHalfW * 1.05f, mouthY - r * 0.04f)
                },
                color = Color.White,
                style = Stroke(width = mouthStroke * 1.1f, cap = StrokeCap.Round)
            )
        }
    }
}

private fun DrawScope.drawMoodForegroundAccents(
    mood: RealityCheckBrainMood,
    cx: Float,
    cy: Float,
    r: Float,
    minDim: Float,
    phase: Float,
    pulse: Float,
    auraColor: Color,
    energy: Float
) {
    when (mood) {
        RealityCheckBrainMood.CURIOUS_HAPPY -> {
            drawSparkleStar(
                center = Offset(cx + r * 0.92f, cy - r * 0.72f),
                radius = minDim * 0.048f * (0.75f + 0.25f * pulse),
                color = BrandBlue
            )
            drawSparkleStar(
                center = Offset(cx - r * 0.95f, cy - r * 0.45f),
                radius = minDim * 0.030f * (0.7f + 0.3f * (1f - pulse)),
                color = BrandPink
            )
        }
        RealityCheckBrainMood.SURPRISED -> {
            // Electric exclamation-like rays around top lobes
            val rayColor = Color(0xFFFDE68A).copy(alpha = 0.75f + 0.25f * pulse)
            val rayAngles = listOf(-125f, -90f, -55f)
            rayAngles.forEach { angleDeg ->
                val rad = angleDeg * (PI / 180.0)
                val inner = r * 1.05f
                val outer = r * (1.24f + 0.08f * pulse)
                drawLine(
                    color = rayColor,
                    start = Offset(cx + (cos(rad) * inner).toFloat(), cy + (sin(rad) * inner).toFloat()),
                    end = Offset(cx + (cos(rad) * outer).toFloat(), cy + (sin(rad) * outer).toFloat()),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        RealityCheckBrainMood.THOUGHTFUL -> {
            // Orbiting time-nodes
            val orbitAngle = phase * 2f * PI.toFloat()
            val dotX = cx + cos(orbitAngle) * r * 1.30f
            val dotY = cy + sin(orbitAngle) * r * 1.30f
            drawCircle(
                color = BrandBlue,
                radius = minDim * 0.022f,
                center = Offset(dotX, dotY)
            )
            val dot2X = cx + cos(orbitAngle + PI.toFloat()) * r * 1.30f
            val dot2Y = cy + sin(orbitAngle + PI.toFloat()) * r * 1.30f
            drawCircle(
                color = BrandPink,
                radius = minDim * 0.018f,
                center = Offset(dot2X, dot2Y)
            )
        }
        RealityCheckBrainMood.SLEEPY -> {
            // Floating crisp geometric "Z" sleep vectors rising peacefully
            val float1 = phase
            val float2 = (phase + 0.5f) % 1f
            drawVectorZ(
                topLeft = Offset(cx + r * 0.72f, cy - r * (0.62f + 0.42f * float1)),
                size = minDim * 0.065f,
                alpha = (1f - float1) * 0.9f,
                color = BrandBlue
            )
            drawVectorZ(
                topLeft = Offset(cx + r * 0.98f, cy - r * (0.45f + 0.45f * float2)),
                size = minDim * 0.048f,
                alpha = (1f - float2) * 0.75f,
                color = Color(0xFFA5B4FC)
            )
        }
        RealityCheckBrainMood.ENERGETIC_CONFIDENT,
        RealityCheckBrainMood.ESCAPING_LOOP -> {
            val sparkleScale = (0.8f + 0.3f * pulse) * energy.coerceAtMost(1.15f)
            drawSparkleStar(
                center = Offset(cx + r * 0.96f, cy - r * 0.72f),
                radius = minDim * 0.052f * sparkleScale,
                color = BrandBlue
            )
            drawSparkleStar(
                center = Offset(cx - r * 0.96f, cy - r * 0.62f),
                radius = minDim * 0.038f * sparkleScale,
                color = Color(0xFFE9D5FF)
            )
            if (mood == RealityCheckBrainMood.ESCAPING_LOOP) {
                // Upward energy light trails showing escape from the scroll loop
                val trailShift = (phase * 1.5f) % 1f
                listOf(-0.68f, 0.68f).forEach { xFactor ->
                    val tx = cx + r * xFactor
                    val tyStart = cy + r * (0.55f - 0.35f * trailShift)
                    drawLine(
                        color = auraColor.copy(alpha = (1f - trailShift) * 0.7f),
                        start = Offset(tx, tyStart),
                        end = Offset(tx, tyStart - r * 0.28f),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawSparkleStar(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path = path, color = color)
}

private fun DrawScope.drawVectorZ(topLeft: Offset, size: Float, alpha: Float, color: Color) {
    val path = Path().apply {
        moveTo(topLeft.x, topLeft.y)
        lineTo(topLeft.x + size, topLeft.y)
        lineTo(topLeft.x, topLeft.y + size)
        lineTo(topLeft.x + size, topLeft.y + size)
    }
    drawPath(
        path = path,
        color = color.copy(alpha = alpha.coerceIn(0f, 1f)),
        style = Stroke(
            width = 2.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}
