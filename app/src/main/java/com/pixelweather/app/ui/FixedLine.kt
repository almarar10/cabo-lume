package com.pixelweather.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import kotlin.math.roundToInt

/** Part of a line over the baseline, as in Roboto. */
private const val BASELINE_SHARE = 0.79f

/** Of a line of Roboto, in font sizes. */
private const val LINE_HEIGHT = 1.18f

/** From the middle of a line to its baseline, in font sizes. */
private const val MIDDLE_TO_BASELINE = 0.34f

/**
 * A line of text exactly [height] tall, with the letters always in the same place. `lineHeight` is not
 * enough: if a character comes from another font, as the space does in some phones, Android makes
 * the line taller and pushes the letters down.
 */
internal fun Modifier.fixedLine(height: TextUnit): Modifier = layout { measurable, constraints ->
    val text = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val line = height.roundToPx()
    val baseline = text[FirstBaseline]
    layout(text.width, line) {
        text.place(0, if (baseline == AlignmentLine.Unspecified) 0 else (line * BASELINE_SHARE).roundToInt() - baseline)
    }
}

/** The lines of [layout], one text for each, so that all of them are equally close. See [fixedLine]. */
@Composable
internal fun EvenLines(layout: TextLayoutResult, color: Color) {
    val text = layout.layoutInput.text.text
    val style = layout.layoutInput.style
    // Large text grows less than small text, so the height comes from the final size of the letters.
    val height = with(LocalDensity.current) { (style.fontSize.toPx() * LINE_HEIGHT).toSp() }
    Column {
        for (line in 0 until layout.lineCount) {
            val end = if (line == layout.lineCount - 1) text.length else layout.getLineEnd(line)
            Text(
                text = text.substring(layout.getLineStart(line), end).trim(),
                modifier = Modifier.fixedLine(height),
                color = color,
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Top of a text of one line, to draw it centred on [center] whatever the height of its line. */
internal fun TextLayoutResult.topCenteredOn(center: Float): Float {
    val fontSize = with(layoutInput.density) { layoutInput.style.fontSize.toPx() }
    return center + MIDDLE_TO_BASELINE * fontSize - firstBaseline
}
