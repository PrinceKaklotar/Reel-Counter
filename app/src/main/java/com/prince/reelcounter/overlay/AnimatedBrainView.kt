package com.prince.reelcounter.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import com.prince.reelcounter.model.EyeEmotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Custom-drawn dark-obsidian animated brain character reflecting [EyeEmotion] states.
 *
 * Uses subtle purple-to-pink gradients, cortical fold lines, smooth blinking, and
 * emotion-specific facial expressions and micro-animations.
 */
class AnimatedBrainView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var emotion: EyeEmotion = EyeEmotion.FRESH
    private var phase: Float = 0f

    private val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val brainFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val brainSheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val brainBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val foldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val eyeWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val pupilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#0B0D18")
    }

    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    private val lidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#2A174B")
    }

    private val featureStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val blushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val tearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val brainPath = Path()
    private val foldPath = Path()
    private val mouthPath = Path()
    private val tearPath = Path()
    private val sparklePath = Path()
    private val eyeClipPath = Path()
    private val ovalBounds = RectF()
    private val arcBounds = RectF()

    private var cachedSize: Float = -1f
    private var cachedEmotion: EyeEmotion? = null

    private var animator: ValueAnimator? = null

    fun setEmotion(newEmotion: EyeEmotion) {
        if (emotion != newEmotion) {
            emotion = newEmotion
            cachedEmotion = null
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
        ensureShaders(w, h, size)

        val breath = sin(phase * 2f * PI.toFloat())
        val shakeX = when (emotion) {
            EyeEmotion.STRESSED -> sin(phase * 18f * PI.toFloat()) * size * 0.016f
            EyeEmotion.OVERWHELMED -> cos(phase * 14f * PI.toFloat()) * size * 0.022f
            else -> 0f
        }
        val shakeY = when (emotion) {
            EyeEmotion.STRESSED -> cos(phase * 22f * PI.toFloat()) * size * 0.011f
            EyeEmotion.OVERWHELMED -> sin(phase * 16f * PI.toFloat()) * size * 0.022f
            EyeEmotion.TIRED -> breath * size * 0.014f
            else -> -breath * size * 0.015f
        }
        val breathScale = when (emotion) {
            EyeEmotion.TIRED -> 1f + 0.012f * breath
            EyeEmotion.OVERWHELMED -> 1f + 0.026f * sin(phase * 6f * PI.toFloat())
            else -> 1f + 0.020f * breath
        }

        val cx = w / 2f + shakeX
        val cy = h / 2f + shakeY
        val r = size * 0.40f * breathScale

        // 1. Subtle ambient purple-pink radial glow behind the brain
        canvas.drawCircle(cx, cy, size * 0.49f, auraPaint)

        // 2. Sculpted brain silhouette with dark purple-to-pink gradient
        buildBrainSilhouette(brainPath, cx, cy, r)
        canvas.drawPath(brainPath, brainFillPaint)

        // Soft upper-left volumetric sheen clipped inside brain
        canvas.save()
        canvas.clipPath(brainPath)
        canvas.drawCircle(cx - r * 0.34f, cy - r * 0.34f, r * 0.85f, brainSheenPaint)
        drawCorticalFolds(canvas, cx, cy, r, size)
        canvas.restore()

        // Crisp luminous purple-pink outline
        brainBorderPaint.strokeWidth = (size * 0.042f).coerceAtLeast(1.5f)
        canvas.drawPath(brainPath, brainBorderPaint)

        // 3. Expressive face & emotion cues
        drawCheekBlush(canvas, cx, cy, r)
        drawEyes(canvas, cx, cy, r, size)
        drawBrows(canvas, cx, cy, r, size)
        drawMouth(canvas, cx, cy, r, size)
        drawEmotionAccents(canvas, cx, cy, r, size)
    }

    private fun ensureShaders(w: Float, h: Float, size: Float) {
        if (cachedSize == size && cachedEmotion == emotion) return
        cachedSize = size
        cachedEmotion = emotion

        val cx = w / 2f
        val cy = h / 2f
        val r = size * 0.42f

        val (auraInner, auraMid) = when (emotion) {
            EyeEmotion.OVERWHELMED -> Color.argb(120, 236, 72, 153) to Color.argb(55, 168, 85, 247)
            EyeEmotion.STRESSED -> Color.argb(105, 217, 70, 239) to Color.argb(45, 244, 114, 182)
            EyeEmotion.CRYING -> Color.argb(95, 129, 140, 248) to Color.argb(40, 192, 132, 252)
            EyeEmotion.TIRED -> Color.argb(65, 139, 92, 246) to Color.argb(25, 192, 132, 252)
            else -> Color.argb(100, 168, 85, 247) to Color.argb(45, 244, 114, 182)
        }
        auraPaint.shader = RadialGradient(
            cx,
            cy,
            size * 0.49f,
            intArrayOf(auraInner, auraMid, Color.TRANSPARENT),
            floatArrayOf(0.15f, 0.62f, 1f),
            Shader.TileMode.CLAMP
        )

        val fillColors = when (emotion) {
            EyeEmotion.FRESH -> intArrayOf(
                Color.parseColor("#3B1D6E"),
                Color.parseColor("#6D28D9"),
                Color.parseColor("#BE185D")
            )
            EyeEmotion.RELAXED -> intArrayOf(
                Color.parseColor("#311B5C"),
                Color.parseColor("#5B21B6"),
                Color.parseColor("#9D174D")
            )
            EyeEmotion.TIRED -> intArrayOf(
                Color.parseColor("#231942"),
                Color.parseColor("#432371"),
                Color.parseColor("#6D285E")
            )
            EyeEmotion.STRESSED -> intArrayOf(
                Color.parseColor("#3D154E"),
                Color.parseColor("#7E22CE"),
                Color.parseColor("#DB2777")
            )
            EyeEmotion.CRYING -> intArrayOf(
                Color.parseColor("#1E1B4B"),
                Color.parseColor("#4338CA"),
                Color.parseColor("#86198F")
            )
            EyeEmotion.OVERWHELMED -> intArrayOf(
                Color.parseColor("#4A1042"),
                Color.parseColor("#9333EA"),
                Color.parseColor("#EC4899")
            )
        }
        brainFillPaint.shader = LinearGradient(
            cx - r,
            cy - r,
            cx + r,
            cy + r,
            fillColors,
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )

        brainSheenPaint.shader = RadialGradient(
            cx - r * 0.34f,
            cy - r * 0.34f,
            r * 0.85f,
            intArrayOf(
                Color.argb(65, 245, 208, 254),
                Color.argb(20, 244, 114, 182),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )

        val borderStart = when (emotion) {
            EyeEmotion.CRYING -> Color.parseColor("#A5B4FC")
            EyeEmotion.TIRED -> Color.parseColor("#A78BFA")
            else -> Color.parseColor("#C084FC")
        }
        val borderEnd = when (emotion) {
            EyeEmotion.CRYING -> Color.parseColor("#E879F9")
            EyeEmotion.OVERWHELMED -> Color.parseColor("#FB7185")
            else -> Color.parseColor("#F472B6")
        }
        brainBorderPaint.shader = LinearGradient(
            cx - r,
            cy - r,
            cx + r,
            cy + r,
            borderStart,
            borderEnd,
            Shader.TileMode.CLAMP
        )
    }

    private fun buildBrainSilhouette(path: Path, cx: Float, cy: Float, r: Float) {
        path.reset()
        // Top medial cleft
        path.moveTo(cx, cy - r * 0.72f)
        // Left frontal & temporal lobes
        path.cubicTo(
            cx - r * 0.36f, cy - r * 0.96f,
            cx - r * 0.96f, cy - r * 0.72f,
            cx - r * 0.96f, cy - r * 0.20f
        )
        path.cubicTo(
            cx - r * 1.08f, cy + r * 0.08f,
            cx - r * 0.96f, cy + r * 0.56f,
            cx - r * 0.56f, cy + r * 0.70f
        )
        // Left base into subtle cerebellum notch
        path.cubicTo(
            cx - r * 0.34f, cy + r * 0.80f,
            cx - r * 0.14f, cy + r * 0.76f,
            cx, cy + r * 0.64f
        )
        // Right cerebellum notch into right lobes
        path.cubicTo(
            cx + r * 0.14f, cy + r * 0.76f,
            cx + r * 0.34f, cy + r * 0.80f,
            cx + r * 0.56f, cy + r * 0.70f
        )
        path.cubicTo(
            cx + r * 0.96f, cy + r * 0.56f,
            cx + r * 1.08f, cy + r * 0.08f,
            cx + r * 0.96f, cy - r * 0.20f
        )
        path.cubicTo(
            cx + r * 0.96f, cy - r * 0.72f,
            cx + r * 0.36f, cy - r * 0.96f,
            cx, cy - r * 0.72f
        )
        path.close()
    }

    private fun drawCorticalFolds(canvas: Canvas, cx: Float, cy: Float, r: Float, size: Float) {
        foldPaint.strokeWidth = (size * 0.028f).coerceAtLeast(1.1f)
        foldPaint.color = Color.argb(115, 245, 208, 254)

        // Central longitudinal fissure from top cleft
        foldPath.reset()
        foldPath.moveTo(cx, cy - r * 0.72f)
        foldPath.quadTo(cx - r * 0.04f, cy - r * 0.52f, cx, cy - r * 0.34f)
        canvas.drawPath(foldPath, foldPaint)

        // Upper-left gyrus
        foldPath.reset()
        foldPath.moveTo(cx - r * 0.58f, cy - r * 0.64f)
        foldPath.cubicTo(
            cx - r * 0.32f, cy - r * 0.54f,
            cx - r * 0.36f, cy - r * 0.32f,
            cx - r * 0.66f, cy - r * 0.34f
        )
        canvas.drawPath(foldPath, foldPaint)

        // Upper-right gyrus
        foldPath.reset()
        foldPath.moveTo(cx + r * 0.58f, cy - r * 0.64f)
        foldPath.cubicTo(
            cx + r * 0.32f, cy - r * 0.54f,
            cx + r * 0.36f, cy - r * 0.32f,
            cx + r * 0.66f, cy - r * 0.34f
        )
        canvas.drawPath(foldPath, foldPaint)

        // Side temporal folds
        foldPath.reset()
        foldPath.moveTo(cx - r * 0.88f, cy - r * 0.06f)
        foldPath.quadTo(cx - r * 0.66f, cy - r * 0.14f, cx - r * 0.64f, cy + r * 0.04f)
        canvas.drawPath(foldPath, foldPaint)

        foldPath.reset()
        foldPath.moveTo(cx + r * 0.88f, cy - r * 0.06f)
        foldPath.quadTo(cx + r * 0.66f, cy - r * 0.14f, cx + r * 0.64f, cy + r * 0.04f)
        canvas.drawPath(foldPath, foldPaint)
    }

    private fun drawCheekBlush(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        if (emotion != EyeEmotion.FRESH && emotion != EyeEmotion.RELAXED) return
        blushPaint.color = Color.argb(95, 244, 114, 182)
        val rx = r * 0.14f
        val ry = r * 0.08f
        val cheekY = cy + r * 0.25f
        ovalBounds.set(cx - r * 0.56f - rx, cheekY - ry, cx - r * 0.56f + rx, cheekY + ry)
        canvas.drawOval(ovalBounds, blushPaint)
        ovalBounds.set(cx + r * 0.56f - rx, cheekY - ry, cx + r * 0.56f + rx, cheekY + ry)
        canvas.drawOval(ovalBounds, blushPaint)
    }

    private fun drawEyes(canvas: Canvas, cx: Float, cy: Float, r: Float, size: Float) {
        val eyeOffsetX = r * 0.33f
        val eyeCenterY = cy + r * 0.05f
        val eyeRadius = r * 0.175f

        val blinkAmount = computeBlinkAmount(emotion, phase)
        val openScale = (1f - blinkAmount).coerceAtLeast(0.08f)

        drawSingleEye(canvas, cx - eyeOffsetX, eyeCenterY, eyeRadius, openScale, size, isLeft = true)
        drawSingleEye(canvas, cx + eyeOffsetX, eyeCenterY, eyeRadius, openScale, size, isLeft = false)
    }

    private fun drawSingleEye(
        canvas: Canvas,
        ex: Float,
        ey: Float,
        eyeRadius: Float,
        openScale: Float,
        size: Float,
        isLeft: Boolean
    ) {
        if (emotion == EyeEmotion.OVERWHELMED) {
            // Dizzy spiral rings
            featureStrokePaint.color = Color.parseColor("#FDF2F8")
            featureStrokePaint.strokeWidth = (size * 0.032f).coerceAtLeast(1.2f)
            val spin = if (isLeft) phase * 720f else -phase * 720f
            val outerR = eyeRadius * 0.92f
            arcBounds.set(ex - outerR, ey - outerR, ex + outerR, ey + outerR)
            canvas.drawArc(arcBounds, spin, 250f, false, featureStrokePaint)

            val innerR = eyeRadius * 0.48f
            featureStrokePaint.color = Color.parseColor("#F472B6")
            arcBounds.set(ex - innerR, ey - innerR, ex + innerR, ey + innerR)
            canvas.drawArc(arcBounds, spin + 120f, 230f, false, featureStrokePaint)
            return
        }

        val halfH = eyeRadius * openScale
        ovalBounds.set(ex - eyeRadius, ey - halfH, ex + eyeRadius, ey + halfH)

        eyeWhitePaint.color = when (emotion) {
            EyeEmotion.CRYING -> Color.parseColor("#EFF6FF")
            EyeEmotion.STRESSED -> Color.parseColor("#FFF1F2")
            else -> Color.parseColor("#F8FAFC")
        }

        eyeClipPath.reset()
        eyeClipPath.addOval(ovalBounds, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(eyeClipPath)
        canvas.drawOval(ovalBounds, eyeWhitePaint)

        // Pupil
        val pupilScale = when (emotion) {
            EyeEmotion.STRESSED -> 0.44f
            EyeEmotion.TIRED -> 0.56f
            else -> 0.62f
        }
        val pupilJitterX = if (emotion == EyeEmotion.STRESSED) {
            sin(phase * 14f * PI.toFloat()) * eyeRadius * 0.14f
        } else {
            0f
        }
        val pupilJitterY = if (emotion == EyeEmotion.TIRED) eyeRadius * 0.12f else 0f
        val pupilR = eyeRadius * pupilScale
        canvas.drawCircle(ex + pupilJitterX, ey + pupilJitterY, pupilR, pupilPaint)

        // Catchlight glint
        if (openScale > 0.25f) {
            canvas.drawCircle(
                ex + pupilJitterX - pupilR * 0.34f,
                ey + pupilJitterY - pupilR * 0.34f,
                pupilR * 0.32f,
                highlightPaint
            )
            if (emotion == EyeEmotion.CRYING || emotion == EyeEmotion.FRESH) {
                canvas.drawCircle(
                    ex + pupilJitterX + pupilR * 0.32f,
                    ey + pupilJitterY + pupilR * 0.28f,
                    pupilR * 0.16f,
                    highlightPaint
                )
            }
        }

        // Drooping upper lid for Relaxed / Tired
        val droop = when (emotion) {
            EyeEmotion.RELAXED -> 0.32f
            EyeEmotion.TIRED -> 0.56f + 0.05f * sin(phase * 2f * PI.toFloat())
            else -> 0f
        }
        if (droop > 0f && openScale > 0.15f) {
            val lidBottom = ey - halfH + (halfH * 2f * droop)
            canvas.drawRect(ex - eyeRadius * 1.1f, ey - halfH * 1.1f, ex + eyeRadius * 1.1f, lidBottom, lidPaint)
        }

        canvas.restore()

        // Tired under-eye arc
        if (emotion == EyeEmotion.TIRED) {
            featureStrokePaint.color = Color.argb(170, 192, 132, 252)
            featureStrokePaint.strokeWidth = (size * 0.025f).coerceAtLeast(1f)
            arcBounds.set(
                ex - eyeRadius * 0.9f,
                ey + eyeRadius * 0.15f,
                ex + eyeRadius * 0.9f,
                ey + eyeRadius * 1.25f
            )
            canvas.drawArc(arcBounds, 20f, 140f, false, featureStrokePaint)
        }
    }

    private fun drawBrows(canvas: Canvas, cx: Float, cy: Float, r: Float, size: Float) {
        val eyeOffsetX = r * 0.33f
        val browY = cy - r * 0.18f
        val browHalfW = r * 0.16f

        featureStrokePaint.strokeWidth = (size * 0.032f).coerceAtLeast(1.2f)
        featureStrokePaint.color = Color.parseColor("#F5D0FE")

        when (emotion) {
            EyeEmotion.FRESH, EyeEmotion.RELAXED -> {
                // Soft happy curved brows
                arcBounds.set(
                    cx - eyeOffsetX - browHalfW,
                    browY - r * 0.05f,
                    cx - eyeOffsetX + browHalfW,
                    browY + r * 0.12f
                )
                canvas.drawArc(arcBounds, 200f, 140f, false, featureStrokePaint)
                arcBounds.set(
                    cx + eyeOffsetX - browHalfW,
                    browY - r * 0.05f,
                    cx + eyeOffsetX + browHalfW,
                    browY + r * 0.12f
                )
                canvas.drawArc(arcBounds, 200f, 140f, false, featureStrokePaint)
            }
            EyeEmotion.TIRED -> {
                // Flat slightly drooped brows
                canvas.drawLine(
                    cx - eyeOffsetX - browHalfW, browY + r * 0.04f,
                    cx - eyeOffsetX + browHalfW, browY + r * 0.06f,
                    featureStrokePaint
                )
                canvas.drawLine(
                    cx + eyeOffsetX - browHalfW, browY + r * 0.06f,
                    cx + eyeOffsetX + browHalfW, browY + r * 0.04f,
                    featureStrokePaint
                )
            }
            EyeEmotion.STRESSED -> {
                // Sharp inward-angled furrowed brows
                featureStrokePaint.color = Color.parseColor("#FBBF24")
                canvas.drawLine(
                    cx - eyeOffsetX - browHalfW, browY - r * 0.06f,
                    cx - eyeOffsetX + browHalfW, browY + r * 0.09f,
                    featureStrokePaint
                )
                canvas.drawLine(
                    cx + eyeOffsetX - browHalfW, browY + r * 0.09f,
                    cx + eyeOffsetX + browHalfW, browY - r * 0.06f,
                    featureStrokePaint
                )
            }
            EyeEmotion.CRYING -> {
                // Sad upturned inner brows
                featureStrokePaint.color = Color.parseColor("#BAE6FD")
                canvas.drawLine(
                    cx - eyeOffsetX - browHalfW, browY + r * 0.08f,
                    cx - eyeOffsetX + browHalfW, browY - r * 0.05f,
                    featureStrokePaint
                )
                canvas.drawLine(
                    cx + eyeOffsetX - browHalfW, browY - r * 0.05f,
                    cx + eyeOffsetX + browHalfW, browY + r * 0.08f,
                    featureStrokePaint
                )
            }
            EyeEmotion.OVERWHELMED -> Unit
        }
    }

    private fun drawMouth(canvas: Canvas, cx: Float, cy: Float, r: Float, size: Float) {
        val mouthY = cy + r * 0.38f
        val mouthHalfW = r * 0.22f
        featureStrokePaint.strokeWidth = (size * 0.036f).coerceAtLeast(1.3f)
        featureStrokePaint.color = Color.parseColor("#FCE7F3")

        mouthPath.reset()
        when (emotion) {
            EyeEmotion.FRESH -> {
                mouthPath.moveTo(cx - mouthHalfW, mouthY - r * 0.03f)
                mouthPath.quadTo(cx, mouthY + r * 0.20f, cx + mouthHalfW, mouthY - r * 0.03f)
                canvas.drawPath(mouthPath, featureStrokePaint)
            }
            EyeEmotion.RELAXED -> {
                mouthPath.moveTo(cx - mouthHalfW * 0.85f, mouthY)
                mouthPath.quadTo(cx, mouthY + r * 0.12f, cx + mouthHalfW * 0.85f, mouthY)
                canvas.drawPath(mouthPath, featureStrokePaint)
            }
            EyeEmotion.TIRED -> {
                val yawnOpen = 0.04f + 0.03f * sin(phase * 2f * PI.toFloat())
                ovalBounds.set(
                    cx - mouthHalfW * 0.45f,
                    mouthY - r * yawnOpen,
                    cx + mouthHalfW * 0.45f,
                    mouthY + r * (0.08f + yawnOpen)
                )
                canvas.drawOval(ovalBounds, featureStrokePaint)
            }
            EyeEmotion.STRESSED -> {
                // Tense wavy line
                mouthPath.moveTo(cx - mouthHalfW, mouthY + r * 0.04f)
                mouthPath.cubicTo(
                    cx - mouthHalfW * 0.35f, mouthY - r * 0.06f,
                    cx + mouthHalfW * 0.35f, mouthY + r * 0.12f,
                    cx + mouthHalfW, mouthY + r * 0.02f
                )
                canvas.drawPath(mouthPath, featureStrokePaint)
            }
            EyeEmotion.CRYING -> {
                val quiver = sin(phase * 10f * PI.toFloat()) * r * 0.02f
                mouthPath.moveTo(cx - mouthHalfW * 0.9f, mouthY + r * 0.10f)
                mouthPath.quadTo(cx, mouthY - r * 0.10f + quiver, cx + mouthHalfW * 0.9f, mouthY + r * 0.10f)
                canvas.drawPath(mouthPath, featureStrokePaint)
            }
            EyeEmotion.OVERWHELMED -> {
                val wobble = sin(phase * 8f * PI.toFloat()) * r * 0.03f
                mouthPath.moveTo(cx - mouthHalfW, mouthY + r * 0.03f)
                mouthPath.cubicTo(
                    cx - mouthHalfW * 0.45f, mouthY - r * 0.10f + wobble,
                    cx - mouthHalfW * 0.05f, mouthY + r * 0.16f - wobble,
                    cx, mouthY + r * 0.03f
                )
                mouthPath.cubicTo(
                    cx + mouthHalfW * 0.05f, mouthY - r * 0.10f + wobble,
                    cx + mouthHalfW * 0.45f, mouthY + r * 0.16f - wobble,
                    cx + mouthHalfW, mouthY + r * 0.03f
                )
                canvas.drawPath(mouthPath, featureStrokePaint)
            }
        }
    }

    private fun drawEmotionAccents(canvas: Canvas, cx: Float, cy: Float, r: Float, size: Float) {
        when (emotion) {
            EyeEmotion.FRESH -> {
                // Tiny pulsing pink-lilac sparkle near top-right lobe
                val twinkle = 0.7f + 0.3f * sin(phase * 4f * PI.toFloat())
                val sx = cx + r * 0.88f
                val sy = cy - r * 0.72f
                val sr = size * 0.075f * twinkle
                sparklePaint.color = Color.parseColor("#F9A8D4")
                sparklePath.reset()
                sparklePath.moveTo(sx, sy - sr)
                sparklePath.quadTo(sx, sy, sx + sr, sy)
                sparklePath.quadTo(sx, sy, sx, sy + sr)
                sparklePath.quadTo(sx, sy, sx - sr, sy)
                sparklePath.quadTo(sx, sy, sx, sy - sr)
                sparklePath.close()
                canvas.drawPath(sparklePath, sparklePaint)
            }
            EyeEmotion.STRESSED -> {
                // Animated sweat droplet on right temple
                val drop = (phase * 1.5f) % 1f
                val alpha = ((1f - drop) * 225f).toInt().coerceIn(0, 225)
                val tx = cx + r * 0.86f
                val ty = cy - r * 0.25f + drop * r * 0.34f
                drawTeardrop(canvas, tx, ty, size * 0.055f, Color.argb(alpha, 125, 211, 252))
            }
            EyeEmotion.CRYING -> {
                // Falling teardrops under both eyes
                val drop1 = (phase * 1.4f) % 1f
                val drop2 = ((phase * 1.4f) + 0.5f) % 1f
                val alpha1 = ((1f - drop1) * 235f).toInt().coerceIn(0, 235)
                val alpha2 = ((1f - drop2) * 235f).toInt().coerceIn(0, 235)
                val tr = size * 0.06f
                drawTeardrop(
                    canvas,
                    cx - r * 0.36f,
                    cy + r * 0.22f + drop1 * r * 0.42f,
                    tr,
                    Color.argb(alpha1, 96, 165, 250)
                )
                drawTeardrop(
                    canvas,
                    cx + r * 0.36f,
                    cy + r * 0.22f + drop2 * r * 0.42f,
                    tr,
                    Color.argb(alpha2, 96, 165, 250)
                )
            }
            EyeEmotion.OVERWHELMED -> {
                // Orbiting dizzy sparks above brain
                val orbitAngle = phase * 2f * PI.toFloat() * 2f
                val ox1 = cx + cos(orbitAngle) * r * 0.65f
                val oy1 = cy - r * 0.88f + sin(orbitAngle) * r * 0.14f
                val ox2 = cx + cos(orbitAngle + PI.toFloat()) * r * 0.65f
                val oy2 = cy - r * 0.88f + sin(orbitAngle + PI.toFloat()) * r * 0.14f
                sparklePaint.color = Color.parseColor("#F472B6")
                canvas.drawCircle(ox1, oy1, size * 0.036f, sparklePaint)
                sparklePaint.color = Color.parseColor("#C084FC")
                canvas.drawCircle(ox2, oy2, size * 0.036f, sparklePaint)
            }
            else -> Unit
        }
    }

    private fun drawTeardrop(canvas: Canvas, tx: Float, ty: Float, r: Float, color: Int) {
        tearPath.reset()
        tearPath.moveTo(tx, ty - r * 1.5f)
        tearPath.cubicTo(tx + r * 0.9f, ty - r * 0.2f, tx + r, ty + r * 0.9f, tx, ty + r)
        tearPath.cubicTo(tx - r, ty + r * 0.9f, tx - r * 0.9f, ty - r * 0.2f, tx, ty - r * 1.5f)
        tearPath.close()
        tearPaint.color = color
        canvas.drawPath(tearPath, tearPaint)
    }

    private fun computeBlinkAmount(emotion: EyeEmotion, phase: Float): Float {
        return when (emotion) {
            EyeEmotion.FRESH -> pulseWindow(phase, start = 0.88f, end = 0.96f)
            EyeEmotion.RELAXED -> pulseWindow(phase, start = 0.82f, end = 0.95f)
            EyeEmotion.TIRED -> pulseWindow(phase, start = 0.72f, end = 0.94f)
            EyeEmotion.STRESSED -> pulseWindow(phase, start = 0.91f, end = 0.97f) * 0.75f
            EyeEmotion.CRYING -> pulseWindow(phase, start = 0.84f, end = 0.94f) * 0.85f
            EyeEmotion.OVERWHELMED -> 0f
        }
    }

    private fun pulseWindow(phase: Float, start: Float, end: Float): Float {
        if (phase !in start..end) return 0f
        val local = (phase - start) / (end - start)
        return sin(local * PI.toFloat()).coerceIn(0f, 1f)
    }

    private companion object {
        const val ANIMATION_CYCLE_MS = 4_000L
    }
}
