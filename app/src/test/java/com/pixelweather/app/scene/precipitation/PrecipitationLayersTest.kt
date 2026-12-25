package com.pixelweather.app.scene.precipitation

import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneInput
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.SceneLook
import com.pixelweather.app.scene.ScenePhase
import com.pixelweather.app.scene.landscape.BoatLayer
import com.pixelweather.app.scene.landscape.CottageLayer
import com.pixelweather.app.scene.landscape.HeadlandLayer
import com.pixelweather.app.scene.landscape.LighthouseLayer
import com.pixelweather.app.scene.landscape.StacksLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrecipitationLayersTest {
    private val geometry = SceneGeometry(WIDTH, HEIGHT, GROUND)
    private val layers = PrecipitationLayers(geometry)

    @Test
    fun eachWeatherUsesOnlyItsLayers() {
        val rain = setOf(WeatherCondition.RAIN, WeatherCondition.THUNDERSTORM)
        val snow = setOf(WeatherCondition.SNOW)
        val storm = setOf(WeatherCondition.THUNDERSTORM)
        for (look in LOOKS) {
            assertEquals("falling, $look", look.condition in rain + snow, everChanges(layers.falling, look))
            assertEquals("water, $look", look.condition in rain, everChanges(layers.water, look))
            assertEquals("cover, $look", look.condition in snow, everChanges(layers.cover, look))
            assertEquals("lightning, $look", look.condition in storm, everChanges(layers.lightning, look))
        }
    }

    @Test
    fun nothingIsPaintedOnThePanelOrTooLightBehindTheTexts() {
        for (g in GEOMETRIES) {
            val all = PrecipitationLayers(g)
            for (look in WET) for (time in TIMES) for (background in 0..2) {
                val canvas = canvas(background, g)
                val frame = frame(look, time, g)
                for (layer in listOf(all.lightning, all.water, all.cover, all.falling)) layer.draw(frame, canvas)
                for (y in 0 until g.height) for (x in 0 until g.width) {
                    if (y >= g.groundY) assertEquals("$look, panel at $x,$y", background, canvas[x, y])
                    // Name and digits: 64 rows, whatever the width.
                    if (y < 64) assertTrue("$look, texts at $x,$y", canvas[x, y] <= 2)
                }
            }
        }
    }

    /** Also checks that Landmarks matches what is drawn of the lighthouse and the boat. */
    @Test
    fun nothingFallsInFrontOfTheLighthouseOrTheBoat() {
        for (g in GEOMETRIES) {
            val falling = PrecipitationLayers(g).falling
            // By day: at night the lamp flash goes beyond the tower.
            for (look in WET.filter { !it.isNight }) for (time in TIMES) {
                val frame = frame(look, time, g)
                val shape = shapeOf(frame, g, LighthouseLayer(g))
                val boat = shapeOf(frame, g, BoatLayer(g))
                val boatBottom = g.boatY(time) + 3
                for (background in listOf(0, 3)) {
                    val canvas = canvas(background, g)
                    falling.draw(frame, canvas)
                    for (y in 0 until g.height) for (x in 0 until g.width) {
                        val covered = shape[x, y] == 1 || (boat[x, y] == 1 && y <= boatBottom)
                        if (covered) assertEquals("$look at $time s, $x,$y", background, canvas[x, y])
                    }
                }
            }
        }
    }

    @Test
    fun snowLiesOnlyOnLandAndLeavesTheLampClear() {
        for (g in GEOMETRIES) {
            val frame = frame(SceneLook(ScenePhase.DAY, WeatherCondition.SNOW), 5f, g)
            val solid = shapeOf(
                frame, g, StacksLayer(g), HeadlandLayer(g), CottageLayer(g), LighthouseLayer(g),
            )
            val canvas = canvas(0, g)
            PrecipitationLayers(g).cover.draw(frame, canvas)
            for (y in 0 until g.height) for (x in 0 until g.width) {
                if (canvas[x, y] == 0) continue
                // The drift at the foot of the tower and on the gallery stands on them.
                val drift = y in g.towerTop - 1..g.towerBaseY + 1 && x in g.towerX - 9..g.towerX + 9
                assertTrue("snow in the air at $x,$y, width ${g.width}", solid[x, y] == 1 || drift)
                val lamp = y in g.lampRoomTop until g.towerTop && x in g.towerX - 2..g.towerX + 2
                assertTrue("snow on the lamp at $x,$y", !lamp)
            }
        }
    }

    @Test
    fun lightningIsRareLocalAndDoesNotFlicker() {
        for (phase in listOf(ScenePhase.DAY, ScenePhase.NIGHT)) {
            val look = SceneLook(phase, WeatherCondition.THUNDERSTORM)
            val frame = SceneFrame()
            val canvas = SceneCanvas(WIDTH, HEIGHT)
            var lastStart = -10f
            var previous = 0
            var peak = 0
            var falling = false
            var flashes = 0
            // Five minutes, at the rate of the app.
            for (step in 0 until 4500) {
                val time = step / 15f
                clear(canvas, 1)
                update(frame, look, time, geometry)
                layers.lightning.draw(frame, canvas)
                val lit = count(canvas, 1)
                assertTrue("covers $lit cells at $time s", lit < WIDTH * GROUND * 0.15f)
                if (lit > 0 && previous == 0) {
                    assertTrue("$lastStart s and $time s", time - lastStart >= 3f)
                    lastStart = time
                    flashes++
                    peak = 0
                    falling = false
                }
                // It grows once and fades once. A few cells of margin for the branches.
                if (lit < peak * 0.9f) falling = true
                if (falling) assertTrue("flickers at $time s", lit <= previous + 5)
                peak = maxOf(peak, lit)
                previous = lit
            }
            assertTrue("$flashes flashes", flashes in 30..60)
        }
    }

    /** Two looks in turn, as in a transition, against layers that draw only once. */
    @Test
    fun layersKeepNoState() {
        for (look in WET) {
            val expected = canvas(1, geometry)
            drawAll(PrecipitationLayers(geometry), frame(look, 7.3f, geometry), expected)
            for (other in WET) drawAll(layers, frame(other, 91f, geometry), canvas(2, geometry))
            val actual = canvas(1, geometry)
            drawAll(layers, frame(look, 7.3f, geometry), actual)
            for (y in 0 until HEIGHT) for (x in 0 until WIDTH) assertEquals(expected[x, y], actual[x, y])
        }
    }

    /** Reflection because these JVM classes are not on the Android compile classpath. */
    @Test
    fun drawingDoesNotAllocate() {
        val bean = Class.forName("java.lang.management.ManagementFactory").getMethod("getThreadMXBean").invoke(null)
        val allocated = Class.forName("com.sun.management.ThreadMXBean")
            .getMethod("getThreadAllocatedBytes", Long::class.javaPrimitiveType)
        val thread = Thread.currentThread().id
        val canvas = canvas(1, geometry)
        for (look in WET) {
            // 6.42 s is in the middle of a flash.
            val frame = frame(look, 6.42f, geometry)
            repeat(5) { drawAll(layers, frame, canvas) }
            allocated.invoke(bean, thread)
            val before = allocated.invoke(bean, thread) as Long
            for (i in 0 until FRAMES) drawAll(layers, frame, canvas)
            val perFrame = ((allocated.invoke(bean, thread) as Long) - before) / FRAMES
            // The measurement itself takes a few bytes; one object per particle would be thousands.
            assertTrue("$look allocates $perFrame bytes per frame", perFrame < 16)
        }
    }

    private fun drawAll(layers: PrecipitationLayers, frame: SceneFrame, canvas: SceneCanvas) {
        layers.lightning.draw(frame, canvas)
        layers.water.draw(frame, canvas)
        layers.cover.draw(frame, canvas)
        layers.falling.draw(frame, canvas)
    }

    private fun everChanges(layer: SceneLayer, look: SceneLook): Boolean = TIMES.any { time ->
        listOf(0, 4).any { background ->
            val canvas = canvas(background, geometry)
            layer.draw(frame(look, time, geometry), canvas)
            count(canvas, background) > 0
        }
    }

    /** 1 in the cells that the layers paint, found over two backgrounds. */
    private fun shapeOf(frame: SceneFrame, g: SceneGeometry, vararg layers: SceneLayer): SceneCanvas {
        val dark = canvas(0, g)
        val light = canvas(4, g)
        for (layer in layers) {
            layer.draw(frame, dark)
            layer.draw(frame, light)
        }
        val shape = canvas(0, g)
        for (y in 0 until g.height) for (x in 0 until g.width) {
            if (dark[x, y] != 0 || light[x, y] != 4) shape.set(x, y, 1)
        }
        return shape
    }

    private fun canvas(tone: Int, g: SceneGeometry) = SceneCanvas(g.width, g.height).also { clear(it, tone) }

    private fun clear(canvas: SceneCanvas, tone: Int) {
        for (y in 0 until canvas.height) for (x in 0 until canvas.width) canvas.set(x, y, tone)
    }

    private fun count(canvas: SceneCanvas, background: Int): Int {
        var count = 0
        for (y in 0 until canvas.height) for (x in 0 until canvas.width) if (canvas[x, y] != background) count++
        return count
    }

    private fun frame(look: SceneLook, time: Float, g: SceneGeometry) =
        SceneFrame().also { update(it, look, time, g) }

    private fun update(frame: SceneFrame, look: SceneLook, time: Float, g: SceneGeometry) {
        frame.update(SceneInput(if (look.isNight) 23f else 13f, 6.6f, 19.9f, time, look), look, g)
    }

    private companion object {
        val LOOKS = ScenePhase.entries.flatMap { phase -> WeatherCondition.entries.map { SceneLook(phase, it) } }
        val WET = LOOKS.filter {
            it.phase in setOf(ScenePhase.DAY, ScenePhase.NIGHT) &&
                it.condition in setOf(WeatherCondition.RAIN, WeatherCondition.THUNDERSTORM, WeatherCondition.SNOW)
        }

        /** 2.14 s and 6.42 s are in the middle of a flash. */
        val TIMES = listOf(0f, 2.14f, 6.42f, 13.5f, 61.2f, 400f, 7200f)
        const val WIDTH = 200
        const val HEIGHT = 345
        const val GROUND = 267
        const val FRAMES = 200
        val GEOMETRIES = listOf(180 to 230, 200 to 345, 224 to 392).map { (w, h) -> SceneGeometry(w, h, h - 78) }
    }
}
