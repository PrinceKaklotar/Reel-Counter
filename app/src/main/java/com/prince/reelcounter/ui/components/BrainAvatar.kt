package com.prince.reelcounter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.prince.reelcounter.model.EyeEmotion
import com.prince.reelcounter.overlay.AnimatedBrainView
import com.prince.reelcounter.ui.theme.BrandPink
import com.prince.reelcounter.ui.theme.BrandViolet

/**
 * Compose host for [AnimatedBrainView] keeping the dashboard brain character visually
 * consistent with the floating overlay brain.
 */
@Composable
fun BrainAvatar(
    emotion: EyeEmotion,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    showAmbientGlow: Boolean = false
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (showAmbientGlow) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                BrandViolet.copy(alpha = 0.30f),
                                BrandPink.copy(alpha = 0.14f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            )
        }
        AndroidView(
            factory = { context ->
                AnimatedBrainView(context).apply {
                    setEmotion(emotion)
                }
            },
            update = { view ->
                view.setEmotion(emotion)
            },
            modifier = Modifier.fillMaxSize(if (showAmbientGlow) 0.84f else 1f)
        )
    }
}
