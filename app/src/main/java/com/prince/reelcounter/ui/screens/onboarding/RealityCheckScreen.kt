package com.prince.reelcounter.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prince.reelcounter.R
import com.prince.reelcounter.ui.components.ResponsiveScreenContainer
import com.prince.reelcounter.ui.components.SurfaceCard
import com.prince.reelcounter.ui.theme.BrandBlue
import com.prince.reelcounter.ui.theme.BrandPink
import com.prince.reelcounter.ui.theme.BrandPurple
import com.prince.reelcounter.ui.theme.BrandViolet
import com.prince.reelcounter.ui.theme.ErrorCoral
import com.prince.reelcounter.ui.theme.ErrorCoralContainer
import com.prince.reelcounter.ui.theme.ObsidianBackground
import com.prince.reelcounter.ui.theme.ObsidianOutline
import com.prince.reelcounter.ui.theme.ObsidianOutlineVariant
import com.prince.reelcounter.ui.theme.ObsidianSurfaceContainer
import com.prince.reelcounter.ui.theme.ObsidianSurfaceContainerHigh
import com.prince.reelcounter.ui.theme.OnErrorCoralContainer
import com.prince.reelcounter.ui.theme.TextPrimary
import kotlin.math.roundToInt

/**
 * Root host for the 7-screen "THE REALITY CHECK" onboarding journey.
 */
@Composable
fun RealityCheckScreen(
    uiState: OnboardingUiState,
    onStartRealityCheck: () -> Unit,
    onUpdateScrollingHours: (String) -> Unit,
    onUpdateScrollingMinutes: (String) -> Unit,
    onAdjustScrollingTime: (Int, Int) -> Unit,
    onBlurScrollingFields: () -> Unit,
    onCalculateScrolling: () -> Unit,
    onContinueFromScrolling: () -> Unit,
    onContinueFromYearlyReality: () -> Unit,
    onUpdateSleepHours: (String) -> Unit,
    onSelectSleepPreset: (Double) -> Unit,
    onContinueFromSleep: () -> Unit,
    onContinueFromYearPerspective: () -> Unit,
    onSelectReductionHours: (Int) -> Unit,
    onContinueFromTakeControl: () -> Unit,
    onGoToStep: (RealityCheckStep) -> Unit,
    onBackStep: () -> Unit,
    onActivateReelCounter: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = uiState.currentStep != RealityCheckStep.WELCOME) {
        onBackStep()
    }

    val (primaryGlow, secondaryGlow) = when (uiState.currentStep) {
        RealityCheckStep.WELCOME -> BrandViolet to BrandBlue
        RealityCheckStep.DAILY_SCROLLING -> if (uiState.hasCalculatedDailyReels) BrandPink to BrandViolet else BrandViolet to BrandBlue
        RealityCheckStep.YEARLY_REALITY -> BrandPink to BrandViolet
        RealityCheckStep.SLEEP_CALCULATION -> BrandBlue to BrandPurple
        RealityCheckStep.YEAR_PERSPECTIVE -> BrandViolet to BrandBlue
        RealityCheckStep.TAKE_CONTROL -> BrandBlue to BrandViolet
        RealityCheckStep.FINAL_TRANSITION -> BrandBlue to BrandPink
    }

    RealityCheckAmbientBackground(
        accentColor = primaryGlow,
        secondaryColor = secondaryGlow,
        modifier = modifier
    ) {
        ResponsiveScreenContainer {
            AnimatedContent(
                targetState = uiState.currentStep,
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    val enter = slideInHorizontally(
                        animationSpec = tween(320),
                        initialOffsetX = { width -> if (forward) width / 5 else -width / 5 }
                    ) + fadeIn(animationSpec = tween(320))
                    val exit = slideOutHorizontally(
                        animationSpec = tween(220),
                        targetOffsetX = { width -> if (forward) -width / 6 else width / 6 }
                    ) + fadeOut(animationSpec = tween(180))
                    (enter togetherWith exit).using(SizeTransform(clip = false))
                },
                label = "reality_check_steps",
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
            ) { step ->
                when (step) {
                    RealityCheckStep.WELCOME -> RealityWelcomeStep(
                        onDiscoverReality = onStartRealityCheck
                    )

                    RealityCheckStep.DAILY_SCROLLING -> RealityDailyScrollingStep(
                        uiState = uiState,
                        onBack = onBackStep,
                        onHoursChanged = onUpdateScrollingHours,
                        onMinutesChanged = onUpdateScrollingMinutes,
                        onAdjustTime = onAdjustScrollingTime,
                        onBlurFields = onBlurScrollingFields,
                        onCalculate = onCalculateScrolling,
                        onContinue = onContinueFromScrolling
                    )

                    RealityCheckStep.YEARLY_REALITY -> RealityYearlyStep(
                        stats = uiState.scrollingStats,
                        onBack = onBackStep,
                        onContinue = onContinueFromYearlyReality
                    )

                    RealityCheckStep.SLEEP_CALCULATION -> RealitySleepStep(
                        uiState = uiState,
                        onBack = onBackStep,
                        onSleepHoursChanged = onUpdateSleepHours,
                        onSelectPreset = onSelectSleepPreset,
                        onContinue = onContinueFromSleep
                    )

                    RealityCheckStep.YEAR_PERSPECTIVE -> RealityYearPerspectiveStep(
                        perspective = uiState.yearPerspectiveStats,
                        onBack = onBackStep,
                        onEditScrolling = { onGoToStep(RealityCheckStep.DAILY_SCROLLING) },
                        onEditSleep = { onGoToStep(RealityCheckStep.SLEEP_CALCULATION) },
                        onContinue = onContinueFromYearPerspective
                    )

                    RealityCheckStep.TAKE_CONTROL -> RealityTakeControlStep(
                        uiState = uiState,
                        onBack = onBackStep,
                        onSelectReductionHours = onSelectReductionHours,
                        onContinue = onContinueFromTakeControl
                    )

                    RealityCheckStep.FINAL_TRANSITION -> RealityFinalTransitionStep(
                        uiState = uiState,
                        onBack = onBackStep,
                        onActivate = onActivateReelCounter
                    )
                }
            }
        }
    }
}

@Composable
private fun RealityWelcomeStep(
    onDiscoverReality: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = viewportHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = ObsidianSurfaceContainer,
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(BrandViolet.copy(alpha = 0.7f), BrandBlue.copy(alpha = 0.7f))
                    )
                )
            ) {
                Text(
                    text = "THE REALITY CHECK",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.0.sp
                    ),
                    color = BrandBlue,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.padding(vertical = 16.dp)
            ) {
                RealityCheckBrainCharacter(
                    mood = RealityCheckBrainMood.CURIOUS_HAPPY,
                    size = 196.dp
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Welcome to ReelCounter",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 32.sp,
                            lineHeight = 38.sp
                        ),
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Before we start tracking your scrolling habits, let's discover where your time goes.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )

                    Text(
                        text = "Your time is limited. Are you controlling it?",
                        style = MaterialTheme.typography.titleMedium,
                        color = BrandViolet,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                PrimaryGradientButton(
                    text = "Discover Your Reality",
                    onClick = onDiscoverReality
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_shield_offline),
                        contentDescription = null,
                        tint = BrandBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "100% private · stays on your device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun RealityDailyScrollingStep(
    uiState: OnboardingUiState,
    onBack: () -> Unit,
    onHoursChanged: (String) -> Unit,
    onMinutesChanged: (String) -> Unit,
    onAdjustTime: (Int, Int) -> Unit,
    onBlurFields: () -> Unit,
    onCalculate: () -> Unit,
    onContinue: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val minutesFocusRequester = remember { FocusRequester() }
    val brainMood = if (uiState.hasCalculatedDailyReels) {
        RealityCheckBrainMood.SURPRISED
    } else {
        RealityCheckBrainMood.CURIOUS_HAPPY
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        RealityCheckStepHeader(stepNumber = 2, totalSteps = 7, onBack = onBack)

        RealityCheckBrainCharacter(
            mood = brainMood,
            size = 148.dp
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "How much time do you spend watching Reels and Shorts every day?",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 24.sp,
                    lineHeight = 30.sp
                ),
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
        }

        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (uiState.scrollingError != null) ErrorCoral else ObsidianOutlineVariant
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DurationNumberBox(
                    value = uiState.scrollingHoursInput,
                    label = "Hours",
                    contentDesc = "Daily scrolling hours",
                    onValueChange = onHoursChanged,
                    onBlur = onBlurFields,
                    imeAction = ImeAction.Next,
                    onImeAction = { minutesFocusRequester.requestFocus() },
                    onDecrement = { onAdjustTime(-1, 0) },
                    onIncrement = { onAdjustTime(1, 0) },
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = ":",
                    style = MaterialTheme.typography.displaySmall,
                    color = BrandViolet,
                    modifier = Modifier.padding(bottom = 26.dp)
                )

                DurationNumberBox(
                    value = uiState.scrollingMinutesInput,
                    label = "Minutes",
                    contentDesc = "Daily scrolling minutes",
                    onValueChange = onMinutesChanged,
                    onBlur = onBlurFields,
                    imeAction = ImeAction.Done,
                    onImeAction = {
                        focusManager.clearFocus()
                        onCalculate()
                    },
                    onDecrement = { onAdjustTime(0, -15) },
                    onIncrement = { onAdjustTime(0, 15) },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(minutesFocusRequester)
                )
            }

            if (uiState.scrollingError != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ErrorCoralContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.scrollingError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnErrorCoralContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianSurfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Tip: Not sure? Check your phone's Screen Time or Digital Wellbeing settings to see your daily average.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }

        if (!uiState.hasCalculatedDailyReels) {
            PrimaryGradientButton(
                text = "Calculate My Scrolling Time",
                onClick = {
                    focusManager.clearFocus()
                    onCalculate()
                }
            )
        } else {
            OutlinedButton(
                onClick = {
                    focusManager.clearFocus()
                    onCalculate()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ObsidianOutline)
            ) {
                Text(
                    text = "Recalculate",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        AnimatedVisibility(
            visible = uiState.hasCalculatedDailyReels && uiState.scrollingStats != null,
            enter = fadeIn(tween(350)) + expandVertically(tween(350)),
            exit = fadeOut(tween(200))
        ) {
            val stats = uiState.scrollingStats
            if (stats != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = Color(0xFF1A1432),
                        borderColor = BrandPink.copy(alpha = 0.55f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = BrandPink.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "${RealityCheckCalculator.formatMinutesAsHoursMinutes(stats.dailyMinutes.toLong())} / day · ${RealityCheckCalculator.formatWholeNumber(stats.dailySeconds)} sec",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = BrandPink,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }

                            val unitWord = if (stats.estimatedReelsPerDay == 1) "Reel" else "Reels"
                            AnimatedCounterText(
                                targetValue = stats.estimatedReelsPerDay,
                                suffix = " $unitWord every day!",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = TextPrimary,
                                textAlign = TextAlign.Center
                            )

                            Text(
                                text = "This is an estimate based on an assumed average viewing time of 25 seconds. Your actual average may differ.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    PrimaryGradientButton(
                        text = "See Your Yearly Reality",
                        onClick = onContinue
                    )
                }
            }
        }
    }
}

@Composable
private fun RealityYearlyStep(
    stats: RealityCheckCalculator.ScrollingStats?,
    onBack: () -> Unit,
    onContinue: () -> Unit
) {
    if (stats == null) return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        RealityCheckStepHeader(stepNumber = 3, totalSteps = 7, onBack = onBack)

        RealityCheckBrainCharacter(
            mood = RealityCheckBrainMood.THOUGHTFUL,
            size = 140.dp
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Your Scrolling Multiplied",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Small daily habits compound into massive chunks of your year.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        // Prominent Yearly Hero Card
        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = Color(0xFF191330),
            borderColor = BrandViolet.copy(alpha = 0.6f)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "IN ONE YEAR (365 DAYS)",
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = BrandBlue
                )

                Text(
                    text = stats.yearlyCalendarLabel,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Imagine getting ${stats.yearlyCalendarLabel} back in one year!",
                    style = MaterialTheme.typography.titleMedium,
                    color = BrandPink,
                    textAlign = TextAlign.Center
                )

                HorizontalDivider(
                    color = ObsidianOutlineVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnimatedDecimalCounterText(
                            targetValue = stats.yearlyHours,
                            suffix = " hrs",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = BrandViolet
                        )
                        Text(
                            text = "Total hours",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnimatedDecimalCounterText(
                            targetValue = stats.yearlyDays,
                            suffix = " days",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = BrandBlue
                        )
                        Text(
                            text = "Equivalent days",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 4 Period Comparison Grid
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PeriodRealityCard(
                    periodLabel = "1 Day",
                    durationLabel = RealityCheckCalculator.formatMinutesAsHoursMinutes(stats.dailyMinutes.toLong()),
                    reelsCount = stats.estimatedReelsPerDay.toLong(),
                    accentColor = BrandBlue,
                    modifier = Modifier.weight(1f)
                )
                PeriodRealityCard(
                    periodLabel = "7 Days",
                    durationLabel = RealityCheckCalculator.formatMinutesAsHoursMinutes(stats.weeklyMinutes),
                    reelsCount = stats.estimatedReelsPerWeek,
                    accentColor = BrandViolet,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PeriodRealityCard(
                    periodLabel = "30 Days",
                    durationLabel = RealityCheckCalculator.formatMinutesAsHoursMinutes(stats.monthlyMinutes),
                    reelsCount = stats.estimatedReelsPerMonth,
                    accentColor = BrandPink,
                    modifier = Modifier.weight(1f)
                )
                PeriodRealityCard(
                    periodLabel = "365 Days",
                    durationLabel = stats.yearlyCalendarLabel,
                    reelsCount = stats.estimatedReelsPerYear,
                    accentColor = BrandPink,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        PrimaryGradientButton(
            text = "Next: Factor in Sleep",
            onClick = onContinue
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RealitySleepStep(
    uiState: OnboardingUiState,
    onBack: () -> Unit,
    onSleepHoursChanged: (String) -> Unit,
    onSelectPreset: (Double) -> Unit,
    onContinue: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val sliderValue = (uiState.sleepHoursInput.toFloatOrNull() ?: 7.5f).coerceIn(1f, 12f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        RealityCheckStepHeader(stepNumber = 4, totalSteps = 7, onBack = onBack)

        RealityCheckBrainCharacter(
            mood = RealityCheckBrainMood.SLEEPY,
            size = 148.dp
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "How many hours do you sleep every day?",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 24.sp,
                    lineHeight = 30.sp
                ),
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Your body invests this time in recovery, health and energy.",
                style = MaterialTheme.typography.bodyMedium,
                color = BrandBlue,
                textAlign = TextAlign.Center
            )
        }

        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (uiState.sleepError != null) ErrorCoral else ObsidianOutlineVariant
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianSurfaceContainerHigh,
                        border = BorderStroke(
                            1.5.dp,
                            if (uiState.sleepError != null) ErrorCoral else BrandBlue.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.width(148.dp)
                    ) {
                        BasicTextField(
                            value = uiState.sleepHoursInput,
                            onValueChange = onSleepHoursChanged,
                            singleLine = true,
                            cursorBrush = SolidColor(BrandBlue),
                            textStyle = MaterialTheme.typography.displaySmall.copy(
                                color = TextPrimary,
                                textAlign = TextAlign.Center,
                                fontFeatureSettings = "tnum"
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    onContinue()
                                }
                            ),
                            decorationBox = { inner ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (uiState.sleepHoursInput.isEmpty()) {
                                        Text(
                                            text = "7.5",
                                            style = MaterialTheme.typography.displaySmall.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                                textAlign = TextAlign.Center
                                            )
                                        )
                                    }
                                    inner()
                                }
                            },
                            modifier = Modifier.semantics {
                                contentDescription = "Daily sleep hours"
                            }
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = "hrs / day",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Slider(
                    value = sliderValue,
                    onValueChange = { raw ->
                        val stepped = (raw * 2f).roundToInt() / 2.0
                        onSelectPreset(stepped)
                    },
                    valueRange = 1f..12f,
                    colors = SliderDefaults.colors(
                        thumbColor = BrandBlue,
                        activeTrackColor = BrandBlue,
                        inactiveTrackColor = ObsidianSurfaceContainerHigh
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(6.0, 7.0, 7.5, 8.0, 9.0).forEach { preset ->
                        val selected = uiState.sleepStats?.dailySleepHours == preset
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) BrandBlue.copy(alpha = 0.22f) else ObsidianSurfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (selected) BrandBlue else ObsidianOutlineVariant
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    focusManager.clearFocus()
                                    onSelectPreset(preset)
                                }
                        ) {
                            Text(
                                text = "${RealityCheckCalculator.formatDecimal(preset)}h",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = if (selected) BrandBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                if (uiState.sleepError != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ErrorCoralContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.sleepError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnErrorCoralContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = uiState.sleepStats != null,
            enter = fadeIn(tween(300)) + expandVertically(tween(300)),
            exit = fadeOut(tween(150))
        ) {
            val sleepStats = uiState.sleepStats
            if (sleepStats != null) {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = Color(0xFF10192D),
                    borderColor = BrandBlue.copy(alpha = 0.45f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Your Annual Recovery Investment",
                            style = MaterialTheme.typography.titleMedium,
                            color = BrandBlue
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            SleepMetricMini(
                                label = "Daily",
                                value = RealityCheckCalculator.formatHours(sleepStats.dailySleepHours)
                            )
                            SleepMetricMini(
                                label = "7 Days",
                                value = RealityCheckCalculator.formatHours(sleepStats.weeklySleepHours)
                            )
                            SleepMetricMini(
                                label = "30 Days",
                                value = RealityCheckCalculator.formatHours(sleepStats.monthlySleepHours)
                            )
                        }

                        HorizontalDivider(color = ObsidianOutlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "In 1 Year (365 Days)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = sleepStats.yearlyCalendarLabel,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = RealityCheckCalculator.formatHours(sleepStats.yearlySleepHours),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    color = BrandBlue
                                )
                                Text(
                                    text = "${RealityCheckCalculator.formatDecimal(sleepStats.yearlySleepDays)} days",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        PrimaryGradientButton(
            text = "See Your Year in Perspective",
            onClick = {
                focusManager.clearFocus()
                onContinue()
            }
        )
    }
}

@Composable
private fun RealityYearPerspectiveStep(
    perspective: RealityCheckCalculator.YearPerspectiveStats?,
    onBack: () -> Unit,
    onEditScrolling: () -> Unit,
    onEditSleep: () -> Unit,
    onContinue: () -> Unit
) {
    if (perspective == null) return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        RealityCheckStepHeader(stepNumber = 5, totalSteps = 7, onBack = onBack)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            RealityCheckBrainCharacter(
                mood = RealityCheckBrainMood.THOUGHTFUL,
                size = 86.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Your Year in Perspective",
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp),
                    color = TextPrimary
                )
                Text(
                    text = "Out of 8,760 hours in one year, here is how your time divides.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (perspective.exceedsYearCapacity) {
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = ErrorCoralContainer,
                borderColor = ErrorCoral
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Your entered averages exceed 24 hours in a day",
                        style = MaterialTheme.typography.titleMedium,
                        color = OnErrorCoralContainer
                    )
                    Text(
                        text = "Combined scrolling and sleep exceed 8,760 hours in a year. Please adjust one of your estimates so your day fits within 24 hours.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnErrorCoralContainer
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onEditScrolling,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Edit Scrolling")
                        }
                        OutlinedButton(
                            onClick = onEditSleep,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Edit Sleep")
                        }
                    }
                }
            }
        }

        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = ObsidianOutlineVariant
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                YearPerspectiveRingChart(perspective = perspective)

                Text(
                    text = "Awake hours before scrolling: ${RealityCheckCalculator.formatHours(perspective.totalRemainingAwakeHours)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PerspectiveBreakdownItem(
                color = BrandPink,
                title = "Social-Media Scrolling",
                subtitle = "Estimated time spent watching Reels & Shorts",
                hoursValue = perspective.yearlyScrollingHours,
                calendarLabel = perspective.scrollingCalendarLabel,
                percentOfYear = perspective.scrollingFraction
            )
            PerspectiveBreakdownItem(
                color = BrandBlue,
                title = "Sleeping",
                subtitle = "Essential recovery, health & energy",
                hoursValue = perspective.yearlySleepHours,
                calendarLabel = perspective.sleepCalendarLabel,
                percentOfYear = perspective.sleepFraction
            )
            PerspectiveBreakdownItem(
                color = BrandViolet,
                title = "Remaining Awake Time",
                subtitle = "After sleep & scrolling",
                hoursValue = perspective.remainingAwakeAfterScrollingHours,
                calendarLabel = perspective.remainingAwakeCalendarLabel,
                percentOfYear = perspective.remainingAwakeFraction
            )
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ObsidianSurfaceContainer,
            border = BorderStroke(1.dp, ObsidianOutlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Your remaining time still includes eating, travelling, studying, working, family, friends and other everyday activities.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
            )
        }

        PrimaryGradientButton(
            text = "What If You Changed One Habit?",
            onClick = onContinue
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RealityTakeControlStep(
    uiState: OnboardingUiState,
    onBack: () -> Unit,
    onSelectReductionHours: (Int) -> Unit,
    onContinue: () -> Unit
) {
    val savings = uiState.habitSavingsStats ?: return
    val scrollingStats = uiState.scrollingStats ?: return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        RealityCheckStepHeader(stepNumber = 6, totalSteps = 7, onBack = onBack)

        RealityCheckBrainCharacter(
            mood = RealityCheckBrainMood.ENERGETIC_CONFIDENT,
            size = 148.dp,
            energyLevel = if (uiState.selectedReductionHours >= 2) 1.2f else 0.95f
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "What if you changed just one habit?",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 24.sp,
                    lineHeight = 30.sp
                ),
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Tap a daily reduction goal to see how much of your year returns to you.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ReductionChoiceCard(
                title = "-1 Hour / Day",
                subtitle = "60 min less scrolling",
                selected = uiState.selectedReductionHours == 1,
                onClick = { onSelectReductionHours(1) },
                modifier = Modifier.weight(1f)
            )
            ReductionChoiceCard(
                title = "-2 Hours / Day",
                subtitle = "120 min less scrolling",
                selected = uiState.selectedReductionHours == 2,
                onClick = { onSelectReductionHours(2) },
                modifier = Modifier.weight(1f)
            )
        }

        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = Color(0xFF131B33),
            borderColor = BrandBlue.copy(alpha = 0.6f)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "YEARLY TIME RECLAIMED",
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = BrandBlue
                )

                Text(
                    text = savings.savedCalendarLabel,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnimatedDecimalCounterText(
                            targetValue = savings.savedHoursPerYear,
                            suffix = " hrs",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = BrandViolet
                        )
                        Text(
                            text = "Saved per year",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnimatedDecimalCounterText(
                            targetValue = savings.savedDaysPerYear,
                            suffix = " days",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = BrandBlue
                        )
                        Text(
                            text = "Approx. days",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = ObsidianOutlineVariant)

                val motivationalText = when {
                    savings.isCappedByCurrentUsage ->
                        "At your current ${RealityCheckCalculator.formatMinutesAsHoursMinutes(scrollingStats.dailyMinutes.toLong())}/day average, cutting it back gives you up to ${savings.savedCalendarLabel} (${RealityCheckCalculator.formatDecimal(savings.savedDaysPerYear)} days) back every year!"
                    uiState.selectedReductionHours == 1 ->
                        "Just one hour less scrolling every day could give you around 15 days back in a year!"
                    else ->
                        "That's approximately one entire month you could reclaim!"
                }

                Text(
                    text = motivationalText,
                    style = MaterialTheme.typography.titleMedium,
                    color = BrandBlue,
                    textAlign = TextAlign.Center
                )
            }
        }

        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "\"You cannot create more time. But you can choose how you spend it.\"",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Learning", "Building", "Creativity", "Family", "Personal Goals").forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ObsidianSurfaceContainerHigh,
                            border = BorderStroke(1.dp, BrandViolet.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelMedium,
                                color = BrandViolet,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        PrimaryGradientButton(
            text = "I'm Ready to Take Control",
            onClick = onContinue
        )
    }
}

@Composable
private fun RealityFinalTransitionStep(
    uiState: OnboardingUiState,
    onBack: () -> Unit,
    onActivate: () -> Unit
) {
    val scrollingStats = uiState.scrollingStats

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = viewportHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            RealityCheckStepHeader(stepNumber = 7, totalSteps = 7, onBack = onBack)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.padding(vertical = 16.dp)
            ) {
                RealityCheckBrainCharacter(
                    mood = RealityCheckBrainMood.ESCAPING_LOOP,
                    size = 204.dp,
                    energyLevel = 1.25f
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Take Back Control.",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Your journey starts now.",
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
                        color = BrandBlue,
                        textAlign = TextAlign.Center
                    )

                    if (scrollingStats != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianSurfaceContainer,
                            border = BorderStroke(1.dp, ObsidianOutlineVariant),
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            Text(
                                text = "From an estimated ${scrollingStats.yearlyCalendarLabel}/year of scrolling — let ReelCounter give you real-time awareness, privately on your device.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PrimaryGradientButton(
                    text = "Activate ReelCounter",
                    onClick = onActivate
                )

                Text(
                    text = "Next: grant local-only Accessibility permission so ReelCounter can count automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun DurationNumberBox(
    value: String,
    label: String,
    contentDesc: String,
    onValueChange: (String) -> Unit,
    onBlur: () -> Unit,
    imeAction: ImeAction,
    onImeAction: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ObsidianSurfaceContainerHigh,
            border = BorderStroke(1.5.dp, BrandViolet.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    cursorBrush = SolidColor(BrandBlue),
                    textStyle = MaterialTheme.typography.displaySmall.copy(
                        color = TextPrimary,
                        textAlign = TextAlign.Center,
                        fontFeatureSettings = "tnum"
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = imeAction
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { onImeAction() },
                        onDone = { onImeAction() }
                    ),
                    decorationBox = { inner ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (value.isEmpty()) {
                                Text(
                                    text = "00",
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                        textAlign = TextAlign.Center
                                    )
                                )
                            }
                            inner()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focusState ->
                            if (!focusState.isFocused) {
                                onBlur()
                            }
                        }
                        .semantics {
                            contentDescription = contentDesc
                        }
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StepperChip(symbol = "-", contentDesc = "Decrease $label", onClick = onDecrement)
            StepperChip(symbol = "+", contentDesc = "Increase $label", onClick = onIncrement)
        }
    }
}

@Composable
private fun StepperChip(
    symbol: String,
    contentDesc: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = ObsidianSurfaceContainerHigh,
        border = BorderStroke(1.dp, ObsidianOutlineVariant),
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = contentDesc }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = symbol,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun PeriodRealityCard(
    periodLabel: String,
    durationLabel: String,
    reelsCount: Long,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    SurfaceCard(
        modifier = modifier,
        contentPadding = 14.dp,
        borderColor = accentColor.copy(alpha = 0.35f)
    ) {
        Text(
            text = periodLabel,
            style = MaterialTheme.typography.labelMedium,
            color = accentColor
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = durationLabel,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "~${RealityCheckCalculator.formatWholeNumber(reelsCount)} Reels",
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SleepMetricMini(
    label: String,
    value: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = TextPrimary
        )
    }
}

@Composable
private fun ReductionChoiceCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) BrandBlue.copy(alpha = 0.16f) else ObsidianSurfaceContainer,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) BrandBlue else ObsidianOutlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (selected) BrandBlue else TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PrimaryGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = BrandViolet,
            contentColor = ObsidianBackground
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
    }
}
