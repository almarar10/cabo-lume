package com.pixelweather.app.ui

import com.pixelweather.app.model.HOURS_PER_DAY
import kotlin.math.roundToInt

/** Horizontal placement of the 24 bars, in cells. */
data class HourTrack(val left: Int, val stride: Int, val barWidth: Int) {

    fun barLeft(hour: Int): Int = left + hour * stride

    /** Centre of the cursor for a fractional hour. */
    fun centerAt(position: Float): Float = left + barWidth / 2f + position * stride

    /** Fractional hour under a horizontal cell coordinate, clamped to the day. */
    fun positionAt(x: Float): Float = ((x - left - barWidth / 2f) / stride).coerceIn(0f, LAST_HOUR)

    companion object {
        const val LAST_HOUR = (HOURS_PER_DAY - 1).toFloat()

        fun fit(columns: Int, margin: Int): HourTrack {
            val stride = ((columns - 2 * margin) / HOURS_PER_DAY).coerceAtLeast(2)
            val barWidth = (stride * 0.6f).roundToInt().coerceAtLeast(1)
            val used = stride * (HOURS_PER_DAY - 1) + barWidth
            return HourTrack(left = (columns - used) / 2, stride = stride, barWidth = barWidth)
        }
    }
}

/** Card size on the pixel grid. Every cell is [cell] x [cell] screen pixels, always an integer. */
data class CardMetrics(val cell: Int, val columns: Int, val rows: Int) {
    val widthPx: Int get() = columns * cell
    val heightPx: Int get() = rows * cell

    /** Row where the controls panel starts. */
    val groundY: Int get() = rows - PANEL_ROWS
    val track: HourTrack = HourTrack.fit(columns, MARGIN)

    companion object {
        const val MARGIN = 13
        const val PANEL_ROWS = 106
        private const val TARGET_COLUMNS = 200
        private const val MIN_COLUMNS = 180
        private const val MAX_COLUMNS = 224
        private const val MIN_ROWS = 258
        private const val MAX_ASPECT = 1.89f

        /** Largest card that fits, about 200 cells wide. Null when there is no usable space. */
        fun fit(availableWidth: Int, availableHeight: Int): CardMetrics? {
            if (availableWidth < MIN_COLUMNS || availableHeight < MIN_ROWS) return null
            var cell = (availableWidth / TARGET_COLUMNS.toFloat()).roundToInt().coerceAtLeast(1)
            while (cell > 1 && (availableWidth / cell < MIN_COLUMNS || availableHeight / cell < MIN_ROWS)) cell--
            val columns = (availableWidth / cell).coerceAtMost(MAX_COLUMNS)
            val rows = (availableHeight / cell).coerceAtMost((columns * MAX_ASPECT).roundToInt())
            return CardMetrics(cell, columns, rows)
        }
    }
}
