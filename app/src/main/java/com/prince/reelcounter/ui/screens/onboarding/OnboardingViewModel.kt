package com.prince.reelcounter.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import com.prince.reelcounter.data.local.OnboardingPreferences
import com.prince.reelcounter.data.local.RealityCheckProgress
import com.prince.reelcounter.overlay.OverlayController
import com.prince.reelcounter.tracking.AccessibilityStatusController
import com.prince.reelcounter.ui.navigation.ReelCounterDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

/**
 * Coordinates the 7-screen Reality Check onboarding flow, progress restoration,
 * permission readiness checks, and persistent onboarding completion.
 */
class OnboardingViewModel(
    private val onboardingPreferences: OnboardingPreferences,
    private val overlayController: OverlayController,
    private val accessibilityStatusController: AccessibilityStatusController
) : ViewModel() {

    private val completedAtLaunch: Boolean = onboardingPreferences.isOnboardingCompleted()

    private val initialUiState: OnboardingUiState = buildInitialUiState()

    /**
     * Captured once at ViewModel creation so [androidx.navigation.compose.NavHost] keeps a
     * stable start destination while transitioning from onboarding into the dashboard.
     */
    val initialStartRoute: String = when {
        completedAtLaunch -> ReelCounterDestination.HOME.route
        initialUiState.hasCompletedRealityCheck -> OnboardingRoutes.SETUP
        else -> OnboardingRoutes.WELCOME
    }

    private val _uiState = MutableStateFlow(initialUiState)
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private fun buildInitialUiState(): OnboardingUiState {
        val saved = onboardingPreferences.getRealityCheckProgress()

        val restoredScrolling = if (saved.scrollingHours != null && saved.scrollingMinutes != null) {
            val validation = RealityCheckCalculator.validateScrollingInput(
                hoursText = saved.scrollingHours.toString(),
                minutesText = saved.scrollingMinutes.toString()
            )
            if (validation is RealityCheckCalculator.ScrollingInputValidation.Valid) {
                validation
            } else {
                null
            }
        } else {
            null
        }

        val scrollingStats = restoredScrolling?.let {
            RealityCheckCalculator.calculateScrollingStats(it.dailyMinutes)
        }

        val restoredSleepHours = saved.dailySleepHours?.let { hours ->
            val validation = RealityCheckCalculator.validateSleepInput(hours.toString())
            if (validation is RealityCheckCalculator.SleepInputValidation.Valid) {
                validation.dailySleepHours
            } else {
                null
            }
        }

        val sleepStats = restoredSleepHours?.let {
            RealityCheckCalculator.calculateSleepStats(it)
        }

        val perspectiveStats = if (scrollingStats != null && sleepStats != null) {
            RealityCheckCalculator.calculateYearPerspective(
                yearlyScrollingHours = scrollingStats.yearlyHours,
                yearlySleepHours = sleepStats.yearlySleepHours
            )
        } else {
            null
        }

        val reductionHours = saved.selectedReductionHours.coerceIn(1, 2)
        val habitSavingsStats = scrollingStats?.let {
            RealityCheckCalculator.calculateHabitSavings(
                dailyScrollingMinutes = it.dailyMinutes,
                reductionHoursPerDay = reductionHours
            )
        }

        val requestedStep = RealityCheckStep.fromIndex(saved.stepIndex)
        val restoredStep = when {
            requestedStep.ordinal >= RealityCheckStep.YEARLY_REALITY.ordinal && scrollingStats == null ->
                RealityCheckStep.DAILY_SCROLLING
            requestedStep.ordinal >= RealityCheckStep.YEAR_PERSPECTIVE.ordinal && sleepStats == null ->
                RealityCheckStep.SLEEP_CALCULATION
            else -> requestedStep
        }

        val canResumeAtSetup = saved.hasCompletedRealityCheck &&
            scrollingStats != null &&
            sleepStats != null

        return OnboardingUiState(
            currentStep = restoredStep,
            scrollingHoursInput = restoredScrolling?.let { formatTwoDigits(it.hours) } ?: "00",
            scrollingMinutesInput = restoredScrolling?.let { formatTwoDigits(it.minutes) } ?: "00",
            hasCalculatedDailyReels = scrollingStats != null,
            scrollingStats = scrollingStats,
            sleepHoursInput = restoredSleepHours?.let { RealityCheckCalculator.formatDecimal(it) } ?: "",
            hasConfirmedSleep = sleepStats != null,
            sleepStats = sleepStats,
            yearPerspectiveStats = perspectiveStats,
            selectedReductionHours = reductionHours,
            habitSavingsStats = habitSavingsStats,
            hasCompletedRealityCheck = canResumeAtSetup,
            currentPermissionStep = PermissionSetupStep.fromIndex(saved.permissionStepIndex),
            hasOverlayPermission = overlayController.hasOverlayPermission(),
            isAccessibilityEnabled = accessibilityStatusController.isAccessibilityServiceEnabled(),
            isAccessibilityConnected = accessibilityStatusController.isServiceConnected.value,
            hasCompletedOnboarding = completedAtLaunch
        )
    }

    fun startRealityCheck() {
        _uiState.update { current ->
            val next = current.copy(currentStep = RealityCheckStep.DAILY_SCROLLING)
            persistProgress(next)
            next
        }
    }

    fun updateScrollingHours(raw: String) {
        _uiState.update { current ->
            val normalized = normalizeTwoDigitInput(current.scrollingHoursInput, raw)
            val changed = normalized != current.scrollingHoursInput
            val parsed = normalized.toIntOrNull()
            val error = when {
                parsed != null && parsed > RealityCheckCalculator.HOURS_PER_DAY ->
                    "Hours must be between 0 and 24."
                parsed == RealityCheckCalculator.HOURS_PER_DAY &&
                    (current.scrollingMinutesInput.toIntOrNull() ?: 0) > 0 ->
                    "Total daily time cannot exceed 24 hours."
                else -> null
            }
            current.copy(
                scrollingHoursInput = normalized,
                scrollingError = error,
                hasCalculatedDailyReels = if (changed) false else current.hasCalculatedDailyReels
            )
        }
    }

    fun updateScrollingMinutes(raw: String) {
        _uiState.update { current ->
            val normalized = normalizeTwoDigitInput(current.scrollingMinutesInput, raw)
            val changed = normalized != current.scrollingMinutesInput
            val parsedMinutes = normalized.toIntOrNull()
            val parsedHours = current.scrollingHoursInput.toIntOrNull() ?: 0
            val error = when {
                parsedMinutes != null && parsedMinutes >= RealityCheckCalculator.MINUTES_PER_HOUR ->
                    "Minutes must be between 0 and 59."
                parsedHours == RealityCheckCalculator.HOURS_PER_DAY &&
                    parsedMinutes != null && parsedMinutes > 0 ->
                    "Total daily time cannot exceed 24 hours."
                else -> null
            }
            current.copy(
                scrollingMinutesInput = normalized,
                scrollingError = error,
                hasCalculatedDailyReels = if (changed) false else current.hasCalculatedDailyReels
            )
        }
    }

    fun adjustScrollingTime(deltaHours: Int = 0, deltaMinutes: Int = 0) {
        _uiState.update { current ->
            val currentHours = (current.scrollingHoursInput.toIntOrNull() ?: 0).coerceIn(0, 24)
            val currentMinutes = (current.scrollingMinutesInput.toIntOrNull() ?: 0).coerceIn(0, 59)
            val baseTotal = (currentHours * 60 + currentMinutes).coerceIn(0, RealityCheckCalculator.MAX_DAILY_MINUTES)
            val updatedTotal = (baseTotal + deltaHours * 60 + deltaMinutes)
                .coerceIn(0, RealityCheckCalculator.MAX_DAILY_MINUTES)
            val newHours = updatedTotal / 60
            val newMinutes = updatedTotal % 60
            current.copy(
                scrollingHoursInput = formatTwoDigits(newHours),
                scrollingMinutesInput = formatTwoDigits(newMinutes),
                scrollingError = null,
                hasCalculatedDailyReels = false
            )
        }
    }

    fun normalizeScrollingFieldsOnBlur() {
        _uiState.update { current ->
            val h = current.scrollingHoursInput.ifBlank { "00" }
            val m = current.scrollingMinutesInput.ifBlank { "00" }
            if (h == current.scrollingHoursInput && m == current.scrollingMinutesInput) {
                current
            } else {
                current.copy(
                    scrollingHoursInput = h,
                    scrollingMinutesInput = m
                )
            }
        }
    }

    fun calculateDailyScrolling(): Boolean {
        var succeeded = false
        _uiState.update { current ->
            val hText = current.scrollingHoursInput.ifBlank {
                if (current.scrollingMinutesInput.isNotBlank()) "0" else ""
            }
            val mText = current.scrollingMinutesInput.ifBlank {
                if (current.scrollingHoursInput.isNotBlank()) "0" else ""
            }
            when (val validation = RealityCheckCalculator.validateScrollingInput(hText, mText)) {
                is RealityCheckCalculator.ScrollingInputValidation.Invalid -> {
                    succeeded = false
                    current.copy(
                        scrollingError = validation.errorMessage,
                        hasCalculatedDailyReels = false
                    )
                }
                is RealityCheckCalculator.ScrollingInputValidation.Valid -> {
                    succeeded = true
                    val stats = RealityCheckCalculator.calculateScrollingStats(validation.dailyMinutes)
                    val habitSavings = RealityCheckCalculator.calculateHabitSavings(
                        dailyScrollingMinutes = validation.dailyMinutes,
                        reductionHoursPerDay = current.selectedReductionHours
                    )
                    val perspective = current.sleepStats?.let { sleep ->
                        RealityCheckCalculator.calculateYearPerspective(
                            yearlyScrollingHours = stats.yearlyHours,
                            yearlySleepHours = sleep.yearlySleepHours
                        )
                    }
                    val next = current.copy(
                        scrollingHoursInput = formatTwoDigits(validation.hours),
                        scrollingMinutesInput = formatTwoDigits(validation.minutes),
                        scrollingError = null,
                        hasCalculatedDailyReels = true,
                        scrollingStats = stats,
                        habitSavingsStats = habitSavings,
                        yearPerspectiveStats = perspective
                    )
                    persistProgress(next)
                    next
                }
            }
        }
        return succeeded
    }

    fun continueFromDailyScrolling() {
        val current = _uiState.value
        if (!current.hasCalculatedDailyReels || current.scrollingStats == null) {
            calculateDailyScrolling()
            return
        }
        _uiState.update { state ->
            val next = state.copy(currentStep = RealityCheckStep.YEARLY_REALITY)
            persistProgress(next)
            next
        }
    }

    fun continueFromYearlyReality() {
        _uiState.update { current ->
            if (current.scrollingStats == null) return@update current
            val next = current.copy(currentStep = RealityCheckStep.SLEEP_CALCULATION)
            persistProgress(next)
            next
        }
    }

    fun updateSleepHours(raw: String) {
        val sanitized = sanitizeDecimalInput(raw)
        _uiState.update { current ->
            if (sanitized.isEmpty()) {
                return@update current.copy(
                    sleepHoursInput = "",
                    sleepError = null,
                    hasConfirmedSleep = false,
                    sleepStats = null
                )
            }
            if (sanitized == ".") {
                return@update current.copy(
                    sleepHoursInput = "0.",
                    sleepError = null,
                    hasConfirmedSleep = false,
                    sleepStats = null
                )
            }
            when (val validation = RealityCheckCalculator.validateSleepInput(sanitized)) {
                is RealityCheckCalculator.SleepInputValidation.Invalid -> {
                    current.copy(
                        sleepHoursInput = sanitized,
                        sleepError = validation.errorMessage,
                        hasConfirmedSleep = false,
                        sleepStats = null
                    )
                }
                is RealityCheckCalculator.SleepInputValidation.Valid -> {
                    val sleepStats = RealityCheckCalculator.calculateSleepStats(validation.dailySleepHours)
                    val perspective = current.scrollingStats?.let { scrolling ->
                        RealityCheckCalculator.calculateYearPerspective(
                            yearlyScrollingHours = scrolling.yearlyHours,
                            yearlySleepHours = sleepStats.yearlySleepHours
                        )
                    }
                    val next = current.copy(
                        sleepHoursInput = sanitized,
                        sleepError = null,
                        hasConfirmedSleep = true,
                        sleepStats = sleepStats,
                        yearPerspectiveStats = perspective
                    )
                    persistProgress(next)
                    next
                }
            }
        }
    }

    fun selectSleepPreset(hours: Double) {
        val formatted = RealityCheckCalculator.formatDecimal(hours)
        updateSleepHours(formatted)
    }

    fun continueFromSleepCalculation(): Boolean {
        var succeeded = false
        _uiState.update { current ->
            when (val validation = RealityCheckCalculator.validateSleepInput(current.sleepHoursInput)) {
                is RealityCheckCalculator.SleepInputValidation.Invalid -> {
                    succeeded = false
                    current.copy(
                        sleepError = validation.errorMessage,
                        hasConfirmedSleep = false
                    )
                }
                is RealityCheckCalculator.SleepInputValidation.Valid -> {
                    val scrolling = current.scrollingStats ?: return@update current
                    succeeded = true
                    val sleepStats = RealityCheckCalculator.calculateSleepStats(validation.dailySleepHours)
                    val perspective = RealityCheckCalculator.calculateYearPerspective(
                        yearlyScrollingHours = scrolling.yearlyHours,
                        yearlySleepHours = sleepStats.yearlySleepHours
                    )
                    val next = current.copy(
                        sleepError = null,
                        hasConfirmedSleep = true,
                        sleepStats = sleepStats,
                        yearPerspectiveStats = perspective,
                        currentStep = RealityCheckStep.YEAR_PERSPECTIVE
                    )
                    persistProgress(next)
                    next
                }
            }
        }
        return succeeded
    }

    fun continueFromYearPerspective() {
        _uiState.update { current ->
            if (current.scrollingStats == null || current.sleepStats == null) return@update current
            val habitSavings = current.habitSavingsStats ?: RealityCheckCalculator.calculateHabitSavings(
                dailyScrollingMinutes = current.scrollingStats.dailyMinutes,
                reductionHoursPerDay = current.selectedReductionHours
            )
            val next = current.copy(
                habitSavingsStats = habitSavings,
                currentStep = RealityCheckStep.TAKE_CONTROL
            )
            persistProgress(next)
            next
        }
    }

    fun selectReductionHours(hours: Int) {
        val clampedHours = hours.coerceIn(1, 2)
        _uiState.update { current ->
            val scrolling = current.scrollingStats
            val habitSavings = scrolling?.let {
                RealityCheckCalculator.calculateHabitSavings(
                    dailyScrollingMinutes = it.dailyMinutes,
                    reductionHoursPerDay = clampedHours
                )
            }
            val next = current.copy(
                selectedReductionHours = clampedHours,
                habitSavingsStats = habitSavings
            )
            persistProgress(next)
            next
        }
    }

    fun continueFromTakeControl() {
        _uiState.update { current ->
            if (current.scrollingStats == null || current.sleepStats == null) return@update current
            val next = current.copy(currentStep = RealityCheckStep.FINAL_TRANSITION)
            persistProgress(next)
            next
        }
    }

    fun completeRealityCheck() {
        _uiState.update { current ->
            val next = current.copy(hasCompletedRealityCheck = true)
            persistProgress(next)
            next
        }
    }

    fun reopenFinalTransitionFromSetup() {
        _uiState.update { current ->
            val next = current.copy(
                currentStep = RealityCheckStep.FINAL_TRANSITION,
                hasCompletedRealityCheck = false
            )
            persistProgress(next)
            next
        }
    }

    fun selectPermissionStep(step: PermissionSetupStep) {
        _uiState.update { current ->
            val next = current.copy(currentPermissionStep = step)
            persistProgress(next)
            next
        }
    }

    fun nextPermissionStep() {
        _uiState.update { current ->
            val nextStep = PermissionSetupStep.fromIndex(
                (current.currentPermissionStep.ordinal + 1).coerceAtMost(PermissionSetupStep.entries.lastIndex)
            )
            val next = current.copy(currentPermissionStep = nextStep)
            persistProgress(next)
            next
        }
    }

    fun previousPermissionStep(): Boolean {
        val current = _uiState.value.currentPermissionStep
        if (current == PermissionSetupStep.FLOATING_DISPLAY) return false
        val prevStep = PermissionSetupStep.fromIndex(current.ordinal - 1)
        selectPermissionStep(prevStep)
        return true
    }

    fun markFloatingPermissionAttempted() {
        _uiState.update { it.copy(hasAttemptedFloatingPermission = true) }
    }

    fun markRestrictedSettingsVisited() {
        _uiState.update { it.copy(hasVisitedRestrictedSettings = true) }
    }

    fun markAccessibilityAttempted() {
        _uiState.update { it.copy(hasAttemptedAccessibilityPermission = true) }
    }

    fun goToStep(step: RealityCheckStep) {
        _uiState.update { current ->
            val next = current.copy(currentStep = step)
            persistProgress(next)
            next
        }
    }

    fun goBackStep(): Boolean {
        val current = _uiState.value.currentStep
        if (current == RealityCheckStep.WELCOME) return false
        val previous = RealityCheckStep.fromIndex(current.ordinal - 1)
        goToStep(previous)
        return true
    }

    fun refreshPermissionStatuses() {
        _uiState.update { current ->
            current.copy(
                hasOverlayPermission = overlayController.hasOverlayPermission(),
                isAccessibilityEnabled = accessibilityStatusController.isAccessibilityServiceEnabled(),
                isAccessibilityConnected = accessibilityStatusController.isServiceConnected.value
            )
        }
    }

    fun completeOnboarding() {
        onboardingPreferences.setOnboardingCompleted(true)
        _uiState.update { current ->
            val next = current.copy(
                hasCompletedRealityCheck = true,
                hasCompletedOnboarding = true
            )
            persistProgress(next)
            next
        }
    }

    private fun persistProgress(state: OnboardingUiState) {
        val scrollingStats = state.scrollingStats
        val scrollingHours = scrollingStats?.let { it.dailyMinutes / 60 }
        val scrollingMinutes = scrollingStats?.let { it.dailyMinutes % 60 }
        onboardingPreferences.saveRealityCheckProgress(
            RealityCheckProgress(
                stepIndex = state.currentStep.ordinal,
                scrollingHours = scrollingHours,
                scrollingMinutes = scrollingMinutes,
                dailySleepHours = state.sleepStats?.dailySleepHours,
                selectedReductionHours = state.selectedReductionHours,
                hasCompletedRealityCheck = state.hasCompletedRealityCheck,
                permissionStepIndex = state.currentPermissionStep.ordinal
            )
        )
    }

    private fun normalizeTwoDigitInput(previous: String, raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        if (previous == "00" && digits.length == 3) {
            return when {
                digits.startsWith("00") -> digits.substring(2)
                digits.endsWith("00") -> digits.substring(0, 1)
                else -> digits.trimStart('0').ifEmpty { "0" }.take(2)
            }
        }
        return digits.take(2)
    }

    private fun sanitizeDecimalInput(raw: String): String {
        val builder = StringBuilder()
        var hasDecimal = false
        var decimalCount = 0
        for (ch in raw) {
            when {
                ch.isDigit() -> {
                    if (hasDecimal) {
                        if (decimalCount < 2) {
                            builder.append(ch)
                            decimalCount++
                        }
                    } else if (builder.length < 2) {
                        builder.append(ch)
                    }
                }
                ch == '.' && !hasDecimal -> {
                    builder.append('.')
                    hasDecimal = true
                }
            }
        }
        return builder.toString()
    }

    private fun formatTwoDigits(value: Int): String {
        return String.format(Locale.US, "%02d", value.coerceIn(0, 99))
    }
}
