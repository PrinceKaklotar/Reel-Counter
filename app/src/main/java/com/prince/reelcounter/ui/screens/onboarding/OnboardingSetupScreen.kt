package com.prince.reelcounter.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.prince.reelcounter.R
import com.prince.reelcounter.ui.components.NumberedInstructionList
import com.prince.reelcounter.ui.components.PermissionGuideType
import com.prince.reelcounter.ui.components.PermissionGuides
import com.prince.reelcounter.ui.components.PermissionIllustration
import com.prince.reelcounter.ui.components.ResponsiveScreenContainer
import com.prince.reelcounter.ui.components.SurfaceCard
import com.prince.reelcounter.ui.theme.AccentIndigo
import com.prince.reelcounter.ui.theme.AccentTeal
import com.prince.reelcounter.ui.theme.BrandBlue
import com.prince.reelcounter.ui.theme.BrandViolet
import com.prince.reelcounter.ui.theme.ObsidianBackground
import com.prince.reelcounter.ui.theme.ObsidianOutlineVariant
import com.prince.reelcounter.ui.theme.ObsidianSurface
import com.prince.reelcounter.ui.theme.ObsidianSurfaceContainer
import com.prince.reelcounter.ui.theme.ObsidianSurfaceContainerHigh
import com.prince.reelcounter.ui.theme.TextPrimary
import com.prince.reelcounter.ui.util.PermissionIntents

/**
 * Guided 3-step permission setup screen covering:
 * 1. Allow Floating Display (Display over other apps)
 * 2. Allow Restricted Settings (if required)
 * 3. Enable ReelCounter Accessibility
 *
 * Automatically re-checks permission state on ON_RESUME without resetting user progress.
 */
@Composable
fun OnboardingSetupScreen(
    uiState: OnboardingUiState,
    onRefreshPermissionStatuses: () -> Unit,
    onSelectPermissionStep: (PermissionSetupStep) -> Unit = {},
    onNextPermissionStep: () -> Unit = {},
    onPreviousPermissionStep: () -> Unit = {},
    onMarkFloatingAttempted: () -> Unit = {},
    onMarkRestrictedVisited: () -> Unit = {},
    onMarkAccessibilityAttempted: () -> Unit = {},
    onBack: () -> Unit,
    onCompleteOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onRefreshPermissionStatuses()
    }

    val handleBack = {
        if (uiState.currentPermissionStep == PermissionSetupStep.FLOATING_DISPLAY) {
            onBack()
        } else {
            onPreviousPermissionStep()
        }
    }

    BackHandler(onBack = handleBack)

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
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = handleBack) {
                        Text("Back")
                    }
                    Text(
                        text = "Private Setup · ${uiState.currentPermissionStep.ordinal + 1} / 3",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = AccentTeal
                    )
                }

                PermissionStepTabs(
                    currentStep = uiState.currentPermissionStep,
                    hasOverlayPermission = uiState.hasOverlayPermission,
                    hasVisitedRestrictedSettings = uiState.hasVisitedRestrictedSettings,
                    isAccessibilityReady = uiState.isAccessibilityReady,
                    onSelectStep = onSelectPermissionStep
                )

                AnimatedContent(
                    targetState = uiState.currentPermissionStep,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        val enter = slideInHorizontally(
                            animationSpec = tween(260),
                            initialOffsetX = { w -> if (forward) w / 6 else -w / 6 }
                        ) + fadeIn(tween(240))
                        val exit = slideOutHorizontally(
                            animationSpec = tween(180),
                            targetOffsetX = { w -> if (forward) -w / 8 else w / 8 }
                        ) + fadeOut(tween(160))
                        (enter togetherWith exit).using(SizeTransform(clip = false))
                    },
                    label = "permission_setup_steps"
                ) { step ->
                    when (step) {
                        PermissionSetupStep.FLOATING_DISPLAY -> FloatingDisplayStepContent(
                            uiState = uiState,
                            onEnableFloatingDisplay = {
                                onMarkFloatingAttempted()
                                PermissionIntents.openOverlayPermissionSettings(context)
                            },
                            onNextStep = onNextPermissionStep
                        )

                        PermissionSetupStep.RESTRICTED_SETTINGS -> RestrictedSettingsStepContent(
                            uiState = uiState,
                            onOpenAppSettings = {
                                onMarkRestrictedVisited()
                                PermissionIntents.openAppDetailsSettings(context)
                            },
                            onNextStep = onNextPermissionStep
                        )

                        PermissionSetupStep.ACCESSIBILITY -> AccessibilityStepContent(
                            uiState = uiState,
                            onEnableAccessibility = {
                                onMarkAccessibilityAttempted()
                                PermissionIntents.openAccessibilitySettings(context)
                            },
                            onGoToRestrictedSettings = {
                                onSelectPermissionStep(PermissionSetupStep.RESTRICTED_SETTINGS)
                            },
                            onCompleteOnboarding = onCompleteOnboarding
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_shield_offline),
                        contentDescription = null,
                        tint = AccentTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Your activity stays on your phone. No servers, cloud sync, or tracking SDKs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionStepTabs(
    currentStep: PermissionSetupStep,
    hasOverlayPermission: Boolean,
    hasVisitedRestrictedSettings: Boolean,
    isAccessibilityReady: Boolean,
    onSelectStep: (PermissionSetupStep) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PermissionStepPill(
            label = if (hasOverlayPermission) "1. Display ✓" else "1. Display",
            selected = currentStep == PermissionSetupStep.FLOATING_DISPLAY,
            completed = hasOverlayPermission,
            onClick = { onSelectStep(PermissionSetupStep.FLOATING_DISPLAY) },
            modifier = Modifier.weight(1f)
        )
        PermissionStepPill(
            label = if (hasVisitedRestrictedSettings) "2. Restricted ✓" else "2. Restricted",
            selected = currentStep == PermissionSetupStep.RESTRICTED_SETTINGS,
            completed = hasVisitedRestrictedSettings,
            onClick = { onSelectStep(PermissionSetupStep.RESTRICTED_SETTINGS) },
            modifier = Modifier.weight(1f)
        )
        PermissionStepPill(
            label = if (isAccessibilityReady) "3. Access ✓" else "3. Access",
            selected = currentStep == PermissionSetupStep.ACCESSIBILITY,
            completed = isAccessibilityReady,
            onClick = { onSelectStep(PermissionSetupStep.ACCESSIBILITY) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PermissionStepPill(
    label: String,
    selected: Boolean,
    completed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = when {
            selected -> BrandViolet.copy(alpha = 0.18f)
            completed -> BrandBlue.copy(alpha = 0.12f)
            else -> ObsidianSurfaceContainer
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = when {
                selected -> BrandViolet
                completed -> BrandBlue.copy(alpha = 0.45f)
                else -> ObsidianOutlineVariant
            }
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = when {
                selected -> TextPrimary
                completed -> BrandBlue
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun FloatingDisplayStepContent(
    uiState: OnboardingUiState,
    onEnableFloatingDisplay: () -> Unit,
    onNextStep: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PermissionStepHeroHeader(
            type = PermissionGuideType.FLOATING_DISPLAY,
            title = "Allow Floating Display",
            subtitle = "Let the small ReelCounter bubble appear on top of other apps so you can see your count.",
            badgeText = if (uiState.hasOverlayPermission) "Enabled" else "Optional",
            isReady = uiState.hasOverlayPermission
        )

        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Follow these steps",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            NumberedInstructionList(
                steps = PermissionGuides.floatingDisplaySteps,
                highlightColor = BrandBlue
            )

            if (uiState.hasOverlayPermission) {
                Spacer(modifier = Modifier.height(14.dp))
                PermissionFeedbackBanner(
                    message = "Floating Display is turned ON! You can continue to the next step.",
                    isSuccess = true
                )
            } else if (uiState.hasAttemptedFloatingPermission) {
                Spacer(modifier = Modifier.height(14.dp))
                PermissionFeedbackBanner(
                    message = "Floating Display is not turned ON yet. Follow the steps above and try again, or tap Next to set it up later.",
                    isSuccess = false
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onEnableFloatingDisplay,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.hasOverlayPermission) ObsidianSurfaceContainerHigh else AccentIndigo,
                    contentColor = if (uiState.hasOverlayPermission) TextPrimary else MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = "Enable Floating Display",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        if (uiState.hasOverlayPermission) {
            Button(
                onClick = onNextStep,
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
                    text = "Next: Allow Restricted Settings",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        } else {
            OutlinedButton(
                onClick = onNextStep,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "Next: Allow Restricted Settings",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun RestrictedSettingsStepContent(
    uiState: OnboardingUiState,
    onOpenAppSettings: () -> Unit,
    onNextStep: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PermissionStepHeroHeader(
            type = PermissionGuideType.RESTRICTED_SETTINGS,
            title = "Allow Restricted Settings",
            subtitle = "On some phones, you need to allow restricted settings before Accessibility can be turned ON.",
            badgeText = if (uiState.hasVisitedRestrictedSettings) "Checked" else "If Required",
            isReady = uiState.hasVisitedRestrictedSettings
        )

        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Follow these steps",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            NumberedInstructionList(
                steps = PermissionGuides.restrictedSettingsSteps,
                highlightColor = BrandBlue
            )

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianSurfaceContainerHigh,
                border = BorderStroke(1.dp, ObsidianOutlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "This option may not appear on every phone. If you cannot find it, return to ReelCounter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            if (uiState.hasVisitedRestrictedSettings) {
                Spacer(modifier = Modifier.height(12.dp))
                PermissionFeedbackBanner(
                    message = "Returned from App Settings. Tap Next below to enable Accessibility.",
                    isSuccess = true
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedButton(
                onClick = onOpenAppSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Open App Settings",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        Button(
            onClick = onNextStep,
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
                text = "Next: Enable Accessibility",
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun AccessibilityStepContent(
    uiState: OnboardingUiState,
    onEnableAccessibility: () -> Unit,
    onGoToRestrictedSettings: () -> Unit,
    onCompleteOnboarding: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PermissionStepHeroHeader(
            type = PermissionGuideType.ACCESSIBILITY,
            title = "Enable ReelCounter Accessibility",
            subtitle = "Helps ReelCounter count Reels and Shorts automatically on your phone. Never reads messages, passwords, or private media.",
            badgeText = when {
                uiState.isAccessibilityConnected -> "Connected"
                uiState.isAccessibilityEnabled -> "Enabled"
                else -> "Needed"
            },
            isReady = uiState.isAccessibilityReady
        )

        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Follow these steps",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            NumberedInstructionList(
                steps = PermissionGuides.accessibilitySteps,
                highlightColor = BrandBlue
            )

            if (uiState.isAccessibilityReady) {
                Spacer(modifier = Modifier.height(14.dp))
                PermissionFeedbackBanner(
                    message = "ReelCounter Accessibility is enabled! Tap Continue to Dashboard below.",
                    isSuccess = true
                )
            } else if (uiState.hasAttemptedAccessibilityPermission) {
                Spacer(modifier = Modifier.height(14.dp))
                PermissionFeedbackBanner(
                    message = "Not enabled yet. Look under Installed apps or Downloaded apps for ReelCounter. If the switch is grayed out, check Allow Restricted Settings.",
                    isSuccess = false
                )
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(onClick = onGoToRestrictedSettings) {
                    Text("Back to Allow Restricted Settings")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onEnableAccessibility,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isAccessibilityReady) ObsidianSurfaceContainerHigh else AccentIndigo,
                    contentColor = if (uiState.isAccessibilityReady) TextPrimary else MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = "Enable Accessibility",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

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
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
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
                    text = "Finish Setup Later",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Text(
                text = "You can finish setting up permissions anytime in Settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PermissionStepHeroHeader(
    type: PermissionGuideType,
    title: String,
    subtitle: String,
    badgeText: String,
    isReady: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PermissionIllustration(
            type = type,
            isEnabled = isReady,
            size = 78.dp
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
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
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PermissionFeedbackBanner(
    message: String,
    isSuccess: Boolean
) {
    val bg = if (isSuccess) {
        Color(0xFF0E293D)
    } else {
        ObsidianSurfaceContainerHigh
    }
    val border = if (isSuccess) BrandBlue.copy(alpha = 0.6f) else BrandViolet.copy(alpha = 0.45f)
    val fg = if (isSuccess) BrandBlue else TextPrimary

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = fg,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}
