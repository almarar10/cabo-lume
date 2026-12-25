package com.pixelweather.app.scene

import org.junit.Assert.assertEquals
import org.junit.Test

class TemperatureRendererTest {

    /** The heading uses the room to the left of the digits, so nothing may be drawn there. */
    @Test
    fun nothingIsDrawnLeftOfTheContent() {
        val buffer = PixelBuffer(TemperatureRenderer.WIDTH, TemperatureRenderer.HEIGHT)
        for (temperature in -40..125) {
            TemperatureRenderer.render(buffer, temperature.toFloat(), color = -1, shadowColor = -2)
            val first = (0 until buffer.width).first { x ->
                (0 until buffer.height).any { y -> buffer.pixels[y * buffer.width + x] != 0 }
            }
            assertEquals("$temperature", true, first in TemperatureRenderer.contentLeft(temperature)..buffer.width)
        }
    }

    @Test
    fun aHundredDegreesShowsItsHundreds() {
        fun pixels(value: Float) = PixelBuffer(TemperatureRenderer.WIDTH, TemperatureRenderer.HEIGHT)
            .also { TemperatureRenderer.render(it, value, -1, -2) }.pixels.count { it != 0 }
        assertEquals(true, pixels(100f) > pixels(0f) + pixels(1f) / 2)
        assertEquals(0, TemperatureRenderer.contentLeft(104))
    }
}
