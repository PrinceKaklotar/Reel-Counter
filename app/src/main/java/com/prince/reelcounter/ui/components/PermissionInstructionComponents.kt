package com.prince.reelcounter.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.prince.reelcounter.ui.theme.BrandBlue
import com.prince.reelcounter.ui.theme.BrandPink
import com.prince.reelcounter.ui.theme.BrandPurple
import com.prince.reelcounter.ui.theme.BrandViolet
import com.prince.reelcounter.ui.theme.ObsidianBackground
import com.prince.reelcounter.ui.theme.ObsidianOutlineVariant
import com.prince.reelcounter.ui.theme.ObsidianSurfaceContainerHigh
import com.prince.reelcounter.ui.theme.TextPrimary

enum class PermissionGuideType {
    FLOATING_DISPLAY,
    RESTRICTED_SETTINGS,
    ACCESSIBILITY
}

data class PermissionInstructionStep(
    val number: Int,
    val segments: List<Pair<String, Boolean>>
)

object PermissionGuides {
    val floatingDisplaySteps: List<PermissionInstructionStep> = listOf(
        PermissionInstructionStep(
            1,
            listOf("Tap the " to false, "\"Enable Floating Display\"" to true, " button below." to false)
        ),
        PermissionInstructionStep(
            2,
            listOf("Your phone's settings will open." to false)
        ),
        PermissionInstructionStep(
            3,
            listOf("Find " to false, "ReelCounter" to true, " in the list." to false)
        ),
        PermissionInstructionStep(
            4,
            listOf(
                "Turn ON " to false,
                "\"Allow display over other apps\"" to true,
                " or " to false,
                "\"Appear on top\"" to true,
                " (some phones show " to false,
                "\"Display over other apps\"" to true,
                ")." to false
            )
        ),
        PermissionInstructionStep(
            5,
            listOf("Return to " to false, "ReelCounter" to true, "." to false)
        )
    )

    val restrictedSettingsSteps: List<PermissionInstructionStep> = listOf(
        PermissionInstructionStep(
            1,
            listOf("Tap the " to false, "\"Open App Settings\"" to true, " button below." to false)
        ),
        PermissionInstructionStep(
            2,
            listOf("Your phone's settings will open." to false)
        ),

        PermissionInstructionStep(
            3,
            listOf(
                "Tap the " to false,
                "three dots (⋮)" to true,
                " in the top-right corner (or " to false,
                "More options" to true,
                ")." to false
            )
        ),
        PermissionInstructionStep(
            4,
            listOf("Select " to false, "\"Allow restricted settings\"" to true, "." to false)
        ),
        PermissionInstructionStep(
            5,
            listOf("Confirm if your phone asks." to false)
        ),
        PermissionInstructionStep(
            6,
            listOf("Return to " to false, "ReelCounter" to true, "." to false)
        )
    )

    val accessibilitySteps: List<PermissionInstructionStep> = listOf(
        PermissionInstructionStep(
            1,
            listOf("Tap the " to false, "\"Enable Accessibility\"" to true, " button below." to false)
        ),
        PermissionInstructionStep(
            2,
            listOf("Your phone's Accessibility settings will open." to false)
        ),
        PermissionInstructionStep(
            3,
            listOf(
                "Find and tap " to false,
                "\"ReelCounter\"" to true,
                " (often inside " to false,
                "Installed apps" to true,
                " or " to false,
                "Downloaded apps" to true,
                ", listed as " to false,
                "ReelCounter Detector" to true,
                ")." to false
            )
        ),
        PermissionInstructionStep(
            4,
            listOf("Turn ON the " to false, "Accessibility Service" to true, "." to false)
        ),
        PermissionInstructionStep(
            5,
            listOf("Read the permission message and tap " to false, "Allow" to true, "." to false)
        ),
        PermissionInstructionStep(
            6,
            listOf("Return to " to false, "ReelCounter" to true, "." to false)
        )
    )
}

/**
 * Displays a clean, numbered list of instruction steps with highlighted setting names.
 */
@Composable
fun NumberedInstructionList(
    steps: List<PermissionInstructionStep>,
    highlightColor: Color = BrandBlue,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        steps.forEach { step ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(highlightColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = step.number.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = highlightColor
                    )
                }

                Text(
                    text = buildHighlightedText(
                        segments = step.segments,
                        highlightColor = highlightColor
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun buildHighlightedText(
    segments: List<Pair<String, Boolean>>,
    highlightColor: Color
): AnnotatedString {
    return buildAnnotatedString {
        segments.forEach { (text, isHighlighted) ->
            if (isHighlighted) {
                withStyle(
                    SpanStyle(
                        color = highlightColor,
                        fontWeight = FontWeight.SemiBold
                    )
                ) {
                    append(text)
                }
            } else {
                withStyle(SpanStyle(color = TextPrimary.copy(alpha = 0.88f))) {
                    append(text)
                }
            }
        }
    }
}

/**
 * Lightweight custom Canvas illustration tailored for each permission step.
 */
@Composable
fun PermissionIllustration(
    type: PermissionGuideType,
    isEnabled: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val primaryAccent = if (isEnabled) BrandBlue else BrandViolet
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(24.dp),
        color = ObsidianSurfaceContainerHigh,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    primaryAccent.copy(alpha = 0.55f),
                    BrandPink.copy(alpha = 0.28f)
                )
            )
        )
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            val w = this.size.width
            val h = this.size.height
            when (type) {
                PermissionGuideType.FLOATING_DISPLAY -> {
                    // Phone outline with glowing floating bubble on top
                    val phoneW = w * 0.58f
                    val phoneH = h * 0.86f
                    val phoneLeft = w * 0.14f
                    val phoneTop = h * 0.08f
                    drawRoundRect(
                        color = ObsidianBackground,
                        topLeft = Offset(phoneLeft, phoneTop),
                        size = Size(phoneW, phoneH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                    drawRoundRect(
                        color = BrandViolet.copy(alpha = 0.7f),
                        topLeft = Offset(phoneLeft, phoneTop),
                        size = Size(phoneW, phoneH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                    // Background app lines inside phone
                    drawRoundRect(
                        color = ObsidianOutlineVariant,
                        topLeft = Offset(phoneLeft + phoneW * 0.18f, phoneTop + phoneH * 0.25f),
                        size = Size(phoneW * 0.64f, phoneH * 0.16f),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                    drawRoundRect(
                        color = ObsidianOutlineVariant.copy(alpha = 0.6f),
                        topLeft = Offset(phoneLeft + phoneW * 0.18f, phoneTop + phoneH * 0.50f),
                        size = Size(phoneW * 0.45f, phoneH * 0.14f),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )

                    // Floating bubble sitting above phone corner
                    val bubbleCenter = Offset(w * 0.74f, h * 0.36f)
                    val bubbleR = w * 0.22f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(BrandBlue, BrandPurple),
                            center = bubbleCenter,
                            radius = bubbleR
                        ),
                        radius = bubbleR,
                        center = bubbleCenter
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.85f),
                        radius = bubbleR,
                        center = bubbleCenter,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White,
                        radius = bubbleR * 0.28f,
                        center = bubbleCenter
                    )
                }

                PermissionGuideType.RESTRICTED_SETTINGS -> {
                    // Settings card with highlighted 3-dots menu and shield unlock
                    val cardW = w * 0.78f
                    val cardH = h * 0.74f
                    val left = w * 0.08f
                    val top = h * 0.12f
                    drawRoundRect(
                        color = ObsidianBackground,
                        topLeft = Offset(left, top),
                        size = Size(cardW, cardH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                    drawRoundRect(
                        color = BrandViolet.copy(alpha = 0.65f),
                        topLeft = Offset(left, top),
                        size = Size(cardW, cardH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = Stroke(width = 1.6.dp.toPx())
                    )

                    // Top-right 3 dots (⋮) highlighted in cyan
                    val dotX = left + cardW * 0.84f
                    listOf(0.24f, 0.35f, 0.46f).forEach { yFactor ->
                        drawCircle(
                            color = BrandBlue,
                            radius = 2.1.dp.toPx(),
                            center = Offset(dotX, top + cardH * yFactor)
                        )
                    }
                    // Highlight circle around 3 dots
                    drawCircle(
                        color = BrandBlue.copy(alpha = 0.35f),
                        radius = 7.dp.toPx(),
                        center = Offset(dotX, top + cardH * 0.35f),
                        style = Stroke(width = 1.3.dp.toPx())
                    )

                    // Shield badge at bottom-right
                    val scx = w * 0.75f
                    val scy = h * 0.72f
                    val sr = w * 0.18f
                    val shieldPath = Path().apply {
                        moveTo(scx, scy - sr)
                        lineTo(scx + sr * 0.85f, scy - sr * 0.55f)
                        lineTo(scx + sr * 0.75f, scy + sr * 0.35f)
                        lineTo(scx, scy + sr * 0.95f)
                        lineTo(scx - sr * 0.75f, scy + sr * 0.35f)
                        lineTo(scx - sr * 0.85f, scy - sr * 0.55f)
                        close()
                    }
                    drawPath(path = shieldPath, color = BrandBlue)
                    // Checkmark inside shield
                    drawPath(
                        path = Path().apply {
                            moveTo(scx - sr * 0.35f, scy)
                            lineTo(scx - sr * 0.05f, scy + sr * 0.30f)
                            lineTo(scx + sr * 0.40f, scy - sr * 0.25f)
                        },
                        color = ObsidianBackground,
                        style = Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                PermissionGuideType.ACCESSIBILITY -> {
                    // Glowing ON switch + pulse arc
                    val pillW = w * 0.78f
                    val pillH = h * 0.38f
                    val pillLeft = (w - pillW) / 2f
                    val pillTop = h * 0.36f
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(BrandPurple, BrandBlue)
                        ),
                        topLeft = Offset(pillLeft, pillTop),
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
                    )
                    val knobR = pillH * 0.38f
                    val knobCenter = Offset(pillLeft + pillW - pillH * 0.5f, pillTop + pillH * 0.5f)
                    drawCircle(
                        color = Color.White,
                        radius = knobR,
                        center = knobCenter
                    )

                    // Subtle awareness arc above switch
                    drawArc(
                        color = BrandBlue.copy(alpha = 0.75f),
                        startAngle = 215f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(w * 0.22f, h * 0.10f),
                        size = Size(w * 0.56f, h * 0.34f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}
