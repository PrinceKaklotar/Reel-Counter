package com.prince.reelcounter.ui.screens.onboarding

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.prince.reelcounter.R
import com.prince.reelcounter.ui.components.ResponsiveScreenContainer
import com.prince.reelcounter.ui.components.SurfaceCard
import com.prince.reelcounter.ui.theme.AccentIndigo
import com.prince.reelcounter.ui.theme.AccentTeal
import com.prince.reelcounter.ui.theme.ObsidianBackground
import com.prince.reelcounter.ui.theme.ObsidianSurface
import com.prince.reelcounter.ui.util.PermissionIntents

/**
 * Second onboarding step explaining local-only overlay and AccessibilityService permissions
 * before directing the user to Android settings or continuing to the dashboard.
 */
@Composable
fun OnboardingSetupScreen(
    uiState: OnboardingUiState,
    onRefreshPermissionStatuses: () -> Unit,
    onBack: () -> Unit,
    onCompleteOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onRefreshPermissionStatuses()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianBackground, ObsidianSurface, ObsidianBackground)
                )
            )
    ) {
        ResponsiveScreenContainer {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onBack) {
                        Text("Back")
                    }
                    Text(
                        text = "Private Setup",
                        style = MaterialTheme.typography.labelLarge,
                        color = AccentTeal
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Set up mindful tracking",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "ReelCounter works completely offline. Grant the permissions below to enable automatic reel counting and the floating eye widget.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                PermissionSetupCard(
                    title = "Accessibility Service",
                    badgeText = when {
                        uiState.isAccessibilityConnected -> "Connected"
                        uiState.isAccessibilityEnabled -> "Enabled"
                        else -> "Needed"
                    },
                    isReady = uiState.isAccessibilityReady,
                    description = "Detects short-video scroll transitions locally in supported apps. Never reads messages, captions, usernames, passwords, or media.",
                    hint = "Tap Open Accessibility Settings > Installed apps > ReelCounter Detector.",
                    buttonLabel = if (uiState.isAccessibilityReady) "Review Settings" else "Open Accessibility Settings",
                    onAction = { PermissionIntents.openAccessibilitySettings(context) }
                )

                PermissionSetupCard(
                    title = "Display Over Other Apps",
                    badgeText = if (uiState.hasOverlayPermission) "Granted" else "Optional",
                    isReady = uiState.hasOverlayPermission,
                    description = "Allows the minimal floating eye widget to appear gently above other apps as a real-time awareness reminder.",
                    hint = "You can start or stop the floating eye anytime in Settings.",
                    buttonLabel = if (uiState.hasOverlayPermission) "Granted" else "Grant Overlay Permission",
                    buttonEnabled = !uiState.hasOverlayPermission,
                    onAction = { PermissionIntents.openOverlayPermissionSettings(context) }
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_shield_offline),
                        contentDescription = null,
                        tint = AccentTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Your activity stays on your device. No servers, cloud sync, or tracking SDKs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (uiState.hasAnyPermission) {
                        Button(
                            onClick = onCompleteOnboarding,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentIndigo,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(
                                text = "Continue to Dashboard",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        if (!uiState.hasAllPermissions) {
                            Text(
                                text = "You can enable any remaining permissions later in Settings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = onCompleteOnboarding,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                text = "Skip for now",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "You can finish setting up permissions anytime in Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionSetupCard(
    title: String,
    badgeText: String,
    isReady: Boolean,
    description: String,
    hint: String,
    buttonLabel: String,
    onAction: () -> Unit,
    buttonEnabled: Boolean = true
) {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isReady) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isReady) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = hint,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(14.dp))

        if (isReady && !buttonEnabled) {
            OutlinedButton(
                onClick = onAction,
                enabled = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(buttonLabel)
            }
        } else if (isReady) {
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(buttonLabel)
            }
        } else {
            Button(
                onClick = onAction,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(buttonLabel)
            }
        }
    }
}
