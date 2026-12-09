package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dock
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CursorMode
import com.example.model.CursorSettings
import com.example.model.PermissionStatus
import com.example.ui.components.MiniOffsetGauge
import com.example.ui.components.PrecisionSliderCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SliderPreset
import com.example.ui.components.drawLaptopCursor
import com.example.ui.theme.CobaltLight
import com.example.ui.theme.HeroDarkBase
import com.example.ui.theme.HeroGlassStroke
import com.example.ui.theme.HeroTextPrimary
import com.example.ui.theme.HeroTextSecondary
import com.example.ui.theme.MintActive
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.MonoMetricStyle

@Composable
fun HomeDashboardScreen(
    settings: CursorSettings,
    permissions: PermissionStatus,
    isOverlayLive: Boolean,
    onToggleCursor: () -> Unit,
    onTogglePadMinimized: () -> Unit,
    onCenterArrow: () -> Unit,
    onOpenPermissions: () -> Unit,
    onSelectMode: (CursorMode) -> Unit,
    onCursorSizeChange: (Float) -> Unit,
    onVerticalOffsetChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isActive = settings.isCursorEnabled || isOverlayLive
    var showGuide by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top App Wordmark Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawLaptopCursor(
                                tip = Offset(size.width * 0.31f, size.height * 0.18f),
                                sizePx = 22.dp.toPx(),
                                style = settings.style,
                                shadowAlpha = 0.25f
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (isActive) "Always-on overlay" else "Mobile laptop pointer",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenPermissions,
                        modifier = Modifier.testTag("header_permissions_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = stringResource(R.string.cd_permissions_button),
                            tint = if (permissions.allRequiredGranted) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            }
                        )
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (settings.darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = stringResource(R.string.cd_theme_toggle),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Hero Master Power Card
        item {
            HeroPowerCard(
                isActive = isActive,
                isPadMinimized = settings.isPadMinimized,
                settings = settings,
                onToggleCursor = onToggleCursor,
                onTogglePadMinimized = onTogglePadMinimized,
                onCenterArrow = onCenterArrow
            )
        }

        // Permission Readiness Banner
        item {
            PermissionBannerCard(
                permissions = permissions,
                onClick = onOpenPermissions
            )
        }

        // Glide Mode Selector
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = stringResource(R.string.section_control_mode),
                    icon = Icons.Default.Mouse
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeCard(
                        title = stringResource(R.string.mode_full_screen_title),
                        icon = Icons.Default.Fullscreen,
                        selected = settings.mode == CursorMode.FULL_SCREEN,
                        testTag = "mode_full_screen",
                        onClick = { onSelectMode(CursorMode.FULL_SCREEN) },
                        modifier = Modifier.weight(1f)
                    )
                    ModeCard(
                        title = stringResource(R.string.mode_floating_pad_title),
                        icon = Icons.Default.LaptopMac,
                        selected = settings.mode == CursorMode.FLOATING_PAD,
                        testTag = "mode_floating_pad",
                        onClick = { onSelectMode(CursorMode.FLOATING_PAD) },
                        modifier = Modifier.weight(1f)
                    )
                    ModeCard(
                        title = stringResource(R.string.mode_edge_handle_title),
                        icon = Icons.Default.Dock,
                        selected = settings.mode == CursorMode.EDGE_HANDLE,
                        testTag = "mode_edge_handle",
                        onClick = { onSelectMode(CursorMode.EDGE_HANDLE) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = when (settings.mode) {
                        CursorMode.FULL_SCREEN -> stringResource(R.string.mode_full_screen_desc)
                        CursorMode.FLOATING_PAD -> stringResource(R.string.mode_floating_pad_desc)
                        CursorMode.EDGE_HANDLE -> stringResource(R.string.mode_edge_handle_desc)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                AnimatedVisibility(visible = settings.mode == CursorMode.FULL_SCREEN) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GestureHintChip("SLIDE", "Move", Modifier.weight(1f))
                        GestureHintChip("TAP", "Click", Modifier.weight(1f))
                        GestureHintChip("HOLD", "Select", Modifier.weight(1f))
                        GestureHintChip("2-FINGER", "Scroll", Modifier.weight(1f))
                    }
                }
            }
        }

        // Essential Sliders right on Dashboard
        item {
            SectionHeader(
                title = stringResource(R.string.section_quick_tuning),
                icon = Icons.Default.Tune
            )
        }

        // Height Above Finger (Vertical Offset) — User's core requested slider!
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
                sliderTestTag = "home_vertical_offset_slider",
                visualBadge = {
                    MiniOffsetGauge(
                        verticalOffsetDp = settings.verticalOffsetDp,
                        style = settings.style
                    )
                },
                presets = listOf(
                    SliderPreset("0", 0f),
                    SliderPreset("48", 48f),
                    SliderPreset("76", 76f),
                    SliderPreset("120", 120f),
                    SliderPreset("165", 165f)
                )
            )
        }

        // Arrow Size — User's core requested slider!
        item {
            PrecisionSliderCard(
                title = stringResource(R.string.label_cursor_size),
                valueText = "${settings.cursorSizeDp.toInt()} dp",
                value = settings.cursorSizeDp,
                valueRange = CursorSettings.MIN_CURSOR_SIZE_DP..CursorSettings.MAX_CURSOR_SIZE_DP,
                onValueChange = onCursorSizeChange,
                icon = Icons.Default.ZoomOutMap,
                accentColor = MaterialTheme.colorScheme.primary,
                sliderTestTag = "home_cursor_size_slider",
                visualBadge = {
                    Canvas(modifier = Modifier.size(34.dp)) {
                        val previewPx = (settings.cursorSizeDp * 0.44f).dp.toPx().coerceIn(10.dp.toPx(), 28.dp.toPx())
                        drawLaptopCursor(
                            tip = Offset(size.width * 0.28f, (size.height - previewPx) / 2f),
                            sizePx = previewPx,
                            style = settings.style,
                            shadowAlpha = 0.25f
                        )
                    }
                },
                presets = listOf(
                    SliderPreset("S", 26f),
                    SliderPreset("M", 38f),
                    SliderPreset("L", 52f),
                    SliderPreset("XL", 66f)
                )
            )
        }

        // Glide Speed
        item {
            PrecisionSliderCard(
                title = stringResource(R.string.label_cursor_speed),
                valueText = "${"%.1f".format(settings.speedMultiplier)}×",
                value = settings.speedMultiplier,
                valueRange = CursorSettings.MIN_SPEED..CursorSettings.MAX_SPEED,
                onValueChange = onSpeedChange,
                icon = Icons.Default.Speed,
                accentColor = MaterialTheme.colorScheme.secondary,
                sliderTestTag = "home_speed_slider",
                presets = listOf(
                    SliderPreset("1.0×", 1.0f),
                    SliderPreset("1.5×", 1.5f),
                    SliderPreset("1.9×", 1.9f),
                    SliderPreset("2.6×", 2.6f),
                    SliderPreset("3.2×", 3.2f)
                )
            )
        }

        // Quick Guide Card (expandable)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showGuide = !showGuide }
                    .testTag("quick_guide_card"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.HelpOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.quick_guide_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AnimatedVisibility(visible = showGuide) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.quick_guide_step_1),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.quick_guide_step_2),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.quick_guide_step_3),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.quick_guide_step_4),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(10.dp)) }
    }
}

@Composable
private fun HeroPowerCard(
    isActive: Boolean,
    isPadMinimized: Boolean,
    settings: CursorSettings,
    onToggleCursor: () -> Unit,
    onTogglePadMinimized: () -> Unit,
    onCenterArrow: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (isActive) MintActive.copy(alpha = 0.72f) else HeroGlassStroke,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "heroBorder"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = HeroDarkBase,
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
        shadowElevation = 6.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_trackpad_1796546739447),
                contentDescription = stringResource(R.string.cd_hero_bg),
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                HeroDarkBase.copy(alpha = 0.92f),
                                HeroDarkBase.copy(alpha = 0.78f),
                                HeroDarkBase.copy(alpha = 0.45f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Live status badge
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isActive) MintActive.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.10f),
                        border = BorderStroke(
                            1.dp,
                            if (isActive) MintActive.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.18f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) MintActive else HeroTextSecondary)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    when {
                                        isActive && (settings.isTouchPaused || (settings.mode != CursorMode.FULL_SCREEN && isPadMinimized)) ->
                                            R.string.status_paused
                                        isActive -> R.string.status_active
                                        else -> R.string.status_off
                                    }
                                ),
                                style = MonoBadgeStyle,
                                color = if (isActive) MintActive else HeroTextSecondary
                            )
                        }
                    }

                    // Live pointer silhouette badge
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawLaptopCursor(
                                tip = Offset(size.width * 0.34f, size.height * 0.22f),
                                sizePx = 22.dp.toPx(),
                                style = settings.style
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(if (isActive) R.string.hero_title_on else R.string.hero_title_off),
                    style = MaterialTheme.typography.headlineSmall,
                    color = HeroTextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(if (isActive) R.string.hero_subtitle_on else R.string.hero_subtitle_off),
                    style = MaterialTheme.typography.bodySmall,
                    color = HeroTextSecondary
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Quick telemetry chips
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroMetricPill("${settings.cursorSizeDp.toInt()} dp")
                    HeroMetricPill("+${settings.verticalOffsetDp.toInt()} dp ↑")
                    HeroMetricPill("${"%.1f".format(settings.speedMultiplier)}×")
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Master Power Button
                Button(
                    onClick = onToggleCursor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("master_power_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isActive) Color(0xFFEF4444) else CobaltLight,
                        contentColor = if (isActive) Color.White else Color(0xFF04142E)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.PowerSettingsNew,
                        contentDescription = null,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(if (isActive) R.string.btn_turn_off else R.string.btn_turn_on),
                        style = MaterialTheme.typography.titleSmall
                    )
                }

                AnimatedVisibility(visible = isActive) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val isFullScreen = settings.mode == CursorMode.FULL_SCREEN
                        OutlinedButton(
                            onClick = onTogglePadMinimized,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("toggle_pad_minimized_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = HeroTextPrimary)
                        ) {
                            Icon(
                                imageVector = when {
                                    isFullScreen && settings.isTouchPaused -> Icons.Default.PlayArrow
                                    isFullScreen -> Icons.Default.Pause
                                    isPadMinimized -> Icons.Default.Visibility
                                    else -> Icons.Default.VisibilityOff
                                },
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    when {
                                        isFullScreen && settings.isTouchPaused -> R.string.btn_resume_touch
                                        isFullScreen -> R.string.btn_pause_touch
                                        isPadMinimized -> R.string.btn_expand_pad
                                        else -> R.string.btn_collapse_pad
                                    }
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onCenterArrow,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("center_arrow_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = HeroTextPrimary)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CenterFocusStrong,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.btn_center_arrow),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricPill(text: String) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = Color.White.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        Text(
            text = text,
            style = MonoMetricStyle,
            color = HeroTextPrimary,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun PermissionBannerCard(
    permissions: PermissionStatus,
    onClick: () -> Unit
) {
    val allReady = permissions.allRequiredGranted
    val bg = if (allReady) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.52f)
    } else {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
    }
    val fg = if (allReady) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    val accent = if (allReady) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("permission_banner_card"),
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (allReady) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (allReady) {
                        stringResource(R.string.setup_banner_ready_title)
                    } else {
                        stringResource(
                            R.string.setup_banner_needed_title,
                            permissions.requiredGrantedCount,
                            permissions.requiredTotalCount
                        )
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = fg
                )
                Text(
                    text = stringResource(
                        if (allReady) R.string.setup_banner_ready_desc else R.string.setup_banner_needed_desc
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = fg.copy(alpha = 0.85f)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = fg
            )
        }
    }
}

@Composable
private fun ModeCard(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "modeBg"
    )
    val border by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant,
        label = "modeBorder"
    )
    val content by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "modeContent"
    )

    Surface(
        modifier = modifier
            .height(82.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else content,
                modifier = Modifier.size(23.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GestureHintChip(
    gesture: String,
    result: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = gesture,
                style = MonoBadgeStyle,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = result,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
