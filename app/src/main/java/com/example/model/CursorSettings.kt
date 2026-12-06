package com.example.model

enum class CursorMode {
    /** Arrow sits directly above your finger by [CursorSettings.verticalOffsetDp] and glides effortlessly with reach scaling. */
    OFFSET_GLIDE,
    /** Classic laptop touchpad relative physics — lift your finger and the arrow parks right where you left it. */
    LAPTOP_TRACKPAD,
    /** Slim side handle — pull out from left or right edge one-handed to glide and tap anywhere. */
    EDGE_HANDLE
}

enum class CursorStyle(
    val fillArgb: Long,
    val strokeArgb: Long,
    val accentArgb: Long,
    val isPrecisionRing: Boolean = false
) {
    CLASSIC_WHITE(
        fillArgb = 0xFFFFFFFF,
        strokeArgb = 0xFF0F172A,
        accentArgb = 0xFF3B82F6
    ),
    OBSIDIAN_DARK(
        fillArgb = 0xFF0B0F17,
        strokeArgb = 0xFFFFFFFF,
        accentArgb = 0xFF60A5FA
    ),
    VIBRANT_COBALT(
        fillArgb = 0xFF2563EB,
        strokeArgb = 0xFFFFFFFF,
        accentArgb = 0xFF93C5FD
    ),
    NEON_EMERALD(
        fillArgb = 0xFF10B981,
        strokeArgb = 0xFF022C22,
        accentArgb = 0xFF6EE7B7
    ),
    PRECISION_CROSS(
        fillArgb = 0xFFF8FAFC,
        strokeArgb = 0xFF0F172A,
        accentArgb = 0xFF38BDF8,
        isPrecisionRing = true
    ),
    AMBER_GLOW(
        fillArgb = 0xFFF59E0B,
        strokeArgb = 0xFF1C1917,
        accentArgb = 0xFFFDE68A
    )
}

enum class EdgeSide {
    LEFT,
    RIGHT
}

data class CursorSettings(
    val isCursorEnabled: Boolean = false,
    val isPadMinimized: Boolean = false,
    val mode: CursorMode = CursorMode.OFFSET_GLIDE,
    val style: CursorStyle = CursorStyle.CLASSIC_WHITE,
    /** Arrow height in dp (20..72) */
    val cursorSizeDp: Float = 38f,
    /** Vertical distance the arrow tip floats ABOVE the finger in dp (0..220) */
    val verticalOffsetDp: Float = 76f,
    /** Optional horizontal shift in dp (-70..+70) for left/right thumb ergonomics */
    val horizontalOffsetDp: Float = 0f,
    /** Pointer glide speed multiplier (0.8..3.5) */
    val speedMultiplier: Float = 1.9f,
    /** Velocity-based acceleration curve just like a laptop trackpad */
    val accelerationEnabled: Boolean = true,
    /** Subtle dashed connector line between finger ripple and floating arrow tip */
    val showGuideLine: Boolean = true,
    /** Animated ripple ring on cursor clicks */
    val clickRippleEnabled: Boolean = true,
    /** Subtle haptic feedback on tap/hold */
    val hapticEnabled: Boolean = true,
    /** Floating trackpad size scale (0.7..1.3) */
    val padScale: Float = 1.0f,
    /** Floating trackpad background opacity (0.18..0.90) */
    val padOpacity: Float = 0.56f,
    /** Vertical scroll slider strip on the right side of the floating trackpad */
    val showScrollStrip: Boolean = true,
    /** Quick action pills (Click, Hold, Back, Minimize) on bottom of pad */
    val showActionBar: Boolean = true,
    /** Never auto-hide arrow while active — remains visible until manually turned off */
    val keepAlwaysVisible: Boolean = true,
    /** Prevent accidental dragging of the trackpad frame itself */
    val lockPadPosition: Boolean = false,
    /** Which edge hosts the minimized pill / Edge Tab trigger */
    val edgeSide: EdgeSide = EdgeSide.RIGHT,
    /** Saved normalized Y fraction (0.15..0.82) for the edge tab / pad anchor */
    val savedPadXFraction: Float = 0.5f,
    val savedPadYFraction: Float = 0.72f,
    val onboardingDismissed: Boolean = false,
    val darkTheme: Boolean = true
) {
    companion object {
        const val MIN_CURSOR_SIZE_DP = 20f
        const val MAX_CURSOR_SIZE_DP = 72f

        const val MIN_VERTICAL_OFFSET_DP = 0f
        const val MAX_VERTICAL_OFFSET_DP = 220f

        const val MIN_HORIZONTAL_OFFSET_DP = -70f
        const val MAX_HORIZONTAL_OFFSET_DP = 70f

        const val MIN_SPEED = 0.8f
        const val MAX_SPEED = 3.5f

        const val MIN_PAD_SCALE = 0.7f
        const val MAX_PAD_SCALE = 1.3f

        const val MIN_PAD_OPACITY = 0.18f
        const val MAX_PAD_OPACITY = 0.90f
    }
}
