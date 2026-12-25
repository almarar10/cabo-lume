package com.pixelweather.app.scene.clouds

import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneInput
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.SceneLook
import com.pixelweather.app.scene.ScenePhase
import com.pixelweather.app.scene.landscape.SkyLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudLayersTest {
    private val geometry = SceneGeometry(WIDTH, HEIGHT, GROUND)
    private val layers = CloudLayers(geometry)

    @Test
    fun eachWeatherUsesOnlyItsLayers() {
        val fair = setOf(WeatherCondition.CLEAR, WeatherCondition.PARTLY_CLOUDY)
        val fog = setOf(WeatherCondition.FOG)
        val overcast = WeatherCondition.entries.toSet() - fair - fog
        for (look in LOOKS) {
            assertEquals("fair, $look", look.condition in fair, changed(layers.fair, look) > 0)
            assertEquals("overcast, $look", look.condition in overcast, changed(layers.overcast, look) > 0)
            assertEquals("far fog, $look", look.condition in fog, changed(layers.farFog, look) > 0)
            assertEquals("near fog, $look", look.condition in fog, changed(layers.nearFog, look) > 0)
        }
    }

    @Test
    fun rainCoversMoreSkyThanCloudy() {
        val cloudy = changed(layers.overcast, SceneLook(ScenePhase.DAY, WeatherCondition.CLOUDY), background = 0)
        val rain = changed(layers.overcast, SceneLook(ScenePhase.DAY, WeatherCondition.RAIN), background = 0)
        assertTrue("cloudy $cloudy, rain $rain", rain > cloudy)
    }

    @Test
    fun cloudsDoNotLightenTheCityName() {
        for (look in LOOKS) for (time in TIMES) {
            val frame = frame(look, time)
            val sky = SceneCanvas(WIDTH, HEIGHT).also { SkyLayer(geometry).draw(frame, it) }
            val clouds = SceneCanvas(WIDTH, HEIGHT).also {
                SkyLayer(geometry).draw(frame, it)
                layers.overcast.draw(frame, it)
                layers.farFog.draw(frame, it)
                layers.nearFog.draw(frame, it)
            }
            for (y in 0 until SceneGeometry.HEADING_BOTTOM) for (x in 0 until SceneGeometry.HEADING_RIGHT) {
                assertTrue("$look at $time s, $x,$y", clouds[x, y] <= sky[x, y])
            }
        }
    }

    /** By day: at night the beam lights the clouds next to the lamp. */
    @Test
    fun cloudsStayDarkerThanTheLighthouse() {
        for (look in LOOKS.filter { !it.isNight && it.condition != WeatherCondition.FOG }) {
            if (changed(layers.overcast, look) == 0) continue
            for (time in TIMES) {
                val frame = frame(look, time)
                val canvas = SceneCanvas(WIDTH, HEIGHT).also { layers.overcast.draw(frame, it) }
                for (y in geometry.lanternY - 6..geometry.towerBaseY) {
                    for (x in geometry.towerX - 8..geometry.towerX + 8) {
                        assertTrue("$look at $time s, $x,$y", canvas[x, y] < frame.style.wallLit - 0.3f)
                    }
                }
            }
        }
    }

    @Test
    fun nearFogStaysBelowTheLighthouse() {
        for (time in TIMES) {
            val canvas = SceneCanvas(WIDTH, HEIGHT)
            layers.nearFog.draw(frame(SceneLook(ScenePhase.DAY, WeatherCondition.FOG), time), canvas)
            for (y in 0..geometry.towerBaseY) for (x in 0 until WIDTH) assertEquals(0, canvas[x, y])
        }
    }

    /** Cells that the layer changes, over two backgrounds so that no tone hides a change. */
    private fun changed(layer: SceneLayer, look: SceneLook): Int =
        changed(layer, look, background = 0) + changed(layer, look, background = 4)

    private fun changed(layer: SceneLayer, look: SceneLook, background: Int): Int {
        val canvas = SceneCanvas(WIDTH, HEIGHT)
        for (y in 0 until HEIGHT) for (x in 0 until WIDTH) canvas.set(x, y, background)
        layer.draw(frame(look, 13.5f), canvas)
        var count = 0
        for (y in 0 until HEIGHT) for (x in 0 until WIDTH) if (canvas[x, y] != background) count++
        return count
    }

    private fun frame(look: SceneLook, time: Float) = SceneFrame().apply {
        val hour = if (look.isNight) 23f else 13f
        update(SceneInput(hour, 6.6f, 19.9f, time, look), look, geometry)
    }

    private companion object {
        val LOOKS = ScenePhase.entries.flatMap { phase -> WeatherCondition.entries.map { SceneLook(phase, it) } }
        val TIMES = listOf(0f, 13.5f, 61.2f, 400f)
        const val WIDTH = 200
        const val HEIGHT = 345
        const val GROUND = 267
    }
}
