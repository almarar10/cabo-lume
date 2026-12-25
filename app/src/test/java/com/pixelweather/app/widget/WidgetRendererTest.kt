package com.pixelweather.app.widget

import com.pixelweather.app.model.DayForecast
import com.pixelweather.app.model.HourlyWeather
import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.SceneLook
import com.pixelweather.app.scene.ScenePalette
import com.pixelweather.app.scene.ScenePhase
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetRendererTest {

    private fun day(condition: WeatherCondition = WeatherCondition.CLEAR) =
        DayForecast("Madrid", 7f, 20f, List(24) { HourlyWeather(it, it, condition) })

    @Test
    fun fillsAnySizeWithWholeCells() {
        for (width in 300..2400 step 70) for (height in 220..1800 step 70) {
            val metrics = WidgetMetrics.fit(width, height)
            assertTrue("$width x $height", metrics.columns * metrics.cell >= width && metrics.rows * metrics.cell >= height)
            val track = metrics.track
            assertTrue("$width x $height", track.barLeft(0) >= 0 && track.barLeft(23) + track.barWidth <= metrics.columns)
            assertTrue("$width x $height", metrics.groundY > WidgetRenderer.DIGITS_BOTTOM)
        }
    }

    @Test
    fun drawsEverySizeHourAndWeatherOnlyWithItsPalette() {
        for ((width, height) in listOf(1080 to 540, 450 to 330, 510 to 540, 1200 to 330, 900 to 1400)) {
            val renderer = WidgetRenderer(WidgetMetrics.fit(width, height))
            for (condition in WeatherCondition.entries) for (hour in listOf(0, 7, 13, 19, 23)) {
                val day = day(condition)
                renderer.render(day, hour, -12, 0.3f, 13.5f)
                val palette = ScenePalette.of(WidgetRenderer.look(day, hour))
                val colors = setOf(palette.ink, palette.shade, palette.mid, palette.light, palette.glow, palette.accent)
                assertEquals("$width x $height $condition $hour", emptySet<Int>(), renderer.buffer.pixels.toSet() - colors)
            }
        }
    }

    @Test
    fun theBarsBeforeTheHourAreLighterAndTheHourHasNoBar() {
        val metrics = WidgetMetrics.fit(1080, 540)
        val renderer = WidgetRenderer(metrics)
        renderer.render(day(), 12, 12, 0.5f, 13.5f)
        val palette = ScenePalette.of(WidgetRenderer.look(day(), 12))
        fun foot(hour: Int) = renderer.buffer[metrics.track.barLeft(hour), metrics.groundY + 24]
        assertEquals(palette.light, foot(3))
        assertEquals(palette.mid, foot(20))
        assertEquals(palette.ink, foot(12))
    }

    @Test
    fun theSameHourIsTheSamePicture() {
        val pictures = List(2) {
            WidgetRenderer(WidgetMetrics.fit(1080, 540)).run {
                render(day(WeatherCondition.RAIN), 5, 5, 0.5f, 13.5f)
                buffer.pixels
            }
        }
        assertArrayEquals(pictures[0], pictures[1])
    }

    @Test
    fun theAnimationRepeatsWithoutAJump() {
        val night = SceneLook(ScenePhase.NIGHT, WeatherCondition.CLEAR)
        val day = SceneLook(ScenePhase.DAY, WeatherCondition.CLEAR)
        val rain = SceneLook(ScenePhase.DAY, WeatherCondition.RAIN)
        assertEquals(listOf(0, 1, 2, 3), WidgetRenderer.order(night, 4))
        assertEquals(listOf(0, 1, 2, 3, 2, 1), WidgetRenderer.order(day, 4))
        assertEquals(listOf(0, 1, 2, 3), WidgetRenderer.order(rain, 4))
        assertEquals(listOf(0), WidgetRenderer.order(day, 1))
        assertEquals(listOf(0, 1), WidgetRenderer.order(day, 2))
        val times = WidgetRenderer.times(night, 4)
        assertEquals(7f, times.last() + (times[1] - times[0]) - times.first(), 0.001f)
    }
}
