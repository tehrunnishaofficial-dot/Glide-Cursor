package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CursorMode
import com.example.model.CursorSettings
import com.example.model.CursorStyle
import com.example.model.EdgeSide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException

private val Context.cursorDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "glide_cursor_prefs"
)

/**
 * Process-wide preferences repository backed by Jetpack DataStore.
 * Shared between the Compose UI and the overlay/accessibility services so slider changes
 * take effect immediately on the live floating cursor.
 */
class CursorPreferencesRepository private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private object Keys {
        val IS_CURSOR_ENABLED = booleanPreferencesKey("is_cursor_enabled")
        val IS_TOUCH_PAUSED = booleanPreferencesKey("is_touch_paused")
        val IS_PAD_MINIMIZED = booleanPreferencesKey("is_pad_minimized")
        val MODE = stringPreferencesKey("cursor_mode_v2")
        val FOLLOW_ABOVE_FINGER = booleanPreferencesKey("follow_above_finger")
        val STYLE = stringPreferencesKey("cursor_style")
        val CURSOR_SIZE_DP = floatPreferencesKey("cursor_size_dp")
        val VERTICAL_OFFSET_DP = floatPreferencesKey("vertical_offset_dp")
        val HORIZONTAL_OFFSET_DP = floatPreferencesKey("horizontal_offset_dp")
        val SPEED_MULTIPLIER = floatPreferencesKey("speed_multiplier")
        val ACCELERATION_ENABLED = booleanPreferencesKey("acceleration_enabled")
        val SHOW_GUIDE_LINE = booleanPreferencesKey("show_guide_line")
        val CLICK_RIPPLE_ENABLED = booleanPreferencesKey("click_ripple_enabled")
        val HAPTIC_ENABLED = booleanPreferencesKey("haptic_enabled")
        val PAD_SCALE = floatPreferencesKey("pad_scale")
        val PAD_OPACITY = floatPreferencesKey("pad_opacity")
        val SHOW_SCROLL_STRIP = booleanPreferencesKey("show_scroll_strip")
        val SHOW_ACTION_BAR = booleanPreferencesKey("show_action_bar")
        val KEEP_ALWAYS_VISIBLE = booleanPreferencesKey("keep_always_visible")
        val LOCK_PAD_POSITION = booleanPreferencesKey("lock_pad_position")
        val EDGE_SIDE = stringPreferencesKey("edge_side")
        val SAVED_PAD_X = floatPreferencesKey("saved_pad_x")
        val SAVED_PAD_Y = floatPreferencesKey("saved_pad_y")
        val SAVED_PILL_Y = floatPreferencesKey("saved_pill_y")
        val ONBOARDING_DISMISSED = booleanPreferencesKey("onboarding_dismissed")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
    }

    val settingsFlow: StateFlow<CursorSettings> = appContext.cursorDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs ->
            CursorSettings(
                isCursorEnabled = prefs[Keys.IS_CURSOR_ENABLED] ?: false,
                isTouchPaused = prefs[Keys.IS_TOUCH_PAUSED] ?: false,
                isPadMinimized = prefs[Keys.IS_PAD_MINIMIZED] ?: false,
                mode = prefs[Keys.MODE]?.let { runCatching { CursorMode.valueOf(it) }.getOrNull() }
                    ?: CursorMode.FULL_SCREEN,
                followAboveFinger = prefs[Keys.FOLLOW_ABOVE_FINGER] ?: false,
                style = prefs[Keys.STYLE]?.let { runCatching { CursorStyle.valueOf(it) }.getOrNull() }
                    ?: CursorStyle.CLASSIC_WHITE,
                cursorSizeDp = (prefs[Keys.CURSOR_SIZE_DP] ?: 38f)
                    .coerceIn(CursorSettings.MIN_CURSOR_SIZE_DP, CursorSettings.MAX_CURSOR_SIZE_DP),
                verticalOffsetDp = (prefs[Keys.VERTICAL_OFFSET_DP] ?: 76f)
                    .coerceIn(CursorSettings.MIN_VERTICAL_OFFSET_DP, CursorSettings.MAX_VERTICAL_OFFSET_DP),
                horizontalOffsetDp = (prefs[Keys.HORIZONTAL_OFFSET_DP] ?: 0f)
                    .coerceIn(CursorSettings.MIN_HORIZONTAL_OFFSET_DP, CursorSettings.MAX_HORIZONTAL_OFFSET_DP),
                speedMultiplier = (prefs[Keys.SPEED_MULTIPLIER] ?: 1.6f)
                    .coerceIn(CursorSettings.MIN_SPEED, CursorSettings.MAX_SPEED),
                accelerationEnabled = prefs[Keys.ACCELERATION_ENABLED] ?: true,
                showGuideLine = prefs[Keys.SHOW_GUIDE_LINE] ?: false,
                clickRippleEnabled = prefs[Keys.CLICK_RIPPLE_ENABLED] ?: true,
                hapticEnabled = prefs[Keys.HAPTIC_ENABLED] ?: true,
                padScale = (prefs[Keys.PAD_SCALE] ?: 1.0f)
                    .coerceIn(CursorSettings.MIN_PAD_SCALE, CursorSettings.MAX_PAD_SCALE),
                padOpacity = (prefs[Keys.PAD_OPACITY] ?: 0.56f)
                    .coerceIn(CursorSettings.MIN_PAD_OPACITY, CursorSettings.MAX_PAD_OPACITY),
                showScrollStrip = prefs[Keys.SHOW_SCROLL_STRIP] ?: true,
                showActionBar = prefs[Keys.SHOW_ACTION_BAR] ?: true,
                keepAlwaysVisible = prefs[Keys.KEEP_ALWAYS_VISIBLE] ?: true,
                lockPadPosition = prefs[Keys.LOCK_PAD_POSITION] ?: false,
                edgeSide = prefs[Keys.EDGE_SIDE]?.let { runCatching { EdgeSide.valueOf(it) }.getOrNull() }
                    ?: EdgeSide.RIGHT,
                savedPadXFraction = (prefs[Keys.SAVED_PAD_X] ?: 0.5f).coerceIn(0f, 1f),
                savedPadYFraction = (prefs[Keys.SAVED_PAD_Y] ?: 0.72f).coerceIn(0.1f, 0.92f),
                savedPillYFraction = (prefs[Keys.SAVED_PILL_Y] ?: 0.45f).coerceIn(0.08f, 0.88f),
                onboardingDismissed = prefs[Keys.ONBOARDING_DISMISSED] ?: false,
                darkTheme = prefs[Keys.DARK_THEME] ?: true
            )
        }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = CursorSettings()
        )

    fun update(transform: (CursorSettings) -> CursorSettings) {
        val next = transform(settingsFlow.value)
        scope.launch {
            appContext.cursorDataStore.edit { prefs ->
                prefs[Keys.IS_CURSOR_ENABLED] = next.isCursorEnabled
                prefs[Keys.IS_TOUCH_PAUSED] = next.isTouchPaused
                prefs[Keys.IS_PAD_MINIMIZED] = next.isPadMinimized
                prefs[Keys.MODE] = next.mode.name
                prefs[Keys.FOLLOW_ABOVE_FINGER] = next.followAboveFinger
                prefs[Keys.STYLE] = next.style.name
                prefs[Keys.CURSOR_SIZE_DP] = next.cursorSizeDp
                    .coerceIn(CursorSettings.MIN_CURSOR_SIZE_DP, CursorSettings.MAX_CURSOR_SIZE_DP)
                prefs[Keys.VERTICAL_OFFSET_DP] = next.verticalOffsetDp
                    .coerceIn(CursorSettings.MIN_VERTICAL_OFFSET_DP, CursorSettings.MAX_VERTICAL_OFFSET_DP)
                prefs[Keys.HORIZONTAL_OFFSET_DP] = next.horizontalOffsetDp
                    .coerceIn(CursorSettings.MIN_HORIZONTAL_OFFSET_DP, CursorSettings.MAX_HORIZONTAL_OFFSET_DP)
                prefs[Keys.SPEED_MULTIPLIER] = next.speedMultiplier
                    .coerceIn(CursorSettings.MIN_SPEED, CursorSettings.MAX_SPEED)
                prefs[Keys.ACCELERATION_ENABLED] = next.accelerationEnabled
                prefs[Keys.SHOW_GUIDE_LINE] = next.showGuideLine
                prefs[Keys.CLICK_RIPPLE_ENABLED] = next.clickRippleEnabled
                prefs[Keys.HAPTIC_ENABLED] = next.hapticEnabled
                prefs[Keys.PAD_SCALE] = next.padScale
                    .coerceIn(CursorSettings.MIN_PAD_SCALE, CursorSettings.MAX_PAD_SCALE)
                prefs[Keys.PAD_OPACITY] = next.padOpacity
                    .coerceIn(CursorSettings.MIN_PAD_OPACITY, CursorSettings.MAX_PAD_OPACITY)
                prefs[Keys.SHOW_SCROLL_STRIP] = next.showScrollStrip
                prefs[Keys.SHOW_ACTION_BAR] = next.showActionBar
                prefs[Keys.KEEP_ALWAYS_VISIBLE] = next.keepAlwaysVisible
                prefs[Keys.LOCK_PAD_POSITION] = next.lockPadPosition
                prefs[Keys.EDGE_SIDE] = next.edgeSide.name
                prefs[Keys.SAVED_PAD_X] = next.savedPadXFraction.coerceIn(0f, 1f)
                prefs[Keys.SAVED_PAD_Y] = next.savedPadYFraction.coerceIn(0.1f, 0.92f)
                prefs[Keys.SAVED_PILL_Y] = next.savedPillYFraction.coerceIn(0.08f, 0.88f)
                prefs[Keys.ONBOARDING_DISMISSED] = next.onboardingDismissed
                prefs[Keys.DARK_THEME] = next.darkTheme
            }
        }
    }

    fun resetAppearanceToDefaults() {
        update { current ->
            CursorSettings(
                isCursorEnabled = current.isCursorEnabled,
                isTouchPaused = current.isTouchPaused,
                isPadMinimized = current.isPadMinimized,
                onboardingDismissed = current.onboardingDismissed,
                darkTheme = current.darkTheme
            )
        }
    }

    companion object {
        @Volatile
        private var instance: CursorPreferencesRepository? = null

        fun getInstance(context: Context): CursorPreferencesRepository {
            return instance ?: synchronized(this) {
                instance ?: CursorPreferencesRepository(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }
}
