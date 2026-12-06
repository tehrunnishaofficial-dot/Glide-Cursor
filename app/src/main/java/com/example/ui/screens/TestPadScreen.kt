package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CursorMode
import com.example.model.CursorSettings
import com.example.overlay.CursorMotionMath
import com.example.ui.components.drawLaptopCursor
import com.example.ui.components.drawOffsetConnector
import com.example.ui.components.drawTrackpadMicroGrid
import com.example.ui.theme.AmberOffset
import com.example.ui.theme.CobaltLight
import com.example.ui.theme.HeroDarkBase
import com.example.ui.theme.HeroTextPrimary
import com.example.ui.theme.HeroTextSecondary
import com.example.ui.theme.MintActive
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.MonoMetricStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

/**
 * Full-screen interactive in-app laptop trackpad playground.
 * Users can glide their finger on the bottom frosted pad right away (even before granting overlay
 * permissions) to test hitting tiny corner buttons, toggling switches, scrolling lists, and dialing
 * in their ideal arrow size and vertical height above finger.
 */
@Composable
fun TestPadScreen(
    settings: CursorSettings,
    onAdjustVerticalOffset: (Float) -> Unit,
    onAdjustCursorSize: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var rootBounds by remember { mutableStateOf(Rect.Zero) }
    var tipInRoot by remember { mutableStateOf(Offset.Zero) }
    var tipInitialized by remember { mutableStateOf(false) }
    var isTouching by remember { mutableStateOf(false) }
    var fingerInRoot by remember { mutableStateOf(Offset.Zero) }

    var hitCount by remember { mutableIntStateOf(0) }
    var lastAction by remember { mutableStateOf("Slide finger on pad below") }
    var wifiOn by remember { mutableStateOf(true) }
    var starOn by remember { mutableStateOf(false) }
    var likeOn by remember { mutableStateOf(false) }
    var bullseyeSlot by remember { mutableIntStateOf(0) }

    val listScrollState = rememberScrollState()
    val targetRects = remember { mutableStateMapOf<String, Rect>() }

    val rippleAnim = remember { Animatable(1f) }
    var ripplePos by remember { mutableStateOf(Offset.Zero) }
    var rippleIsLong by remember { mutableStateOf(false) }

    fun fireClickAtTip(isLongPress: Boolean) {
        if (settings.hapticEnabled) {
            haptic.performHapticFeedback(
                if (isLongPress) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
            )
        }
        ripplePos = tipInRoot
        rippleIsLong = isLongPress
        if (settings.clickRippleEnabled) {
            scope.launch {
                rippleAnim.snapTo(0f)
                rippleAnim.animateTo(1f, tween(if (isLongPress) 400 else 260))
            }
        }

        val hitKey = targetRects.entries.firstOrNull { (_, rect) ->
            rect.contains(tipInRoot)
        }?.key

        if (hitKey != null) {
            hitCount++
            val prefix = if (isLongPress) "Held" else "Clicked"
            when (hitKey) {
                "back" -> lastAction = "$prefix corner Back button"
                "close" -> lastAction = "$prefix corner Close button"
                "search" -> lastAction = "$prefix Search bar"
                "wifi" -> {
                    wifiOn = !wifiOn
                    lastAction = "Wi-Fi ${if (wifiOn) "ON" else "OFF"}"
                }
                "star" -> {
                    starOn = !starOn
                    lastAction = "Star ${if (starOn) "saved" else "removed"}"
                }
                "like" -> {
                    likeOn = !likeOn
                    lastAction = "Favorite ${if (likeOn) "added" else "cleared"}"
                }
                "bullseye" -> {
                    bullseyeSlot = (bullseyeSlot + 1) % 3
                    lastAction = "Bullseye hit! ($hitCount)"
                }
                else -> lastAction = "$prefix $hitKey"
            }
        } else {
            val localX = (tipInRoot.x - rootBounds.left).toInt().coerceAtLeast(0)
            val localY = (tipInRoot.y - rootBounds.top).toInt().coerceAtLeast(0)
            lastAction = "${if (isLongPress) "Hold" else "Tap"} at ($localX, $localY)"
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                val bounds = coords.boundsInRoot()
                rootBounds = bounds
                if (!tipInitialized && bounds.width > 10f && bounds.height > 10f) {
                    tipInRoot = Offset(
                        bounds.left + bounds.width * 0.5f,
                        bounds.top + bounds.height * 0.30f
                    )
                    tipInitialized = true
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top telemetry bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.testpad_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = lastAction,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("testpad_last_action_text")
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = stringResource(R.string.testpad_hits_format, hitCount),
                        style = MonoMetricStyle,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("testpad_hits_badge")
                    )
                }
                IconButton(
                    onClick = {
                        hitCount = 0
                        lastAction = "Slide finger on pad below"
                        wifiOn = true
                        starOn = false
                        likeOn = false
                        bullseyeSlot = 0
                        tipInRoot = Offset(
                            rootBounds.left + rootBounds.width * 0.5f,
                            rootBounds.top + rootBounds.height * 0.30f
                        )
                    },
                    modifier = Modifier.testTag("testpad_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.testpad_reset),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Simulated App Target Arena (Top ~52%)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.08f),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Hard-to-reach mini top toolbar (Back, Search, Close)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniTargetIcon(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            hovered = targetRects["back"]?.contains(tipInRoot) == true,
                            onBounds = { targetRects["back"] = it },
                            onDirectTap = {
                                hitCount++
                                lastAction = "Clicked corner Back button"
                            }
                        )
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .onGloballyPositioned { targetRects["search"] = it.boundsInRoot() }
                                .clickable {
                                    hitCount++
                                    lastAction = "Clicked Search bar"
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (targetRects["search"]?.contains(tipInRoot) == true) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            border = BorderStroke(
                                1.dp,
                                if (targetRects["search"]?.contains(tipInRoot) == true) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Tiny search bar target",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        MiniTargetIcon(
                            icon = Icons.Default.Close,
                            hovered = targetRects["close"]?.contains(tipInRoot) == true,
                            onBounds = { targetRects["close"] = it },
                            onDirectTap = {
                                hitCount++
                                lastAction = "Clicked corner Close button"
                            }
                        )
                    }

                    // 3 Interactive Toggle Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ToggleTargetPill(
                            label = "Wi-Fi",
                            icon = Icons.Default.Wifi,
                            active = wifiOn,
                            hovered = targetRects["wifi"]?.contains(tipInRoot) == true,
                            activeColor = MaterialTheme.colorScheme.primary,
                            onBounds = { targetRects["wifi"] = it },
                            onClick = {
                                wifiOn = !wifiOn
                                hitCount++
                                lastAction = "Wi-Fi ${if (wifiOn) "ON" else "OFF"}"
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ToggleTargetPill(
                            label = "Star",
                            icon = Icons.Default.Star,
                            active = starOn,
                            hovered = targetRects["star"]?.contains(tipInRoot) == true,
                            activeColor = MaterialTheme.colorScheme.tertiary,
                            onBounds = { targetRects["star"] = it },
                            onClick = {
                                starOn = !starOn
                                hitCount++
                                lastAction = "Star ${if (starOn) "saved" else "removed"}"
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ToggleTargetPill(
                            label = "Like",
                            icon = Icons.Default.Favorite,
                            active = likeOn,
                            hovered = targetRects["like"]?.contains(tipInRoot) == true,
                            activeColor = Color(0xFFEC4899),
                            onBounds = { targetRects["like"] = it },
                            onClick = {
                                likeOn = !likeOn
                                hitCount++
                                lastAction = "Favorite ${if (likeOn) "added" else "cleared"}"
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Moving precision Bullseye row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = when (bullseyeSlot) {
                            0 -> Arrangement.Start
                            1 -> Arrangement.Center
                            else -> Arrangement.End
                        }
                    ) {
                        val hovered = targetRects["bullseye"]?.contains(tipInRoot) == true
                        Surface(
                            modifier = Modifier
                                .height(38.dp)
                                .onGloballyPositioned { targetRects["bullseye"] = it.boundsInRoot() }
                                .clickable {
                                    hitCount++
                                    bullseyeSlot = (bullseyeSlot + 1) % 3
                                    lastAction = "Bullseye hit! ($hitCount)"
                                },
                            shape = RoundedCornerShape(999.dp),
                            color = if (hovered) MintActive.copy(alpha = 0.28f) else MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(
                                if (hovered) 2.dp else 1.dp,
                                MaterialTheme.colorScheme.secondary
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GpsFixed,
                                    contentDescription = "Moving target",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "HIT ME",
                                    style = MonoBadgeStyle,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    // Scrollable sample list (controlled by right-side scroll strip!)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(listScrollState)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "SCROLL TEST FEED · USE RIGHT EDGE STRIP",
                                style = MonoBadgeStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val sampleItems = listOf(
                                "Item 01 · Messages & quick replies",
                                "Item 02 · Browser top-bar link target",
                                "Item 03 · Video player mini settings",
                                "Item 04 · Spreadsheet cell precision",
                                "Item 05 · Photo gallery corner menu",
                                "Item 06 · App drawer one-handed reach",
                                "Item 07 · Long-press context preview",
                                "Item 08 · Smooth laptop scroll bottom"
                            )
                            sampleItems.forEachIndexed { idx, label ->
                                val key = "row_${idx + 1}"
                                val hovered = targetRects[key]?.contains(tipInRoot) == true
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onGloballyPositioned { targetRects[key] = it.boundsInRoot() }
                                        .clickable {
                                            hitCount++
                                            lastAction = "Clicked Item 0${idx + 1}"
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (hovered) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    }
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick inline stepper strip for Offset & Size
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InlineStepperPill(
                    label = "↑ GAP",
                    valueText = "+${settings.verticalOffsetDp.toInt()}dp",
                    onMinus = {
                        onAdjustVerticalOffset(
                            (settings.verticalOffsetDp - 12f).coerceIn(
                                CursorSettings.MIN_VERTICAL_OFFSET_DP,
                                CursorSettings.MAX_VERTICAL_OFFSET_DP
                            )
                        )
                    },
                    onPlus = {
                        onAdjustVerticalOffset(
                            (settings.verticalOffsetDp + 12f).coerceIn(
                                CursorSettings.MIN_VERTICAL_OFFSET_DP,
                                CursorSettings.MAX_VERTICAL_OFFSET_DP
                            )
                        )
                    },
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
                InlineStepperPill(
                    label = "SIZE",
                    valueText = "${settings.cursorSizeDp.toInt()}dp",
                    onMinus = {
                        onAdjustCursorSize(
                            (settings.cursorSizeDp - 4f).coerceIn(
                                CursorSettings.MIN_CURSOR_SIZE_DP,
                                CursorSettings.MAX_CURSOR_SIZE_DP
                            )
                        )
                    },
                    onPlus = {
                        onAdjustCursorSize(
                            (settings.cursorSizeDp + 4f).coerceIn(
                                CursorSettings.MIN_CURSOR_SIZE_DP,
                                CursorSettings.MAX_CURSOR_SIZE_DP
                            )
                        )
                    },
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            // Bottom Frosted Laptop Trackpad Simulator
            var padBounds by remember { mutableStateOf(Rect.Zero) }
            val padAlpha = settings.padOpacity.coerceIn(0.45f, 0.95f)

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.92f)
                    .testTag("in_app_laptop_trackpad"),
                shape = RoundedCornerShape(24.dp),
                color = HeroDarkBase.copy(alpha = padAlpha),
                border = BorderStroke(
                    1.2.dp,
                    if (isTouching) MintActive else CobaltLight.copy(alpha = 0.55f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Main Glide Surface
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFF17233B),
                                            Color(0xFF0E1627)
                                        )
                                    )
                                )
                                .onGloballyPositioned { padBounds = it.boundsInRoot() }
                                .pointerInput(settings, rootBounds) {
                                    val slop = viewConfiguration.touchSlop * 0.45f
                                    awaitPointerEventScope {
                                        while (true) {
                                            val down = awaitPointerEvent().changes.firstOrNull { it.pressed }
                                                ?: continue
                                            val downPos = down.position
                                            val downRoot = Offset(
                                                padBounds.left + downPos.x,
                                                padBounds.top + downPos.y
                                            )
                                            var lastRoot = downRoot
                                            var lastTime = down.uptimeMillis
                                            var moved = false
                                            var longPressTriggered = false

                                            isTouching = true
                                            fingerInRoot = downRoot

                                            val longJob = scope.launch {
                                                delay(480L)
                                                if (!moved && isTouching) {
                                                    longPressTriggered = true
                                                    fireClickAtTip(isLongPress = true)
                                                }
                                            }

                                            var pointerDown = true
                                            while (pointerDown) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                    ?: event.changes.firstOrNull()
                                                    ?: break
                                                if (change.changedToUp() || !change.pressed) {
                                                    pointerDown = false
                                                    change.consume()
                                                    break
                                                }
                                                val curRoot = Offset(
                                                    padBounds.left + change.position.x,
                                                    padBounds.top + change.position.y
                                                )
                                                val totalDist = hypot(curRoot.x - downRoot.x, curRoot.y - downRoot.y)
                                                val isFirstDrag = !moved && totalDist > slop
                                                if (isFirstDrag) {
                                                    moved = true
                                                    longJob.cancel()
                                                }
                                                if (moved && rootBounds.width > 10f && rootBounds.height > 10f) {
                                                    val dx = curRoot.x - lastRoot.x
                                                    val dy = curRoot.y - lastRoot.y
                                                    val dt = (change.uptimeMillis - lastTime).coerceAtLeast(1L)
                                                    val next = CursorMotionMath.stepCursor(
                                                        mode = settings.mode,
                                                        settings = settings,
                                                        currentTipX = tipInRoot.x - rootBounds.left,
                                                        currentTipY = tipInRoot.y - rootBounds.top,
                                                        downRawX = downRoot.x - rootBounds.left,
                                                        downRawY = downRoot.y - rootBounds.top,
                                                        curRawX = curRoot.x - rootBounds.left,
                                                        curRawY = curRoot.y - rootBounds.top,
                                                        dxPx = dx,
                                                        dyPx = dy,
                                                        dtMs = dt,
                                                        density = density,
                                                        boundsWidth = rootBounds.width,
                                                        boundsHeight = rootBounds.height,
                                                        anchorOffsetOnDragStart = isFirstDrag &&
                                                            settings.mode != CursorMode.LAPTOP_TRACKPAD
                                                    )
                                                    tipInRoot = Offset(
                                                        rootBounds.left + next.x,
                                                        rootBounds.top + next.y
                                                    )
                                                }
                                                fingerInRoot = curRoot
                                                lastRoot = curRoot
                                                lastTime = change.uptimeMillis
                                                change.consume()
                                            }
                                            longJob.cancel()
                                            isTouching = false
                                            if (!moved && !longPressTriggered) {
                                                fireClickAtTip(isLongPress = false)
                                            }
                                        }
                                    }
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawTrackpadMicroGrid(
                                    dotColor = Color(0xFF94A3B8).copy(alpha = 0.24f),
                                    stepDp = 18f
                                )
                            }
                            Text(
                                text = stringResource(R.string.testpad_pad_label),
                                style = MonoBadgeStyle,
                                color = HeroTextSecondary.copy(alpha = 0.52f),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 10.dp)
                            )
                        }

                        // Right-side vertical scroll slider strip
                        if (settings.showScrollStrip) {
                            Surface(
                                modifier = Modifier
                                    .width(34.dp)
                                    .fillMaxHeight()
                                    .pointerInput(Unit) {
                                        detectVerticalDragGestures { change, dragAmount ->
                                            change.consume()
                                            scope.launch {
                                                listScrollState.scrollTo(
                                                    (listScrollState.value + (dragAmount * 2.2f).toInt())
                                                        .coerceIn(0, listScrollState.maxValue)
                                                )
                                            }
                                            lastAction = if (dragAmount > 0) "Scrolling down ↓" else "Scrolling up ↑"
                                        }
                                    }
                                    .testTag("testpad_scroll_strip"),
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF1E2D4A),
                                border = BorderStroke(1.dp, CobaltLight.copy(alpha = 0.35f))
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "▲",
                                        style = MonoBadgeStyle,
                                        color = HeroTextSecondary,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                    Text(
                                        text = "⋮\n⋮",
                                        style = MonoBadgeStyle,
                                        color = MintActive
                                    )
                                    Text(
                                        text = "▼",
                                        style = MonoBadgeStyle,
                                        color = HeroTextSecondary,
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Action bar mirroring real overlay
                    if (settings.showActionBar) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PadQuickButton(
                                label = "CLICK",
                                primary = true,
                                testTag = "testpad_click_btn",
                                onClick = { fireClickAtTip(isLongPress = false) },
                                modifier = Modifier.weight(1.3f)
                            )
                            PadQuickButton(
                                label = "HOLD",
                                testTag = "testpad_hold_btn",
                                onClick = { fireClickAtTip(isLongPress = true) },
                                modifier = Modifier.weight(1f)
                            )
                            PadQuickButton(
                                label = "CENTER",
                                testTag = "testpad_center_btn",
                                onClick = {
                                    tipInRoot = Offset(
                                        rootBounds.left + rootBounds.width * 0.5f,
                                        rootBounds.top + rootBounds.height * 0.28f
                                    )
                                    lastAction = "Arrow centered"
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Full-playground pass-through laptop arrow overlay
        if (tipInitialized) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val localTip = Offset(tipInRoot.x - rootBounds.left, tipInRoot.y - rootBounds.top)
                val localFinger = Offset(fingerInRoot.x - rootBounds.left, fingerInRoot.y - rootBounds.top)

                if (isTouching && settings.showGuideLine) {
                    val dist = hypot(localTip.x - localFinger.x, localTip.y - localFinger.y)
                    if (dist > 16.dp.toPx()) {
                        drawOffsetConnector(
                            finger = localFinger,
                            tip = localTip,
                            lineColor = Color(settings.style.accentArgb).copy(alpha = 0.65f),
                            fingerColor = MintActive
                        )
                    }
                }

                if (rippleAnim.value < 1f) {
                    val localRipple = Offset(ripplePos.x - rootBounds.left, ripplePos.y - rootBounds.top)
                    val color = if (rippleIsLong) AmberOffset else Color(settings.style.accentArgb)
                    drawCircle(
                        color = color.copy(alpha = (1f - rippleAnim.value) * 0.85f),
                        radius = 4.dp.toPx() + (if (rippleIsLong) 32.dp.toPx() else 22.dp.toPx()) * rippleAnim.value,
                        center = localRipple,
                        style = Stroke(width = 2.6.dp.toPx() * (1f - rippleAnim.value * 0.5f))
                    )
                }

                drawLaptopCursor(
                    tip = localTip,
                    sizePx = settings.cursorSizeDp.dp.toPx(),
                    style = settings.style
                )
            }
        }
    }
}

@Composable
private fun MiniTargetIcon(
    icon: ImageVector,
    hovered: Boolean,
    onBounds: (Rect) -> Unit,
    onDirectTap: () -> Unit
) {
    val bg by animateColorAsState(
        if (hovered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
        label = "miniBg"
    )
    Surface(
        modifier = Modifier
            .size(36.dp)
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .clickable(onClick = onDirectTap),
        shape = CircleShape,
        color = bg,
        border = BorderStroke(
            1.dp,
            if (hovered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (hovered) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ToggleTargetPill(
    label: String,
    icon: ImageVector,
    active: Boolean,
    hovered: Boolean,
    activeColor: Color,
    onBounds: (Rect) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(40.dp)
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (active) activeColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (hovered) 2.dp else 1.dp,
            color = when {
                hovered -> MaterialTheme.colorScheme.secondary
                active -> activeColor
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun InlineStepperPill(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onMinus,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "Decrease $label",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = label,
                    style = MonoBadgeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = valueText,
                    style = MonoMetricStyle,
                    color = accent
                )
            }
            IconButton(
                onClick = onPlus,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Increase $label",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun PadQuickButton(
    label: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false
) {
    Surface(
        modifier = modifier
            .height(38.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = if (primary) Color(0xFF2563EB) else Color(0xFF1E293B),
        border = BorderStroke(
            1.dp,
            if (primary) Color(0xFF93C5FD) else Color(0xFF475569)
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MonoBadgeStyle,
                color = HeroTextPrimary
            )
        }
    }
}
