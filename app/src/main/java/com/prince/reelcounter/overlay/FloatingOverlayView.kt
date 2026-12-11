package com.prince.reelcounter.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.prince.reelcounter.R
import com.prince.reelcounter.model.EyeEmotion
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Floating dark-obsidian brain widget with an expandable compact information panel.
 *
 * Displays:
 * - Compact pill: [AnimatedBrainView] + today's reel count.
 * - Expanded info panel (shown alongside the brain): today's actual wasted watch time,
 *   total reels watched, Instagram logo + count, and YouTube logo + count.
 */
@SuppressLint("ViewConstructor")
class FloatingOverlayView(
    context: Context,
    private val onDragDelta: (dx: Float, dy: Float) -> Unit,
    private val onDragStart: () -> Unit,
    private val onDragEnd: () -> Unit = {},
    private val onPanelVisibilityChanged: (isOpen: Boolean) -> Unit
) : LinearLayout(context) {

    private val brainPillContainer: LinearLayout
    private val brainView: AnimatedBrainView
    private val countTextView: TextView

    private val infoPanelContainer: LinearLayout
    private val wastedTimeTextView: TextView
    private val totalReelsTextView: TextView
    private val instagramCountTextView: TextView
    private val youtubeCountTextView: TextView

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    var isPanelOpen: Boolean = false
        private set

    private var currentState: OverlayUiState = OverlayUiState()
    private var preferPanelAbove: Boolean = false

    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var isDragging = false
    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var touchHandlersAttached = false

    init {
        orientation = VERTICAL
        gravity = Gravity.START
        clipChildren = false
        clipToPadding = false
        isFocusable = false

        brainPillContainer = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#F2121324"), Color.parseColor("#F21A142E"))
            ).apply {
                cornerRadius = dpToPx(22f).toFloat()
                setStroke(dpToPx(1.2f), Color.parseColor("#8B5CF6"))
            }
            elevation = dpToPx(10f).toFloat()
            setPadding(dpToPx(10f), dpToPx(7f), dpToPx(13f), dpToPx(7f))
        }

        brainView = AnimatedBrainView(context)
        val brainSizePx = dpToPx(34f)
        brainPillContainer.addView(
            brainView,
            LayoutParams(brainSizePx, brainSizePx).apply {
                marginEnd = dpToPx(8f)
            }
        )

        countTextView = TextView(context).apply {
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            includeFontPadding = false
            maxLines = 1
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            text = "0"
        }
        brainPillContainer.addView(countTextView)

        infoPanelContainer = LinearLayout(context).apply {
            orientation = VERTICAL
            visibility = GONE
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#F5111322"), Color.parseColor("#F51B1430"))
            ).apply {
                cornerRadius = dpToPx(18f).toFloat()
                setStroke(dpToPx(1.2f), Color.parseColor("#A855F7"))
            }
            elevation = dpToPx(12f).toFloat()
            setPadding(dpToPx(14f), dpToPx(12f), dpToPx(14f), dpToPx(12f))
        }

        wastedTimeTextView = TextView(context).apply {
            setTextColor(Color.parseColor("#F5D0FE"))
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            text = currentState.wastedTodayText
        }
        infoPanelContainer.addView(
            wastedTimeTextView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dpToPx(4f)
            }
        )

        totalReelsTextView = TextView(context).apply {
            setTextColor(Color.parseColor("#E2E8F0"))
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            fontFeatureSettings = "tnum"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            text = "Total reels watched: 0"
        }
        infoPanelContainer.addView(
            totalReelsTextView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dpToPx(9f)
            }
        )

        val divider = View(context).apply {
            setBackgroundColor(Color.parseColor("#312A52"))
        }
        infoPanelContainer.addView(
            divider,
            LayoutParams(LayoutParams.MATCH_PARENT, dpToPx(1f)).apply {
                bottomMargin = dpToPx(9f)
            }
        )

        val igRow = buildPlatformRow(
            iconRes = R.drawable.ic_logo_instagram,
            label = "Instagram"
        )
        instagramCountTextView = igRow.countView
        infoPanelContainer.addView(
            igRow.row,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dpToPx(7f)
            }
        )

        val ytRow = buildPlatformRow(
            iconRes = R.drawable.ic_logo_youtube,
            label = "YouTube Shorts"
        )
        youtubeCountTextView = ytRow.countView
        infoPanelContainer.addView(
            ytRow.row,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        )

        val pillLp = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        addView(brainPillContainer, pillLp)
        placeInfoPanelRelativeToPill()
        attachTouchHandlers()
    }

    fun updateState(state: OverlayUiState) {
        currentState = state
        countTextView.text = state.todayCount.toString()
        brainView.setEmotion(state.emotion)
        wastedTimeTextView.text = state.wastedTodayText
        totalReelsTextView.text = "Total reels watched: ${state.todayCount}"
        instagramCountTextView.text = state.instagramTodayCount.toString()
        youtubeCountTextView.text = state.youtubeTodayCount.toString()
    }

    fun updateCount(todayCount: Int) {
        val safeCount = todayCount.coerceAtLeast(0)
        updateState(
            currentState.copy(
                todayCount = safeCount,
                emotion = EyeEmotion.fromTodayCount(safeCount)
            )
        )
    }

    fun setPanelAbove(above: Boolean) {
        if (preferPanelAbove == above) return
        preferPanelAbove = above
        placeInfoPanelRelativeToPill()
    }

    fun currentPillTopOffset(): Int {
        return if (isPanelOpen && preferPanelAbove) brainPillContainer.top else 0
    }

    fun isCurrentlyDragging(): Boolean = isDragging

    fun collapsePanel() {
        if (!isPanelOpen) return
        isPanelOpen = false
        isDragging = false
        activePointerId = MotionEvent.INVALID_POINTER_ID
        infoPanelContainer.animate().cancel()
        infoPanelContainer.alpha = 1f
        infoPanelContainer.visibility = GONE
        onPanelVisibilityChanged(false)
    }

    fun collapsePanelWithoutCallback() {
        isPanelOpen = false
        isDragging = false
        activePointerId = MotionEvent.INVALID_POINTER_ID
        infoPanelContainer.animate().cancel()
        infoPanelContainer.alpha = 1f
        infoPanelContainer.visibility = GONE
    }

    override fun onDetachedFromWindow() {
        isDragging = false
        activePointerId = MotionEvent.INVALID_POINTER_ID
        infoPanelContainer.animate().cancel()
        super.onDetachedFromWindow()
    }

    private fun togglePanel() {
        isPanelOpen = !isPanelOpen
        infoPanelContainer.animate().cancel()
        if (isPanelOpen) {
            infoPanelContainer.visibility = VISIBLE
            infoPanelContainer.alpha = 0f
            infoPanelContainer.animate()
                .alpha(1f)
                .setDuration(150L)
                .start()
        } else {
            infoPanelContainer.alpha = 1f
            infoPanelContainer.visibility = GONE
        }
        onPanelVisibilityChanged(isPanelOpen)
    }

    private fun placeInfoPanelRelativeToPill() {
        val panelWidthPx = dpToPx(244f)
        val gapPx = dpToPx(8f)
        val panelLp = LayoutParams(panelWidthPx, LayoutParams.WRAP_CONTENT).apply {
            if (preferPanelAbove) {
                bottomMargin = gapPx
                topMargin = 0
            } else {
                topMargin = gapPx
                bottomMargin = 0
            }
        }
        // Only reposition the info panel so brainPillContainer stays continuously attached.
        if (infoPanelContainer.parent === this) {
            removeView(infoPanelContainer)
        }
        if (preferPanelAbove) {
            addView(infoPanelContainer, 0, panelLp)
        } else {
            addView(infoPanelContainer, panelLp)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachTouchHandlers() {
        if (touchHandlersAttached) return
        touchHandlersAttached = true
        // Tapping outside the window (or on transparent container space) closes the panel.
        setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_OUTSIDE -> {
                    if (isPanelOpen) {
                        collapsePanel()
                    }
                    true
                }
                MotionEvent.ACTION_DOWN -> {
                    if (isPanelOpen && !isPointInsideView(brainPillContainer, event) &&
                        !isPointInsideView(infoPanelContainer, event)
                    ) {
                        collapsePanel()
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }

        brainPillContainer.setOnTouchListener(
            DraggableTouchListener(
                onTap = { togglePanel() }
            )
        )
        infoPanelContainer.setOnTouchListener(
            DraggableTouchListener(
                onTap = null
            )
        )
    }

    private fun isPointInsideView(target: View, event: MotionEvent): Boolean {
        if (target.visibility != VISIBLE) return false
        val rect = Rect(target.left, target.top, target.right, target.bottom)
        return rect.contains(event.x.roundToInt(), event.y.roundToInt())
    }

    private inner class DraggableTouchListener(
        private val onTap: (() -> Unit)?
    ) : OnTouchListener {
        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    activePointerId = event.getPointerId(0)
                    downRawX = event.rawX
                    downRawY = event.rawY
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    isDragging = false
                    onDragStart()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (activePointerId == MotionEvent.INVALID_POINTER_ID) return false
                    val pointerIndex = event.findPointerIndex(activePointerId)
                    if (pointerIndex < 0) return false
                    val rawX = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        event.getRawX(pointerIndex)
                    } else {
                        event.rawX
                    }
                    val rawY = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        event.getRawY(pointerIndex)
                    } else {
                        event.rawY
                    }

                    val totalDx = rawX - downRawX
                    val totalDy = rawY - downRawY
                    if (!isDragging && hypot(totalDx, totalDy) > touchSlop) {
                        isDragging = true
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    val stepDx = rawX - lastRawX
                    val stepDy = rawY - lastRawY
                    lastRawX = rawX
                    lastRawY = rawY
                    if (isDragging && (stepDx != 0f || stepDy != 0f)) {
                        onDragDelta(stepDx, stepDy)
                    }
                    return true
                }
                MotionEvent.ACTION_POINTER_UP -> {
                    val actionIndex = event.actionIndex
                    val liftedPointerId = event.getPointerId(actionIndex)
                    if (liftedPointerId == activePointerId) {
                        val wasDragging = isDragging
                        isDragging = false
                        activePointerId = MotionEvent.INVALID_POINTER_ID
                        if (wasDragging) {
                            onDragEnd()
                        }
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val wasDragging = isDragging
                    val hadPointer = activePointerId != MotionEvent.INVALID_POINTER_ID
                    isDragging = false
                    activePointerId = MotionEvent.INVALID_POINTER_ID
                    if (hadPointer) {
                        if (!wasDragging) {
                            onTap?.invoke()
                        } else {
                            onDragEnd()
                        }
                    }
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    val wasDragging = isDragging
                    isDragging = false
                    activePointerId = MotionEvent.INVALID_POINTER_ID
                    if (wasDragging) {
                        onDragEnd()
                    }
                    return true
                }
            }
            return false
        }
    }

    private fun buildPlatformRow(iconRes: Int, label: String): PlatformRowViews {
        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val iconSizePx = dpToPx(18f)
        val iconView = ImageView(context).apply {
            setImageResource(iconRes)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        row.addView(
            iconView,
            LayoutParams(iconSizePx, iconSizePx).apply {
                marginEnd = dpToPx(8f)
            }
        )

        val labelView = TextView(context).apply {
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            text = label
        }
        row.addView(
            labelView,
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dpToPx(8f)
            }
        )

        val countView = TextView(context).apply {
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            maxLines = 1
            text = "0"
        }
        row.addView(countView)

        return PlatformRowViews(row, countView)
    }

    private data class PlatformRowViews(
        val row: LinearLayout,
        val countView: TextView
    )

    private fun dpToPx(dp: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            resources.displayMetrics
        ).roundToInt()
    }
}
