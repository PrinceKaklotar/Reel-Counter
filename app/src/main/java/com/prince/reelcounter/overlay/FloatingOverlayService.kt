package com.prince.reelcounter.overlay

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.prince.reelcounter.MainActivity
import com.prince.reelcounter.R
import com.prince.reelcounter.ReelCounterApplication
import com.prince.reelcounter.model.StatsPeriod
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Foreground [Service] hosting the draggable floating brain overlay, streaming today's
 * reel counts and Stage 1 watch-time durations, and showing/hiding the overlay window
 * based on [OverlayVisibilityController.shouldShowOverlay].
 */
class FloatingOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var windowManager: WindowManager? = null
    private var overlayView: FloatingOverlayView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var dataJob: Job? = null
    private var visibilityJob: Job? = null

    private var savedOverlayX = 0
    private var savedOverlayY = 0
    private var hasSavedPosition = false

    private var exactDragX = 0f
    private var exactDragY = 0f

    private var latestUiState: OverlayUiState = OverlayUiState()
    private var lastObservedDate: LocalDate? = null
    private var attachedViewDate: LocalDate? = null
    private var isScreenReceiverRegistered = false

    private val midnightRunnable = Runnable {
        handleSystemClockOrDateChange(forceImmediateResetIfDateChanged = true)
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val visController = (application as? ReelCounterApplication)
                ?.container
                ?.overlayVisibilityController as? DefaultOverlayVisibilityController ?: return
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF, Intent.ACTION_SHUTDOWN -> {
                    visController.setScreenUnlocked(false)
                }
                Intent.ACTION_USER_PRESENT, Intent.ACTION_SCREEN_ON -> {
                    visController.setScreenUnlocked(isDeviceInteractiveAndUnlocked())
                    handleSystemClockOrDateChange(forceImmediateResetIfDateChanged = true)
                }
                Intent.ACTION_DATE_CHANGED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED -> {
                    handleSystemClockOrDateChange(forceImmediateResetIfDateChanged = true)
                }
                Intent.ACTION_TIME_TICK -> {
                    val today = LocalDate.now()
                    if ((lastObservedDate != null && lastObservedDate != today) ||
                        (attachedViewDate != null && attachedViewDate != today)
                    ) {
                        handleSystemClockOrDateChange(forceImmediateResetIfDateChanged = true)
                    }
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        // Defensive cleanup in case an earlier service instance was terminated abruptly.
        detachOverlay()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundNotification()
        registerScreenReceiverIfNeeded()
        scheduleNextMidnightCheck()
        observeTodayData()
        observeOverlayVisibility()
        setOverlayRunning(true)
        (application as? ReelCounterApplication)?.container?.systemTimeChangeSource?.notifyTimeChange()

        return START_STICKY
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(midnightRunnable)
        unregisterScreenReceiverIfNeeded()
        visibilityJob?.cancel()
        visibilityJob = null
        dataJob?.cancel()
        dataJob = null
        detachOverlay()
        setOverlayRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundNotification() {
        createNotificationChannel()
        val launchAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = Notification.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_brain_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Floating brain counter active")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(NOTIFICATION_CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            "Floating Overlay",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps the floating brain reel counter ready over supported apps"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun observeOverlayVisibility() {
        if (visibilityJob?.isActive == true) return
        val container = (application as ReelCounterApplication).container
        (container.overlayVisibilityController as? DefaultOverlayVisibilityController)
            ?.setScreenUnlocked(isDeviceInteractiveAndUnlocked())

        visibilityJob = serviceScope.launch {
            container.overlayVisibilityController.shouldShowOverlay.collectLatest { shouldShow ->
                if (shouldShow && Settings.canDrawOverlays(this@FloatingOverlayService)) {
                    val currentLocalDate = LocalDate.now()
                    val hasStaleDate = (lastObservedDate != null && lastObservedDate != currentLocalDate) ||
                        (attachedViewDate != null && attachedViewDate != currentLocalDate)
                    if (hasStaleDate) {
                        // Date rolled over while hidden or asleep; drop any stale view & cached state
                        // immediately so yesterday's count never flashes before today's Room query emits.
                        detachOverlay()
                        latestUiState = OverlayUiState(localDate = currentLocalDate)
                        container.systemTimeChangeSource.notifyTimeChange()
                    }
                    attachOverlayIfNeeded()
                } else {
                    detachOverlay()
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeTodayData() {
        if (dataJob?.isActive == true) return
        val container = (application as ReelCounterApplication).container
        dataJob = serviceScope.launch {
            container.timeRangeCalculator
                .observeRangeFor(StatsPeriod.TODAY, container.systemTimeChangeSource.timeChanges)
                .flatMapLatest { todayRange ->
                    val stateDate = if (todayRange != null) {
                        Instant.ofEpochMilli(todayRange.startInclusiveMillis)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                    } else {
                        LocalDate.now()
                    }
                    val dataFlow = if (todayRange == null) {
                        combine(
                            container.reelEventRepository.observeCountForPeriod(StatsPeriod.TODAY),
                            container.reelEventRepository.observeAppCountsForPeriod(StatsPeriod.TODAY),
                            container.watchTimeRepository.observeTotalDurationForPeriod(StatsPeriod.TODAY)
                        ) { todayCount, appCountsToday, todayWatchDurationMillis ->
                            WatchTimeFormatter.fromTodayData(
                                todayCount = todayCount,
                                appCountsToday = appCountsToday,
                                todayWatchDurationMillis = todayWatchDurationMillis,
                                localDate = stateDate
                            )
                        }
                    } else {
                        combine(
                            container.reelEventRepository.observeCountInRange(
                                startInclusiveMillis = todayRange.startInclusiveMillis,
                                endExclusiveMillis = todayRange.endExclusiveMillis
                            ),
                            container.reelEventRepository.observeAppCountsInRange(
                                startInclusiveMillis = todayRange.startInclusiveMillis,
                                endExclusiveMillis = todayRange.endExclusiveMillis
                            ),
                            container.watchTimeRepository.observeTotalDurationInRange(
                                startInclusiveMillis = todayRange.startInclusiveMillis,
                                endExclusiveMillis = todayRange.endExclusiveMillis
                            )
                        ) { todayCount, appCountsToday, todayWatchDurationMillis ->
                            WatchTimeFormatter.fromTodayData(
                                todayCount = todayCount,
                                appCountsToday = appCountsToday,
                                todayWatchDurationMillis = todayWatchDurationMillis,
                                localDate = stateDate
                            )
                        }
                    }
                    if (lastObservedDate != null && lastObservedDate != stateDate) {
                        dataFlow.onStart {
                            emit(OverlayUiState(localDate = stateDate))
                        }
                    } else {
                        dataFlow
                    }
                }
                .collectLatest { state ->
                    val previousDate = lastObservedDate
                    val dateRolledOver = (previousDate != null && previousDate != state.localDate) ||
                        (attachedViewDate != null && attachedViewDate != state.localDate)
                    lastObservedDate = state.localDate
                    latestUiState = state

                    if (dateRolledOver) {
                        Log.i(TAG, "Date rolled over to ${state.localDate}; resetting overlay state")
                        scheduleNextMidnightCheck()
                        if (overlayView != null && attachedViewDate != state.localDate) {
                            // Detach the old day's WindowManager view and attach a fresh single instance.
                            refreshOverlayAfterMidnight()
                            return@collectLatest
                        }
                    }
                    overlayView?.updateState(state)
                }
        }
    }

    private fun attachOverlayIfNeeded() {
        val currentView = overlayView
        if (currentView != null && currentView in activeProcessOverlayViews) {
            if (attachedViewDate != null && attachedViewDate != latestUiState.localDate) {
                detachOverlay()
            } else {
                currentView.updateState(latestUiState)
                return
            }
        }
        if (overlayView != null || activeProcessOverlayViews.isNotEmpty()) {
            detachOverlay()
        }

        val wm = windowManager ?: return
        val bounds = usableScreenBounds()

        val view = FloatingOverlayView(
            context = this,
            onDragStart = {
                val currentParams = layoutParams ?: return@FloatingOverlayView
                exactDragX = currentParams.x.toFloat()
                exactDragY = currentParams.y.toFloat()
            },
            onDragDelta = { dx, dy ->
                val currentParams = layoutParams ?: return@FloatingOverlayView
                val attachedView = overlayView ?: return@FloatingOverlayView
                val dragBounds = usableScreenBounds()
                val viewW = (attachedView.width.takeIf { it > 0 } ?: attachedView.measuredWidth)
                    .coerceAtLeast(dpToPx(64f))
                val viewH = (attachedView.height.takeIf { it > 0 } ?: attachedView.measuredHeight)
                    .coerceAtLeast(dpToPx(48f))
                val maxX = (dragBounds.right - viewW).coerceAtLeast(dragBounds.left)
                val maxY = (dragBounds.bottom - viewH).coerceAtLeast(dragBounds.top)

                exactDragX = (exactDragX + dx).coerceIn(dragBounds.left.toFloat(), maxX.toFloat())
                exactDragY = (exactDragY + dy).coerceIn(dragBounds.top.toFloat(), maxY.toFloat())

                currentParams.x = exactDragX.roundToInt()
                currentParams.y = exactDragY.roundToInt()
                savedOverlayX = currentParams.x
                savedOverlayY = (currentParams.y + attachedView.currentPillTopOffset())
                    .coerceIn(dragBounds.top, (dragBounds.bottom - dpToPx(48f)).coerceAtLeast(dragBounds.top))
                hasSavedPosition = true
                updateViewLayoutSafely(wm, attachedView, currentParams)
            },
            onDragEnd = {
                val currentParams = layoutParams ?: return@FloatingOverlayView
                val attachedView = overlayView ?: return@FloatingOverlayView
                val dragBounds = usableScreenBounds()
                val viewW = (attachedView.width.takeIf { it > 0 } ?: attachedView.measuredWidth)
                    .coerceAtLeast(dpToPx(64f))
                val viewH = (attachedView.height.takeIf { it > 0 } ?: attachedView.measuredHeight)
                    .coerceAtLeast(dpToPx(48f))
                val maxX = (dragBounds.right - viewW).coerceAtLeast(dragBounds.left)
                val maxY = (dragBounds.bottom - viewH).coerceAtLeast(dragBounds.top)
                currentParams.x = currentParams.x.coerceIn(dragBounds.left, maxX)
                currentParams.y = currentParams.y.coerceIn(dragBounds.top, maxY)
                exactDragX = currentParams.x.toFloat()
                exactDragY = currentParams.y.toFloat()
                savedOverlayX = currentParams.x
                savedOverlayY = (currentParams.y + attachedView.currentPillTopOffset())
                    .coerceIn(dragBounds.top, (dragBounds.bottom - dpToPx(48f)).coerceAtLeast(dragBounds.top))
                hasSavedPosition = true
                updateViewLayoutSafely(wm, attachedView, currentParams)
            },
            onPanelVisibilityChanged = { isOpen ->
                handlePanelVisibilityChanged(isOpen)
            }
        )
        view.updateState(latestUiState)

        val unspecMeasure = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        view.measure(unspecMeasure, unspecMeasure)
        val measuredPillW = view.measuredWidth.coerceAtLeast(dpToPx(64f))
        val measuredPillH = view.measuredHeight.coerceAtLeast(dpToPx(48f))

        if (!hasSavedPosition) {
            val (defaultX, defaultY) = computeTopCenterPosition(
                boundsLeft = bounds.left,
                boundsTop = bounds.top,
                boundsRight = bounds.right,
                boundsBottom = bounds.bottom,
                viewWidth = measuredPillW,
                viewHeight = measuredPillH,
                topMarginPx = dpToPx(DEFAULT_TOP_MARGIN_DP)
            )
            savedOverlayX = defaultX
            savedOverlayY = defaultY
            hasSavedPosition = true
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            BASE_OVERLAY_FLAGS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            val maxInitX = (bounds.right - measuredPillW).coerceAtLeast(bounds.left)
            val maxInitY = (bounds.bottom - measuredPillH).coerceAtLeast(bounds.top)
            x = savedOverlayX.coerceIn(bounds.left, maxInitX)
            y = savedOverlayY.coerceIn(bounds.top, maxInitY)
        }
        savedOverlayX = params.x
        savedOverlayY = params.y

        val added = runCatching {
            wm.addView(view, params)
        }.onFailure { error ->
            Log.w(TAG, "Failed to add floating overlay view", error)
        }.isSuccess

        if (added) {
            layoutParams = params
            overlayView = view
            attachedViewDate = latestUiState.localDate
            activeProcessOverlayViews.add(view)
            Log.d(TAG, "Attached single floating brain overlay for ${latestUiState.localDate} (count=${latestUiState.todayCount})")
        }
    }

    private fun refreshOverlayAfterMidnight() {
        val controller = (application as? ReelCounterApplication)
            ?.container
            ?.overlayVisibilityController
        val shouldShow = controller?.shouldShowOverlay?.value == true && Settings.canDrawOverlays(this)
        detachOverlay()
        if (shouldShow) {
            attachOverlayIfNeeded()
        }
    }

    private fun handlePanelVisibilityChanged(isOpen: Boolean) {
        val wm = windowManager ?: return
        val view = overlayView ?: return
        val params = layoutParams ?: return

        params.flags = if (isOpen) {
            BASE_OVERLAY_FLAGS or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        } else {
            BASE_OVERLAY_FLAGS
        }

        val bounds = usableScreenBounds()
        if (isOpen) {
            val usableHeight = (bounds.bottom - bounds.top).coerceAtLeast(1)
            val preferAbove = savedOverlayY > (bounds.top + usableHeight * 0.55f)
            view.setPanelAbove(preferAbove)
            updateViewLayoutSafely(wm, view, params)
            view.post {
                val activeView = overlayView ?: return@post
                val activeParams = layoutParams ?: return@post
                if (activeView !== view || !activeView.isPanelOpen || activeView.isCurrentlyDragging()) return@post
                if (activeView !in activeProcessOverlayViews) return@post
                val postBounds = usableScreenBounds()
                val viewW = activeView.width.takeIf { it > 0 } ?: activeView.measuredWidth
                val viewH = activeView.height.takeIf { it > 0 } ?: activeView.measuredHeight
                val maxX = (postBounds.right - viewW).coerceAtLeast(postBounds.left)
                val maxY = (postBounds.bottom - viewH).coerceAtLeast(postBounds.top)
                val targetY = (savedOverlayY - activeView.currentPillTopOffset())
                    .coerceIn(postBounds.top, maxY)
                val clampedX = savedOverlayX.coerceIn(postBounds.left, maxX)
                if (clampedX != activeParams.x || targetY != activeParams.y) {
                    activeParams.x = clampedX
                    activeParams.y = targetY
                    updateViewLayoutSafely(wm, activeView, activeParams)
                }
            }
        } else {
            view.setPanelAbove(false)
            params.x = savedOverlayX
            params.y = savedOverlayY
            updateViewLayoutSafely(wm, view, params)
            view.post {
                val activeView = overlayView ?: return@post
                val activeParams = layoutParams ?: return@post
                if (activeView !== view || activeView.isPanelOpen || activeView.isCurrentlyDragging()) return@post
                if (activeView !in activeProcessOverlayViews) return@post
                val postBounds = usableScreenBounds()
                val viewW = activeView.width.takeIf { it > 0 } ?: activeView.measuredWidth
                val viewH = activeView.height.takeIf { it > 0 } ?: activeView.measuredHeight
                val maxX = (postBounds.right - viewW).coerceAtLeast(postBounds.left)
                val maxY = (postBounds.bottom - viewH).coerceAtLeast(postBounds.top)
                activeParams.x = savedOverlayX.coerceIn(postBounds.left, maxX)
                activeParams.y = savedOverlayY.coerceIn(postBounds.top, maxY)
                savedOverlayX = activeParams.x
                savedOverlayY = activeParams.y
                updateViewLayoutSafely(wm, activeView, activeParams)
            }
        }
    }

    private fun updateViewLayoutSafely(
        wm: WindowManager,
        view: FloatingOverlayView,
        params: WindowManager.LayoutParams
    ) {
        if (view !== overlayView || view !in activeProcessOverlayViews) return
        runCatching {
            wm.updateViewLayout(view, params)
        }
    }

    private fun detachOverlay() {
        val wm = windowManager ?: (getSystemService(WINDOW_SERVICE) as? WindowManager)
        val viewsToRemove = LinkedHashSet<FloatingOverlayView>().apply {
            overlayView?.let { add(it) }
            addAll(activeProcessOverlayViews)
        }
        overlayView = null
        layoutParams = null
        attachedViewDate = null
        activeProcessOverlayViews.clear()

        viewsToRemove.forEach { view ->
            view.removeCallbacks(null)
            view.collapsePanelWithoutCallback()
            runCatching {
                wm?.removeViewImmediate(view)
            }.onFailure {
                runCatching { wm?.removeView(view) }
            }
        }
        if (viewsToRemove.isNotEmpty()) {
            Log.d(TAG, "Detached ${viewsToRemove.size} floating overlay view(s)")
        }
    }

    private fun handleSystemClockOrDateChange(forceImmediateResetIfDateChanged: Boolean = false) {
        val today = LocalDate.now()
        if (forceImmediateResetIfDateChanged &&
            ((lastObservedDate != null && lastObservedDate != today) ||
                (attachedViewDate != null && attachedViewDate != today))
        ) {
            latestUiState = OverlayUiState(localDate = today)
            if (overlayView != null) {
                refreshOverlayAfterMidnight()
            }
        }
        (application as? ReelCounterApplication)
            ?.container
            ?.systemTimeChangeSource
            ?.notifyTimeChange()
        scheduleNextMidnightCheck()
    }

    private fun scheduleNextMidnightCheck() {
        mainHandler.removeCallbacks(midnightRunnable)
        val zoneId = ZoneId.systemDefault()
        val nowMillis = System.currentTimeMillis()
        val nextMidnightMillis = LocalDate.now(zoneId)
            .plusDays(1)
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()
        val delayMillis = (nextMidnightMillis - nowMillis).coerceAtLeast(1L) + 50L
        mainHandler.postDelayed(midnightRunnable, delayMillis)
    }

    private fun setOverlayRunning(running: Boolean) {
        val controller = (application as ReelCounterApplication).container.overlayController
        if (controller is DefaultOverlayController) {
            controller.setRunning(running)
        }
    }

    private fun registerScreenReceiverIfNeeded() {
        if (isScreenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_SHUTDOWN)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        isScreenReceiverRegistered = true
    }

    private fun unregisterScreenReceiverIfNeeded() {
        if (!isScreenReceiverRegistered) return
        runCatching { unregisterReceiver(screenReceiver) }
        isScreenReceiverRegistered = false
    }

    private fun isDeviceInteractiveAndUnlocked(): Boolean {
        val powerManager = getSystemService(PowerManager::class.java)
        if (powerManager != null && !powerManager.isInteractive) return false
        val keyguardManager = getSystemService(KeyguardManager::class.java)
        if (keyguardManager != null && keyguardManager.isKeyguardLocked) return false
        return true
    }

    private fun usableScreenBounds(): UsableScreenBounds {
        val wm = windowManager ?: return UsableScreenBounds(0, 0, 1080, 1860)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // WindowManager lays out TYPE_APPLICATION_OVERLAY within the system-bars-inset parent frame,
            // so mAttrs.x / mAttrs.y = 0 starts right below the status bar and above the nav bar.
            val metrics = wm.currentWindowMetrics
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            val bounds = metrics.bounds
            val usableW = (bounds.width() - insets.left - insets.right).coerceAtLeast(dpToPx(80f))
            val usableH = (bounds.height() - insets.top - insets.bottom).coerceAtLeast(dpToPx(64f))
            UsableScreenBounds(0, 0, usableW, usableH)
        } else {
            @Suppress("DEPRECATION")
            val metrics = DisplayMetrics().also { wm.defaultDisplay.getMetrics(it) }
            val usableH = (metrics.heightPixels - dpToPx(56f)).coerceAtLeast(dpToPx(64f))
            UsableScreenBounds(0, 0, metrics.widthPixels, usableH)
        }
    }

    private data class UsableScreenBounds(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int
    )

    private fun dpToPx(dp: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            resources.displayMetrics
        ).roundToInt()
    }

    internal fun resetOverlayPosition() {
        hasSavedPosition = false
    }

    internal companion object {
        const val TAG = "FloatingOverlaySvc"
        const val NOTIFICATION_CHANNEL_ID = "reel_counter_overlay_channel"
        const val NOTIFICATION_ID = 1001
        const val BASE_OVERLAY_FLAGS = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        const val DEFAULT_TOP_MARGIN_DP = 12f

        private val activeProcessOverlayViews = LinkedHashSet<FloatingOverlayView>()

        /**
         * Computes the default top-center coordinates for the complete floating pill within
         * the given usable screen bounds and top safe margin.
         */
        internal fun computeTopCenterPosition(
            boundsLeft: Int,
            boundsTop: Int,
            boundsRight: Int,
            boundsBottom: Int,
            viewWidth: Int,
            viewHeight: Int,
            topMarginPx: Int
        ): Pair<Int, Int> {
            val safeWidth = viewWidth.coerceAtLeast(1)
            val safeHeight = viewHeight.coerceAtLeast(1)
            val maxX = (boundsRight - safeWidth).coerceAtLeast(boundsLeft)
            val maxY = (boundsBottom - safeHeight).coerceAtLeast(boundsTop)
            val centeredX = boundsLeft + ((boundsRight - boundsLeft - safeWidth) / 2)
            val topY = boundsTop + topMarginPx.coerceAtLeast(0)
            return centeredX.coerceIn(boundsLeft, maxX) to topY.coerceIn(boundsTop, maxY)
        }
    }
}
