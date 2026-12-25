package com.pixelweather.app.scene

import com.pixelweather.app.model.WeatherCondition
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneRendererTest {

    @Test
    fun sameInputGivesTheSameFrame() {
        val first = PixelBuffer(WIDTH, HEIGHT)
        val second = PixelBuffer(WIDTH, HEIGHT)
        val renderer = SceneRenderer(WIDTH, HEIGHT, GROUND)
        renderer.render(input(ScenePhase.DUSK, 4f), first)
        // An unrelated frame in between must not leave traces.
        renderer.render(input(ScenePhase.NIGHT, 9f), second)
        renderer.render(input(ScenePhase.DUSK, 4f), second)
        assertArrayEquals(first.pixels, second.pixels)
        SceneRenderer(WIDTH, HEIGHT, GROUND).render(input(ScenePhase.DUSK, 4f), second)
        assertArrayEquals(first.pixels, second.pixels)
    }

    /** The layers keep what does not change: whatever changes, nothing old may be left. */
    @Test
    fun aUsedRendererDrawsTheSameAsANewOne() {
        val (used, new) = List(2) { PixelBuffer(WIDTH, HEIGHT) }
        val renderer = SceneRenderer(WIDTH, HEIGHT, GROUND)
        val start = input(ScenePhase.DUSK, 4f)
        val changes = listOf(
            start, start.copy(hour = 19.2f), start.copy(sunsetHour = 20.1f), start.copy(textBottom = 60),
            start.copy(timeSeconds = 4.1f), start.copy(timeSeconds = 4.1f, seaSeconds = 4f), start.copy(seaSeconds = 3.9f),
            start.copy(look = clear(ScenePhase.NIGHT)), start.copy(look = clear(ScenePhase.NIGHT), hour = 23f),
        )
        for (input in changes) {
            renderer.render(input, used)
            SceneRenderer(WIDTH, HEIGHT, GROUND).render(input, new)
            assertArrayEquals("$input", new.pixels, used.pixels)
        }
    }

    @Test
    fun timeMovesTheScene() {
        val first = PixelBuffer(WIDTH, HEIGHT)
        val second = PixelBuffer(WIDTH, HEIGHT)
        val renderer = SceneRenderer(WIDTH, HEIGHT, GROUND)
        renderer.render(input(ScenePhase.DAY, 1f), first)
        renderer.render(input(ScenePhase.DAY, 2f), second)
        assertFalse(first.pixels.contentEquals(second.pixels))
    }

    /** What every weather layer must respect, whatever it draws. */
    @Test
    fun everyLookKeepsTheContract() {
        val buffer = PixelBuffer(WIDTH, HEIGHT)
        val again = PixelBuffer(WIDTH, HEIGHT)
        val renderer = SceneRenderer(WIDTH, HEIGHT, GROUND)
        for (look in LOOKS) {
            val palette = ScenePalette.of(look)
            val allowed = (0..ScenePalette.MAX_INDEX).map(palette::color).toSet()
            val quiet = setOf(palette.ink, palette.shade, palette.mid)
            for (step in 0 until 12) {
                val input = SceneInput(HOURS.getValue(look.phase), 6.6f, 19.9f, step * 1.37f, look)
                renderer.render(input, buffer)
                val name = "$look at ${input.timeSeconds} s"
                assertTrue("$name uses only its palette", allowed.containsAll(buffer.pixels.toSet()))
                for (y in 0 until SceneGeometry.HEADING_BOTTOM) for (x in 0 until SceneGeometry.HEADING_RIGHT) {
                    assertTrue("$name is too light under the city name at $x,$y", buffer[x, y] in quiet)
                }
                for (y in GROUND until HEIGHT) for (x in 0 until WIDTH) {
                    assertEquals("$name paints on the panel at $x,$y", palette.ink, buffer[x, y])
                }
            }
            // Same input again, after other frames and from a new renderer.
            val input = SceneInput(HOURS.getValue(look.phase), 6.6f, 19.9f, 3f, look)
            renderer.render(input, buffer)
            SceneRenderer(WIDTH, HEIGHT, GROUND).render(input, again)
            assertArrayEquals("$look is not deterministic", again.pixels, buffer.pixels)
        }
    }

    /** Each weather at each time of day is a scene of its own. */
    @Test
    fun noTwoLooksAreTheSamePicture() {
        val renderer = SceneRenderer(WIDTH, HEIGHT, GROUND)
        val frames = LOOKS.associateWith { look ->
            val buffer = PixelBuffer(WIDTH, HEIGHT)
            renderer.render(SceneInput(HOURS.getValue(look.phase), 6.6f, 19.9f, 3f, look), buffer)
            buffer.pixels.contentHashCode()
        }
        val repeated = frames.entries.groupBy({ it.value }, { it.key }).values.filter { it.size > 1 }
        assertEquals(emptyList<List<SceneLook>>(), repeated)
    }

    @Test
    fun theMoonShowsItsPhase() {
        val renderer = SceneRenderer(WIDTH, HEIGHT, GROUND)
        val glow = ScenePalette.of(clear(ScenePhase.NIGHT)).glow
        fun glowing(cycle: Float): Pair<Int, Int> {
            val buffer = PixelBuffer(WIDTH, HEIGHT)
            renderer.render(input(ScenePhase.NIGHT, 3f).copy(hour = 23f, moonCycle = cycle), buffer)
            val x = CelestialPath.moonX(23f, 6.6f, 19.9f) * WIDTH
            val y = SKY - 2 - CelestialPath.moonAltitude(23f, 6.6f, 19.9f) * SKY * 0.54f
            fun count(columns: IntRange) = columns.sumOf { dx -> (-13..13).count { dy -> buffer[x.toInt() + dx, y.toInt() + dy] == glow } }
            return count(-13..-1) to count(1..13)
        }
        val (fullLeft, fullRight) = glowing(0.5f)
        val (firstLeft, firstRight) = glowing(0.25f)
        val (lastLeft, lastRight) = glowing(0.75f)
        val (newLeft, newRight) = glowing(0f)
        assertTrue(fullLeft > 100 && fullRight > 100)
        assertTrue("first quarter $firstLeft $firstRight", firstRight > 100 && firstLeft < firstRight / 5)
        assertTrue("last quarter $lastLeft $lastRight", lastLeft > 100 && lastRight < lastLeft / 5)
        assertTrue("new moon $newLeft $newRight", newLeft + newRight < 20)
    }

    @Test
    fun weatherWipeMixesOnlyTheTwoLooks() {
        val rain = SceneLook(ScenePhase.DAY, WeatherCondition.RAIN)
        val wipe = PaletteWipe(originX = 100f, originY = 300f, reach = 320f, progress = 0.5f)
        val input = input(ScenePhase.DAY, 3f)
        val renderer = SceneRenderer(WIDTH, HEIGHT, GROUND)
        val (before, after, mixed) = List(3) { PixelBuffer(WIDTH, HEIGHT) }
        renderer.render(input, before)
        renderer.render(input.copy(look = rain), after)
        renderer.render(input.copy(look = rain, previousLook = clear(ScenePhase.DAY), wipe = wipe), mixed)
        for (y in 0 until HEIGHT) for (x in 0 until WIDTH) {
            assertEquals(if (wipe.reached(x, y)) after[x, y] else before[x, y], mixed[x, y])
        }
        assertFalse(mixed.pixels.contentEquals(before.pixels))
        assertFalse(mixed.pixels.contentEquals(after.pixels))
    }

    /** In a short card the moon would be behind the name of the city, both in the same colour. */
    @Test
    fun theBodyStaysUnderTheTextInShortScenes() {
        val (width, height, textBottom) = Triple(200, 280, 45)
        val buffer = PixelBuffer(width, height)
        val renderer = SceneRenderer(width, height, height - 106)
        for (hour in 0..23) {
            val look = clear(ScenePhase.of(hour.toFloat(), 8.6f, 17.9f))
            renderer.render(SceneInput(hour.toFloat(), 8.6f, 17.9f, 3f, look, textBottom = textBottom), buffer)
            // The stars are single cells; the body is not.
            val glow = ScenePalette.of(look).glow
            val solid = (0 until textBottom - 1).sumOf { y ->
                (0 until width / 2).count { x -> buffer[x, y] == glow && buffer[x + 1, y] == glow && buffer[x, y + 1] == glow }
            }
            assertEquals("$hour h", 0, solid)
        }
    }

    @Test
    fun allSupportedSizesRender() {
        for ((width, height) in listOf(180 to 230, 200 to 350, 224 to 392)) {
            val renderer = SceneRenderer(width, height, height - 78)
            val buffer = PixelBuffer(width, height)
            for (look in LOOKS) renderer.render(input(look.phase, 5f).copy(look = look), buffer)
        }
    }

    private fun input(phase: ScenePhase, time: Float) =
        SceneInput(19f, 6.6f, 19.9f, time, clear(phase))

    private fun clear(phase: ScenePhase) = SceneLook(phase, WeatherCondition.CLEAR)

    private companion object {
        val LOOKS = ScenePhase.entries.flatMap { phase -> WeatherCondition.entries.map { SceneLook(phase, it) } }
        val HOURS = mapOf(
            ScenePhase.NIGHT to 23f, ScenePhase.DAWN to 7f, ScenePhase.DAY to 13f, ScenePhase.DUSK to 19f,
        )
        const val WIDTH = 200
        const val HEIGHT = 345
        const val GROUND = 267

        /** Rows of the sky. */
        const val SKY = 171
    }
}
