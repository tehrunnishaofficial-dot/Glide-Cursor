package com.example.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.example.model.CursorSettings
import com.example.model.CursorStyle
import kotlin.math.hypot

/**
 * Full-screen, pass-through overlay view that renders the floating laptop arrow,
 * optional finger-to-arrow dashed offset guide line, drag-lock ring, and click ripples.
 * The arrow's sharp tip hotspot is pinned strictly to ([tipX], [tipY]).
 */
class CursorArrowOverlayView(context: Context) : View(context) {

    private var settings: CursorSettings = CursorSettings()
    private var tipX: Float = 320f
    private var tipY: Float = 620f
    private var isTouching: Boolean = false
    private var fingerX: Float = 320f
    private var fingerY: Float = 820f
    private var isDragLocked: Boolean = false
    private var arrowVisible: Boolean = true

    private var rippleProgress: Float = 1f
    private var rippleX: Float = 0f
    private var rippleY: Float = 0f
    private var rippleIsLongPress: Boolean = false
    private var rippleAnimator: ValueAnimator? = null

    private val density: Float = resources.displayMetrics.density
    private val arrowPath = Path()

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(95, 4, 8, 18)
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        strokeJoin = Paint.Join.ROUND
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val guideLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * density
        pathEffect = DashPathEffect(floatArrayOf(7f * density, 6f * density), 0f)
    }

    private val fingerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
    }

    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val dragBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.4f * density
        color = Color.parseColor("#FBBF24")
    }

    private val screenLoc = IntArray(2)

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun applySettings(newSettings: CursorSettings) {
        settings = newSettings
        if (newSettings.keepAlwaysVisible) {
            arrowVisible = true
        }
        invalidate()
    }

    fun updateCursorPosition(screenX: Float, screenY: Float) {
        tipX = screenX
        tipY = screenY
        arrowVisible = true
        invalidate()
    }

    fun updateFingerState(touching: Boolean, screenX: Float, screenY: Float) {
        isTouching = touching
        fingerX = screenX
        fingerY = screenY
        if (touching) {
            arrowVisible = true
        }
        invalidate()
    }

    fun setDragLocked(locked: Boolean) {
        isDragLocked = locked
        invalidate()
    }

    fun setArrowVisible(visible: Boolean) {
        if (arrowVisible != visible) {
            arrowVisible = visible
            invalidate()
        }
    }

    fun triggerClickRipple(screenX: Float, screenY: Float, isLongPress: Boolean = false) {
        if (!settings.clickRippleEnabled) return
        rippleX = screenX
        rippleY = screenY
        rippleIsLongPress = isLongPress
        rippleAnimator?.cancel()
        rippleAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (isLongPress) 420L else 280L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                rippleProgress = anim.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        rippleAnimator?.cancel()
        rippleAnimator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!arrowVisible && rippleProgress >= 1f) return

        // Convert raw screen coordinates into this overlay view's local coordinates
        getLocationOnScreen(screenLoc)
        val localTipX = tipX - screenLoc[0]
        val localTipY = tipY - screenLoc[1]
        val localFingerX = fingerX - screenLoc[0]
        val localFingerY = fingerY - screenLoc[1]

        val style: CursorStyle = settings.style
        val accentColor = style.accentArgb.toInt()

        // 1. Subtle finger-to-arrow guide line while actively touching
        if (arrowVisible && isTouching && settings.showGuideLine) {
            val dist = hypot(localTipX - localFingerX, localTipY - localFingerY)
            if (dist > 18f * density) {
                guideLinePaint.color = Color.argb(
                    135,
                    Color.red(accentColor),
                    Color.green(accentColor),
                    Color.blue(accentColor)
                )
                canvas.drawLine(localFingerX, localFingerY, localTipX, localTipY, guideLinePaint)

                fingerDotPaint.color = Color.argb(
                    155,
                    Color.red(accentColor),
                    Color.green(accentColor),
                    Color.blue(accentColor)
                )
                canvas.drawCircle(localFingerX, localFingerY, 7f * density, fingerDotPaint)
            }
        }

        // 2. Click / Long-press ripple ring
        if (rippleProgress < 1f) {
            val rx = rippleX - screenLoc[0]
            val ry = rippleY - screenLoc[1]
            val maxRadius = (if (rippleIsLongPress) 34f else 24f) * density
            val currentRadius = (4f * density) + maxRadius * rippleProgress
            val alpha = ((1f - rippleProgress) * 230f).toInt().coerceIn(0, 255)
            val baseColor = if (rippleIsLongPress) Color.parseColor("#FBBF24") else accentColor
            ripplePaint.color = Color.argb(
                alpha,
                Color.red(baseColor),
                Color.green(baseColor),
                Color.blue(baseColor)
            )
            ripplePaint.strokeWidth = ((1f - rippleProgress * 0.6f) * 3.2f * density)
            canvas.drawCircle(rx, ry, currentRadius, ripplePaint)
        }

        if (!arrowVisible) return

        // 3. Drag-lock amber halo at tip
        if (isDragLocked) {
            canvas.drawCircle(localTipX, localTipY, 10f * density, dragBadgePaint)
        }

        // 4. Precision reticle ring if selected
        val arrowSizePx = settings.cursorSizeDp * density
        if (style.isPrecisionRing) {
            accentPaint.color = Color.argb(210, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
            accentPaint.strokeWidth = 1.8f * density
            canvas.drawCircle(localTipX, localTipY, (arrowSizePx * 0.24f).coerceAtLeast(6f * density), accentPaint)
        }

        // 5. Crisp classic laptop pointer arrow normalized to height = 1.0, tip at (0, 0)
        buildLaptopArrowPath(arrowPath, arrowSizePx)

        // Soft offset drop shadow
        canvas.save()
        canvas.translate(localTipX + 1.8f * density, localTipY + 2.6f * density)
        canvas.drawPath(arrowPath, shadowPaint)
        canvas.restore()

        // Main arrow fill + crisp outline stroke
        fillPaint.color = style.fillArgb.toInt()
        strokePaint.color = style.strokeArgb.toInt()
        strokePaint.strokeWidth = (arrowSizePx * 0.055f).coerceIn(1.5f * density, 3.2f * density)

        canvas.save()
        canvas.translate(localTipX, localTipY)
        canvas.drawPath(arrowPath, fillPaint)
        canvas.drawPath(arrowPath, strokePaint)

        // Tiny pinpoint accent dot right at the tip for instant click clarity
        if (style.isPrecisionRing) {
            fillPaint.color = accentColor
            canvas.drawCircle(0f, 0f, 2.2f * density, fillPaint)
        }
        canvas.restore()
    }

    companion object {
        /**
         * Classic ergonomic laptop arrow polygon with sharp tip at (0, 0) and vertical span = [sizePx].
         */
        fun buildLaptopArrowPath(path: Path, sizePx: Float) {
            path.reset()
            path.moveTo(0f, 0f)
            path.lineTo(0f, sizePx * 0.84f)
            path.lineTo(sizePx * 0.21f, sizePx * 0.64f)
            path.lineTo(sizePx * 0.36f, sizePx * 0.96f)
            path.lineTo(sizePx * 0.49f, sizePx * 0.90f)
            path.lineTo(sizePx * 0.34f, sizePx * 0.58f)
            path.lineTo(sizePx * 0.61f, sizePx * 0.58f)
            path.close()
        }
    }
}
