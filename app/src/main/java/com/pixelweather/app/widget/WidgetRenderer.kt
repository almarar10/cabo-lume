package com.pixelweather.app.widget

import com.pixelweather.app.model.DayForecast
import com.pixelweather.app.scene.CursorIcon
import com.pixelweather.app.scene.PixelBuffer
import com.pixelweather.app.scene.PuffinSpot
import com.pixelweather.app.scene.SceneInput
import com.pixelweather.app.scene.SceneLook
import com.pixelweather.app.scene.ScenePalette
import com.pixelweather.app.scene.SceneRenderer
import com.pixelweather.app.scene.TemperatureRenderer
import com.pixelweather.app.ui.HourTrack
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Size of a widget on the pixel grid. The last column and row can be cut by the edge. */
data class WidgetMetrics(val cell: Int, val columns: Int, val rows: Int) {
    /** Row where the bars panel starts. */
    val groundY: Int get() = rows - PANEL_ROWS

    /** Widgets are wide and short: there the height decides the size of the landscape. */
    val scale: Float get() = min(columns / CARD_COLUMNS, groundY / CARD_GROUND)
    val track: HourTrack = HourTrack.fit(columns, MARGIN)

    /** Row under the feet of the puffin. */
    val puffinFeet: Int get() = PuffinSpot.feet(groundY, scale)

    companion object {
        const val MARGIN = 7
        const val PANEL_ROWS = 30

        /** Proportions of the card the landscape was designed for. */
        private const val CARD_COLUMNS = 200f
        private const val CARD_GROUND = 190f
        private const val TARGET_ROWS = 165f
        private const val MIN_COLUMNS = 150
        private const val MIN_ROWS = 115

        fun fit(widthPx: Int, heightPx: Int): WidgetMetrics {
            var cell = min(widthPx / CARD_COLUMNS, heightPx / TARGET_ROWS).roundToInt().coerceAtLeast(1)
            while (cell > 1 && (widthPx / cell < MIN_COLUMNS || heightPx / cell < MIN_ROWS)) cell--
            return WidgetMetrics(
                cell = cell,
                columns = ((widthPx + cell - 1) / cell).coerceAtLeast(MIN_COLUMNS),
                rows = ((heightPx + cell - 1) / cell).coerceAtLeast(MIN_ROWS),
            )
        }
    }
}

/** Draws the landscape, the temperature and the bars of an hour. The texts are drawn over it. */
class WidgetRenderer(private val metrics: WidgetMetrics) {
    val buffer = PixelBuffer(metrics.columns, metrics.rows)

    private val scene = SceneRenderer(metrics.columns, metrics.rows, metrics.groundY, metrics.scale)
    private val digits = PixelBuffer(TemperatureRenderer.WIDTH, TemperatureRenderer.HEIGHT)

    /** First row free under the lighthouse. */
    val towerBottom: Int get() = scene.towerBottom

    /**
     * @param degrees temperature of the hour, in the unit of the user.
     * @param textBottom first row free under the texts. In a small widget they leave no room for the puffin.
     */
    fun render(
        forecast: DayForecast, hour: Int, degrees: Int, moonCycle: Float, timeSeconds: Float, textBottom: Int = DIGITS_BOTTOM,
    ) {
        val look = look(forecast, hour).let { if (fitsPuffin(textBottom)) it else it.copy(puffin = null) }
        val palette = ScenePalette.of(look)
        scene.render(
            SceneInput(
                hour = hour.toFloat(),
                sunriseHour = forecast.sunriseHour,
                sunsetHour = forecast.sunsetHour,
                timeSeconds = timeSeconds,
                look = look,
                textBottom = DIGITS_BOTTOM,
                moonCycle = moonCycle,
            ),
            buffer,
        )
        drawDigits(degrees, palette)
        drawBars(forecast, hour, palette)
        drawCursor(CursorIcon.of(look.condition, look.phase), hour, palette)
    }

    fun fitsPuffin(textBottom: Int): Boolean = metrics.puffinFeet - PuffinSpot.HEIGHT >= textBottom

    private fun drawDigits(degrees: Int, palette: ScenePalette) {
        TemperatureRenderer.render(digits, degrees.toFloat(), palette.glow, palette.ink)
        val first = TemperatureRenderer.contentLeft(degrees)
        for (y in 0 until digits.height) for (x in first until digits.width) {
            val color = digits[x, y]
            if (color != 0) set(WidgetMetrics.MARGIN + x - first, DIGITS_TOP - TemperatureRenderer.TOP_PADDING + y, color)
        }
    }

    private fun drawBars(forecast: DayForecast, hour: Int, palette: ScenePalette) {
        val range = (forecast.maxTemperature - forecast.minTemperature).coerceAtLeast(1)
        val track = metrics.track
        val center = track.centerAt(hour.toFloat())
        for (entry in forecast.hours) {
            val left = track.barLeft(entry.hour)
            // Leave room for the icon.
            if (abs(left + track.barWidth / 2f - center) < (CursorIcon.SIZE + track.barWidth) / 2f) continue
            val share = (entry.temperatureCelsius - forecast.minTemperature).toFloat() / range
            val height = (MIN_BAR_ROWS + share * (MAX_BAR_ROWS - MIN_BAR_ROWS)).roundToInt()
            val color = if (entry.hour < hour) palette.light else palette.mid
            for (y in 0 until height) for (x in 0 until track.barWidth) {
                // Wet hours are a chequerboard, as in the app.
                if (!entry.condition.isWet || y == 0 || (x + y) % 2 == 0) {
                    set(left + x, metrics.groundY + BAR_BASE_ROW - height + y, color)
                }
            }
        }
    }

    private fun drawCursor(icon: CursorIcon, hour: Int, palette: ScenePalette) {
        val left = (metrics.track.centerAt(hour.toFloat()) - CursorIcon.SIZE / 2f).roundToInt()
        val top = metrics.groundY + CURSOR_CENTER_ROW - CursorIcon.SIZE / 2
        for (y in 0 until CursorIcon.SIZE) for (x in 0 until CursorIcon.SIZE) {
            if (icon.covers(x, y)) set(left + x, top + y, palette.glow)
        }
    }

    private fun set(x: Int, y: Int, color: Int) {
        if (x in 0 until buffer.width && y in 0 until buffer.height) buffer.pixels[y * buffer.width + x] = color
    }

    companion object {
        const val DIGITS_TOP = 8
        const val DIGITS_ROWS = 46
        const val DIGITS_BOTTOM = DIGITS_TOP + DIGITS_ROWS + 1

        private const val BAR_BASE_ROW = 25
        private const val CURSOR_CENTER_ROW = 16
        private const val MIN_BAR_ROWS = 4
        private const val MAX_BAR_ROWS = 19

        /** Time for the beam of the lighthouse to go round. */
        private const val BEAM_SECONDS = 7f

        fun look(forecast: DayForecast, hour: Int) = SceneLook.of(forecast, hour)

        /**
         * Instants of [frames] pictures that repeat without a jump: a turn of the lighthouse at night
         * and a few waves by day.
         */
        fun times(look: SceneLook, frames: Int): List<Float> {
            if (frames <= 1) return listOf(START_SECONDS)
            val step = when {
                look.isNight -> BEAM_SECONDS / frames
                else -> 0.4f
            }
            return List(frames) { START_SECONDS + it * step }
        }

        /** Order to show the pictures. By day the sea comes and goes; rain never goes up. */
        fun order(look: SceneLook, frames: Int): List<Int> {
            val forward = (0 until frames).toList()
            return if (look.isNight || look.condition.isWet) forward else forward + (frames - 2 downTo 1)
        }

        /** The beam points away from the tower and the clouds are spread. */
        private const val START_SECONDS = 13.5f
    }
}
