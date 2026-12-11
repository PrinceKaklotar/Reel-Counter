package com.prince.reelcounter.ui.screens.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.prince.reelcounter.ui.theme.BrandBlue
import com.prince.reelcounter.ui.theme.BrandPink
import com.prince.reelcounter.ui.theme.BrandPurple
import com.prince.reelcounter.ui.theme.BrandViolet
import com.prince.reelcounter.ui.theme.ObsidianBackground
import com.prince.reelcounter.ui.theme.ObsidianOutlineVariant
import com.prince.reelcounter.ui.theme.ObsidianSurface
import com.prince.reelcounter.ui.theme.ObsidianSurfaceContainer
import com.prince.reelcounter.ui.theme.ObsidianSurfaceContainerHigh
import kotlin.math.roundToInt

/**
 * Full-screen cinematic dark obsidian and deep purple gradient backdrop with subtle animated glow orbs.
 */
@Composable
fun RealityCheckAmbientBackground(
    accentColor: Color = BrandViolet,
    secondaryColor: Color = BrandBlue,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "ambient_bg")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bg_drift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ObsidianBackground,
                        Color(0xFF0E0B1E),
                        ObsidianSurface,
                        ObsidianBackground
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val topGlowCenter = Offset(
                x = size.width * (0.25f + 0.15f * drift),
                y = size.height * (0.14f + 0.04f * drift)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.20f),
                        BrandPurple.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = topGlowCenter,
                    radius = size.maxDimension * 0.48f
                ),
                center = topGlowCenter,
                radius = size.maxDimension * 0.48f
            )

            val bottomGlowCenter = Offset(
                x = size.width * (0.82f - 0.14f * drift),
                y = size.height * (0.80f - 0.05f * drift)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryColor.copy(alpha = 0.15f),
                        Color.Transparent
                    ),
                    center = bottomGlowCenter,
                    radius = size.maxDimension * 0.42f
                ),
                center = bottomGlowCenter,
                radius = size.maxDimension * 0.42f
            )
        }
        content()
    }
}

/**
 * Top step bar for Reality Check screens 2..7 showing Back navigation and a glowing progress bar.
 * Intentionally omits any Skip control because Reality Check is mandatory.
 */
@Composable
fun RealityCheckStepHeader(
    stepNumber: Int,
    totalSteps: Int,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val progressTarget = (stepNumber.toFloat() / totalSteps.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "step_progress"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                TextButton(onClick = onBack) {
                    Text(
                        text = "Back",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(48.dp))
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = ObsidianSurfaceContainer,
                border = BorderStroke(1.dp, ObsidianOutlineVariant)
            ) {
                Text(
                    text = "THE REALITY CHECK",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.4.spOrDefault()
                    ),
                    color = BrandBlue,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            Text(
                text = "$stepNumber / $totalSteps",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(ObsidianSurfaceContainerHigh)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(BrandPurple, BrandViolet, BrandBlue)
                        )
                    )
            )
        }
    }
}

@Composable
private fun Double.spOrDefault() = androidx.compose.ui.unit.TextUnit(
    this.toFloat(),
    androidx.compose.ui.unit.TextUnitType.Sp
)

/**
 * Smoothly animated integer counter that counts from 0 to [targetValue] whenever [targetValue] changes.
 */
@Composable
fun AnimatedCounterText(
    targetValue: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    suffix: String = "",
    textAlign: TextAlign = TextAlign.Start
) {
    val animatable = remember { Animatable(0f) }
    LaunchedEffect(targetValue) {
        animatable.snapTo(0f)
        animatable.animateTo(
            targetValue = targetValue.toFloat(),
            animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
        )
    }
    val display = RealityCheckCalculator.formatWholeNumber(animatable.value.roundToInt())
    Text(
        text = "$display$suffix",
        style = style.copy(fontFeatureSettings = "tnum"),
        color = color,
        textAlign = textAlign,
        modifier = modifier
    )
}

/**
 * Smoothly animated decimal counter that counts from 0 to [targetValue].
 */
@Composable
fun AnimatedDecimalCounterText(
    targetValue: Double,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    suffix: String = "",
    textAlign: TextAlign = TextAlign.Start
) {
    val animatable = remember { Animatable(0f) }
    LaunchedEffect(targetValue) {
        animatable.snapTo(0f)
        animatable.animateTo(
            targetValue = targetValue.toFloat(),
            animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing)
        )
    }
    val display = RealityCheckCalculator.formatDecimal(animatable.value.toDouble())
    Text(
        text = "$display$suffix",
        style = style.copy(fontFeatureSettings = "tnum"),
        color = color,
        textAlign = textAlign,
        modifier = modifier
    )
}

/**
 * Animated segmented circular donut chart illustrating how 8,760 yearly hours split
 * across Social-Media Scrolling, Sleeping, and Remaining Awake Time.
 */
@Composable
fun YearPerspectiveRingChart(
    perspective: RealityCheckCalculator.YearPerspectiveStats,
    modifier: Modifier = Modifier,
    ringSize: Dp = 212.dp
) {
    val sweepProgress = remember { Animatable(0f) }
    LaunchedEffect(
        perspective.scrollingFraction,
        perspective.sleepFraction,
        perspective.remainingAwakeFraction
    ) {
        sweepProgress.snapTo(0f)
        sweepProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
        )
    }

    val scrollSweep = perspective.scrollingFraction * 360f * sweepProgress.value
    val sleepSweep = perspective.sleepFraction * 360f * sweepProgress.value
    val remainingSweep = perspective.remainingAwakeFraction * 360f * sweepProgress.value

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 22.dp.toPx()
            val inset = strokeWidth * 0.65f
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Base track
            drawArc(
                color = ObsidianSurfaceContainerHigh,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth)
            )

            // Gap between non-zero segments for clean visual separation
            val nonZeroCount = listOf(scrollSweep, sleepSweep, remainingSweep).count { it > 1f }
            val gapDeg = if (nonZeroCount > 1) 4f else 0f

            var cursor = -90f

            // 1. Social-media scrolling segment (Electric Pink)
            if (scrollSweep > 0.5f) {
                val actualSweep = (scrollSweep - gapDeg).coerceAtLeast(3f)
                drawArc(
                    color = BrandPink.copy(alpha = 0.25f),
                    startAngle = cursor,
                    sweepAngle = actualSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 1.35f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = BrandPink,
                    startAngle = cursor,
                    sweepAngle = actualSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                cursor += scrollSweep
            }

            // 2. Sleeping segment (Calm Electric Cyan)
            if (sleepSweep > 0.5f) {
                val actualSweep = (sleepSweep - gapDeg).coerceAtLeast(3f)
                drawArc(
                    color = BrandBlue,
                    startAngle = cursor,
                    sweepAngle = actualSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                cursor += sleepSweep
            }

            // 3. Remaining awake time segment (Electric Violet)
            if (remainingSweep > 0.5f) {
                val actualSweep = (remainingSweep - gapDeg).coerceAtLeast(3f)
                drawArc(
                    color = BrandViolet.copy(alpha = 0.85f),
                    startAngle = cursor,
                    sweepAngle = actualSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = if (perspective.exceedsYearCapacity) "Over 24h" else "8,760",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (perspective.exceedsYearCapacity) MaterialTheme.colorScheme.error else Color.White
            )
            Text(
                text = if (perspective.exceedsYearCapacity) "exceeds 1 day" else "hours / year",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Color-coded legend row with animated bar indicator for breakdown categories.
 */
@Composable
fun PerspectiveBreakdownItem(
    color: Color,
    title: String,
    subtitle: String,
    hoursValue: Double,
    calendarLabel: String,
    percentOfYear: Float,
    modifier: Modifier = Modifier
) {
    val barFraction by animateFloatAsState(
        targetValue = percentOfYear.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "perspective_bar"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurfaceContainer,
        border = BorderStroke(1.dp, ObsidianOutlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = calendarLabel,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = color
                    )
                    Text(
                        text = "${RealityCheckCalculator.formatHours(hoursValue)} · ${(percentOfYear * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(ObsidianSurfaceContainerHigh)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(barFraction.coerceAtLeast(if (hoursValue > 0.0) 0.03f else 0f))
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(color)
                )
            }
        }
    }
}
