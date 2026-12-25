package com.pixelweather.app.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DitherTest {

    @Test
    fun coverageMatchesTheShareOfCells() {
        for (sixteenths in 0..16) {
            val covered = tile().count { (x, y) -> Dither.covers(sixteenths / 16f, x, y) }
            assertEquals(sixteenths, covered)
        }
    }

    @Test
    fun thresholdsAreDistinctAndRepeatEveryFourCells() {
        assertEquals(16, tile().map { (x, y) -> Dither.threshold(x, y) }.toSet().size)
        for ((x, y) in tile()) {
            assertEquals(Dither.threshold(x, y), Dither.threshold(x + 4, y + 8), 0f)
        }
    }

    @Test
    fun wholeTonesAreFlat() {
        for (tone in 0..4) {
            assertTrue(tile().all { (x, y) -> Dither.quantize(tone.toFloat(), x, y, 4) == tone })
        }
    }

    @Test
    fun halfTonesMixOnlyTheTwoNearestColours() {
        val indices = tile().map { (x, y) -> Dither.quantize(1.5f, x, y, 4) }
        assertEquals(8, indices.count { it == 1 })
        assertEquals(8, indices.count { it == 2 })
    }

    @Test
    fun tonesOutsideThePaletteAreClamped() {
        assertEquals(0, Dither.quantize(-3f, 1, 1, 4))
        assertEquals(4, Dither.quantize(9f, 1, 1, 4))
    }

    private fun tile() = (0 until 4).flatMap { y -> (0 until 4).map { x -> x to y } }
}
