package com.example.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Completely invisible full-screen laptop trackpad overlay (`MATCH_PARENT x MATCH_PARENT`).
 *
 * Gesture grammar (zero arrow jump on tap, zero gesture cancellation by physical fingers):
 *  - 1-finger quick tap anywhere       -> Instant click at the arrow tip (arrow NEVER moves)
 *  - 1-finger slide anywhere           -> Smoothly glides the arrow across the screen
 *  - 1-finger hold (420ms) + release   -> Long-press at arrow tip (select text in Notes, menus)
 *  - 1-finger hold (420ms) + slide     -> Live drag stroke (selection handles, sliders, swipe)
 *  - 2-finger slide anywhere           -> Laptop-style smooth scrolling up/down/left/right
 */
class FullScreenTouchOverlayView(
    context: Context,
    private val listener: Listener
) : View(context) {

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
        fun onHoldArmed()
        fun onLongPressRelease()
        fun onHoldDragStarted()
        fun onHoldDragRelease()
        fun onTwoFingerScrollPreview(totalDx: Float, totalDy: Float)
        fun onTwoFingerScrollCommit(totalDx: Float, totalDy: Float)
        fun onGestureCancelled()
    }

    private val handler = Handler(Looper.getMainLooper())
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val tapSlop = (touchSlop * 0.9f).coerceAtLeast(10f)
    private val slideStartSlop = (touchSlop * 0.48f).coerceAtLeast(6f)

    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var isActive = false
    private var hasMoved = false
    private var holdArmed = false
    private var holdDragging = false

    // Two-finger scroll state
    private var isTwoFingerMode = false
    private var twoFingerStartX = 0f
    private var twoFingerStartY = 0f
    private var twoFingerTotalDx = 0f
    private var twoFingerTotalDy = 0f

    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var lastEventTime = 0L

    private val holdArmRunnable = Runnable {
        if (isActive && !hasMoved && !isTwoFingerMode) {
            holdArmed = true
            listener.onHoldArmed()
        }
    }

    init {
        setBackgroundColor(Color.TRANSPARENT)
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun resetState() {
        handler.removeCallbacks(holdArmRunnable)
        activePointerId = MotionEvent.INVALID_POINTER_ID
        isActive = false
        hasMoved = false
        holdArmed = false
        holdDragging = false
        isTwoFingerMode = false
        twoFingerTotalDx = 0f
        twoFingerTotalDy = 0f
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                resetState()
                activePointerId = event.getPointerId(0)
                isActive = true
                downRawX = event.rawX
                downRawY = event.rawY
                lastRawX = event.rawX
                lastRawY = event.rawY
                lastEventTime = event.eventTime

                listener.onFingerDown(event.rawX, event.rawY)
                handler.postDelayed(holdArmRunnable, HOLD_ARM_MS)
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                if (!isActive) return true
                if (event.pointerCount >= 2 && !holdDragging) {
                    handler.removeCallbacks(holdArmRunnable)
                    holdArmed = false
                    isTwoFingerMode = true
                    val (mx, my) = computeMidpoint(event)
                    twoFingerStartX = mx
                    twoFingerStartY = my
                    twoFingerTotalDx = 0f
                    twoFingerTotalDy = 0f
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!isActive) return true

                if (isTwoFingerMode) {
                    if (event.pointerCount >= 2) {
                        val (mx, my) = computeMidpoint(event)
                        twoFingerTotalDx = mx - twoFingerStartX
                        twoFingerTotalDy = my - twoFingerStartY
                        listener.onTwoFingerScrollPreview(twoFingerTotalDx, twoFingerTotalDy)
                    }
                    return true
                }

                val idx = event.findPointerIndex(activePointerId)
                if (idx < 0) return true
                // Compute raw delta safely across pointer indices
                val curRawX = if (idx == 0) event.rawX else event.getX(idx) + (event.rawX - event.x)
                val curRawY = if (idx == 0) event.rawY else event.getY(idx) + (event.rawY - event.y)
                val totalDist = hypot(curRawX - downRawX, curRawY - downRawY)

                if (holdArmed) {
                    if (!holdDragging && totalDist > slideStartSlop) {
                        holdDragging = true
                        hasMoved = true
                        listener.onHoldDragStarted()
                    }
                    if (holdDragging) {
                        val dx = curRawX - lastRawX
                        val dy = curRawY - lastRawY
                        val dt = (event.eventTime - lastEventTime).coerceAtLeast(1L)
                        listener.onFingerMove(
                            downRawX = downRawX,
                            downRawY = downRawY,
                            curRawX = curRawX,
                            curRawY = curRawY,
                            dx = dx,
                            dy = dy,
                            dtMs = dt,
                            isFirstDragStep = false
                        )
                    }
                    lastRawX = curRawX
                    lastRawY = curRawY
                    lastEventTime = event.eventTime
                    return true
                }

                val isFirstDrag = !hasMoved && totalDist > slideStartSlop
                if (isFirstDrag) {
                    hasMoved = true
                    handler.removeCallbacks(holdArmRunnable)
                }
                if (hasMoved) {
                    val dx = curRawX - lastRawX
                    val dy = curRawY - lastRawY
                    val dt = (event.eventTime - lastEventTime).coerceAtLeast(1L)
                    listener.onFingerMove(
                        downRawX = downRawX,
                        downRawY = downRawY,
                        curRawX = curRawX,
                        curRawY = curRawY,
                        dx = dx,
                        dy = dy,
                        dtMs = dt,
                        isFirstDragStep = isFirstDrag
                    )
                }
                lastRawX = curRawX
                lastRawY = curRawY
                lastEventTime = event.eventTime
                return true
            }

            MotionEvent.ACTION_POINTER_UP -> {
                if (isTwoFingerMode) {
                    // Wait until all fingers leave the screen before committing the scroll stroke
                    return true
                }
                val liftedIndex = event.actionIndex
                val liftedId = event.getPointerId(liftedIndex)
                if (liftedId == activePointerId && event.pointerCount > 1) {
                    val newIdx = if (liftedIndex == 0) 1 else 0
                    activePointerId = event.getPointerId(newIdx)
                    lastRawX = event.getX(newIdx) + (event.rawX - event.x)
                    lastRawY = event.getY(newIdx) + (event.rawY - event.y)
                    lastEventTime = event.eventTime
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(holdArmRunnable)
                val wasTwoFinger = isTwoFingerMode
                val scrollDx = twoFingerTotalDx
                val scrollDy = twoFingerTotalDy
                val wasHoldArmed = holdArmed
                val wasHoldDragging = holdDragging
                val wasMoved = hasMoved
                val finalDist = hypot(event.rawX - downRawX, event.rawY - downRawY)

                resetState()
                listener.onFingerUp()

                when {
                    wasTwoFinger -> {
                        if (abs(scrollDx) > touchSlop || abs(scrollDy) > touchSlop) {
                            listener.onTwoFingerScrollCommit(scrollDx, scrollDy)
                        } else {
                            listener.onGestureCancelled()
                        }
                    }

                    wasHoldDragging -> {
                        listener.onHoldDragRelease()
                    }

                    wasHoldArmed -> {
                        listener.onLongPressRelease()
                    }

                    !wasMoved && finalDist <= tapSlop -> {
                        // Crisp single-tap click strictly at arrow tip — arrow NEVER moved!
                        listener.onTapClick()
                    }
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                resetState()
                listener.onFingerUp()
                listener.onGestureCancelled()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun computeMidpoint(event: MotionEvent): Pair<Float, Float> {
        val x = (event.getX(0) + event.getX(1)) * 0.5f
        val y = (event.getY(0) + event.getY(1)) * 0.5f
        return x to y
    }

    companion object {
        private const val HOLD_ARM_MS = 400L
    }
}
