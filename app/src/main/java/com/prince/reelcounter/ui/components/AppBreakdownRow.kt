package com.prince.reelcounter.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prince.reelcounter.ui.theme.BrandPink
import com.prince.reelcounter.ui.theme.BrandViolet
import com.prince.reelcounter.ui.util.AppDisplayFormatter
import kotlin.math.roundToInt

/**
 * Displays per-application reels watched, watch time, branded icon, and share progress bar.
 */
@Composable
fun AppBreakdownRow(
    appPackageName: String,
    reelsCount: Int,
    watchDurationMillis: Long,
    shareFraction: Float,
    modifier: Modifier = Modifier
) {
    val safeFraction = shareFraction.coerceIn(0f, 1f)
    val percentage = (safeFraction * 100f).roundToInt()
    val accent = appAccentColor(appPackageName)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppBrandBadge(packageName = appPackageName)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = AppDisplayFormatter.appLabel(appPackageName),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$reelsCount reels · ${AppDisplayFormatter.formatDuration(watchDurationMillis)} watched",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "$percentage%",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = accent
            )
        }
        UsageProgressBar(
            progress = safeFraction,
            startColor = accent,
            endColor = if (accent == BrandViolet) BrandPink else BrandViolet
        )
    }
}
