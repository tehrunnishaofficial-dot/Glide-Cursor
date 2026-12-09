package com.example.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.model.CursorMode
import com.example.model.CursorSettings
import com.example.model.EdgeSide
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Floating translucent laptop trackpad & edge-tab handle rendered over all apps.
 * Supports:
 *  - Smooth finger sliding (Offset Glide & Classic Laptop Trackpad modes)
 *  - Single-tap to click, long-press to hold, drag-lock toggle
 *  - Dedicated right-edge vertical scroll slider strip (2-finger scroll feel with 1 thumb)
 *  - Draggable top handle bar to reposition anywhere on screen (unless locked)
 *  - Minimized Edge Tab mode for ultra-clean one-handed operation
 */
class TouchpadOverlayView(
    context: Context,
    private val listener: Listener
) : FrameLayout(context) {

    interface Listener {
        fun onFingerDown(rawX: Float, rawY: Float)
        fun onFingerMove(
            downRawX: Float,
            downRawY: Float,
            curRawX: Float,
            curRawY: Float,
            dx: Float,
            dy: Float,
            dtMs: Long,
            isFirstDragStep: Boolean
        )
        fun onFingerUp()
        fun onTapClick()
        fun onLongPressClick()
        fun onToggleDragLock()
        fun onScrollDelta(dyPx: Float)
        fun onBackAction()
        fun onToggleMinimized()
        fun onRepositionBy(dx: Int, dy: Int)
        fun onRepositionFinished()
    }

    private val density = resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val handler = Handler(Looper.getMainLooper())

    private var settings: CursorSettings = CursorSettings()
    private var isDragLocked: Boolean = false

    private val expandedContainer: LinearLayout
    private val topBar: LinearLayout
    private val modeLabel: TextView
    private val minimizeBtn: TextView
    private val padSurface: GlideSurfaceView
    private val scrollStrip: ScrollStripView
    private val actionBar: LinearLayout
    private val dragActionBtn: TextView
    private val edgeHandleView: EdgeHandleView

    private val expandedBg = GradientDrawable()

    init {
        clipChildren = false
        clipToPadding = false

        // --- Expanded Laptop Trackpad ---
        expandedContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = expandedBg
            setPadding(dp(8), dp(6), dp(8), dp(7))
            elevation = dp(10).toFloat()
        }

        // Top drag handle bar
        topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(2), dp(2), dp(5))
        }

        val gripDots = TextView(context).apply {
            text = "⋮⋮"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(Color.parseColor("#94A3B8"))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, dp(6), 0)
        }

        modeLabel = TextView(context).apply {
            text = "OFFSET GLIDE"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setTextColor(Color.parseColor("#CBD5E1"))
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.08f
            layoutParams = LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }

        minimizeBtn = makeTopIconButton("−", "Minimize trackpad") {
            listener.onToggleMinimized()
        }

        topBar.addView(gripDots)
        topBar.addView(modeLabel)
        topBar.addView(minimizeBtn)
        setupTopBarDrag(topBar)

        // Middle row: main glide pad + optional right scroll strip
        val padRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        padSurface = GlideSurfaceView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                0,
                LayoutParams.MATCH_PARENT,
                1f
            )
        }

        scrollStrip = ScrollStripView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                dp(28),
                LayoutParams.MATCH_PARENT
            ).apply {
                marginStart = dp(6)
            }
        }

        padRow.addView(padSurface)
        padRow.addView(scrollStrip)

        // Bottom quick action bar
        actionBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, 0)
        }

        val clickBtn = makeActionPill("CLICK", primary = true) { listener.onTapClick() }
        val holdBtn = makeActionPill("HOLD") { listener.onLongPressClick() }
        dragActionBtn = makeActionPill("DRAG") { listener.onToggleDragLock() }
        val backBtn = makeActionPill("BACK") { listener.onBackAction() }

        actionBar.addView(clickBtn)
        actionBar.addView(makeHorizontalSpacer(5))
        actionBar.addView(holdBtn)
        actionBar.addView(makeHorizontalSpacer(5))
        actionBar.addView(dragActionBtn)
        actionBar.addView(makeHorizontalSpacer(5))
        actionBar.addView(backBtn)

        expandedContainer.addView(topBar)
        expandedContainer.addView(padRow)
        expandedContainer.addView(actionBar)

        // --- Minimized / One-Handed Edge Handle ---
        edgeHandleView = EdgeHandleView(context).apply {
            visibility = GONE
        }

        addView(expandedContainer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(edgeHandleView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        applySettings(settings)
    }

    fun applySettings(newSettings: CursorSettings) {
        settings = newSettings
        val showEdge = newSettings.isPadMinimized || newSettings.mode == CursorMode.EDGE_HANDLE

        expandedContainer.visibility = if (showEdge) GONE else VISIBLE
        edgeHandleView.visibility = if (showEdge) VISIBLE else GONE

        val alphaInt = (newSettings.padOpacity * 255f).toInt().coerceIn(48, 240)
        expandedBg.apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(20).toFloat()
            setColor(Color.argb(alphaInt, 13, 20, 34))
            setStroke(
                dp(1),
                Color.argb((alphaInt + 45).coerceAtMost(215), 91, 155, 255)
            )
        }

        modeLabel.text = when (newSettings.mode) {
            CursorMode.FULL_SCREEN -> "FULL SCREEN"
            CursorMode.FLOATING_PAD -> if (newSettings.followAboveFinger) {
                "PAD +${newSettings.verticalOffsetDp.toInt()}dp"
            } else {
                "TRACKPAD ${"%.1f".format(newSettings.speedMultiplier)}×"
            }
            CursorMode.EDGE_HANDLE -> "EDGE TAB"
        }

        scrollStrip.visibility = if (newSettings.showScrollStrip) VISIBLE else GONE
        actionBar.visibility = if (newSettings.showActionBar) VISIBLE else GONE

        padSurface.updateOpacity(newSettings.padOpacity)
        scrollStrip.updateOpacity(newSettings.padOpacity)
        edgeHandleView.updateAppearance(newSettings.edgeSide, newSettings.padOpacity)
        updateDragButtonStyle()
    }

    fun setDragLocked(locked: Boolean) {
        isDragLocked = locked
        updateDragButtonStyle()
    }

    fun computeTargetWidthPx(): Int {
        val showEdge = settings.isPadMinimized || settings.mode == CursorMode.EDGE_HANDLE
        return if (showEdge) {
            dp(36)
        } else {
            (dp(258) * settings.padScale).toInt().coerceAtLeast(dp(186))
        }
    }

    fun computeTargetHeightPx(): Int {
        val showEdge = settings.isPadMinimized || settings.mode == CursorMode.EDGE_HANDLE
        return if (showEdge) {
            dp(132)
        } else {
            val baseHeight = if (settings.showActionBar) 186 else 148
            (dp(baseHeight) * settings.padScale).toInt().coerceAtLeast(dp(120))
        }
    }

    private fun updateDragButtonStyle() {
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(10).toFloat()
            if (isDragLocked) {
                setColor(Color.argb(225, 245, 158, 11))
                setStroke(dp(1), Color.parseColor("#FDE68A"))
            } else {
                setColor(Color.argb(145, 30, 41, 62))
                setStroke(dp(1), Color.argb(110, 100, 116, 139))
            }
        }
        dragActionBtn.background = bg
        dragActionBtn.setTextColor(if (isDragLocked) Color.parseColor("#0B0F17") else Color.parseColor("#E2E8F0"))
        dragActionBtn.text = if (isDragLocked) "DROP" else "DRAG"
    }

    private fun makeTopIconButton(symbol: String, desc: String, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = symbol
            contentDescription = desc
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#E2E8F0"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(8).toFloat()
                setColor(Color.argb(135, 34, 47, 72))
            }
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(24))
            setOnClickListener { onClick() }
        }
    }

    private fun makeActionPill(label: String, primary: Boolean = false, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.04f
            setTextColor(if (primary) Color.WHITE else Color.parseColor("#E2E8F0"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(10).toFloat()
                if (primary) {
                    setColor(Color.argb(215, 37, 99, 235))
                    setStroke(dp(1), Color.argb(190, 147, 197, 253))
                } else {
                    setColor(Color.argb(145, 30, 41, 62))
                    setStroke(dp(1), Color.argb(110, 100, 116, 139))
                }
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(30), if (primary) 1.25f else 1f)
            setOnClickListener { onClick() }
        }
    }

    private fun makeHorizontalSpacer(widthDp: Int): View {
        return View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(widthDp), 1)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupTopBarDrag(bar: View) {
        var lastX = 0f
        var lastY = 0f
        var dragging = false
        var lastTapTime = 0L

        bar.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = event.rawX
                    lastY = event.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (settings.lockPadPosition) return@setOnTouchListener true
                    val dx = event.rawX - lastX
                    val dy = event.rawY - lastY
                    if (!dragging && hypot(dx, dy) > touchSlop * 0.5f) {
                        dragging = true
                    }
                    if (dragging) {
                        listener.onRepositionBy(dx.toInt(), dy.toInt())
                        lastX = event.rawX
                        lastY = event.rawY
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        listener.onRepositionFinished()
                    } else {
                        val now = System.currentTimeMillis()
                        if (now - lastTapTime < 300L) {
                            listener.onToggleMinimized()
                            lastTapTime = 0L
                        } else {
                            lastTapTime = now
                        }
                    }
                    dragging = false
                    true
                }
                else -> false
            }
        }
    }

    private fun dp(value: Int): Int = (value * density).toInt()

    /**
     * Frosted laptop-style glide surface with micro-dot grid and fingertip glow.
     */
    private inner class GlideSurfaceView(context: Context) : View(context) {
        private var opacity: Float = 0.56f
        private var isActive = false
        private var localTouchX = 0f
        private var localTouchY = 0f
        private var downRawX = 0f
        private var downRawY = 0f
        private var lastRawX = 0f
        private var lastRawY = 0f
        private var lastEventTime = 0L
        private var hasMovedBeyondSlop = false
        private var longPressFired = false

        private val bgRect = RectF()
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f * density
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val touchHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val touchRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * density
        }

        private val longPressRunnable = Runnable {
            if (isActive && !hasMovedBeyondSlop) {
                longPressFired = true
                listener.onLongPressClick()
            }
        }

        fun updateOpacity(newOpacity: Float) {
            opacity = newOpacity
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val radius = 14f * density
            bgRect.set(0.5f * density, 0.5f * density, w - 0.5f * density, h - 0.5f * density)

            val alpha = (opacity * 175f).toInt().coerceIn(32, 210)
            bgPaint.color = Color.argb(alpha, 22, 33, 54)
            canvas.drawRoundRect(bgRect, radius, radius, bgPaint)

            borderPaint.color = if (isActive) {
                Color.argb(200, 52, 211, 153)
            } else {
                Color.argb((alpha + 35).coerceAtMost(160), 100, 128, 175)
            }
            canvas.drawRoundRect(bgRect, radius, radius, borderPaint)

            // Crisp micro-dot coordinate grid
            val step = 18f * density
            dotPaint.color = Color.argb((alpha * 0.55f).toInt().coerceIn(24, 110), 148, 176, 218)
            var y = step
            while (y < h - step * 0.4f) {
                var x = step
                while (x < w - step * 0.4f) {
                    canvas.drawCircle(x, y, 1.1f * density, dotPaint)
                    x += step
                }
                y += step
            }

            if (isActive) {
                touchHaloPaint.color = Color.argb(55, 59, 130, 246)
                canvas.drawCircle(localTouchX, localTouchY, 20f * density, touchHaloPaint)
                touchRingPaint.color = Color.argb(200, 52, 211, 153)
                canvas.drawCircle(localTouchX, localTouchY, 10f * density, touchRingPaint)
            }
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    isActive = true
                    hasMovedBeyondSlop = false
                    longPressFired = false
                    localTouchX = event.x
                    localTouchY = event.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    lastEventTime = event.eventTime
                    listener.onFingerDown(event.rawX, event.rawY)
                    handler.removeCallbacks(longPressRunnable)
                    handler.postDelayed(longPressRunnable, 480L)
                    invalidate()
                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    localTouchX = event.x
                    localTouchY = event.y
                    val totalDist = hypot(event.rawX - downRawX, event.rawY - downRawY)
                    val isFirstDrag = !hasMovedBeyondSlop && totalDist > touchSlop * 0.48f
                    if (isFirstDrag) {
                        hasMovedBeyondSlop = true
                        handler.removeCallbacks(longPressRunnable)
                    }
                    if (hasMovedBeyondSlop) {
                        val dx = event.rawX - lastRawX
                        val dy = event.rawY - lastRawY
                        val dt = (event.eventTime - lastEventTime).coerceAtLeast(1L)
                        listener.onFingerMove(
                            downRawX = downRawX,
                            downRawY = downRawY,
                            curRawX = event.rawX,
                            curRawY = event.rawY,
                            dx = dx,
                            dy = dy,
                            dtMs = dt,
                            isFirstDragStep = isFirstDrag
                        )
                    }
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    lastEventTime = event.eventTime
                    invalidate()
                    return true
                }

                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(longPressRunnable)
                    isActive = false
                    listener.onFingerUp()
                    if (!hasMovedBeyondSlop && !longPressFired) {
                        listener.onTapClick()
                    }
                    invalidate()
                    return true
                }

                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPressRunnable)
                    isActive = false
                    listener.onFingerUp()
                    invalidate()
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }

    /**
     * Sleek vertical scroll slider strip on the right side of the trackpad.
     */
    private inner class ScrollStripView(context: Context) : View(context) {
        private var opacity: Float = 0.56f
        private var lastY: Float = 0f
        private var active: Boolean = false
        private var accumDy: Float = 0f

        private val rect = RectF()
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 2f * density
        }

        fun updateOpacity(newOpacity: Float) {
            opacity = newOpacity
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            rect.set(0f, 0f, w, h)
            val alpha = (opacity * 175f).toInt().coerceIn(36, 210)
            bgPaint.color = if (active) Color.argb(200, 30, 58, 110) else Color.argb(alpha, 20, 30, 48)
            canvas.drawRoundRect(rect, 11f * density, 11f * density, bgPaint)

            linePaint.color = if (active) Color.parseColor("#34D399") else Color.argb(150, 148, 163, 184)
            val cx = w / 2f
            val cy = h / 2f
            // Subtle vertical scroll ribs
            for (offset in -2..2) {
                val y = cy + offset * 7f * density
                canvas.drawLine(cx - 5f * density, y, cx + 5f * density, y, linePaint)
            }
            // Tiny up / down chevron lines
            val topY = 12f * density
            canvas.drawLine(cx - 4f * density, topY + 3f * density, cx, topY, linePaint)
            canvas.drawLine(cx, topY, cx + 4f * density, topY + 3f * density, linePaint)

            val botY = h - 12f * density
            canvas.drawLine(cx - 4f * density, botY - 3f * density, cx, botY, linePaint)
            canvas.drawLine(cx, botY, cx + 4f * density, botY - 3f * density, linePaint)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    active = true
                    lastY = event.rawY
                    accumDy = 0f
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = event.rawY - lastY
                    lastY = event.rawY
                    accumDy += dy
                    val threshold = 24f * density
                    if (abs(accumDy) >= threshold) {
                        listener.onScrollDelta(accumDy)
                        accumDy = 0f
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (abs(accumDy) > 10f * density) {
                        listener.onScrollDelta(accumDy)
                    }
                    active = false
                    accumDy = 0f
                    invalidate()
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }

    /**
     * Compact side-edge trigger handle (Clicky-style one-handed swipe + quick expand).
     * Swipe across it to move the laptop arrow above your finger; tap to click; double-tap to expand full pad.
     */
    private inner class EdgeHandleView(context: Context) : View(context) {
        private var edgeSide: EdgeSide = EdgeSide.RIGHT
        private var opacity: Float = 0.65f
        private var active = false
        private var downRawX = 0f
        private var downRawY = 0f
        private var lastRawX = 0f
        private var lastRawY = 0f
        private var lastTime = 0L
        private var moved = false
        private var lastTapTime = 0L
        private var longPressFired = false

        private val rect = RectF()
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 3.2f * density
        }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * density
        }

        private val singleTapRunnable = Runnable {
            listener.onTapClick()
        }

        private val longPressRunnable = Runnable {
            if (active && !moved) {
                longPressFired = true
                listener.onLongPressClick()
            }
        }

        fun updateAppearance(side: EdgeSide, padOpacity: Float) {
            edgeSide = side
            opacity = padOpacity
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val pad = 3f * density
            rect.set(
                if (edgeSide == EdgeSide.LEFT) -14f * density else pad,
                pad,
                if (edgeSide == EdgeSide.RIGHT) w + 14f * density else w - pad,
                h - pad
            )
            val alpha = ((opacity + 0.18f).coerceAtMost(0.92f) * 255f).toInt()
            bgPaint.color = if (active) Color.argb(235, 22, 42, 82) else Color.argb(alpha, 14, 23, 42)
            canvas.drawRoundRect(rect, 18f * density, 18f * density, bgPaint)

            strokePaint.color = if (active) Color.parseColor("#34D399") else Color.argb(180, 91, 155, 255)
            canvas.drawRoundRect(rect, 18f * density, 18f * density, strokePaint)

            // Glowing vertical indicator bar
            barPaint.color = if (active) Color.parseColor("#34D399") else Color.parseColor("#60A5FA")
            val barX = if (edgeSide == EdgeSide.RIGHT) w * 0.48f else w * 0.52f
            canvas.drawLine(barX, h * 0.28f, barX, h * 0.72f, barPaint)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    active = true
                    moved = false
                    longPressFired = false
                    downRawX = event.rawX
                    downRawY = event.rawY
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    lastTime = event.eventTime
                    listener.onFingerDown(event.rawX, event.rawY)
                    handler.removeCallbacks(longPressRunnable)
                    handler.postDelayed(longPressRunnable, 520L)
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dist = hypot(event.rawX - downRawX, event.rawY - downRawY)
                    val firstDrag = !moved && dist > touchSlop * 0.45f
                    if (firstDrag) {
                        moved = true
                        handler.removeCallbacks(longPressRunnable)
                    }
                    if (moved) {
                        val dx = event.rawX - lastRawX
                        val dy = event.rawY - lastRawY
                        val dt = (event.eventTime - lastTime).coerceAtLeast(1L)
                        listener.onFingerMove(
                            downRawX = downRawX,
                            downRawY = downRawY,
                            curRawX = event.rawX,
                            curRawY = event.rawY,
                            dx = dx,
                            dy = dy,
                            dtMs = dt,
                            isFirstDragStep = firstDrag
                        )
                    }
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    lastTime = event.eventTime
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(longPressRunnable)
                    active = false
                    listener.onFingerUp()
                    if (!moved && !longPressFired) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapTime < 280L) {
                            handler.removeCallbacks(singleTapRunnable)
                            lastTapTime = 0L
                            listener.onToggleMinimized()
                        } else {
                            lastTapTime = now
                            handler.postDelayed(singleTapRunnable, 240L)
                        }
                    }
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPressRunnable)
                    active = false
                    listener.onFingerUp()
                    invalidate()
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }
}
