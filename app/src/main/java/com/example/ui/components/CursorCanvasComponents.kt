package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.CursorStyle
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.MonoMetricStyle

/**
 * Draws the exact same ergonomic laptop pointer polygon used by the live system overlay,
 * with its sharp tip hotspot anchored precisely at [tip].
 */
fun DrawScope.drawLaptopCursor(
    tip: Offset,
    sizePx: Float,
    style: CursorStyle,
    shadowAlpha: Float = 0.34f,
    isDragLocked: Boolean = false
) {
    val fill = Color(style.fillArgb)
    val stroke = Color(style.strokeArgb)
    val accent = Color(style.accentArgb)

    val path = Path().apply {
        moveTo(0f, 0f)
        lineTo(0f, sizePx * 0.84f)
        lineTo(sizePx * 0.21f, sizePx * 0.64f)
        lineTo(sizePx * 0.36f, sizePx * 0.96f)
        lineTo(sizePx * 0.49f, sizePx * 0.90f)
        lineTo(sizePx * 0.34f, sizePx * 0.58f)
        lineTo(sizePx * 0.61f, sizePx * 0.58f)
        close()
    }

    if (isDragLocked) {
        drawCircle(
            color = Color(0xFFFBBF24),
            radius = (sizePx * 0.3f).coerceAtLeast(10f),
            center = tip,
            style = Stroke(width = 2.5.dp.toPx())
        )
    }

    if (style.isPrecisionRing) {
        drawCircle(
            color = accent.copy(alpha = 0.85f),
            radius = (sizePx * 0.24f).coerceAtLeast(6.dp.toPx()),
            center = tip,
            style = Stroke(width = 1.8.dp.toPx())
        )
    }

    // Soft realistic offset shadow
    translate(left = tip.x + 1.8.dp.toPx(), top = tip.y + 2.4.dp.toPx()) {
        drawPath(path = path, color = Color(0xFF040812).copy(alpha = shadowAlpha))
    }

    val strokeWidth = (sizePx * 0.056f).coerceIn(1.4.dp.toPx(), 3.2.dp.toPx())
    translate(left = tip.x, top = tip.y) {
        drawPath(path = path, color = fill)
        drawPath(
            path = path,
            color = stroke,
            style = Stroke(width = strokeWidth, join = StrokeJoin.Round, cap = StrokeCap.Round)
        )
        if (style.isPrecisionRing) {
            drawCircle(color = accent, radius = 2.2.dp.toPx(), center = Offset.Zero)
        }
    }
}

/**
 * Draws a dashed micro-dot coordinate trackpad grid background inside a Canvas.
 */
fun DrawScope.drawTrackpadMicroGrid(
    dotColor: Color,
    stepDp: Float = 18f
) {
    val step = stepDp.dp.toPx().coerceAtLeast(12f)
    val dotRadius = 1.05.dp.toPx()
    var y = step
    while (y < size.height - step * 0.35f) {
        var x = step
        while (x < size.width - step * 0.35f) {
            drawCircle(color = dotColor, radius = dotRadius, center = Offset(x, y))
            x += step
        }
        y += step
    }
}

/**
 * Draws a subtle dashed vertical guide beam connecting a fingertip to the floating cursor tip.
 */
fun DrawScope.drawOffsetConnector(
    finger: Offset,
    tip: Offset,
    lineColor: Color,
    fingerColor: Color
) {
    drawLine(
        color = lineColor,
        start = finger,
        end = tip,
        strokeWidth = 1.6.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()), 0f)
    )
    drawCircle(
        color = fingerColor.copy(alpha = 0.22f),
        radius = 16.dp.toPx(),
        center = finger
    )
    drawCircle(
        color = fingerColor,
        radius = 8.dp.toPx(),
        center = finger,
        style = Stroke(width = 1.8.dp.toPx())
    )
}

@Composable
fun SectionHeader(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title.uppercase(),
                style = MonoBadgeStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        trailing?.invoke()
    }
}

data class SliderPreset(
    val label: String,
    val value: Float
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrecisionSliderCard(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    presets: List<SliderPreset> = emptyList(),
    sliderTestTag: String = "",
    visualBadge: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (visualBadge != null) {
                    visualBadge()
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = valueText,
                        style = MonoMetricStyle,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (sliderTestTag.isNotEmpty()) it.testTag(sliderTestTag) else it },
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            )

            if (presets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { preset ->
                        val selected = kotlin.math.abs(value - preset.value) < 2.2f ||
                            (valueRange.endInclusive - valueRange.start < 5f &&
                                kotlin.math.abs(value - preset.value) < 0.08f)
                        val chipBg by animateColorAsState(
                            if (selected) accentColor.copy(alpha = 0.22f)
                            else MaterialTheme.colorScheme.surfaceContainer,
                            label = "presetBg"
                        )
                        val chipBorder by animateColorAsState(
                            if (selected) accentColor
                            else MaterialTheme.colorScheme.outlineVariant,
                            label = "presetBorder"
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = chipBg,
                            border = BorderStroke(1.dp, chipBorder),
                            modifier = Modifier
                                .clickable { onValueChange(preset.value) }
                        ) {
                            Text(
                                text = preset.label,
                                style = MonoBadgeStyle,
                                color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .let { if (testTag.isNotEmpty()) it.testTag(testTag) else it },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.minimumInteractiveComponentSize(),
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

/**
 * Compact miniature visual showing the vertical gap between fingertip and floating arrow.
 */
@Composable
fun MiniOffsetGauge(
    verticalOffsetDp: Float,
    style: CursorStyle,
    modifier: Modifier = Modifier
) {
    val amber = MaterialTheme.colorScheme.tertiary
    Canvas(modifier = modifier.size(width = 34.dp, height = 40.dp)) {
        val frac = (verticalOffsetDp / 220f).coerceIn(0f, 1f)
        val fingerY = size.height - 6.dp.toPx()
        val tipY = (fingerY - 5.dp.toPx()) - frac * (size.height - 17.dp.toPx())
        val cx = size.width * 0.42f

        if (fingerY - tipY > 4.dp.toPx()) {
            drawLine(
                color = amber,
                start = Offset(cx, fingerY),
                end = Offset(cx, tipY),
                strokeWidth = 1.4.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.5.dp.toPx()))
            )
        }
        drawCircle(
            color = amber.copy(alpha = 0.85f),
            radius = 3.5.dp.toPx(),
            center = Offset(cx, fingerY)
        )
        drawLaptopCursor(
            tip = Offset(cx, tipY),
            sizePx = 12.dp.toPx(),
            style = style,
            shadowAlpha = 0.2f
        )
    }
}
