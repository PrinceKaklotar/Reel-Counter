package com.prince.reelcounter.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import com.prince.reelcounter.MainActivity
import com.prince.reelcounter.R
import com.prince.reelcounter.ReelCounterApplication
import com.prince.reelcounter.model.StatsPeriod
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Foreground [Service] hosting the draggable minimal floating eye overlay and
 * streaming today's reel count from [com.prince.reelcounter.data.repository.ReelEventRepository].
 */
class FloatingOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var windowManager: WindowManager? = null
    private var overlayView: FloatingOverlayView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var countJob: Job? = null

    private var dragOriginX = 0
    private var dragOriginY = 0
    private var accumulatedDx = 0
    private var accumulatedDy = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundNotification()
        attachOverlayIfNeeded()
        observeTodayCount()
        setOverlayRunning(true)

        return START_STICKY
    }

    override fun onDestroy() {
        countJob?.cancel()
        countJob = null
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
            .setSmallIcon(R.drawable.ic_eye_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Floating counter active")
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
            description = "Keeps the minimal floating reel counter visible over other apps"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun attachOverlayIfNeeded() {
        if (overlayView != null) return

        val wm = windowManager ?: return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dpToPx(20f)
            y = dpToPx(120f)
        }

        val view = FloatingOverlayView(
            context = this,
            onDragStart = {
                val currentParams = layoutParams ?: return@FloatingOverlayView
                dragOriginX = currentParams.x
                dragOriginY = currentParams.y
                accumulatedDx = 0
                accumulatedDy = 0
            },
            onDragDelta = { dx, dy ->
                val currentParams = layoutParams ?: return@FloatingOverlayView
                val attachedView = overlayView ?: return@FloatingOverlayView
                accumulatedDx += dx
                accumulatedDy += dy

                val (screenW, screenH) = currentScreenBounds()
                val maxX = (screenW - attachedView.width).coerceAtLeast(0)
                val maxY = (screenH - attachedView.height).coerceAtLeast(0)

                currentParams.x = (dragOriginX + accumulatedDx).coerceIn(0, maxX)
                currentParams.y = (dragOriginY + accumulatedDy).coerceIn(0, maxY)
                wm.updateViewLayout(attachedView, currentParams)
            }
        )

        layoutParams = params
        overlayView = view
        wm.addView(view, params)
    }

    private fun detachOverlay() {
        val view = overlayView ?: return
        val wm = windowManager
        runCatching {
            if (view.isAttachedToWindow) {
                wm?.removeViewImmediate(view)
            }
        }
        overlayView = null
        layoutParams = null
    }

    private fun observeTodayCount() {
        if (countJob?.isActive == true) return
        val repository = (application as ReelCounterApplication).container.reelEventRepository
        countJob = serviceScope.launch {
            repository.observeCountForPeriod(StatsPeriod.TODAY).collectLatest { todayCount ->
                overlayView?.updateCount(todayCount)
            }
        }
    }

    private fun setOverlayRunning(running: Boolean) {
        val controller = (application as ReelCounterApplication).container.overlayController
        if (controller is DefaultOverlayController) {
            controller.setRunning(running)
        }
    }

    private fun currentScreenBounds(): Pair<Int, Int> {
        val wm = windowManager ?: return 1080 to 1920
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            @Suppress("DEPRECATION")
            val metrics = DisplayMetrics().also { wm.defaultDisplay.getMetrics(it) }
            metrics.widthPixels to metrics.heightPixels
        }
    }

    private fun dpToPx(dp: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            resources.displayMetrics
        ).roundToInt()
    }

    private companion object {
        const val NOTIFICATION_CHANNEL_ID = "reel_counter_overlay_channel"
        const val NOTIFICATION_ID = 1001
    }
}
