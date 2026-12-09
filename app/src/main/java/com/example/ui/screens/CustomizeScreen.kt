package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dock
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SmartButton
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CursorSettings
import com.example.model.CursorStyle
import com.example.model.EdgeSide
import com.example.overlay.CursorMotionMath
import com.example.ui.components.PrecisionSliderCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingToggleRow
import com.example.ui.components.SliderPreset
import com.example.ui.components.drawLaptopCursor
import com.example.ui.components.drawOffsetConnector
import com.example.ui.components.drawTrackpadMicroGrid
import com.example.ui.theme.AmberOffset
import com.example.ui.theme.HeroDarkBase
import com.example.ui.theme.HeroTextPrimary
import com.example.ui.theme.HeroTextSecondary
import com.example.ui.theme.MintActive
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.MonoMetricStyle
import kotlinx.coroutines.launch

@Composable
fun CustomizeScreen(
    settings: CursorSettings,
    onSelectStyle: (CursorStyle) -> Unit,
    onCursorSizeChange: (Float) -> Unit,
    onVerticalOffsetChange: (Float) -> Unit,
    onHorizontalOffsetChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onFollowAboveFingerChange: (Boolean) -> Unit,
    onAccelerationChange: (Boolean) -> Unit,
    onGuideLineChange: (Boolean) -> Unit,
    onClickRippleChange: (Boolean) -> Unit,
    onHapticChange: (Boolean) -> Unit,
    onPadScaleChange: (Float) -> Unit,
    onPadOpacityChange: (Float) -> Unit,
    onScrollStripChange: (Boolean) -> Unit,
    onActionBarChange: (Boolean) -> Unit,
    onKeepAlwaysVisibleChange: (Boolean) -> Unit,
    onLockPadPositionChange: (Boolean) -> Unit,
    onEdgeSideChange: (EdgeSide) -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        // Pinned Interactive Live Offset & Size Preview Stage so every slider change is instantly visible!
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.nav_customize),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = "${settings.cursorSizeDp.toInt()}dp · +${settings.verticalOffsetDp.toInt()}dp ↑",
                        style = MonoMetricStyle,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            LiveOffsetPreviewStage(settings = settings)
        }

        // Scrollable controls below pinned preview stage
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Cursor Style Gallery
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.section_cursor_style),
                        icon = Icons.Default.Palette
                    )
                    val styles = CursorStyle.entries
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        styles.chunked(3).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { style ->
                                    StyleSwatchCard(
                                        style = style,
                                        selected = settings.style == style,
                                        onClick = { onSelectStyle(style) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Geometry & Offset Sliders
            item {
                SectionHeader(
                    title = stringResource(R.string.section_pointer_geometry),
                    icon = Icons.Default.Straighten
                )
            }

            item {
                PrecisionSliderCard(
                    title = stringResource(R.string.label_cursor_size),
                    valueText = "${settings.cursorSizeDp.toInt()} dp",
                    value = settings.cursorSizeDp,
                    valueRange = CursorSettings.MIN_CURSOR_SIZE_DP..CursorSettings.MAX_CURSOR_SIZE_DP,
                    onValueChange = onCursorSizeChange,
                    icon = Icons.Default.ZoomOutMap,
                    accentColor = MaterialTheme.colorScheme.primary,
                    sliderTestTag = "custom_cursor_size_slider",
                    presets = listOf(
                        SliderPreset("S · 26", 26f),
                        SliderPreset("M · 38", 38f),
                        SliderPreset("L · 52", 52f),
                        SliderPreset("XL · 66", 66f)
                    )
                )
            }

            item {
                PrecisionSliderCard(
                    title = stringResource(R.string.label_vertical_offset),
                    subtitle = stringResource(R.string.label_vertical_offset_hint),
                    valueText = "+${settings.verticalOffsetDp.toInt()} dp",
                    value = settings.verticalOffsetDp,
                    valueRange = CursorSettings.MIN_VERTICAL_OFFSET_DP..CursorSettings.MAX_VERTICAL_OFFSET_DP,
                    onValueChange = onVerticalOffsetChange,
                    icon = Icons.Default.Height,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    sliderTestTag = "custom_vertical_offset_slider",
                    presets = listOf(
                        SliderPreset("0 dp", 0f),
                        SliderPreset("48 dp", 48f),
                        SliderPreset("76 dp", 76f),
                        SliderPreset("120 dp", 120f),
                        SliderPreset("180 dp", 180f)
                    )
                )
            }

            item {
                val hInt = settings.horizontalOffsetDp.toInt()
                val hLabel = when {
                    hInt > 0 -> "+$hInt dp →"
                    hInt < 0 -> "$hInt dp ←"
                    else -> "0 dp"
                }
                PrecisionSliderCard(
                    title = stringResource(R.string.label_horizontal_offset),
                    subtitle = stringResource(R.string.label_horizontal_offset_hint),
                    valueText = hLabel,
                    value = settings.horizontalOffsetDp,
                    valueRange = CursorSettings.MIN_HORIZONTAL_OFFSET_DP..CursorSettings.MAX_HORIZONTAL_OFFSET_DP,
                    onValueChange = onHorizontalOffsetChange,
                    icon = Icons.Default.SwapHoriz,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    sliderTestTag = "custom_horizontal_offset_slider",
                    presets = listOf(
                        SliderPreset("Left (-32)", -32f),
                        SliderPreset("Center (0)", 0f),
                        SliderPreset("Right (+32)", 32f)
                    )
                )
            }

            item {
                PrecisionSliderCard(
                    title = stringResource(R.string.label_cursor_speed),
                    valueText = "${"%.1f".format(settings.speedMultiplier)}×",
                    value = settings.speedMultiplier,
                    valueRange = CursorSettings.MIN_SPEED..CursorSettings.MAX_SPEED,
                    onValueChange = onSpeedChange,
                    icon = Icons.Default.Speed,
                    accentColor = MaterialTheme.colorScheme.primary,
                    sliderTestTag = "custom_speed_slider",
                    presets = listOf(
                        SliderPreset("1.0×", 1.0f),
                        SliderPreset("1.5×", 1.5f),
                        SliderPreset("1.9×", 1.9f),
                        SliderPreset("2.8×", 2.8f)
                    )
                )
            }

            // Pointer Feel Toggles
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column {
                        SettingToggleRow(
                            title = stringResource(R.string.label_follow_above_finger),
                            subtitle = stringResource(R.string.label_follow_above_finger_desc),
                            checked = settings.followAboveFinger,
                            onCheckedChange = onFollowAboveFingerChange,
                            icon = Icons.Default.Height,
                            testTag = "toggle_follow_above_finger"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        SettingToggleRow(
                            title = stringResource(R.string.label_acceleration),
                            subtitle = stringResource(R.string.label_acceleration_desc),
                            checked = settings.accelerationEnabled,
                            onCheckedChange = onAccelerationChange,
                            icon = Icons.Default.AutoAwesome,
                            testTag = "toggle_acceleration"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        SettingToggleRow(
                            title = stringResource(R.string.label_guide_line),
                            subtitle = stringResource(R.string.label_guide_line_desc),
                            checked = settings.showGuideLine,
                            onCheckedChange = onGuideLineChange,
                            icon = Icons.Default.Timeline,
                            testTag = "toggle_guide_line"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        SettingToggleRow(
                            title = stringResource(R.string.label_click_ripple),
                            subtitle = stringResource(R.string.label_click_ripple_desc),
                            checked = settings.clickRippleEnabled,
                            onCheckedChange = onClickRippleChange,
                            icon = Icons.Default.RadioButtonChecked,
                            testTag = "toggle_click_ripple"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        SettingToggleRow(
                            title = stringResource(R.string.label_haptic_feedback),
                            subtitle = stringResource(R.string.label_haptic_feedback_desc),
                            checked = settings.hapticEnabled,
                            onCheckedChange = onHapticChange,
                            icon = Icons.Default.Vibration,
                            testTag = "toggle_haptic"
                        )
                    }
                }
            }

            // Floating Trackpad Settings
            item {
                SectionHeader(
                    title = stringResource(R.string.section_trackpad_settings),
                    icon = Icons.Default.Dock
                )
            }

            item {
                PrecisionSliderCard(
                    title = stringResource(R.string.label_pad_size),
                    valueText = "${(settings.padScale * 100).toInt()}%",
                    value = settings.padScale,
                    valueRange = CursorSettings.MIN_PAD_SCALE..CursorSettings.MAX_PAD_SCALE,
                    onValueChange = onPadScaleChange,
                    icon = Icons.Default.AspectRatio,
                    sliderTestTag = "custom_pad_size_slider",
                    presets = listOf(
                        SliderPreset("Compact", 0.78f),
                        SliderPreset("Standard", 1.0f),
                        SliderPreset("Wide", 1.24f)
                    )
                )
            }

            item {
                PrecisionSliderCard(
                    title = stringResource(R.string.label_pad_opacity),
                    valueText = "${(settings.padOpacity * 100).toInt()}%",
                    value = settings.padOpacity,
                    valueRange = CursorSettings.MIN_PAD_OPACITY..CursorSettings.MAX_PAD_OPACITY,
                    onValueChange = onPadOpacityChange,
                    icon = Icons.Default.Opacity,
                    sliderTestTag = "custom_pad_opacity_slider",
                    presets = listOf(
                        SliderPreset("Glass 25%", 0.25f),
                        SliderPreset("Mid 56%", 0.56f),
                        SliderPreset("Solid 85%", 0.85f)
                    )
                )
            }

            // Edge Tab Side Selector
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.label_edge_side),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EdgeSideChip(
                                label = stringResource(R.string.side_left),
                                selected = settings.edgeSide == EdgeSide.LEFT,
                                testTag = "edge_side_left",
                                onClick = { onEdgeSideChange(EdgeSide.LEFT) }
                            )
                            EdgeSideChip(
                                label = stringResource(R.string.side_right),
                                selected = settings.edgeSide == EdgeSide.RIGHT,
                                testTag = "edge_side_right",
                                onClick = { onEdgeSideChange(EdgeSide.RIGHT) }
                            )
                        }
                    }
                }
            }

            // Behavior Toggles
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column {
                        SettingToggleRow(
                            title = stringResource(R.string.label_scroll_strip),
                            subtitle = stringResource(R.string.label_scroll_strip_desc),
                            checked = settings.showScrollStrip,
                            onCheckedChange = onScrollStripChange,
                            icon = Icons.Default.SwapVert,
                            testTag = "toggle_scroll_strip"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        SettingToggleRow(
                            title = stringResource(R.string.label_action_bar),
                            subtitle = stringResource(R.string.label_action_bar_desc),
                            checked = settings.showActionBar,
                            onCheckedChange = onActionBarChange,
                            icon = Icons.Default.SmartButton,
                            testTag = "toggle_action_bar"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        SettingToggleRow(
                            title = stringResource(R.string.label_always_visible),
                            subtitle = stringResource(R.string.label_always_visible_desc),
                            checked = settings.keepAlwaysVisible,
                            onCheckedChange = onKeepAlwaysVisibleChange,
                            icon = Icons.Default.Visibility,
                            testTag = "toggle_always_visible"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        SettingToggleRow(
                            title = stringResource(R.string.label_lock_pad),
                            subtitle = stringResource(R.string.label_lock_pad_desc),
                            checked = settings.lockPadPosition,
                            onCheckedChange = onLockPadPositionChange,
                            icon = Icons.Default.Lock,
                            testTag = "toggle_lock_pad"
                        )
                    }
                }
            }

            // Reset Defaults Button
            item {
                OutlinedButton(
                    onClick = onResetDefaults,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("reset_defaults_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.btn_reset_defaults),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }
}

/**
 * Interactive pinned preview box where sliding your finger shows the EXACT arrow size and
 * scaled vertical height offset above your fingertip in real time.
 */
@Composable
private fun LiveOffsetPreviewStage(settings: CursorSettings) {
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    var boxSize by remember { mutableStateOf(IntSize(600, 360)) }
    var fingerPos by remember { mutableStateOf<Offset?>(null) }
    val ripple = remember { Animatable(1f) }
    var rippleCenter by remember { mutableStateOf(Offset.Zero) }

    // Scale vertical offset slightly if needed so full 0..220dp range fits nicely inside 188dp preview
    val effectivePreviewScale = 0.64f

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(188.dp)
            .clip(RoundedCornerShape(24.dp))
            .onSizeChanged { boxSize = it }
            .pointerInput(settings.verticalOffsetDp, settings.horizontalOffsetDp, settings.clickRippleEnabled) {
                detectTapGestures { offset ->
                    fingerPos = offset
                    val tipPt = CursorMotionMath.directAboveFinger(
                        fingerX = offset.x,
                        fingerY = offset.y,
                        verticalOffsetDp = settings.verticalOffsetDp * effectivePreviewScale,
                        horizontalOffsetDp = settings.horizontalOffsetDp * effectivePreviewScale,
                        density = density,
                        boundsWidth = size.width.toFloat(),
                        boundsHeight = size.height.toFloat()
                    )
                    rippleCenter = Offset(tipPt.x, tipPt.y)
                    if (settings.clickRippleEnabled) {
                        scope.launch {
                            ripple.snapTo(0f)
                            ripple.animateTo(1f, tween(300))
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset -> fingerPos = offset },
                    onDragEnd = { },
                    onDragCancel = { },
                    onDrag = { change, _ ->
                        change.consume()
                        fingerPos = Offset(
                            change.position.x.coerceIn(16f, (size.width - 16).toFloat().coerceAtLeast(16f)),
                            change.position.y.coerceIn(24f, (size.height - 16).toFloat().coerceAtLeast(24f))
                        )
                    }
                )
            }
            .testTag("live_offset_preview_stage"),
        shape = RoundedCornerShape(24.dp),
        color = HeroDarkBase,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF182848),
                            HeroDarkBase
                        )
                    )
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawTrackpadMicroGrid(
                    dotColor = Color(0xFF94A3B8).copy(alpha = 0.22f),
                    stepDp = 18f
                )

                val defaultFinger = Offset(size.width * 0.5f, size.height * 0.80f)
                val fPos = fingerPos ?: defaultFinger
                val tipPt = CursorMotionMath.directAboveFinger(
                    fingerX = fPos.x,
                    fingerY = fPos.y,
                    verticalOffsetDp = settings.verticalOffsetDp * effectivePreviewScale,
                    horizontalOffsetDp = settings.horizontalOffsetDp * effectivePreviewScale,
                    density = density,
                    boundsWidth = size.width,
                    boundsHeight = size.height
                )
                val tip = Offset(tipPt.x, tipPt.y)

                if (settings.showGuideLine || settings.verticalOffsetDp > 1f) {
                    drawOffsetConnector(
                        finger = fPos,
                        tip = tip,
                        lineColor = AmberOffset.copy(alpha = if (settings.showGuideLine) 0.85f else 0.35f),
                        fingerColor = MintActive
                    )
                } else {
                    drawCircle(
                        color = MintActive.copy(alpha = 0.25f),
                        radius = 15.dp.toPx(),
                        center = fPos
                    )
                }

                if (ripple.value < 1f) {
                    val accent = Color(settings.style.accentArgb)
                    drawCircle(
                        color = accent.copy(alpha = (1f - ripple.value) * 0.85f),
                        radius = 4.dp.toPx() + 26.dp.toPx() * ripple.value,
                        center = rippleCenter,
                        style = Stroke(width = 2.5.dp.toPx() * (1f - ripple.value * 0.5f))
                    )
                }

                drawLaptopCursor(
                    tip = tip,
                    sizePx = settings.cursorSizeDp.dp.toPx(),
                    style = settings.style
                )
            }

            // Corner label tags
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.42f)
            ) {
                Text(
                    text = "LIVE PREVIEW",
                    style = MonoBadgeStyle,
                    color = MintActive,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                shape = RoundedCornerShape(8.dp),
                color = AmberOffset.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, AmberOffset.copy(alpha = 0.45f))
            ) {
                Text(
                    text = "GAP +${settings.verticalOffsetDp.toInt()}dp",
                    style = MonoBadgeStyle,
                    color = AmberOffset,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Text(
                text = stringResource(R.string.preview_drag_hint),
                style = MaterialTheme.typography.bodySmall,
                color = HeroTextSecondary.copy(alpha = 0.8f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun StyleSwatchCard(
    style: CursorStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val labelRes = when (style) {
        CursorStyle.CLASSIC_WHITE -> R.string.style_classic_white
        CursorStyle.OBSIDIAN_DARK -> R.string.style_obsidian_dark
        CursorStyle.VIBRANT_COBALT -> R.string.style_vibrant_cobalt
        CursorStyle.NEON_EMERALD -> R.string.style_neon_emerald
        CursorStyle.PRECISION_CROSS -> R.string.style_precision_cross
        CursorStyle.AMBER_GLOW -> R.string.style_amber_glow
    }
    val border by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        label = "swatchBorder"
    )
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "swatchBg"
    )

    Surface(
        modifier = modifier
            .height(84.dp)
            .clickable(onClick = onClick)
            .testTag("style_${style.name.lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(if (selected) 1.8.dp else 1.dp, border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E293B)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawLaptopCursor(
                        tip = Offset(size.width * 0.34f, size.height * 0.19f),
                        sizePx = 24.dp.toPx(),
                        style = style
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EdgeSideChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .height(40.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
