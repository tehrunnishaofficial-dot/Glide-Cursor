package com.example.model

enum class CursorMode {
    /**
     * Invisible full-screen laptop trackpad — slide ANYWHERE on screen to glide the arrow,
     * tap anywhere to click at the arrow tip without moving it, hold & release to long-press/select text,
     * hold & slide to drag, and slide with 2 fingers to scroll.
     */
    FULL_SCREEN,
    /**
     * Classic small floating translucent trackpad box with quick action buttons and side scroll strip.
     */
    FLOATING_PAD,
    /**
     * Slim side handle — pull out from left or right edge one-handed to glide and tap anywhere.
     */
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
    /** When true in FULL_SCREEN mode, normal finger touch passes straight through (for fast typing). */
    val isTouchPaused: Boolean = false,
    val isPadMinimized: Boolean = false,
    val mode: CursorMode = CursorMode.FULL_SCREEN,
    /**
     * When true, starting a slide repositions the arrow directly above your finger by [verticalOffsetDp]
     * (tapping STILL never moves the arrow!). When false (default), pure laptop relative glide keeps
     * the arrow strictly where you left it until you slide.
     */
    val followAboveFinger: Boolean = false,
    val style: CursorStyle = CursorStyle.CLASSIC_WHITE,
    /** Arrow height in dp (20..72) */
    val cursorSizeDp: Float = 38f,
    /** Vertical distance the arrow tip sits ABOVE the finger in dp (0..220) */
    val verticalOffsetDp: Float = 76f,
    /** Optional horizontal shift in dp (-70..+70) for left/right thumb ergonomics */
    val horizontalOffsetDp: Float = 0f,
    /** Pointer glide speed multiplier (0.8..3.5) */
    val speedMultiplier: Float = 1.6f,
    /** Velocity-based acceleration curve just like a laptop trackpad */
    val accelerationEnabled: Boolean = true,
    /** Subtle dashed connector line between fingertip and floating arrow tip */
    val showGuideLine: Boolean = false,
    /** Animated ripple ring on cursor clicks */
    val clickRippleEnabled: Boolean = true,
    /** Subtle haptic feedback on tap/hold */
    val hapticEnabled: Boolean = true,
    /** Floating trackpad size scale (0.7..1.3) */
    val padScale: Float = 1.0f,
    /** Floating trackpad / mini-pill opacity (0.18..0.90) */
    val padOpacity: Float = 0.56f,
    /** Vertical scroll slider strip on the right side of the floating trackpad */
    val showScrollStrip: Boolean = true,
    /** Quick action pills (Click, Hold, Back, Minimize) on bottom of floating pad */
    val showActionBar: Boolean = true,
    /** Never auto-hide arrow while active — remains visible until manually turned off */
    val keepAlwaysVisible: Boolean = true,
    /** Prevent accidental dragging of the trackpad frame itself */
    val lockPadPosition: Boolean = false,
    /** Which edge hosts the tiny quick-toggle pill / Edge Tab trigger */
    val edgeSide: EdgeSide = EdgeSide.RIGHT,
    /** Saved normalized positions for pad / edge pill */
    val savedPadXFraction: Float = 0.5f,
    val savedPadYFraction: Float = 0.72f,
    val savedPillYFraction: Float = 0.45f,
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
