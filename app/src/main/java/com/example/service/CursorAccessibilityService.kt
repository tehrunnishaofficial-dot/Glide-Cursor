package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import com.example.data.CursorPreferencesRepository
import com.example.data.CursorRuntimeState
import com.example.overlay.CursorOverlayController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Accessibility service that performs real tap, long-press, swipe/scroll, and drag gestures
 * strictly at the user-controlled laptop arrow tip, and hosts the system-wide
 * [android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY] window so the cursor
 * remains reliably above all apps, keyboards, and status bars.
 */
class CursorAccessibilityService : AccessibilityService() {

    private var overlayController: CursorOverlayController? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var settingsJob: Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        CursorRuntimeState.setAccessibilityConnected(true)

        val repo = CursorPreferencesRepository.getInstance(this)
        settingsJob?.cancel()
        settingsJob = serviceScope.launch {
            repo.settingsFlow.collect { settings ->
                if (settings.isCursorEnabled) {
                    ensureOverlayAttached()
                } else {
                    detachOverlay()
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally empty: GlideCursor never reads screen text, notifications, or user content.
    }

    override fun onInterrupt() {
        // No audio/braille feedback streams to interrupt.
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlayController?.onConfigurationChanged()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        serviceScope.cancel()
        super.onDestroy()
    }

    fun ensureOverlayAttached() {
        // Release foreground service's fallback overlay if active so we never show duplicates.
        CursorForegroundService.releaseFallbackOverlay()
        if (overlayController == null) {
            overlayController = CursorOverlayController(
                context = this,
                useAccessibilityOverlay = true
            )
        }
        overlayController?.attach()
    }

    fun detachOverlay() {
        overlayController?.detach()
    }

    fun dispatchTap(x: Float, y: Float, onFinished: () -> Unit = {}) {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 48L)
        dispatchSingleStroke(stroke, onFinished)
    }

    fun dispatchLongPress(x: Float, y: Float, onFinished: () -> Unit = {}) {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 620L)
        dispatchSingleStroke(stroke, onFinished)
    }

    fun dispatchSwipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long,
        onFinished: () -> Unit = {}
    ) {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val safeDuration = durationMs.coerceIn(40L, 1200L)
        val stroke = GestureDescription.StrokeDescription(path, 0L, safeDuration)
        dispatchSingleStroke(stroke, onFinished)
    }

    fun performBackAction() {
        performGlobalAction(GLOBAL_ACTION_BACK)
    }

    private fun dispatchSingleStroke(
        stroke: GestureDescription.StrokeDescription,
        onFinished: () -> Unit
    ) {
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val dispatched = runCatching {
            dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        onFinished()
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        onFinished()
                    }
                },
                null
            )
        }.getOrDefault(false)

        if (!dispatched) {
            onFinished()
        }
    }

    private fun cleanup() {
        settingsJob?.cancel()
        settingsJob = null
        overlayController?.destroy()
        overlayController = null
        if (instance === this) {
            instance = null
        }
        CursorRuntimeState.setAccessibilityConnected(false)
        // If user still wants cursor ON and has SYSTEM_ALERT_WINDOW, restore fallback overlay.
        if (CursorPreferencesRepository.getInstance(this).settingsFlow.value.isCursorEnabled) {
            CursorForegroundService.syncFallbackOverlayIfNeeded()
        }
    }

    companion object {
        @Volatile
        var instance: CursorAccessibilityService? = null
            private set
    }
}
