package com.prince.reelcounter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prince.reelcounter.ui.theme.InstagramPink
import com.prince.reelcounter.ui.theme.YouTubeRed

/**
 * Dual-segment visual split bar comparing Instagram vs YouTube Shorts shares.
 */
@Composable
fun PlatformSplitBar(
    instagramValue: Long,
    youtubeValue: Long,
    instagramLabel: String,
    youtubeLabel: String,
    modifier: Modifier = Modifier
) {
    val total = (instagramValue + youtubeValue).coerceAtLeast(0L)
    val igFraction = if (total > 0L) (instagramValue.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    val ytFraction = if (total > 0L) (1f - igFraction).coerceIn(0f, 1f) else 0f

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            if (total > 0L) {
                Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                    if (igFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(igFraction.coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .background(InstagramPink)
                        )
                    }
                    if (ytFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(ytFraction.coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .background(YouTubeRed)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(InstagramPink)
                )
                Text(
                    text = instagramLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(YouTubeRed)
                )
                Text(
                    text = youtubeLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
