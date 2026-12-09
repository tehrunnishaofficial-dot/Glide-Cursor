package com.example.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.LinearLayout
import android.widget.TextView
import com.example.model.EdgeSide
import kotlin.math.abs

/**
 * Tiny, discreet side-edge toggle pill displayed in Full-Screen Trackpad mode.
 * Gives instant access to Pause/Resume (for fast keyboard typing), Drag Lock, Back, and Turn Off
 * without ever cluttering the screen with a box.
 */
class MiniControlPillView(
    context: Context,
    private val listener: Listener
) : LinearLayout(context) {

    interface Listener {
        fun onTogglePause()
        fun onToggleDragLock()
        fun onBackAction()
        fun onTurnOff()
        fun onOpenAccessibilitySettings()
        fun onExpandedChanged(expanded: Boolean)
        fun onDragVerticallyBy(dy: Int)
        fun onDragVerticallyFinished()
    }

    private val density = resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()

    private var edgeSide: EdgeSide = EdgeSide.RIGHT
    private var isPaused: Boolean = false
    private var isDragLocked: Boolean = false
    private var isExpanded: Boolean = false
    private var isAccessibilityReady: Boolean = true
    private var opacity: Float = 0.56f

    private val handleTab: TextView
    private val menuColumn: LinearLayout
    private val pauseBtn: TextView
    private val dragBtn: TextView
    private val backBtn: TextView
    private val offBtn: TextView
    private val enableAccBtn: TextView

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        clipChildren = false
        clipToPadding = false

        handleTab = TextView(context).apply {
            gravity = Gravity.CENTER
            text = "▮"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            contentDescription = "GlideCursor quick menu"
            layoutParams = LayoutParams(dp(26), dp(58))
        }
        setupHandleTouch(handleTab)

        menuColumn = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(6), dp(6), dp(6), dp(6))
            visibility = GONE
        }

        enableAccBtn = makeMenuPill("ENABLE\nCLICK", Color.parseColor("#D97706"), Color.WHITE) {
            isExpanded = false
            updateLayoutState()
            listener.onOpenAccessibilitySettings()
        }
        pauseBtn = makeMenuPill("PAUSE", Color.parseColor("#1E293B"), Color.WHITE) {
            isExpanded = false
            updateLayoutState()
            listener.onTogglePause()
        }
        dragBtn = makeMenuPill("DRAG", Color.parseColor("#1E293B"), Color.WHITE) {
            isExpanded = false
            updateLayoutState()
            listener.onToggleDragLock()
        }
        backBtn = makeMenuPill("BACK", Color.parseColor("#1E293B"), Color.WHITE) {
            isExpanded = false
            updateLayoutState()
            listener.onBackAction()
        }
        offBtn = makeMenuPill("OFF", Color.parseColor("#B91C1C"), Color.WHITE) {
            isExpanded = false
            updateLayoutState()
            listener.onTurnOff()
        }

        menuColumn.addView(enableAccBtn)
        menuColumn.addView(makeSpacer(5))
        menuColumn.addView(pauseBtn)
        menuColumn.addView(makeSpacer(5))
        menuColumn.addView(dragBtn)
        menuColumn.addView(makeSpacer(5))
        menuColumn.addView(backBtn)
        menuColumn.addView(makeSpacer(5))
        menuColumn.addView(offBtn)

        rebuildOrder()
        updateVisuals()
    }

    fun updateState(
        side: EdgeSide,
        paused: Boolean,
        dragLocked: Boolean,
        accessibilityReady: Boolean,
        padOpacity: Float
    ) {
        val sideChanged = side != edgeSide
        val accChanged = accessibilityReady != isAccessibilityReady
        edgeSide = side
        isPaused = paused
        isDragLocked = dragLocked
        isAccessibilityReady = accessibilityReady
        opacity = padOpacity

        if (!accessibilityReady && accChanged) {
            // Surface the clear prompt pill if Accessibility was disabled
            isExpanded = true
        }
        if (sideChanged) {
            rebuildOrder()
        }
        updateVisuals()
    }

    fun collapseIfExpanded() {
        if (isExpanded) {
            isExpanded = false
            updateLayoutState()
        }
    }

    fun computeTargetWidthPx(): Int {
        return if (isExpanded) dp(104) else dp(26)
    }

    fun computeTargetHeightPx(): Int {
        return if (isExpanded) {
            if (isAccessibilityReady) dp(164) else dp(196)
        } else {
            dp(58)
        }
    }

    private fun rebuildOrder() {
        removeAllViews()
        if (edgeSide == EdgeSide.LEFT) {
            addView(handleTab)
            addView(menuColumn)
        } else {
            addView(menuColumn)
            addView(handleTab)
        }
    }

    private fun updateLayoutState() {
        menuColumn.visibility = if (isExpanded) VISIBLE else GONE
        updateVisuals()
        listener.onExpandedChanged(isExpanded)
    }

    private fun updateVisuals() {
        menuColumn.visibility = if (isExpanded) VISIBLE else GONE
        enableAccBtn.visibility = if (isAccessibilityReady) GONE else VISIBLE

        val alpha = ((opacity + 0.14f).coerceIn(0.32f, 0.90f) * 255f).toInt()
        val r = dp(14).toFloat()
        val radii = if (edgeSide == EdgeSide.LEFT) {
            floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
        } else {
            floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
        }

        val accentColor = when {
            !isAccessibilityReady -> Color.parseColor("#F59E0B")
            isDragLocked -> Color.parseColor("#FBBF24")
            isPaused -> Color.parseColor("#94A3B8")
            else -> Color.parseColor("#34D399")
        }

        handleTab.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadii = radii
            setColor(Color.argb(alpha, 12, 19, 34))
            setStroke(dp(1), accentColor)
        }
        handleTab.text = when {
            !isAccessibilityReady -> "!"
            isPaused -> "▶"
            isExpanded -> if (edgeSide == EdgeSide.RIGHT) "›" else "‹"
            else -> "┃"
        }
        handleTab.setTextColor(accentColor)

        menuColumn.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(16).toFloat()
            setColor(Color.argb(232, 11, 16, 28))
            setStroke(dp(1), Color.argb(170, 91, 155, 255))
        }

        pauseBtn.text = if (isPaused) "RESUME" else "PAUSE"
        styleMenuPill(
            pauseBtn,
            bg = if (isPaused) Color.parseColor("#059669") else Color.parseColor("#1E293B"),
            stroke = if (isPaused) Color.parseColor("#6EE7B7") else Color.parseColor("#475569"),
            fg = Color.WHITE
        )

        dragBtn.text = if (isDragLocked) "DROP" else "DRAG"
        styleMenuPill(
            dragBtn,
            bg = if (isDragLocked) Color.parseColor("#F59E0B") else Color.parseColor("#1E293B"),
            stroke = if (isDragLocked) Color.parseColor("#FDE68A") else Color.parseColor("#475569"),
            fg = if (isDragLocked) Color.parseColor("#0B0F17") else Color.WHITE
        )
    }

    private fun makeMenuPill(
        label: String,
        bg: Int,
        fg: Int,
        onClick: () -> Unit
    ): TextView {
        return TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.04f
            layoutParams = LayoutParams(dp(64), dp(32))
            styleMenuPill(this, bg, Color.argb(140, 148, 163, 184), fg)
            setOnClickListener { onClick() }
        }
    }

    private fun styleMenuPill(view: TextView, bg: Int, stroke: Int, fg: Int) {
        view.setTextColor(fg)
        view.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(10).toFloat()
            setColor(bg)
            setStroke(dp(1), stroke)
        }
    }

    private fun makeSpacer(heightDp: Int): View {
        return View(context).apply {
            layoutParams = LayoutParams(1, dp(heightDp))
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupHandleTouch(tab: View) {
        var lastY = 0f
        var downY = 0f
        var dragging = false
        var lastTapTime = 0L

        tab.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downY = event.rawY
                    lastY = event.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = event.rawY - lastY
                    if (!dragging && abs(event.rawY - downY) > touchSlop * 0.7f) {
                        dragging = true
                    }
                    if (dragging) {
                        listener.onDragVerticallyBy(dy.toInt())
                        lastY = event.rawY
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        listener.onDragVerticallyFinished()
                    } else {
                        val now = System.currentTimeMillis()
                        if (now - lastTapTime < 280L) {
                            // Quick double-tap toggles Pause/Resume directly
                            lastTapTime = 0L
                            isExpanded = false
                            updateLayoutState()
                            listener.onTogglePause()
                        } else {
                            lastTapTime = now
                            isExpanded = !isExpanded
                            updateLayoutState()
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
}
