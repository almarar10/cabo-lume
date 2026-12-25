package com.pixelweather.app.scene

import com.pixelweather.app.model.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class ScenePaletteTest {

    @Test
    fun eachHourGetsItsPhase() {
        val expected = mapOf(
            0 to ScenePhase.NIGHT, 5 to ScenePhase.NIGHT,
            6 to ScenePhase.DAWN, 7 to ScenePhase.DAWN, 8 to ScenePhase.DAWN,
            9 to ScenePhase.DAY, 13 to ScenePhase.DAY, 18 to ScenePhase.DAY,
            19 to ScenePhase.DUSK, 20 to ScenePhase.DUSK,
            21 to ScenePhase.NIGHT, 23 to ScenePhase.NIGHT,
        )
        for ((hour, phase) in expected) {
            assertEquals("hour $hour", phase, ScenePhase.of(hour.toFloat(), 6.6f, 19.9f))
        }
    }

    @Test
    fun phasesFollowTheSun() {
        assertEquals(ScenePhase.NIGHT, ScenePhase.of(7f, 8.6f, 17.5f))
        assertEquals(ScenePhase.DUSK, ScenePhase.of(17f, 8.6f, 17.5f))
    }

    @Test
    fun everyLookHasItsOwnPalette() {
        val palettes = LOOKS
            .filter { it.condition != WeatherCondition.PARTLY_CLOUDY }
            .map(ScenePalette::of)
        assertEquals(24, palettes.map { it.page }.toSet().size)
        assertNotSame(ScenePalette.of(clear(ScenePhase.DAWN)), ScenePalette.of(clear(ScenePhase.DUSK)))
    }

    @Test
    fun rampGoesFromDarkToLight() {
        for (look in LOOKS) {
            val palette = ScenePalette.of(look)
            val luminance = (0..ScenePalette.MAX_INDEX).map { luminance(palette.color(it)) }
            assertEquals("$look", luminance.sorted(), luminance)
        }
    }

    @Test
    fun textIsReadable() {
        for (look in LOOKS) {
            val palette = ScenePalette.of(look)
            // The heading sits on the flat top of the sky, mid at the lightest.
            val sky = if (look == clear(ScenePhase.NIGHT)) palette.shade else palette.mid
            assertTrue("$look heading ${contrast(palette.glow, sky)}", contrast(palette.glow, sky) >= 4.5f)
            assertTrue("$look axis", contrast(palette.light, palette.ink) >= 4.5f)
        }
    }

    private fun clear(phase: ScenePhase) = SceneLook(phase, WeatherCondition.CLEAR)

    private fun contrast(a: Int, b: Int): Float {
        val first = luminance(a)
        val second = luminance(b)
        return (max(first, second) + 0.05f) / (min(first, second) + 0.05f)
    }

    private fun luminance(color: Int): Float {
        fun channel(shift: Int): Float {
            val value = (color shr shift and 0xFF) / 255f
            return if (value <= 0.04045f) value / 12.92f else ((value + 0.055f) / 1.055f).pow(2.4f)
        }
        return 0.2126f * channel(16) + 0.7152f * channel(8) + 0.0722f * channel(0)
    }

    private companion object {
        val LOOKS = ScenePhase.entries.flatMap { phase -> WeatherCondition.entries.map { SceneLook(phase, it) } }
    }
}
