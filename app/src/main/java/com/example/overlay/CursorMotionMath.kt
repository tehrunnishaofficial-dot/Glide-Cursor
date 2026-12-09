package com.example.overlay

import android.graphics.PointF
import com.example.model.CursorMode
import com.example.model.CursorSettings
import kotlin.math.hypot
import kotlin.math.pow

/**
 * Shared physics and vertical-offset calculation used by both the live system overlay
 * and the in-app interactive trackpad playground.
 *
 * Design guarantee: TAPPING never calls [stepCursor], so the arrow strictly moves ONLY
 * when the user slides their finger beyond touch slop.
 */
object CursorMotionMath {

    /**
     * Computes a laptop-style pointer acceleration factor given movement speed in dp/ms.
     * Slow movements stay steady for pinpoint accuracy (e.g. text selection handles);
     * fast flicks glide effortlessly across the entire phone screen.
     */
    fun computeGain(
        dxPx: Float,
        dyPx: Float,
        dtMs: Long,
        density: Float,
        baseSpeed: Float,
        accelerationEnabled: Boolean
    ): Float {
        if (!accelerationEnabled) return baseSpeed
        val safeDt = dtMs.coerceIn(4L, 120L).toFloat()
        val distDp = hypot(dxPx, dyPx) / density.coerceAtLeast(1f)
        val velocityDpPerMs = distDp / safeDt
        val boost = when {
            velocityDpPerMs < 0.18f -> 0.78f + (velocityDpPerMs / 0.18f) * 0.22f
            velocityDpPerMs < 1.2f -> 1.0f + ((velocityDpPerMs - 0.18f) / 1.02f).pow(1.25f) * 0.72f
            else -> 1.72f + ((velocityDpPerMs - 1.2f).coerceAtMost(2.0f) * 0.22f)
        }
        return (baseSpeed * boost).coerceIn(0.45f, 6.0f)
    }

    /**
     * Computes the next clamped cursor tip coordinate for a slide step.
     */
    fun stepCursor(
        mode: CursorMode,
        settings: CursorSettings,
        currentTipX: Float,
        currentTipY: Float,
        downRawX: Float,
        downRawY: Float,
        curRawX: Float,
        curRawY: Float,
        dxPx: Float,
        dyPx: Float,
        dtMs: Long,
        density: Float,
        boundsWidth: Float,
        boundsHeight: Float,
        anchorOffsetOnDragStart: Boolean
    ): PointF {
        val vOffsetPx = settings.verticalOffsetDp * density
        val hOffsetPx = settings.horizontalOffsetDp * density
        val gain = computeGain(
            dxPx = dxPx,
            dyPx = dyPx,
            dtMs = dtMs,
            density = density,
            baseSpeed = settings.speedMultiplier,
            accelerationEnabled = settings.accelerationEnabled
        )

        val shouldSnapAboveFinger = anchorOffsetOnDragStart &&
            (settings.followAboveFinger || mode == CursorMode.EDGE_HANDLE)

        val rawNextX: Float
        val rawNextY: Float
        if (shouldSnapAboveFinger) {
            val totalDx = curRawX - downRawX
            val totalDy = curRawY - downRawY
            rawNextX = downRawX + hOffsetPx + totalDx * settings.speedMultiplier
            rawNextY = downRawY - vOffsetPx + totalDy * settings.speedMultiplier
        } else {
            // True relative laptop trackpad movement: arrow glides strictly by slide delta, never jumps!
            rawNextX = currentTipX + dxPx * gain
            rawNextY = currentTipY + dyPx * gain
        }

        val maxX = (boundsWidth - 2f).coerceAtLeast(1f)
        val maxY = (boundsHeight - 2f).coerceAtLeast(1f)
        return PointF(
            rawNextX.coerceIn(1f, maxX),
            rawNextY.coerceIn(1f, maxY)
        )
    }

    /**
     * Direct-mapping offset calculation used in the live height-offset preview box.
     */
    fun directAboveFinger(
        fingerX: Float,
        fingerY: Float,
        verticalOffsetDp: Float,
        horizontalOffsetDp: Float,
        density: Float,
        boundsWidth: Float,
        boundsHeight: Float
    ): PointF {
        val x = (fingerX + horizontalOffsetDp * density).coerceIn(4f, (boundsWidth - 4f).coerceAtLeast(4f))
        val y = (fingerY - verticalOffsetDp * density).coerceIn(4f, (boundsHeight - 4f).coerceAtLeast(4f))
        return PointF(x, y)
    }
}
