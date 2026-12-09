package com.example.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.example.model.CursorSettings
import com.example.model.CursorStyle
import kotlin.math.hypot

/**
 * Full-screen, pass-through overlay view that renders the floating laptop arrow,
 * optional finger-to-arrow dashed offset guide line, hold-to-select/drag amber indicator,
 * drag vector line, two-finger scroll badge, and click ripples.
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
    private var dragAnchorX: Float = 0f
    private var dragAnchorY: Float = 0f
    private var isHoldArmed: Boolean = false
    private var isPausedVisual: Boolean = false
    private var arrowVisible: Boolean = true
    private var statusBadgeText: String? = null

    private var rippleProgress: Float = 1f
    private var rippleX: Float = 0f
    private var rippleY: Float = 0f
    private var rippleIsLongPress: Boolean = false
    private var rippleAnimator: ValueAnimator? = null

    private val density: Float = resources.displayMetrics.density
    private val arrowPath = Path()
    private val badgeRect = RectF()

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

    private val dragLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.4f * density
        color = Color.argb(215, 251, 191, 36)
        pathEffect = DashPathEffect(floatArrayOf(8f * density, 5f * density), 0f)
    }

    private val dragAnchorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#FBBF24")
    }

    private val fingerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
    }

    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val dragRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.6f * density
        color = Color.parseColor("#FBBF24")
    }

    private val holdFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(58, 251, 191, 36)
    }

    private val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(228, 12, 19, 34)
    }

    private val badgeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = Color.parseColor("#FBBF24")
    }

    private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FDE68A")
        textSize = 10f * density
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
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

    fun setDragState(active: Boolean, anchorX: Float = 0f, anchorY: Float = 0f, badge: String? = null) {
        isDragLocked = active
        dragAnchorX = anchorX
        dragAnchorY = anchorY
        statusBadgeText = badge
        invalidate()
    }

    fun setHoldArmed(armed: Boolean, badge: String? = null) {
        isHoldArmed = armed
        statusBadgeText = badge
        invalidate()
    }

    fun setStatusBadge(badge: String?) {
        if (statusBadgeText != badge) {
            statusBadgeText = badge
            invalidate()
        }
    }

    fun setPausedVisual(paused: Boolean) {
        if (isPausedVisual != paused) {
            isPausedVisual = paused
            alpha = if (paused) 0.42f else 1f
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
            duration = if (isLongPress) 460L else 260L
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

        getLocationOnScreen(screenLoc)
        val localTipX = tipX - screenLoc[0]
        val localTipY = tipY - screenLoc[1]
        val localFingerX = fingerX - screenLoc[0]
        val localFingerY = fingerY - screenLoc[1]

        val style: CursorStyle = settings.style
        val accentColor = style.accentArgb.toInt()

        // 1. Optional finger-to-arrow guide line while sliding
        if (arrowVisible && isTouching && settings.showGuideLine && !isDragLocked) {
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

        // 2. Active Drag vector preview line (from start anchor to current arrow tip)
        if (arrowVisible && isDragLocked) {
            val ax = dragAnchorX - screenLoc[0]
            val ay = dragAnchorY - screenLoc[1]
            canvas.drawCircle(ax, ay, 5.5f * density, dragAnchorPaint)
            if (hypot(localTipX - ax, localTipY - ay) > 6f * density) {
                canvas.drawLine(ax, ay, localTipX, localTipY, dragLinePaint)
            }
        }

        // 3. Click / Long-press ripple ring
        if (rippleProgress < 1f) {
            val rx = rippleX - screenLoc[0]
            val ry = rippleY - screenLoc[1]
            val maxRadius = (if (rippleIsLongPress) 36f else 24f) * density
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

        // 4. Hold-armed / Drag-lock glowing amber halo at tip
        if (isHoldArmed || isDragLocked) {
            canvas.drawCircle(localTipX, localTipY, 14f * density, holdFillPaint)
            canvas.drawCircle(localTipX, localTipY, 12f * density, dragRingPaint)
        }

        // 5. Precision reticle ring if selected
        val arrowSizePx = settings.cursorSizeDp * density
        if (style.isPrecisionRing) {
            accentPaint.color = Color.argb(
                210,
                Color.red(accentColor),
                Color.green(accentColor),
                Color.blue(accentColor)
            )
            accentPaint.strokeWidth = 1.8f * density
            canvas.drawCircle(
                localTipX,
                localTipY,
                (arrowSizePx * 0.24f).coerceAtLeast(6f * density),
                accentPaint
            )
        }

        // 6. Crisp classic laptop pointer arrow normalized to height = 1.0, tip at (0, 0)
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

        if (style.isPrecisionRing) {
            fillPaint.color = accentColor
            canvas.drawCircle(0f, 0f, 2.2f * density, fillPaint)
        }
        canvas.restore()

        // 7. Compact floating gesture micro-badge (SELECT / DRAG / SCROLL)
        val badge = statusBadgeText
        if (!badge.isNullOrBlank()) {
            val textW = badgeTextPaint.measureText(badge)
            val padH = 7f * density
            val boxH = 20f * density
            val boxW = textW + padH * 2f
            val bx = (localTipX + arrowSizePx * 0.45f)
                .coerceIn(8f * density, (width - boxW - 8f * density).coerceAtLeast(8f * density))
            val by = (localTipY - boxH - 8f * density).let { preferred ->
                if (preferred < 24f * density) localTipY + arrowSizePx + 8f * density else preferred
            }
            badgeRect.set(bx, by, bx + boxW, by + boxH)
            canvas.drawRoundRect(badgeRect, 8f * density, 8f * density, badgeBgPaint)
            canvas.drawRoundRect(badgeRect, 8f * density, 8f * density, badgeStrokePaint)
            val fm = badgeTextPaint.fontMetrics
            val textY = by + (boxH - fm.ascent - fm.descent) * 0.5f
            canvas.drawText(badge, bx + padH, textY, badgeTextPaint)
        }
    }

    companion object {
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
