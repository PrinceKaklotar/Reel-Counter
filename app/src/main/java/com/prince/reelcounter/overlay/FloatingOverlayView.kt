package com.prince.reelcounter.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.LinearLayout
import android.widget.TextView
import com.prince.reelcounter.model.EyeEmotion
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Minimal rounded obsidian floating widget displaying ONLY:
 * 1. [AnimatedEyeView] on the left
 * 2. Today's reel count in clear white text on the right
 *
 * Supports dragging across the screen and tap-to-toggle compact/expanded size
 * without introducing any extra visible elements.
 */
@SuppressLint("ViewConstructor")
class FloatingOverlayView(
    context: Context,
    private val onDragDelta: (dx: Int, dy: Int) -> Unit,
    private val onDragStart: () -> Unit
) : LinearLayout(context) {

    private val eyeView: AnimatedEyeView
    private val countTextView: TextView
    private val backgroundShape: GradientDrawable

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private var isExpanded = false

    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var isDragging = false

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isClickable = true
        isFocusable = false

        backgroundShape = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.parseColor("#EE121723"))
            setStroke(dpToPx(1f), Color.parseColor("#33415C"))
        }
        background = backgroundShape
        elevation = dpToPx(10f).toFloat()

        eyeView = AnimatedEyeView(context)
        countTextView = TextView(context).apply {
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            includeFontPadding = false
            maxLines = 1
            text = "0"
        }

        addView(eyeView)
        addView(countTextView)

        applySizeState()
    }

    fun updateCount(todayCount: Int) {
        val safeCount = todayCount.coerceAtLeast(0)
        countTextView.text = safeCount.toString()
        eyeView.setEmotion(EyeEmotion.fromTodayCount(safeCount))
    }

    override fun performClick(): Boolean {
        super.performClick()
        isExpanded = !isExpanded
        applySizeState()
        return true
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                lastRawX = event.rawX
                lastRawY = event.rawY
                isDragging = false
                onDragStart()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val totalDx = event.rawX - downRawX
                val totalDy = event.rawY - downRawY
                if (!isDragging && hypot(totalDx, totalDy) > touchSlop) {
                    isDragging = true
                }
                if (isDragging) {
                    val stepDx = (event.rawX - lastRawX).roundToInt()
                    val stepDy = (event.rawY - lastRawY).roundToInt()
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    if (stepDx != 0 || stepDy != 0) {
                        onDragDelta(stepDx, stepDy)
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!isDragging) {
                    performClick()
                }
                isDragging = false
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun applySizeState() {
        val eyeSizePx = dpToPx(if (isExpanded) 42f else 28f)
        val gapPx = dpToPx(if (isExpanded) 12f else 8f)
        val horizontalPaddingPx = dpToPx(if (isExpanded) 18f else 12f)
        val verticalPaddingPx = dpToPx(if (isExpanded) 12f else 8f)
        val cornerRadiusPx = dpToPx(if (isExpanded) 24f else 20f).toFloat()
        val textSizeSp = if (isExpanded) 22f else 16f

        backgroundShape.cornerRadius = cornerRadiusPx
        setPadding(horizontalPaddingPx, verticalPaddingPx, horizontalPaddingPx, verticalPaddingPx)

        eyeView.layoutParams = LayoutParams(eyeSizePx, eyeSizePx).apply {
            marginEnd = gapPx
        }
        countTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
        requestLayout()
    }

    private fun dpToPx(dp: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            resources.displayMetrics
        ).roundToInt()
    }
}
