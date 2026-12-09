package com.prince.reelcounter.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val ReelCounterDarkColorScheme = darkColorScheme(
    primary = AccentIndigo,
    onPrimary = OnAccentIndigo,
    primaryContainer = AccentIndigoContainer,
    onPrimaryContainer = OnAccentIndigoContainer,
    secondary = AccentTeal,
    onSecondary = OnAccentTeal,
    secondaryContainer = AccentTealContainer,
    onSecondaryContainer = OnAccentTealContainer,
    tertiary = AccentRose,
    onTertiary = OnAccentRose,
    tertiaryContainer = AccentRoseContainer,
    onTertiaryContainer = OnAccentRoseContainer,
    background = ObsidianBackground,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = ObsidianSurfaceContainerLow,
    surfaceContainer = ObsidianSurfaceContainer,
    surfaceContainerHigh = ObsidianSurfaceContainerHigh,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    error = ErrorCoral,
    onError = OnErrorCoral,
    errorContainer = ErrorCoralContainer,
    onErrorContainer = OnErrorCoralContainer
)

@Composable
fun ReelCounterTheme(
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(LocalContext.current)
    } else {
        ReelCounterDarkColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
