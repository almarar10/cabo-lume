package com.pixelweather.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.pixelweather.app.R
import com.pixelweather.app.model.DayForecast
import com.pixelweather.app.scene.CursorIcon
import com.pixelweather.app.scene.Dither
import com.pixelweather.app.scene.ScenePalette
import kotlin.math.abs
import kotlin.math.roundToInt

/** Panel rows, measured from the top of the panel. */
internal const val CURSOR_CENTER_ROW = 31
private const val LABEL_CENTER_ROW = 12
private const val BAR_BASE_ROW = 50
private const val AXIS_CENTER_ROW = 60
private const val MIN_BAR_ROWS = 6
private const val MAX_BAR_ROWS = 30
private const val AXIS_STEP_HOURS = 6

/** The 24 bars with the draggable cursor. TalkBack sees them as one slider. */
@Composable
internal fun HourBars(
    forecast: DayForecast,
    metrics: CardMetrics,
    selectedHour: Int,
    /** Smoothed cursor position; read only while drawing. */
    cursorPosition: () -> Float,
    palette: ScenePalette,
    icon: CursorIcon,
    /** Text over the cursor. */
    hourLabel: String,
    formats: Formats,
    haptics: Boolean,
    selectionDescription: String,
    onScrub: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val past by animateColorAsState(Color(palette.light), tween(COLOR_MILLIS), label = "past")
    val future by animateColorAsState(Color(palette.mid), tween(COLOR_MILLIS), label = "future")
    val glow by animateColorAsState(Color(palette.glow), tween(COLOR_MILLIS), label = "glow")

    // One change at a time: an icon that arrives halfway waits, or the shape would jump.
    val latestIcon by rememberUpdatedState(icon)
    var previousIcon by remember { mutableStateOf(icon) }
    var shownIcon by remember { mutableStateOf(icon) }
    val iconProgress = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        snapshotFlow { latestIcon }.collect { next ->
            if (next == shownIcon) return@collect
            iconProgress.snapTo(0f)
            previousIcon = shownIcon
            shownIcon = next
            iconProgress.animateTo(1f, tween(ICON_MILLIS))
        }
    }

    val feedback = LocalHapticFeedback.current
    var lastHour by remember { mutableIntStateOf(selectedHour) }
    LaunchedEffect(selectedHour) {
        if (haptics && selectedHour != lastHour) feedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
        lastHour = selectedHour
    }

    // Room for every hour label plus the axis, so dragging does not measure text again.
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val scrub by rememberUpdatedState(onScrub)
    val scrubEnd by rememberUpdatedState(onScrubEnd)
    val description = stringResource(R.string.hour_selector)
    val axisLabels = (0 until forecast.hours.size step AXIS_STEP_HOURS).map(formats::hour)

    Canvas(
        modifier
            .semantics {
                contentDescription = description
                stateDescription = selectionDescription
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = selectedHour.toFloat(),
                    range = 0f..HourTrack.LAST_HOUR,
                    steps = forecast.hours.size - 2,
                )
                setProgress { value ->
                    scrub(value)
                    scrubEnd()
                    true
                }
            }
            .pointerInput(metrics) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    scrub(metrics.track.positionAt(down.position.x / metrics.cell))
                    try {
                        horizontalDrag(down.id) { change ->
                            change.consume()
                            scrub(metrics.track.positionAt(change.position.x / metrics.cell))
                        }
                    } finally {
                        scrubEnd()
                    }
                }
            },
    ) {
        val position = cursorPosition()
        drawBars(forecast, metrics, position, past, future)
        drawAxis(measurer, axisLabels, metrics, past)
        drawCursor(metrics, position, previousIcon, shownIcon, iconProgress.value, glow)
        drawCursorLabel(measurer, hourLabel, metrics, position, glow)
    }
}

private fun DrawScope.drawCells(x: Int, y: Int, width: Int, height: Int, cell: Int, color: Color) {
    drawRect(
        color = color,
        topLeft = Offset((x * cell).toFloat(), (y * cell).toFloat()),
        size = Size((width * cell).toFloat(), (height * cell).toFloat()),
    )
}

private fun DrawScope.drawBars(
    forecast: DayForecast,
    metrics: CardMetrics,
    position: Float,
    past: Color,
    future: Color,
) {
    val range = (forecast.maxTemperature - forecast.minTemperature).coerceAtLeast(1)
    val track = metrics.track
    for (entry in forecast.hours) {
        val distance = abs(entry.hour - position)
        if (distance < 0.5f) continue
        val share = (entry.temperatureCelsius - forecast.minTemperature).toFloat() / range
        val full = MIN_BAR_ROWS + share * (MAX_BAR_ROWS - MIN_BAR_ROWS)
        // Bars next to the cursor duck so the icon has room.
        val room = ((distance - 0.9f) / 0.9f).coerceIn(0f, 1f)
        val rows = (full * room).roundToInt().coerceAtLeast(1)
        val color = if (entry.hour < position) past else future
        val left = track.barLeft(entry.hour)
        val top = BAR_BASE_ROW - rows
        if (!entry.condition.isWet) {
            drawCells(left, top, track.barWidth, rows, metrics.cell, color)
            continue
        }
        for (y in 0 until rows) {
            for (x in 0 until track.barWidth) {
                if (y == 0 || (x + y) % 2 == 0) drawCells(left + x, top + y, 1, 1, metrics.cell, color)
            }
        }
    }
}

private fun DrawScope.drawCursor(
    metrics: CardMetrics,
    position: Float,
    previous: CursorIcon,
    icon: CursorIcon,
    progress: Float,
    color: Color,
) {
    val left = (metrics.track.centerAt(position) - CursorIcon.SIZE / 2f).roundToInt()
    val top = CURSOR_CENTER_ROW - CursorIcon.SIZE / 2
    for (y in 0 until CursorIcon.SIZE) {
        // Merge neighbouring cells of a row into one rectangle.
        var start = -1
        for (x in 0..CursorIcon.SIZE) {
            val shown = if (progress >= 1f || Dither.covers(progress, x, y)) icon else previous
            val filled = shown.covers(x, y)
            if (filled && start < 0) start = x
            if (!filled && start >= 0) {
                drawCells(left + start, top + y, x - start, 1, metrics.cell, color)
                start = -1
            }
        }
    }
}

private fun DrawScope.drawAxis(measurer: TextMeasurer, labels: List<String>, metrics: CardMetrics, color: Color) {
    labels.forEachIndexed { index, label ->
        val layout = measurer.measure(label, AXIS_STYLE)
        drawText(
            textLayoutResult = layout,
            color = color,
            topLeft = Offset(
                x = (metrics.track.barLeft(index * AXIS_STEP_HOURS) * metrics.cell).toFloat(),
                y = layout.topCenteredOn((AXIS_CENTER_ROW * metrics.cell).toFloat()),
            ),
        )
    }
}

private fun DrawScope.drawCursorLabel(
    measurer: TextMeasurer,
    label: String,
    metrics: CardMetrics,
    position: Float,
    color: Color,
) {
    val layout = measurer.measure(label, LABEL_STYLE)
    val margin = CardMetrics.MARGIN * metrics.cell.toFloat()
    val centered = metrics.track.centerAt(position) * metrics.cell - layout.size.width / 2f
    drawText(
        textLayoutResult = layout,
        color = color,
        topLeft = Offset(
            x = centered.coerceIn(margin, size.width - margin - layout.size.width),
            y = layout.topCenteredOn((LABEL_CENTER_ROW * metrics.cell).toFloat()),
        ),
    )
}

private const val COLOR_MILLIS = 350
private const val ICON_MILLIS = 220
private val LABEL_STYLE = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium)
private val AXIS_STYLE = TextStyle(fontSize = 12.sp)
