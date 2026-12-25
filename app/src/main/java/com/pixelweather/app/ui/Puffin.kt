package com.pixelweather.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.sp
import com.pixelweather.app.R
import com.pixelweather.app.scene.PuffinSpot
import com.pixelweather.app.scene.ScenePalette
import com.pixelweather.app.scene.SpeechBubble
import kotlin.math.ceil
import kotlin.math.max

/** What the puffin says, over the sea at its right. It grows upwards, always under the lighthouse. */
@Composable
internal fun PuffinBubble(text: String, palette: ScenePalette, metrics: CardMetrics) {
    val cell = metrics.cell
    val left = PuffinSpot.right(metrics.columns) + SpeechBubble.TAIL
    val bottom = PuffinSpot.feet(metrics.groundY, metrics.columns / 200f) - PuffinSpot.TAIL_ROW + SpeechBubble.TAIL_TO_BOTTOM
    val density = LocalDensity.current
    fun cells(count: Int) = with(density) { (count * cell).toDp() }

    // Read only while drawing: with the hours the palette changes all the time.
    val ink = animateColorAsState(Color(palette.ink), label = "bubbleInk")
    val glow = animateColorAsState(Color(palette.glow), label = "bubble")
    // A text of several lines asks for all the width, also if its lines are shorter.
    val lines = remember { arrayOfNulls<TextLayoutResult>(1) }
    Box(
        Modifier.absoluteOffset(cells(left)).size(cells(metrics.columns - left - BUBBLE_MARGIN), cells(bottom)),
        contentAlignment = Alignment.BottomStart,
    ) {
        BasicText(
            text,
            onTextLayout = { lines[0] = it },
            modifier = KEPT_AS_IMAGE
                .drawBehind {
                    SpeechBubble.draw(size.width.toInt() / cell, size.height.toInt() / cell) { x, y, width, height, outline ->
                        drawRect(
                            color = if (outline) ink.value else glow.value,
                            topLeft = Offset((x * cell).toFloat(), (y * cell).toFloat()),
                            size = Size((width * cell).toFloat(), (height * cell).toFloat()),
                        )
                    }
                }
                .wholeCells(cell) { lines[0]?.run { (0 until lineCount).maxOf { getLineRight(it) } } }
                .padding(horizontal = cells(SpeechBubble.PADDING), vertical = cells(SpeechBubble.PADDING - 1)),
            style = LocalTextStyle.current.merge(fontSize = 14.sp, fontWeight = FontWeight.Medium, lineBreak = LineBreak.Heading),
            color = { ink.value },
        )
    }
}

/** Fits the text, whose width is known after measuring it, and rounds the size up to the grid of the scene. */
private fun Modifier.wholeCells(cell: Int, textWidth: () -> Float?) = layout { measurable, constraints ->
    val content = measurable.measure(constraints)
    val needed = textWidth()?.let { ceil(it).toInt() + 2 * SpeechBubble.PADDING * cell } ?: content.width
    val width = (needed.coerceAtMost(content.width) + cell - 1) / cell * cell
    val height = max((content.height + cell - 1) / cell, SpeechBubble.MIN_ROWS) * cell
    layout(width, height) { content.place(0, (height - content.height) / 2) }
}

/** Goes through the 24 hours, or stops. */
@Composable
internal fun PlayButton(playing: Boolean, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(if (playing) R.string.play_stop else R.string.play_day)
    Box(
        modifier
            .then(KEPT_AS_IMAGE)
            .size(TOUCH_SIZE)
            .clip(PixelCorners)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        PixelImage(if (playing) PixelIcon.STOP else PixelIcon.PLAY, color)
    }
}

/** Columns between the bubble and the edge of the card. */
private const val BUBBLE_MARGIN = 6
