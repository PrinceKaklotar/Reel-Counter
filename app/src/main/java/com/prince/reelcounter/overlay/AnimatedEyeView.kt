package com.prince.reelcounter.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import com.prince.reelcounter.model.EyeEmotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Lightweight custom-drawn animated eye view reflecting [EyeEmotion] states.
 *
 * Independent of WindowManager/Service so it can be reused in any Android View or Compose host.
 */
class AnimatedEyeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var emotion: EyeEmotion = EyeEmotion.FRESH
    private var phase: Float = 0f

    private val scleraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#F8FAFC")
    }

    private val irisOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val irisInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val pupilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#090D16")
    }

    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    private val lidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#1B2233")
    }

    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val veinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.argb(185, 239, 68, 68)
    }

    private val tearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val spiralPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val eyeClipPath = Path()
    private val lidPath = Path()
    private val tearPath = Path()
    private val arcBounds = RectF()

    private var animator: ValueAnimator? = null

    fun setEmotion(newEmotion: EyeEmotion) {
        if (emotion != newEmotion) {
            emotion = newEmotion
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startAnimation()
    }

    override fun onDetachedFromWindow() {
        stopAnimation()
        super.onDetachedFromWindow()
    }

    private fun startAnimation() {
        if (animator != null) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = ANIMATION_CYCLE_MS
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun stopAnimation() {
        animator?.cancel()
        animator = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val size = min(w, h)
        val cx = w / 2f
        val cy = h / 2f

        val shakeX = when (emotion) {
            EyeEmotion.STRESSED -> sin(phase * 18f * PI.toFloat()) * size * 0.018f
            EyeEmotion.OVERWHELMED -> cos(phase * 14f * PI.toFloat()) * size * 0.025f
            else -> 0f
        }
        val shakeY = when (emotion) {
            EyeEmotion.STRESSED -> cos(phase * 22f * PI.toFloat()) * size * 0.012f
            EyeEmotion.OVERWHELMED -> sin(phase * 16f * PI.toFloat()) * size * 0.025f
            else -> 0f
        }

        val eyeHalfW = size * 0.43f
        val eyeHalfH = when (emotion) {
            EyeEmotion.FRESH, EyeEmotion.STRESSED, EyeEmotion.OVERWHELMED -> size * 0.27f
            EyeEmotion.RELAXED -> size * 0.25f
            EyeEmotion.TIRED -> size * 0.23f
            EyeEmotion.CRYING -> size * 0.25f
        }

        val blinkAmount = computeBlinkAmount(emotion, phase)
        val openScale = (1f - blinkAmount).coerceAtLeast(0.06f)
        val currentHalfH = eyeHalfH * openScale

        val eyeCx = cx + shakeX
        val eyeCy = cy + shakeY

        buildEyePath(eyeClipPath, eyeCx, eyeCy, eyeHalfW, currentHalfH, emotion)

        // Draw sclera clipped to almond eye contour
        canvas.save()
        canvas.clipPath(eyeClipPath)

        scleraPaint.color = when (emotion) {
            EyeEmotion.STRESSED, EyeEmotion.OVERWHELMED -> Color.parseColor("#FFF1F2")
            EyeEmotion.CRYING -> Color.parseColor("#EFF6FF")
            else -> Color.parseColor("#F8FAFC")
        }
        canvas.drawRect(eyeCx - eyeHalfW, eyeCy - eyeHalfH, eyeCx + eyeHalfW, eyeCy + eyeHalfH, scleraPaint)

        // Sclera veins for stressed / overwhelmed states
        if (emotion == EyeEmotion.STRESSED || emotion == EyeEmotion.OVERWHELMED) {
            drawScleraVeins(canvas, eyeCx, eyeCy, eyeHalfW, currentHalfH, size)
        }

        // Iris and pupil positioning
        val irisRadius = when (emotion) {
            EyeEmotion.STRESSED -> size * 0.16f
            EyeEmotion.OVERWHELMED -> size * 0.18f
            else -> size * 0.175f
        }
        val pupilOffsetX = when (emotion) {
            EyeEmotion.OVERWHELMED -> cos(phase * 6f * PI.toFloat()) * irisRadius * 0.18f
            EyeEmotion.STRESSED -> sin(phase * 12f * PI.toFloat()) * irisRadius * 0.08f
            else -> 0f
        }
        val pupilOffsetY = when (emotion) {
            EyeEmotion.OVERWHELMED -> sin(phase * 6f * PI.toFloat()) * irisRadius * 0.18f
            EyeEmotion.TIRED -> irisRadius * 0.10f
            else -> 0f
        }

        drawIrisAndPupil(
            canvas = canvas,
            cx = eyeCx + pupilOffsetX,
            cy = eyeCy + pupilOffsetY,
            irisRadius = irisRadius,
            size = size
        )

        // Upper eyelid droop overlay inside eye clip
        val baseDroopFraction = when (emotion) {
            EyeEmotion.FRESH -> 0f
            EyeEmotion.RELAXED -> 0.24f
            EyeEmotion.TIRED -> 0.48f + sin(phase * 2f * PI.toFloat()) * 0.04f
            EyeEmotion.STRESSED -> 0.08f
            EyeEmotion.CRYING -> 0.18f
            EyeEmotion.OVERWHELMED -> 0f
        }
        if (baseDroopFraction > 0f && openScale > 0.12f) {
            drawDroopingLid(canvas, eyeCx, eyeCy, eyeHalfW, currentHalfH, baseDroopFraction, emotion)
        }

        // Watery lower sheen for crying
        if (emotion == EyeEmotion.CRYING && openScale > 0.2f) {
            outlinePaint.color = Color.argb(175, 147, 197, 253)
            outlinePaint.strokeWidth = size * 0.045f
            canvas.drawArc(
                eyeCx - eyeHalfW * 0.72f,
                eyeCy - currentHalfH * 0.35f,
                eyeCx + eyeHalfW * 0.72f,
                eyeCy + currentHalfH * 0.92f,
                20f,
                140f,
                false,
                outlinePaint
            )
        }

        canvas.restore()

        // Crisp eye outline
        outlinePaint.strokeWidth = size * 0.045f
        outlinePaint.color = when (emotion) {
            EyeEmotion.FRESH -> Color.parseColor("#CBD5E1")
            EyeEmotion.RELAXED -> Color.parseColor("#94A3B8")
            EyeEmotion.TIRED -> Color.parseColor("#64748B")
            EyeEmotion.STRESSED -> Color.parseColor("#FCA5A5")
            EyeEmotion.CRYING -> Color.parseColor("#93C5FD")
            EyeEmotion.OVERWHELMED -> Color.parseColor("#FDA4AF")
        }
        canvas.drawPath(eyeClipPath, outlinePaint)

        // External emotion cues: tired under-eye arc, stressed brow, crying teardrop
        when (emotion) {
            EyeEmotion.TIRED -> drawTiredBag(canvas, eyeCx, eyeCy, eyeHalfW, eyeHalfH, size)
            EyeEmotion.STRESSED -> drawStressedBrow(canvas, eyeCx, eyeCy, eyeHalfW, eyeHalfH, size)
            EyeEmotion.CRYING -> drawFallingTear(canvas, eyeCx, eyeCy, eyeHalfW, eyeHalfH, size, phase)
            else -> Unit
        }
    }

    private fun computeBlinkAmount(emotion: EyeEmotion, phase: Float): Float {
        return when (emotion) {
            EyeEmotion.FRESH -> pulseWindow(phase, start = 0.88f, end = 0.96f)
            EyeEmotion.RELAXED -> pulseWindow(phase, start = 0.82f, end = 0.95f)
            EyeEmotion.TIRED -> pulseWindow(phase, start = 0.74f, end = 0.94f)
            EyeEmotion.STRESSED -> pulseWindow(phase, start = 0.92f, end = 0.97f) * 0.75f
            EyeEmotion.CRYING -> pulseWindow(phase, start = 0.84f, end = 0.94f) * 0.85f
            EyeEmotion.OVERWHELMED -> 0f
        }
    }

    private fun pulseWindow(phase: Float, start: Float, end: Float): Float {
        if (phase !in start..end) return 0f
        val local = (phase - start) / (end - start)
        return sin(local * PI.toFloat()).coerceIn(0f, 1f)
    }

    private fun buildEyePath(
        path: Path,
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        emotion: EyeEmotion
    ) {
        path.reset()
        val leftX = cx - halfW
        val rightX = cx + halfW
        val topControlY = if (emotion == EyeEmotion.CRYING) {
            cy - halfH * 1.35f
        } else {
            cy - halfH * 1.45f
        }
        val bottomControlY = cy + halfH * 1.45f

        path.moveTo(leftX, cy)
        if (emotion == EyeEmotion.CRYING) {
            path.cubicTo(
                cx - halfW * 0.45f,
                cy - halfH * 1.55f,
                cx + halfW * 0.45f,
                cy - halfH * 0.85f,
                rightX,
                cy + halfH * 0.12f
            )
            path.quadTo(cx, bottomControlY, leftX, cy)
        } else {
            path.quadTo(cx, topControlY, rightX, cy)
            path.quadTo(cx, bottomControlY, leftX, cy)
        }
        path.close()
    }

    private fun drawIrisAndPupil(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        irisRadius: Float,
        size: Float
    ) {
        when (emotion) {
            EyeEmotion.FRESH -> {
                irisOuterPaint.color = Color.parseColor("#6366F1")
                irisInnerPaint.color = Color.parseColor("#38BDF8")
                canvas.drawCircle(cx, cy, irisRadius, irisOuterPaint)
                canvas.drawCircle(cx, cy, irisRadius * 0.76f, irisInnerPaint)
            }
            EyeEmotion.RELAXED -> {
                irisOuterPaint.color = Color.parseColor("#0D9488")
                irisInnerPaint.color = Color.parseColor("#2DD4BF")
                canvas.drawCircle(cx, cy, irisRadius, irisOuterPaint)
                canvas.drawCircle(cx, cy, irisRadius * 0.74f, irisInnerPaint)
            }
            EyeEmotion.TIRED -> {
                irisOuterPaint.color = Color.parseColor("#64748B")
                irisInnerPaint.color = Color.parseColor("#D97706")
                canvas.drawCircle(cx, cy, irisRadius, irisOuterPaint)
                canvas.drawCircle(cx, cy, irisRadius * 0.68f, irisInnerPaint)
            }
            EyeEmotion.STRESSED -> {
                irisOuterPaint.color = Color.parseColor("#EA580C")
                irisInnerPaint.color = Color.parseColor("#FB923C")
                canvas.drawCircle(cx, cy, irisRadius, irisOuterPaint)
                canvas.drawCircle(cx, cy, irisRadius * 0.70f, irisInnerPaint)
            }
            EyeEmotion.CRYING -> {
                irisOuterPaint.color = Color.parseColor("#2563EB")
                irisInnerPaint.color = Color.parseColor("#60A5FA")
                canvas.drawCircle(cx, cy, irisRadius, irisOuterPaint)
                canvas.drawCircle(cx, cy, irisRadius * 0.75f, irisInnerPaint)
            }
            EyeEmotion.OVERWHELMED -> {
                irisOuterPaint.color = Color.parseColor("#E11D48")
                irisInnerPaint.color = Color.parseColor("#F472B6")
                canvas.drawCircle(cx, cy, irisRadius, irisOuterPaint)
                canvas.drawCircle(cx, cy, irisRadius * 0.72f, irisInnerPaint)

                // Dizzy rotating inner ring
                spiralPaint.color = Color.parseColor("#FFF1F2")
                spiralPaint.strokeWidth = size * 0.03f
                val startAngle = phase * 720f
                val ringR = irisRadius * 0.56f
                arcBounds.set(cx - ringR, cy - ringR, cx + ringR, cy + ringR)
                canvas.drawArc(arcBounds, startAngle, 210f, false, spiralPaint)
            }
        }

        val pupilRadius = when (emotion) {
            EyeEmotion.STRESSED -> irisRadius * 0.30f
            EyeEmotion.OVERWHELMED -> irisRadius * (0.34f + 0.08f * sin(phase * 8f * PI.toFloat()))
            EyeEmotion.TIRED -> irisRadius * 0.42f
            else -> irisRadius * 0.44f
        }
        canvas.drawCircle(cx, cy, pupilRadius, pupilPaint)

        // Specular catchlight
        val glintRadius = irisRadius * if (emotion == EyeEmotion.CRYING) 0.24f else 0.18f
        canvas.drawCircle(
            cx - irisRadius * 0.30f,
            cy - irisRadius * 0.30f,
            glintRadius,
            highlightPaint
        )
        if (emotion == EyeEmotion.CRYING) {
            canvas.drawCircle(
                cx + irisRadius * 0.28f,
                cy + irisRadius * 0.24f,
                irisRadius * 0.11f,
                highlightPaint
            )
        }
    }

    private fun drawScleraVeins(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        size: Float
    ) {
        veinPaint.strokeWidth = size * 0.025f
        // Left corner vein
        canvas.drawLine(cx - halfW * 0.90f, cy - halfH * 0.10f, cx - halfW * 0.56f, cy - halfH * 0.22f, veinPaint)
        canvas.drawLine(cx - halfW * 0.74f, cy - halfH * 0.14f, cx - halfW * 0.58f, cy + halfH * 0.10f, veinPaint)
        // Right corner vein
        canvas.drawLine(cx + halfW * 0.90f, cy + halfH * 0.08f, cx + halfW * 0.56f, cy + halfH * 0.20f, veinPaint)
        canvas.drawLine(cx + halfW * 0.72f, cy + halfH * 0.12f, cx + halfW * 0.58f, cy - halfH * 0.12f, veinPaint)
    }

    private fun drawDroopingLid(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        droopFraction: Float,
        emotion: EyeEmotion
    ) {
        val lidBottomY = cy - halfH + (halfH * 2f * droopFraction)
        lidPath.reset()
        lidPath.moveTo(cx - halfW * 1.1f, cy - halfH * 1.2f)
        lidPath.lineTo(cx + halfW * 1.1f, cy - halfH * 1.2f)
        if (emotion == EyeEmotion.CRYING) {
            lidPath.lineTo(cx + halfW * 1.1f, lidBottomY + halfH * 0.2f)
            lidPath.quadTo(cx, lidBottomY - halfH * 0.35f, cx - halfW * 1.1f, lidBottomY - halfH * 0.15f)
        } else {
            lidPath.lineTo(cx + halfW * 1.1f, lidBottomY)
            lidPath.quadTo(cx, lidBottomY + halfH * 0.15f, cx - halfW * 1.1f, lidBottomY)
        }
        lidPath.close()
        canvas.drawPath(lidPath, lidPaint)
    }

    private fun drawTiredBag(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        size: Float
    ) {
        outlinePaint.color = Color.argb(140, 100, 116, 139)
        outlinePaint.strokeWidth = size * 0.035f
        arcBounds.set(
            cx - halfW * 0.65f,
            cy + halfH * 0.35f,
            cx + halfW * 0.65f,
            cy + halfH * 1.55f
        )
        canvas.drawArc(arcBounds, 20f, 140f, false, outlinePaint)
    }

    private fun drawStressedBrow(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        size: Float
    ) {
        outlinePaint.color = Color.parseColor("#FB923C")
        outlinePaint.strokeWidth = size * 0.05f
        canvas.drawLine(
            cx - halfW * 0.72f,
            cy - halfH * 1.38f,
            cx + halfW * 0.78f,
            cy - halfH * 0.96f,
            outlinePaint
        )
    }

    private fun drawFallingTear(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        size: Float,
        phase: Float
    ) {
        val dropProgress = (phase * 1.4f) % 1f
        val tearAlpha = ((1f - dropProgress) * 235f).toInt().coerceIn(0, 235)
        val tearX = cx + halfW * 0.56f
        val startY = cy + halfH * 0.45f
        val tearY = startY + dropProgress * size * 0.28f
        val r = size * 0.085f

        tearPath.reset()
        tearPath.moveTo(tearX, tearY - r * 1.55f)
        tearPath.cubicTo(
            tearX + r * 0.95f,
            tearY - r * 0.25f,
            tearX + r,
            tearY + r * 0.95f,
            tearX,
            tearY + r
        )
        tearPath.cubicTo(
            tearX - r,
            tearY + r * 0.95f,
            tearX - r * 0.95f,
            tearY - r * 0.25f,
            tearX,
            tearY - r * 1.55f
        )
        tearPath.close()

        tearPaint.color = Color.argb(tearAlpha, 96, 165, 250)
        canvas.drawPath(tearPath, tearPaint)
    }

    private companion object {
        const val ANIMATION_CYCLE_MS = 4_000L
    }
}
