package com.pixelweather.app.scene

import com.pixelweather.app.model.DayForecast
import com.pixelweather.app.model.HourDetails
import com.pixelweather.app.model.HourlyWeather
import com.pixelweather.app.model.WeatherCondition
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PuffinTest {

    @Test
    fun itsPoseFollowsTheWeatherTheHourAndTheCold() {
        fun pose(hour: Int, condition: WeatherCondition, feelsLike: Double = 15.0): PuffinPose? {
            val hours = List(24) { HourlyWeather(it, 15, condition, HourDetails(feelsLikeCelsius = feelsLike)) }
            return SceneLook.of(DayForecast("Cabo Lume", 7f, 19f, hours), hour).puffin
        }
        assertEquals(PuffinPose.RESTING, pose(13, WeatherCondition.CLEAR))
        assertEquals(PuffinPose.COAT, pose(13, WeatherCondition.CLEAR, feelsLike = 7.9))
        assertEquals(PuffinPose.COAT, pose(13, WeatherCondition.SNOW))
        assertEquals(PuffinPose.ASLEEP, pose(23, WeatherCondition.CLOUDY, feelsLike = 2.0))
        assertEquals(PuffinPose.UMBRELLA, pose(23, WeatherCondition.RAIN))
        assertEquals(PuffinPose.SHELTERED, pose(23, WeatherCondition.THUNDERSTORM))
    }

    /** It is always whole and only changes its place: not the lighthouse, the texts or the panel. */
    @Test
    fun itStaysInItsPlaceInAnySize() {
        for ((width, height) in listOf(180 to 258, 200 to 296, 201 to 378, 224 to 423)) {
            val groundY = height - 106
            val geometry = SceneGeometry(width, height, groundY)
            val renderer = SceneRenderer(width, height, groundY)
            val (without, with) = List(2) { PixelBuffer(width, height) }
            for (pose in PuffinPose.entries) for (time in listOf(0f, 1.8f, 3f)) {
                val look = SceneLook(ScenePhase.NIGHT, WeatherCondition.SNOW)
                val input = SceneInput(23f, 6.6f, 19.9f, time, look)
                renderer.render(input, without)
                renderer.render(input.copy(look = look.copy(puffin = pose)), with)
                val name = "$pose at $time s in $width x $height"
                var accents = 0
                for (y in 0 until height) for (x in 0 until width) {
                    if (with[x, y] == without[x, y]) continue
                    if (with[x, y] == ScenePalette.of(look).accent) accents++
                    assertTrue("$name paints at $x,$y", y in geometry.towerBaseY + 1 until groundY)
                    assertTrue("$name reaches the bubble at $x,$y", x < PuffinSpot.right(width) + 1)
                }
                assertTrue("$name shows its beak", accents >= 20)
            }
        }
    }

    @Test
    fun itBlinksAndTheSamePoseIsTheSamePicture() {
        fun frame(time: Float) = PixelBuffer(200, 345).also {
            val look = SceneLook(ScenePhase.DAY, WeatherCondition.CLEAR, PuffinPose.RESTING)
            SceneRenderer(200, 345, 267).render(SceneInput(13f, 6.6f, 19.9f, time, look), it)
        }
        val palette = ScenePalette.of(SceneLook(ScenePhase.DAY, WeatherCondition.CLEAR))
        val (eyeX, eyeY) = PuffinSpot.left(200) + 11 to PuffinSpot.feet(267, 1f) - 24
        assertEquals(palette.ink, frame(0f)[eyeX, eyeY])
        assertEquals(palette.glow, frame(1.8f)[eyeX, eyeY])
        assertArrayEquals(frame(3f).pixels, frame(3f).pixels)
    }
}
