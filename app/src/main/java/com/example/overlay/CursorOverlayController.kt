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
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import com.example.R
import com.example.data.CursorCommand
import com.example.data.CursorPreferencesRepository
import com.example.data.CursorRuntimeState
import com.example.data.PermissionChecker
import com.example.model.CursorMode
import com.example.model.CursorSettings
import com.example.model.EdgeSide
import com.example.service.CursorAccessibilityService
import com.example.service.CursorForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Coordinates the overlay windows on the device [WindowManager]:
 *  1. [FullScreenTouchOverlayView] — invisible whole-screen laptop trackpad (default [CursorMode.FULL_SCREEN]).
 *  2. [TouchpadOverlayView] — optional compact floating trackpad box ([CursorMode.FLOATING_PAD] / [CursorMode.EDGE_HANDLE]).
 *  3. [MiniControlPillView] — tiny side-edge safety pill for Pause/Resume, Drag Lock, Back, and Turn Off in Full-Screen mode.
 *  4. [CursorArrowOverlayView] — topmost pass-through laptop arrow layer.
 *
 * Safety guarantee: Full-screen touch capture is ONLY activated when [CursorAccessibilityService]
 * is actively connected, so the user can never be locked out of tapping system Settings.
 */
class CursorOverlayController(
    private val context: Context,
    private val useAccessibilityOverlay: Boolean
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val repository = CursorPreferencesRepository.getInstance(context)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var fullScreenView: FullScreenTouchOverlayView? = null
    private var fullScreenParams: WindowManager.LayoutParams? = null

    private var touchpadView: TouchpadOverlayView? = null
    private var touchpadParams: WindowManager.LayoutParams? = null

    private var miniPillView: MiniControlPillView? = null
    private var miniPillParams: WindowManager.LayoutParams? = null

    private var arrowView: CursorArrowOverlayView? = null

    private var collectJob: Job? = null
    private var commandJob: Job? = null
    private var accJob: Job? = null

    private var currentSettings: CursorSettings = repository.settingsFlow.value
    private var tipX: Float = 0f
    private var tipY: Float = 0f
    private var isAttached: Boolean = false
    private var isDispatchingGesture: Boolean = false
    private var isDragLocked: Boolean = false
    private var isHoldDragging: Boolean = false
    private var dragStartX: Float = 0f
    private var dragStartY: Float = 0f
    private var lastToastTime: Long = 0L
    private var lastScrollTime: Long = 0L

    private val density: Float
        get() = context.resources.displayMetrics.density

    private val tempRect = Rect()
    private val restoreTouchableRunnable = Runnable {
        isDispatchingGesture = false
        syncTouchabilityFlags()
    }

    fun attach() {
        if (isAttached) return
        val (screenW, screenH) = getScreenSize()
        currentSettings = repository.settingsFlow.value
        tipX = screenW * 0.5f
        tipY = (screenH * 0.44f - currentSettings.verticalOffsetDp * density * 0.35f)
            .coerceIn(72f * density, screenH * 0.72f)

        val windowType = resolveWindowType()

        // 1. Invisible Full-Screen Trackpad touch layer
        val fsView = FullScreenTouchOverlayView(context, fullScreenListener)
        val fsParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            baseFullScreenFlags(touchable = false),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        // 2. Optional Floating Trackpad Box / Edge Handle
        val pad = TouchpadOverlayView(context, touchpadListener)
        pad.applySettings(currentSettings)
        val padW = pad.computeTargetWidthPx()
        val padH = pad.computeTargetHeightPx()
        val (padX, padY) = computePadPosition(currentSettings, screenW, screenH, padW, padH)
        val padParams = WindowManager.LayoutParams(
            padW,
            padH,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = padX
            y = padY
        }

        // 3. Tiny Side-Edge Mini Control Pill (shown only in FULL_SCREEN mode)
        val pill = MiniControlPillView(context, miniPillListener)
        pill.updateState(
            side = currentSettings.edgeSide,
            paused = currentSettings.isTouchPaused,
            dragLocked = isDragLocked,
            accessibilityReady = isAccessibilityReady(),
            padOpacity = currentSettings.padOpacity
        )
        val pillW = pill.computeTargetWidthPx()
        val pillH = pill.computeTargetHeightPx()
        val (pillX, pillY) = computePillPosition(currentSettings, screenW, screenH, pillW, pillH)
        val pillParams = WindowManager.LayoutParams(
            pillW,
            pillH,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = pillX
            y = pillY
        }

        // 4. Topmost Pass-Through Laptop Arrow layer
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

        val added = runCatching {
            windowManager.addView(fsView, fsParams)
            windowManager.addView(pad, padParams)
            windowManager.addView(pill, pillParams)
            windowManager.addView(arrow, arrowParams)
            true
        }.getOrDefault(false)

        if (!added) {
            runCatching { windowManager.removeViewImmediate(fsView) }
            runCatching { windowManager.removeViewImmediate(pad) }
            runCatching { windowManager.removeViewImmediate(pill) }
            runCatching { windowManager.removeViewImmediate(arrow) }
            return
        }

        fullScreenView = fsView
        fullScreenParams = fsParams
        touchpadView = pad
        touchpadParams = padParams
        miniPillView = pill
        miniPillParams = pillParams
        arrowView = arrow
        isAttached = true

        applyModeVisibilityAndLayout(currentSettings)
        syncTouchabilityFlags()

        CursorRuntimeState.setOverlayActive(true)
        CursorRuntimeState.setUsingAccessibilityOverlay(useAccessibilityOverlay)

        collectJob = scope.launch {
            repository.settingsFlow.collect { updated ->
                onSettingsChanged(updated)
            }
        }

        accJob = scope.launch {
            CursorRuntimeState.isAccessibilityConnected.collect {
                syncPillState()
                syncTouchabilityFlags()
            }
        }

        commandJob = scope.launch {
            CursorRuntimeState.commands.collect { command ->
                when (command) {
                    CursorCommand.CenterArrow -> centerArrow()
                    CursorCommand.TogglePadMinimized -> togglePadMinimized()
                    CursorCommand.ToggleTouchPaused -> toggleTouchPaused()
                    CursorCommand.PulsePreviewClick -> arrowView?.triggerClickRipple(tipX, tipY)
                }
            }
        }
    }

    fun detach() {
        mainHandler.removeCallbacks(restoreTouchableRunnable)
        collectJob?.cancel()
        commandJob?.cancel()
        accJob?.cancel()
        collectJob = null
        commandJob = null
        accJob = null
        isDispatchingGesture = false
        isDragLocked = false
        isHoldDragging = false

        arrowView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        miniPillView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        touchpadView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        fullScreenView?.let { runCatching { windowManager.removeViewImmediate(it) } }

        arrowView = null
        miniPillView = null
        miniPillParams = null
        touchpadView = null
        touchpadParams = null
        fullScreenView = null
        fullScreenParams = null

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
        updatePillLayout(currentSettings)
    }

    private fun isAccessibilityReady(): Boolean = CursorAccessibilityService.instance != null

    private fun onSettingsChanged(updated: CursorSettings) {
        val modeOrLayoutDirty = updated.mode != currentSettings.mode ||
            updated.isPadMinimized != currentSettings.isPadMinimized ||
            updated.padScale != currentSettings.padScale ||
            updated.showActionBar != currentSettings.showActionBar ||
            updated.edgeSide != currentSettings.edgeSide

        val pauseDirty = updated.isTouchPaused != currentSettings.isTouchPaused

        currentSettings = updated
        arrowView?.applySettings(updated)
        arrowView?.setPausedVisual(updated.mode == CursorMode.FULL_SCREEN && updated.isTouchPaused)
        touchpadView?.applySettings(updated)
        syncPillState()

        if (modeOrLayoutDirty) {
            applyModeVisibilityAndLayout(updated)
        }
        if (modeOrLayoutDirty || pauseDirty) {
            syncTouchabilityFlags()
        }
    }

    private fun applyModeVisibilityAndLayout(settings: CursorSettings) {
        val isFullScreen = settings.mode == CursorMode.FULL_SCREEN
        fullScreenView?.visibility = if (isFullScreen) View.VISIBLE else View.GONE
        miniPillView?.visibility = if (isFullScreen) View.VISIBLE else View.GONE
        touchpadView?.visibility = if (isFullScreen) View.GONE else View.VISIBLE
        arrowView?.setPausedVisual(isFullScreen && settings.isTouchPaused)

        if (isFullScreen) {
            updatePillLayout(settings)
        } else {
            updatePadLayout(settings)
        }
    }

    private fun syncPillState() {
        miniPillView?.updateState(
            side = currentSettings.edgeSide,
            paused = currentSettings.isTouchPaused,
            dragLocked = isDragLocked,
            accessibilityReady = isAccessibilityReady(),
            padOpacity = currentSettings.padOpacity
        )
        updatePillLayout(currentSettings)
    }

    private fun syncTouchabilityFlags(
        forcePassThroughPad: Boolean = false,
        forcePassThroughPill: Boolean = false
    ) {
        if (!isAttached) return
        val isFullScreen = currentSettings.mode == CursorMode.FULL_SCREEN

        // Full-screen invisible overlay is touchable ONLY in FULL_SCREEN mode, not paused,
        // not dispatching a gesture, AND AccessibilityService is genuinely connected!
        val shouldCaptureFullScreen = isFullScreen &&
            !currentSettings.isTouchPaused &&
            !isDispatchingGesture &&
            isAccessibilityReady()

        fullScreenView?.let { fs ->
            fullScreenParams?.let { params ->
                val targetFlags = baseFullScreenFlags(touchable = shouldCaptureFullScreen)
                if (params.flags != targetFlags) {
                    params.flags = targetFlags
                    if (!shouldCaptureFullScreen) fs.resetState()
                    runCatching { windowManager.updateViewLayout(fs, params) }
                }
            }
        }

        touchpadView?.let { pad ->
            touchpadParams?.let { params ->
                val makePassThrough = isFullScreen || forcePassThroughPad
                val old = params.flags
                params.flags = if (makePassThrough) {
                    old or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                } else {
                    old and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                }
                if (params.flags != old) {
                    runCatching { windowManager.updateViewLayout(pad, params) }
                }
            }
        }

        miniPillView?.let { pill ->
            miniPillParams?.let { params ->
                val makePassThrough = !isFullScreen || forcePassThroughPill
                val old = params.flags
                params.flags = if (makePassThrough) {
                    old or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                } else {
                    old and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                }
                if (params.flags != old) {
                    runCatching { windowManager.updateViewLayout(pill, params) }
                }
            }
        }
    }

    private fun baseFullScreenFlags(touchable: Boolean): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (!touchable) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        return flags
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

    private fun updatePillLayout(settings: CursorSettings) {
        val pill = miniPillView ?: return
        val params = miniPillParams ?: return
        val (screenW, screenH) = getScreenSize()
        val newW = pill.computeTargetWidthPx()
        val newH = pill.computeTargetHeightPx()
        val (newX, newY) = computePillPosition(settings, screenW, screenH, newW, newH)
        if (params.width != newW || params.height != newH || params.x != newX || params.y != newY) {
            params.width = newW
            params.height = newH
            params.x = newX
            params.y = newY
            runCatching { windowManager.updateViewLayout(pill, params) }
        }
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

    private fun computePillPosition(
        settings: CursorSettings,
        screenW: Int,
        screenH: Int,
        pillW: Int,
        pillH: Int
    ): Pair<Int, Int> {
        val marginY = (44f * density).toInt()
        val maxY = (screenH - pillH - marginY).coerceAtLeast(marginY)
        val y = (settings.savedPillYFraction * (screenH - pillH)).toInt().coerceIn(marginY, maxY)
        val x = if (settings.edgeSide == EdgeSide.LEFT) 0 else (screenW - pillW).coerceAtLeast(0)
        return x to y
    }

    private fun centerArrow() {
        val (screenW, screenH) = getScreenSize()
        tipX = screenW * 0.5f
        tipY = (screenH * 0.44f - currentSettings.verticalOffsetDp * density * 0.3f)
            .coerceIn(60f * density, screenH * 0.68f)
        arrowView?.updateCursorPosition(tipX, tipY)
        arrowView?.triggerClickRipple(tipX, tipY)
    }

    private fun togglePadMinimized() {
        repository.update { cur ->
            if (cur.mode == CursorMode.EDGE_HANDLE) {
                cur.copy(mode = CursorMode.FLOATING_PAD, isPadMinimized = false)
            } else {
                cur.copy(isPadMinimized = !cur.isPadMinimized)
            }
        }
    }

    private fun toggleTouchPaused() {
        clearActiveDragVisuals()
        repository.update { cur -> cur.copy(isTouchPaused = !cur.isTouchPaused) }
        performHaptic(12L)
    }

    private fun clearActiveDragVisuals() {
        isDragLocked = false
        isHoldDragging = false
        arrowView?.setHoldArmed(false, null)
        arrowView?.setDragState(false, badge = null)
        touchpadView?.setDragLocked(false)
        syncPillState()
    }

    private fun handleSlideMove(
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
            anchorOffsetOnDragStart = isFirstDragStep && !isDragLocked && !isHoldDragging
        )
        tipX = next.x
        tipY = next.y
        arrowView?.updateCursorPosition(tipX, tipY)
        arrowView?.updateFingerState(true, curRawX, curRawY)
    }

    // --- Invisible Full-Screen Laptop Trackpad Listener ---
    private val fullScreenListener = object : FullScreenTouchOverlayView.Listener {
        override fun onFingerDown(rawX: Float, rawY: Float) {
            miniPillView?.collapseIfExpanded()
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
            handleSlideMove(downRawX, downRawY, curRawX, curRawY, dx, dy, dtMs, isFirstDragStep)
        }

        override fun onFingerUp() {
            arrowView?.updateFingerState(false, 0f, 0f)
        }

        override fun onTapClick() {
            if (isDragLocked) {
                commitDragLock()
            } else {
                performClickAtTip(longPress = false)
            }
        }

        override fun onHoldArmed() {
            performHaptic(24L)
            arrowView?.setHoldArmed(true, "RELEASE = SELECT")
        }

        override fun onLongPressRelease() {
            arrowView?.setHoldArmed(false, null)
            performClickAtTip(longPress = true)
        }

        override fun onHoldDragStarted() {
            isHoldDragging = true
            dragStartX = tipX
            dragStartY = tipY
            performHaptic(14L)
            arrowView?.setHoldArmed(false, null)
            arrowView?.setDragState(true, dragStartX, dragStartY, "RELEASE = DRAG")
        }

        override fun onHoldDragRelease() {
            val sx = dragStartX
            val sy = dragStartY
            val ex = tipX
            val ey = tipY
            isHoldDragging = false
            arrowView?.setDragState(false, badge = null)
            val service = CursorAccessibilityService.instance
            if (service == null) {
                notifyAccessibilityMissing()
                return
            }
            performHaptic(14L)
            withPassThroughForGesture(sx, sy, ex, ey) { onDone ->
                arrowView?.triggerClickRipple(ex, ey)
                service.dispatchDrag(sx, sy, ex, ey, holdBeforeMoveMs = 0L, dragDurationMs = 380L, onFinished = onDone)
            }
        }

        override fun onTwoFingerScrollPreview(totalDx: Float, totalDy: Float) {
            val label = if (abs(totalDy) >= abs(totalDx)) {
                if (totalDy < 0f) "SCROLL ↓" else "SCROLL ↑"
            } else {
                if (totalDx < 0f) "SCROLL →" else "SCROLL ←"
            }
            arrowView?.setStatusBadge(label)
        }

        override fun onTwoFingerScrollCommit(totalDx: Float, totalDy: Float) {
            arrowView?.setStatusBadge(null)
            val service = CursorAccessibilityService.instance
            if (service == null) {
                notifyAccessibilityMissing()
                return
            }
            val (screenW, screenH) = getScreenSize()
            val startX = tipX.coerceIn(screenW * 0.14f, screenW * 0.86f)
            val startY = tipY.coerceIn(screenH * 0.16f, screenH * 0.84f)
            // Natural finger-drag scroll: dragging 2 fingers up swipes screen up (moves down the page)
            val swipeDx = (totalDx * 1.45f).coerceIn(-screenW * 0.55f, screenW * 0.55f)
            val swipeDy = (totalDy * 1.55f).coerceIn(-screenH * 0.58f, screenH * 0.58f)
            val endX = (startX + swipeDx).coerceIn(24f * density, screenW - 24f * density)
            val endY = (startY + swipeDy).coerceIn(32f * density, screenH - 32f * density)
            withPassThroughForGesture(startX, startY, endX, endY) { onDone ->
                service.dispatchSwipe(startX, startY, endX, endY, 260L, onDone)
            }
        }

        override fun onGestureCancelled() {
            isHoldDragging = false
            arrowView?.setHoldArmed(false, null)
            arrowView?.setStatusBadge(if (isDragLocked) "SLIDE · TAP TO DROP" else null)
        }
    }

    // --- Tiny Edge Safety Pill Listener ---
    private val miniPillListener = object : MiniControlPillView.Listener {
        override fun onTogglePause() {
            toggleTouchPaused()
        }

        override fun onToggleDragLock() {
            toggleDragLock()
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

        override fun onTurnOff() {
            performHaptic(16L)
            CursorForegroundService.stop(context)
        }

        override fun onOpenAccessibilitySettings() {
            PermissionChecker.openAccessibilitySettings(context)
        }

        override fun onExpandedChanged(expanded: Boolean) {
            updatePillLayout(currentSettings)
        }

        override fun onDragVerticallyBy(dy: Int) {
            val pill = miniPillView ?: return
            val params = miniPillParams ?: return
            val (_, screenH) = getScreenSize()
            val minY = (36f * density).toInt()
            val maxY = (screenH - params.height - (28f * density).toInt()).coerceAtLeast(minY)
            params.y = (params.y + dy).coerceIn(minY, maxY)
            runCatching { windowManager.updateViewLayout(pill, params) }
        }

        override fun onDragVerticallyFinished() {
            val params = miniPillParams ?: return
            val (_, screenH) = getScreenSize()
            val maxY = (screenH - params.height).coerceAtLeast(1)
            val frac = (params.y.toFloat() / maxY).coerceIn(0.08f, 0.88f)
            repository.update { it.copy(savedPillYFraction = frac) }
        }
    }

    // --- Optional Floating Trackpad Box / Edge Tab Listener ---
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
            handleSlideMove(downRawX, downRawY, curRawX, curRawY, dx, dy, dtMs, isFirstDragStep)
        }

        override fun onFingerUp() {
            arrowView?.updateFingerState(false, 0f, 0f)
        }

        override fun onTapClick() {
            if (isDragLocked) commitDragLock() else performClickAtTip(longPress = false)
        }

        override fun onLongPressClick() {
            performClickAtTip(longPress = true)
        }

        override fun onToggleDragLock() {
            toggleDragLock()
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
            val strokeLen = (dyPx * 3.4f).coerceIn(-340f * density, 340f * density)
            val endY = (startY - strokeLen).coerceIn(40f * density, screenH - 40f * density)
            withPassThroughForGesture(startX, startY, startX, endY) { onDone ->
                service.dispatchSwipe(startX, startY, startX, endY, 150L, onDone)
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

    private fun toggleDragLock() {
        val service = CursorAccessibilityService.instance
        if (service == null) {
            notifyAccessibilityMissing()
            return
        }
        if (!isDragLocked) {
            isDragLocked = true
            dragStartX = tipX
            dragStartY = tipY
            arrowView?.setDragState(true, dragStartX, dragStartY, "SLIDE · TAP TO DROP")
            touchpadView?.setDragLocked(true)
            syncPillState()
            performHaptic(18L)
        } else {
            commitDragLock()
        }
    }

    private fun commitDragLock() {
        val service = CursorAccessibilityService.instance ?: run {
            clearActiveDragVisuals()
            notifyAccessibilityMissing()
            return
        }
        val sx = dragStartX
        val sy = dragStartY
        val ex = tipX
        val ey = tipY
        clearActiveDragVisuals()
        performHaptic(14L)
        withPassThroughForGesture(sx, sy, ex, ey) { onDone ->
            arrowView?.triggerClickRipple(ex, ey)
            service.dispatchDrag(sx, sy, ex, ey, holdBeforeMoveMs = 0L, dragDurationMs = 380L, onFinished = onDone)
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

        withPassThroughForGesture(x, y, x, y) { onDone ->
            if (longPress) {
                service.dispatchLongPress(x, y, onDone)
            } else {
                service.dispatchTap(x, y, onDone)
            }
        }
    }

    /**
     * Temporarily makes overlapping interactive overlay layers pass-through (`FLAG_NOT_TOUCHABLE`)
     * so Android's InputDispatcher delivers the Accessibility gesture strictly to the underlying app pixel.
     */
    private fun withPassThroughForGesture(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        action: (onDone: () -> Unit) -> Unit
    ) {
        val isFullScreen = currentSettings.mode == CursorMode.FULL_SCREEN
        val padHit = !isFullScreen && viewContainsAny(touchpadView, x1, y1, x2, y2)
        val pillHit = isFullScreen && viewContainsAny(miniPillView, x1, y1, x2, y2)
        val needsPassThrough = isFullScreen || padHit || pillHit

        if (!needsPassThrough) {
            action {}
            return
        }

        isDispatchingGesture = true
        syncTouchabilityFlags(forcePassThroughPad = padHit, forcePassThroughPill = pillHit)

        mainHandler.removeCallbacks(restoreTouchableRunnable)
        mainHandler.postDelayed(restoreTouchableRunnable, 1900L)

        // Allow 38ms for SurfaceFlinger/InputDispatcher to remove our window from hit testing
        mainHandler.postDelayed({
            action {
                mainHandler.removeCallbacks(restoreTouchableRunnable)
                mainHandler.postDelayed(restoreTouchableRunnable, 48L)
            }
        }, 38L)
    }

    private fun viewContainsAny(view: View?, x1: Float, y1: Float, x2: Float, y2: Float): Boolean {
        if (view == null || view.visibility != View.VISIBLE || !isAttached) return false
        val loc = IntArray(2)
        view.getLocationOnScreen(loc)
        tempRect.set(loc[0], loc[1], loc[0] + view.width, loc[1] + view.height)
        return tempRect.contains(x1.toInt(), y1.toInt()) || tempRect.contains(x2.toInt(), y2.toInt())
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
