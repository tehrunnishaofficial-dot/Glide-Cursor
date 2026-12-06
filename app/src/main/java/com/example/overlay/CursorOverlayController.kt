package com.example.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import com.example.R
import com.example.data.CursorCommand
import com.example.data.CursorPreferencesRepository
import com.example.data.CursorRuntimeState
import com.example.model.CursorMode
import com.example.model.CursorSettings
import com.example.model.EdgeSide
import com.example.service.CursorAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Coordinates the full-screen pass-through [CursorArrowOverlayView] and the interactive
 * [TouchpadOverlayView] on the device [WindowManager].
 * Uses [WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY] when hosted by
 * [CursorAccessibilityService] (appears even over system UI & keyboards), or falls back to
 * [WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY] when hosted by the foreground service.
 */
class CursorOverlayController(
    private val context: Context,
    private val useAccessibilityOverlay: Boolean
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val repository = CursorPreferencesRepository.getInstance(context)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var arrowView: CursorArrowOverlayView? = null
    private var touchpadView: TouchpadOverlayView? = null
    private var touchpadParams: WindowManager.LayoutParams? = null
    private var collectJob: Job? = null
    private var commandJob: Job? = null

    private var currentSettings: CursorSettings = repository.settingsFlow.value
    private var tipX: Float = 0f
    private var tipY: Float = 0f
    private var isAttached: Boolean = false
    private var isDragLocked: Boolean = false
    private var dragStartX: Float = 0f
    private var dragStartY: Float = 0f
    private var lastToastTime: Long = 0L
    private var lastScrollTime: Long = 0L

    private val density: Float
        get() = context.resources.displayMetrics.density

    private val padRect = Rect()
    private val restoreTouchableRunnable = Runnable { setTouchpadPassThrough(false) }

    fun attach() {
        if (isAttached) return
        val (screenW, screenH) = getScreenSize()
        currentSettings = repository.settingsFlow.value
        tipX = screenW * 0.5f
        tipY = (screenH * 0.42f).coerceAtLeast(80f * density)

        val windowType = resolveWindowType()

        // 1. Full-screen pass-through arrow layer
        val arrow = CursorArrowOverlayView(context).apply {
            applySettings(currentSettings)
            updateCursorPosition(tipX, tipY)
        }
        val arrowParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        // 2. Interactive floating trackpad / edge handle layer
        val pad = TouchpadOverlayView(context, touchpadListener)
        pad.applySettings(currentSettings)

        val padW = pad.computeTargetWidthPx()
        val padH = pad.computeTargetHeightPx()
        val (initX, initY) = computePadPosition(currentSettings, screenW, screenH, padW, padH)

        val padParams = WindowManager.LayoutParams(
            padW,
            padH,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initX
            y = initY
        }

        val added = runCatching {
            windowManager.addView(pad, padParams)
            windowManager.addView(arrow, arrowParams)
            true
        }.getOrDefault(false)

        if (!added) {
            runCatching { windowManager.removeViewImmediate(pad) }
            runCatching { windowManager.removeViewImmediate(arrow) }
            return
        }

        touchpadView = pad
        touchpadParams = padParams
        arrowView = arrow
        isAttached = true
        CursorRuntimeState.setOverlayActive(true)
        CursorRuntimeState.setUsingAccessibilityOverlay(useAccessibilityOverlay)

        collectJob = scope.launch {
            repository.settingsFlow.collect { updated ->
                onSettingsChanged(updated)
            }
        }

        commandJob = scope.launch {
            CursorRuntimeState.commands.collect { command ->
                when (command) {
                    CursorCommand.CenterArrow -> centerArrow()
                    CursorCommand.TogglePadMinimized -> togglePadMinimized()
                    CursorCommand.PulsePreviewClick -> arrowView?.triggerClickRipple(tipX, tipY)
                }
            }
        }
    }

    fun detach() {
        mainHandler.removeCallbacks(restoreTouchableRunnable)
        collectJob?.cancel()
        commandJob?.cancel()
        collectJob = null
        commandJob = null

        arrowView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        touchpadView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        arrowView = null
        touchpadView = null
        touchpadParams = null

        if (isAttached) {
            isAttached = false
            CursorRuntimeState.setOverlayActive(false)
            CursorRuntimeState.setUsingAccessibilityOverlay(false)
        }
    }

    fun destroy() {
        detach()
        scope.cancel()
    }

    fun onConfigurationChanged() {
        if (!isAttached) return
        val (screenW, screenH) = getScreenSize()
        tipX = tipX.coerceIn(4f, (screenW - 4).toFloat())
        tipY = tipY.coerceIn(4f, (screenH - 4).toFloat())
        arrowView?.updateCursorPosition(tipX, tipY)
        updatePadLayout(currentSettings)
    }

    private fun onSettingsChanged(updated: CursorSettings) {
        val layoutDirty = updated.isPadMinimized != currentSettings.isPadMinimized ||
            updated.mode != currentSettings.mode ||
            updated.padScale != currentSettings.padScale ||
            updated.showActionBar != currentSettings.showActionBar ||
            updated.edgeSide != currentSettings.edgeSide

        currentSettings = updated
        arrowView?.applySettings(updated)
        touchpadView?.applySettings(updated)

        if (layoutDirty) {
            updatePadLayout(updated)
        }
    }

    private fun updatePadLayout(settings: CursorSettings) {
        val pad = touchpadView ?: return
        val params = touchpadParams ?: return
        val (screenW, screenH) = getScreenSize()
        val newW = pad.computeTargetWidthPx()
        val newH = pad.computeTargetHeightPx()
        val (newX, newY) = computePadPosition(settings, screenW, screenH, newW, newH)
        params.width = newW
        params.height = newH
        params.x = newX
        params.y = newY
        runCatching { windowManager.updateViewLayout(pad, params) }
    }

    private fun computePadPosition(
        settings: CursorSettings,
        screenW: Int,
        screenH: Int,
        padW: Int,
        padH: Int
    ): Pair<Int, Int> {
        val isEdge = settings.isPadMinimized || settings.mode == CursorMode.EDGE_HANDLE
        val marginY = (36f * density).toInt()
        val maxY = (screenH - padH - marginY).coerceAtLeast(marginY)
        val y = (settings.savedPadYFraction * (screenH - padH)).toInt().coerceIn(marginY, maxY)

        val x = if (isEdge) {
            if (settings.edgeSide == EdgeSide.LEFT) 0 else (screenW - padW).coerceAtLeast(0)
        } else {
            val maxX = (screenW - padW).coerceAtLeast(0)
            (settings.savedPadXFraction * maxX).toInt().coerceIn(0, maxX)
        }
        return x to y
    }

    private fun centerArrow() {
        val (screenW, screenH) = getScreenSize()
        tipX = screenW * 0.5f
        tipY = (screenH * 0.42f - currentSettings.verticalOffsetDp * density * 0.25f)
            .coerceIn(60f * density, screenH * 0.65f)
        arrowView?.updateCursorPosition(tipX, tipY)
        arrowView?.triggerClickRipple(tipX, tipY)
    }

    private fun togglePadMinimized() {
        repository.update { cur ->
            if (cur.mode == CursorMode.EDGE_HANDLE) {
                cur.copy(mode = CursorMode.OFFSET_GLIDE, isPadMinimized = false)
            } else {
                cur.copy(isPadMinimized = !cur.isPadMinimized)
            }
        }
    }

    private val touchpadListener = object : TouchpadOverlayView.Listener {
        override fun onFingerDown(rawX: Float, rawY: Float) {
            arrowView?.updateFingerState(true, rawX, rawY)
        }

        override fun onFingerMove(
            downRawX: Float,
            downRawY: Float,
            curRawX: Float,
            curRawY: Float,
            dx: Float,
            dy: Float,
            dtMs: Long,
            isFirstDragStep: Boolean
        ) {
            val (screenW, screenH) = getScreenSize()
            val next = CursorMotionMath.stepCursor(
                mode = currentSettings.mode,
                settings = currentSettings,
                currentTipX = tipX,
                currentTipY = tipY,
                downRawX = downRawX,
                downRawY = downRawY,
                curRawX = curRawX,
                curRawY = curRawY,
                dxPx = dx,
                dyPx = dy,
                dtMs = dtMs,
                density = density,
                boundsWidth = screenW.toFloat(),
                boundsHeight = screenH.toFloat(),
                anchorOffsetOnDragStart = isFirstDragStep &&
                    currentSettings.mode != CursorMode.LAPTOP_TRACKPAD &&
                    !isDragLocked
            )
            tipX = next.x
            tipY = next.y
            arrowView?.updateCursorPosition(tipX, tipY)
            arrowView?.updateFingerState(true, curRawX, curRawY)
        }

        override fun onFingerUp() {
            arrowView?.updateFingerState(false, 0f, 0f)
        }

        override fun onTapClick() {
            performClickAtTip(longPress = false)
        }

        override fun onLongPressClick() {
            performClickAtTip(longPress = true)
        }

        override fun onToggleDragLock() {
            val service = CursorAccessibilityService.instance
            if (service == null) {
                notifyAccessibilityMissing()
                return
            }
            if (!isDragLocked) {
                isDragLocked = true
                dragStartX = tipX
                dragStartY = tipY
                arrowView?.setDragLocked(true)
                touchpadView?.setDragLocked(true)
                performHaptic(18L)
            } else {
                isDragLocked = false
                arrowView?.setDragLocked(false)
                touchpadView?.setDragLocked(false)
                val endX = tipX
                val endY = tipY
                performHaptic(14L)
                withPassThroughIfNeeded(dragStartX, dragStartY, endX, endY) { onDone ->
                    arrowView?.triggerClickRipple(endX, endY)
                    service.dispatchSwipe(dragStartX, dragStartY, endX, endY, 320L, onDone)
                }
            }
        }

        override fun onScrollDelta(dyPx: Float) {
            val now = System.currentTimeMillis()
            if (now - lastScrollTime < 140L) return
            lastScrollTime = now

            val service = CursorAccessibilityService.instance
            if (service == null) {
                notifyAccessibilityMissing()
                return
            }
            val (_, screenH) = getScreenSize()
            val startX = tipX
            val startY = tipY.coerceIn(screenH * 0.18f, screenH * 0.82f)
            // Dragging down on the scroll strip scrolls content upward (laptop natural scroll feel)
            val strokeLen = (dyPx * 3.4f).coerceIn(-340f * density, 340f * density)
            val endY = (startY - strokeLen).coerceIn(40f * density, screenH - 40f * density)
            withPassThroughIfNeeded(startX, startY, startX, endY) { onDone ->
                service.dispatchSwipe(startX, startY, startX, endY, 130L, onDone)
            }
        }

        override fun onBackAction() {
            val service = CursorAccessibilityService.instance
            if (service == null) {
                notifyAccessibilityMissing()
                return
            }
            performHaptic(12L)
            service.performBackAction()
        }

        override fun onToggleMinimized() {
            performHaptic(10L)
            togglePadMinimized()
        }

        override fun onRepositionBy(dx: Int, dy: Int) {
            val pad = touchpadView ?: return
            val params = touchpadParams ?: return
            val (screenW, screenH) = getScreenSize()
            val maxX = (screenW - params.width).coerceAtLeast(0)
            val maxY = (screenH - params.height - (16f * density).toInt()).coerceAtLeast(0)
            params.x = (params.x + dx).coerceIn(0, maxX)
            params.y = (params.y + dy).coerceIn((24f * density).toInt(), maxY)
            runCatching { windowManager.updateViewLayout(pad, params) }
        }

        override fun onRepositionFinished() {
            val params = touchpadParams ?: return
            val (screenW, screenH) = getScreenSize()
            val maxX = (screenW - params.width).coerceAtLeast(1)
            val maxY = (screenH - params.height).coerceAtLeast(1)
            val xFrac = (params.x.toFloat() / maxX).coerceIn(0f, 1f)
            val yFrac = (params.y.toFloat() / maxY).coerceIn(0.1f, 0.92f)
            repository.update { it.copy(savedPadXFraction = xFrac, savedPadYFraction = yFrac) }
        }
    }

    private fun performClickAtTip(longPress: Boolean) {
        val x = tipX
        val y = tipY
        arrowView?.triggerClickRipple(x, y, isLongPress = longPress)
        performHaptic(if (longPress) 28L else 12L)

        val service = CursorAccessibilityService.instance
        if (service == null) {
            notifyAccessibilityMissing()
            return
        }

        withPassThroughIfNeeded(x, y, x, y) { onDone ->
            if (longPress) {
                service.dispatchLongPress(x, y, onDone)
            } else {
                service.dispatchTap(x, y, onDone)
            }
        }
    }

    /**
     * If the target click/gesture overlaps our own floating touchpad window, temporarily makes
     * the touchpad non-touchable so Android routes the Accessibility gesture strictly to the
     * underlying app pixel at the arrow tip.
     */
    private fun withPassThroughIfNeeded(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        action: (onDone: () -> Unit) -> Unit
    ) {
        val pad = touchpadView
        val needsPassThrough = if (pad != null && isAttached) {
            val loc = IntArray(2)
            pad.getLocationOnScreen(loc)
            padRect.set(loc[0], loc[1], loc[0] + pad.width, loc[1] + pad.height)
            padRect.contains(x1.toInt(), y1.toInt()) || padRect.contains(x2.toInt(), y2.toInt())
        } else {
            false
        }

        if (!needsPassThrough) {
            action {}
            return
        }

        setTouchpadPassThrough(true)
        mainHandler.removeCallbacks(restoreTouchableRunnable)
        mainHandler.postDelayed(restoreTouchableRunnable, 950L)

        mainHandler.postDelayed({
            action {
                mainHandler.removeCallbacks(restoreTouchableRunnable)
                mainHandler.post { setTouchpadPassThrough(false) }
            }
        }, 28L)
    }

    private fun setTouchpadPassThrough(passThrough: Boolean) {
        val pad = touchpadView ?: return
        val params = touchpadParams ?: return
        if (!isAttached) return

        val oldFlags = params.flags
        params.flags = if (passThrough) {
            oldFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else {
            oldFlags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        }
        if (params.flags != oldFlags) {
            runCatching { windowManager.updateViewLayout(pad, params) }
        }
    }

    private fun notifyAccessibilityMissing() {
        val now = System.currentTimeMillis()
        if (now - lastToastTime > 3000L) {
            lastToastTime = now
            Toast.makeText(
                context,
                context.getString(R.string.accessibility_missing_toast),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    @Suppress("DEPRECATION")
    private fun performHaptic(durationMs: Long) {
        if (!currentSettings.hapticEnabled) return
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                vibrator.vibrate(durationMs)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveWindowType(): Int {
        return when {
            useAccessibilityOverlay -> WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ->
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else -> WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    @Suppress("DEPRECATION")
    private fun getScreenSize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width().coerceAtLeast(320) to bounds.height().coerceAtLeast(480)
        } else {
            val metrics = DisplayMetrics()
            windowManager.defaultDisplay.getRealMetrics(metrics)
            metrics.widthPixels.coerceAtLeast(320) to metrics.heightPixels.coerceAtLeast(480)
        }
    }
}
