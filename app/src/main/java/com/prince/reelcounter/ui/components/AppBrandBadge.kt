package com.prince.reelcounter.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.prince.reelcounter.R
import com.prince.reelcounter.tracking.SupportedApps
import com.prince.reelcounter.ui.theme.BrandViolet
import com.prince.reelcounter.ui.theme.InstagramPink
import com.prince.reelcounter.ui.theme.ObsidianSurfaceContainerHigh
import com.prince.reelcounter.ui.theme.YouTubeRed

/**
 * Renders the branded icon badge for Instagram or YouTube Shorts.
 */
@Composable
fun AppBrandBadge(
    packageName: String,
    modifier: Modifier = Modifier,
    containerSize: Dp = 36.dp,
    iconSize: Dp = 20.dp
) {
    val (drawableRes, bgTint) = when (packageName) {
        SupportedApps.INSTAGRAM_PACKAGE -> R.drawable.ic_logo_instagram to InstagramPink.copy(alpha = 0.14f)
        SupportedApps.YOUTUBE_PACKAGE -> R.drawable.ic_logo_youtube to YouTubeRed.copy(alpha = 0.14f)
        else -> null to ObsidianSurfaceContainerHigh
    }

    Box(
        modifier = modifier
            .size(containerSize)
            .clip(RoundedCornerShape(11.dp))
            .background(bgTint),
        contentAlignment = Alignment.Center
    ) {
        if (drawableRes != null) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = null,
                modifier = Modifier.size(iconSize)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(iconSize * 0.55f)
                    .clip(RoundedCornerShape(4.dp))
                    .background(BrandViolet)
            )
        }
    }
}

fun appAccentColor(packageName: String): Color {
    return when (packageName) {
        SupportedApps.INSTAGRAM_PACKAGE -> InstagramPink
        SupportedApps.YOUTUBE_PACKAGE -> YouTubeRed
        else -> BrandViolet
    }
}
