package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CursorSettings
import com.example.overlay.CursorMotionMath
import com.example.ui.components.drawLaptopCursor
import com.example.ui.components.drawOffsetConnector
import com.example.ui.theme.AmberOffset
import com.example.ui.theme.MintActive
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.MonoMetricStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Full-screen interactive in-app trackpad lab mirroring the invisible whole-screen cursor!
 * - Slide 1 finger ANYWHERE inside the arena to move the arrow (no small box needed).
 * - Tap ANYWHERE once to click at the arrow tip — the arrow NEVER jumps on tap.
 * - Hold ANYWHERE (~400ms until buzz) & release over a sample Note word to select it, then tap COPY!
 * - Slide 2 fingers ANYWHERE to scroll the sample list.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TestPadScreen(
    settings: CursorSettings,
    onAdjustVerticalOffset: (Float) -> Unit,
    onAdjustCursorSize: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var arenaBounds by remember { mutableStateOf(Rect.Zero) }
    var tipInRoot by remember { mutableStateOf(Offset.Zero) }
    var tipInitialized by remember { mutableStateOf(false) }
    var isTouching by remember { mutableStateOf(false) }
    var isHoldArmed by remember { mutableStateOf(false) }
    var fingerInRoot by remember { mutableStateOf(Offset.Zero) }

    var hitCount by remember { mutableIntStateOf(0) }
    var lastAction by remember { mutableStateOf("Slide anywhere inside lab to move arrow") }
    var wifiOn by remember { mutableStateOf(true) }
    var starOn by remember { mutableStateOf(false) }
    var likeOn by remember { mutableStateOf(false) }
    var bullseyeSlot by remember { mutableIntStateOf(0) }
    var selectedNoteWord by remember { mutableStateOf<String?>(null) }

    val noteWords = remember {
        listOf("GlideCursor", "Meeting 4PM", "Invoice #204", "Copy this note", "Laptop Feel")
    }

    val listScrollState = rememberScrollState()
    val targetRects = remember { mutableStateMapOf<String, Rect>() }

    val rippleAnim = remember { Animatable(1f) }
    var ripplePos by remember { mutableStateOf(Offset.Zero) }
    var rippleIsLong by remember { mutableStateOf(false) }

    fun fireGestureAtTip(isLongPress: Boolean) {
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
                rippleAnim.animateTo(1f, tween(if (isLongPress) 420 else 250))
            }
        }

        val hitKey = targetRects.entries.firstOrNull { (_, rect) ->
            rect.contains(tipInRoot)
        }?.key

        if (hitKey != null) {
            hitCount++
            when {
                hitKey == "copy_btn" -> {
                    val word = selectedNoteWord
                    if (word != null) {
                        clipboard.setText(AnnotatedString(word))
                        lastAction = "Copied \"$word\" to clipboard!"
                        selectedNoteWord = null
                    }
                }
                hitKey.startsWith("note_") -> {
                    val word = hitKey.removePrefix("note_")
                    if (isLongPress) {
                        selectedNoteWord = word
                        lastAction = "Selected \"$word\" — move to COPY & tap!"
                    } else {
                        lastAction = "Tip: HOLD over \"$word\" to select & copy"
                    }
                }
                hitKey == "back" -> lastAction = "${if (isLongPress) "Held" else "Clicked"} Back button"
                hitKey == "close" -> lastAction = "${if (isLongPress) "Held" else "Clicked"} Close button"
                hitKey == "search" -> lastAction = "${if (isLongPress) "Held" else "Clicked"} Search bar"
                hitKey == "wifi" -> {
                    wifiOn = !wifiOn
                    lastAction = "Wi-Fi ${if (wifiOn) "ON" else "OFF"}"
                }
                hitKey == "star" -> {
                    starOn = !starOn
                    lastAction = "Star ${if (starOn) "saved" else "removed"}"
                }
                hitKey == "like" -> {
                    likeOn = !likeOn
                    lastAction = "Favorite ${if (likeOn) "added" else "cleared"}"
                }
                hitKey == "bullseye" -> {
                    bullseyeSlot = (bullseyeSlot + 1) % 3
                    lastAction = "Bullseye hit! ($hitCount)"
                }
                else -> lastAction = "${if (isLongPress) "Held" else "Clicked"} $hitKey"
            }
        } else {
            if (!isLongPress && selectedNoteWord != null) {
                selectedNoteWord = null
            }
            val localX = (tipInRoot.x - arenaBounds.left).toInt().coerceAtLeast(0)
            val localY = (tipInRoot.y - arenaBounds.top).toInt().coerceAtLeast(0)
            lastAction = "${if (isLongPress) "Long-press" else "Click"} at ($localX, $localY)"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top header bar (remains directly tappable for quick reset)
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
                    color = if (isHoldArmed) AmberOffset else MaterialTheme.colorScheme.secondary,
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
                    selectedNoteWord = null
                    lastAction = "Slide anywhere inside lab to move arrow"
                    wifiOn = true
                    starOn = false
                    likeOn = false
                    bullseyeSlot = 0
                    if (arenaBounds.width > 10f) {
                        tipInRoot = Offset(
                            arenaBounds.left + arenaBounds.width * 0.5f,
                            arenaBounds.top + arenaBounds.height * 0.42f
                        )
                    }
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

        // Whole-screen invisible trackpad arena — NO ugly box at the bottom!
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .onGloballyPositioned { coords ->
                    val bounds = coords.boundsInRoot()
                    arenaBounds = bounds
                    if (!tipInitialized && bounds.width > 10f && bounds.height > 10f) {
                        tipInRoot = Offset(
                            bounds.left + bounds.width * 0.5f,
                            bounds.top + bounds.height * 0.42f
                        )
                        tipInitialized = true
                    }
                }
                .testTag("in_app_laptop_trackpad")
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = if (isTouching) 1.6.dp else 1.dp,
                    color = when {
                        isHoldArmed -> AmberOffset
                        isTouching -> MintActive
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Simulated mini app toolbar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniTargetIcon(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            hovered = targetRects["back"]?.contains(tipInRoot) == true,
                            onBounds = { targetRects["back"] = it }
                        )
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .onGloballyPositioned { targetRects["search"] = it.boundsInRoot() },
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
                                    text = "Slide anywhere · tap anywhere to click",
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
                            onBounds = { targetRects["close"] = it }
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
                            modifier = Modifier.weight(1f)
                        )
                        ToggleTargetPill(
                            label = "Star",
                            icon = Icons.Default.Star,
                            active = starOn,
                            hovered = targetRects["star"]?.contains(tipInRoot) == true,
                            activeColor = MaterialTheme.colorScheme.tertiary,
                            onBounds = { targetRects["star"] = it },
                            modifier = Modifier.weight(1f)
                        )
                        ToggleTargetPill(
                            label = "Like",
                            icon = Icons.Default.Favorite,
                            active = likeOn,
                            hovered = targetRects["like"]?.contains(tipInRoot) == true,
                            activeColor = Color(0xFFEC4899),
                            onBounds = { targetRects["like"] = it },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Sample Notes Card (Practice Long-Press to Select & Copy!)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (selectedNoteWord != null) AmberOffset else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "NOTES COPY TEST · HOLD TO SELECT",
                                        style = MonoBadgeStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AnimatedVisibility(visible = selectedNoteWord != null) {
                                    val copyHovered = targetRects["copy_btn"]?.contains(tipInRoot) == true
                                    Surface(
                                        modifier = Modifier
                                            .onGloballyPositioned { targetRects["copy_btn"] = it.boundsInRoot() },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (copyHovered) MintActive else MaterialTheme.colorScheme.primary
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ContentCopy,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "COPY",
                                                style = MonoBadgeStyle,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                            if (selectedNoteWord == null) {
                                targetRects.remove("copy_btn")
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                noteWords.forEach { word ->
                                    val key = "note_$word"
                                    val selected = selectedNoteWord == word
                                    val hovered = targetRects[key]?.contains(tipInRoot) == true
                                    Surface(
                                        modifier = Modifier.onGloballyPositioned {
                                            targetRects[key] = it.boundsInRoot()
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        color = when {
                                            selected -> AmberOffset.copy(alpha = 0.28f)
                                            hovered -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        border = BorderStroke(
                                            width = if (selected || hovered) 1.5.dp else 1.dp,
                                            color = when {
                                                selected -> AmberOffset
                                                hovered -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.outlineVariant
                                            }
                                        )
                                    ) {
                                        Text(
                                            text = word,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Moving Bullseye Row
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
                                .onGloballyPositioned { targetRects["bullseye"] = it.boundsInRoot() },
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

                    // Scrollable sample list (controlled by 2-finger slide anywhere!)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(listScrollState)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text(
                                text = "2-FINGER SLIDE ANYWHERE TO SCROLL",
                                style = MonoBadgeStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val sampleItems = listOf(
                                "Item 01 · Slide anywhere — no box blocks your screen",
                                "Item 02 · Tap anywhere to click without moving arrow",
                                "Item 03 · Hold 0.4s until buzz & lift to select text",
                                "Item 04 · Move arrow to COPY and tap once to copy",
                                "Item 05 · Hold & slide to drag handles or sliders",
                                "Item 06 · 2-finger slide anywhere scrolls smoothly",
                                "Item 07 · Use tiny edge pill to Pause for typing",
                                "Item 08 · End of sample feed"
                            )
                            sampleItems.forEachIndexed { idx, label ->
                                val key = "Item 0${idx + 1}"
                                val hovered = targetRects[key]?.contains(tipInRoot) == true
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onGloballyPositioned { targetRects[key] = it.boundsInRoot() },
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
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "INVISIBLE FULL-SCREEN TRACKPAD ACTIVE · SLIDE ANYWHERE ABOVE",
                        style = MonoBadgeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
            }

            // Invisible full-arena touch interceptor (EXACT same gestures as live system overlay!)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(settings, arenaBounds) {
                        val slop = viewConfiguration.touchSlop * 0.48f
                        val tapSlop = viewConfiguration.touchSlop * 0.9f
                        awaitPointerEventScope {
                            while (true) {
                                val firstEvent = awaitPointerEvent()
                                val down = firstEvent.changes.firstOrNull { it.pressed } ?: continue
                                val downRoot = Offset(
                                    arenaBounds.left + down.position.x,
                                    arenaBounds.top + down.position.y
                                )
                                var lastRoot = downRoot
                                var lastTime = down.uptimeMillis
                                var moved = false
                                var armed = false
                                var twoFinger = false
                                var lastMidY = down.position.y

                                isTouching = true
                                isHoldArmed = false
                                fingerInRoot = downRoot

                                val holdJob = scope.launch {
                                    delay(400L)
                                    if (!moved && !twoFinger && isTouching) {
                                        armed = true
                                        isHoldArmed = true
                                        if (settings.hapticEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        lastAction = "Release to SELECT / Long-Press!"
                                    }
                                }

                                var lastUpPos = downRoot
                                var pointerDown = true
                                while (pointerDown) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) {
                                        val changed = event.changes.firstOrNull()
                                        if (changed != null) {
                                            lastUpPos = Offset(
                                                arenaBounds.left + changed.position.x,
                                                arenaBounds.top + changed.position.y
                                            )
                                            changed.consume()
                                        }
                                        pointerDown = false
                                        break
                                    }

                                    if (pressed.size >= 2) {
                                        val midY = (pressed[0].position.y + pressed[1].position.y) * 0.5f
                                        if (!twoFinger) {
                                            twoFinger = true
                                            holdJob.cancel()
                                            armed = false
                                            isHoldArmed = false
                                            lastMidY = midY
                                        } else {
                                            val dy = midY - lastMidY
                                            if (abs(dy) > 1f) {
                                                scope.launch {
                                                    listScrollState.scrollTo(
                                                        (listScrollState.value - (dy * 1.4f).toInt())
                                                            .coerceIn(0, listScrollState.maxValue)
                                                    )
                                                }
                                                lastAction = if (dy < 0f) "Scrolling down ↓" else "Scrolling up ↑"
                                                lastMidY = midY
                                            }
                                        }
                                        pressed.forEach { it.consume() }
                                        continue
                                    }

                                    if (twoFinger) {
                                        pressed.forEach { it.consume() }
                                        continue
                                    }

                                    val change = pressed.firstOrNull { it.id == down.id } ?: pressed.first()
                                    if (change.changedToUp()) {
                                        pointerDown = false
                                        change.consume()
                                        break
                                    }
                                    val curRoot = Offset(
                                        arenaBounds.left + change.position.x,
                                        arenaBounds.top + change.position.y
                                    )
                                    lastUpPos = curRoot
                                    val totalDist = hypot(curRoot.x - downRoot.x, curRoot.y - downRoot.y)
                                    val isFirstDrag = !moved && totalDist > slop
                                    if (isFirstDrag) {
                                        moved = true
                                        holdJob.cancel()
                                        armed = false
                                        isHoldArmed = false
                                    }
                                    if (moved && arenaBounds.width > 10f && arenaBounds.height > 10f) {
                                        val dx = curRoot.x - lastRoot.x
                                        val dy = curRoot.y - lastRoot.y
                                        val dt = (change.uptimeMillis - lastTime).coerceAtLeast(1L)
                                        val next = CursorMotionMath.stepCursor(
                                            mode = settings.mode,
                                            settings = settings,
                                            currentTipX = tipInRoot.x - arenaBounds.left,
                                            currentTipY = tipInRoot.y - arenaBounds.top,
                                            downRawX = downRoot.x - arenaBounds.left,
                                            downRawY = downRoot.y - arenaBounds.top,
                                            curRawX = curRoot.x - arenaBounds.left,
                                            curRawY = curRoot.y - arenaBounds.top,
                                            dxPx = dx,
                                            dyPx = dy,
                                            dtMs = dt,
                                            density = density,
                                            boundsWidth = arenaBounds.width,
                                            boundsHeight = arenaBounds.height,
                                            anchorOffsetOnDragStart = isFirstDrag
                                        )
                                        tipInRoot = Offset(
                                            arenaBounds.left + next.x,
                                            arenaBounds.top + next.y
                                        )
                                    }
                                    fingerInRoot = curRoot
                                    lastRoot = curRoot
                                    lastTime = change.uptimeMillis
                                    change.consume()
                                }

                                holdJob.cancel()
                                isTouching = false
                                isHoldArmed = false
                                val finalDist = hypot(lastUpPos.x - downRoot.x, lastUpPos.y - downRoot.y)
                                when {
                                    twoFinger -> Unit
                                    armed -> fireGestureAtTip(isLongPress = true)
                                    !moved && finalDist <= tapSlop -> fireGestureAtTip(isLongPress = false)
                                }
                            }
                        }
                    }
            )

            // Floating laptop arrow drawn cleanly over the entire arena
            if (tipInitialized) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val localTip = Offset(tipInRoot.x - arenaBounds.left, tipInRoot.y - arenaBounds.top)
                    val localFinger = Offset(fingerInRoot.x - arenaBounds.left, fingerInRoot.y - arenaBounds.top)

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

                    if (isHoldArmed) {
                        drawCircle(
                            color = AmberOffset.copy(alpha = 0.25f),
                            radius = 15.dp.toPx(),
                            center = localTip
                        )
                        drawCircle(
                            color = AmberOffset,
                            radius = 13.dp.toPx(),
                            center = localTip,
                            style = Stroke(width = 2.6.dp.toPx())
                        )
                    }

                    if (rippleAnim.value < 1f) {
                        val localRipple = Offset(ripplePos.x - arenaBounds.left, ripplePos.y - arenaBounds.top)
                        val color = if (rippleIsLong) AmberOffset else Color(settings.style.accentArgb)
                        drawCircle(
                            color = color.copy(alpha = (1f - rippleAnim.value) * 0.85f),
                            radius = 4.dp.toPx() + (if (rippleIsLong) 34.dp.toPx() else 22.dp.toPx()) * rippleAnim.value,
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

        // Compact inline tuning steppers below arena (always directly tappable!)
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
    }
}

@Composable
private fun MiniTargetIcon(
    icon: ImageVector,
    hovered: Boolean,
    onBounds: (Rect) -> Unit
) {
    val bg by animateColorAsState(
        if (hovered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
        label = "miniBg"
    )
    Surface(
        modifier = Modifier
            .size(38.dp)
            .onGloballyPositioned { onBounds(it.boundsInRoot()) },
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
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(42.dp)
            .onGloballyPositioned { onBounds(it.boundsInRoot()) },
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
