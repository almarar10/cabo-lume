package com.pixelweather.app.scene

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Big pixel temperature that rolls like an odometer. A fractional value shows the digits halfway:
 * rising numbers enter from below, falling ones from above. Uncovered pixels stay transparent.
 */
object TemperatureRenderer {
    private const val GLYPH_WIDTH = 24
    private const val GLYPH_HEIGHT = 46
    private const val STROKE_RADIUS = 3.7f
    private const val GAP = 4
    private const val DEGREE_SIZE = 15
    private const val SIGN_COLUMN_WIDTH = GLYPH_WIDTH
    private const val SHADOW = 2
    private const val FADE = 7
    private const val ROLL_DISTANCE = GLYPH_HEIGHT + 9
    /** Empty columns at the left of the minus. */
    private const val MINUS_LEFT = 5
    private const val BLANK = 10
    private const val MINUS = 11

    /** Rows above the digits, used only while they roll. */
    const val TOP_PADDING = FADE

    const val WIDTH =
        SIGN_COLUMN_WIDTH + GAP + GLYPH_WIDTH + GAP + GLYPH_WIDTH + GAP + DEGREE_SIZE + SHADOW
    const val HEIGHT = GLYPH_HEIGHT + SHADOW + 2 * FADE

    private const val DEGREE_X = WIDTH - SHADOW - DEGREE_SIZE
    private const val ONES_X = DEGREE_X - GAP - GLYPH_WIDTH
    private const val TENS_X = ONES_X - GAP - GLYPH_WIDTH
    private const val SIGN_X = TENS_X - GAP - GLYPH_WIDTH

    /** First column used by a resting [temperature]; everything to its left is free. */
    fun contentLeft(temperature: Int): Int = when {
        temperature >= 100 -> SIGN_X
        temperature <= -10 -> SIGN_X + MINUS_LEFT
        tensGlyph(temperature) != BLANK -> TENS_X
        else -> ONES_X
    }

    private val glyphs: Array<BooleanArray> = buildGlyphs()

    fun render(out: PixelBuffer, temperature: Float, color: Int, shadowColor: Int) {
        require(out.width == WIDTH && out.height == HEIGHT) { "Unexpected buffer size" }
        out.pixels.fill(0)
        val lower = floor(temperature).toInt()
        val roll = temperature - lower
        // Shadow first, so it never covers a neighbouring digit.
        for (pass in 0..1) {
            val offset = if (pass == 0) SHADOW else 0
            val argb = if (pass == 0) shadowColor else color
            drawColumn(out, ONES_X, onesGlyph(lower), onesGlyph(lower + 1), roll, offset, argb)
            drawColumn(out, TENS_X, tensGlyph(lower), tensGlyph(lower + 1), roll, offset, argb)
            drawColumn(out, SIGN_X, signGlyph(lower), signGlyph(lower + 1), roll, offset, argb)
            drawDegree(out, offset, argb)
        }
    }

    private fun onesGlyph(value: Int) = abs(value) % 10

    private fun tensGlyph(value: Int) = when {
        abs(value) >= 10 -> abs(value) / 10 % 10
        value < 0 -> MINUS
        else -> BLANK
    }

    /** Minus, or the hundreds of a hot day in Fahrenheit. */
    private fun signGlyph(value: Int) = when {
        value <= -10 -> MINUS
        value >= 100 -> value / 100 % 10
        else -> BLANK
    }

    private fun drawColumn(out: PixelBuffer, left: Int, current: Int, next: Int, roll: Float, offset: Int, argb: Int) {
        if (current == next) {
            drawGlyph(out, left, 0, current, offset, argb)
            return
        }
        val shift = (roll * ROLL_DISTANCE).roundToInt()
        drawGlyph(out, left, -shift, current, offset, argb)
        drawGlyph(out, left, ROLL_DISTANCE - shift, next, offset, argb)
    }

    private fun drawGlyph(out: PixelBuffer, left: Int, top: Int, glyph: Int, offset: Int, argb: Int) {
        if (glyph == BLANK) return
        val mask = glyphs[glyph]
        for (gy in 0 until GLYPH_HEIGHT) {
            val y = TOP_PADDING + top + gy + offset
            if (y !in 0 until HEIGHT) continue
            val visible = edgeVisibility(y - offset)
            for (gx in 0 until GLYPH_WIDTH) {
                val x = left + gx + offset
                if (x < 0 || !mask[gy * GLYPH_WIDTH + gx]) continue
                if (visible < 1f && !Dither.covers(visible, x, y)) continue
                out.pixels[y * WIDTH + x] = argb
            }
        }
    }

    /** 1 inside the resting area, falling to 0 at the edges of the buffer. */
    private fun edgeVisibility(y: Int): Float {
        val outside = max(TOP_PADDING - y, y - (TOP_PADDING + GLYPH_HEIGHT - 1))
        return if (outside <= 0) 1f else 1f - outside / (FADE + 1f)
    }

    private fun drawDegree(out: PixelBuffer, offset: Int, argb: Int) {
        val center = DEGREE_SIZE / 2f
        for (y in 0 until DEGREE_SIZE) {
            for (x in 0 until DEGREE_SIZE) {
                val dx = x + 0.5f - center
                val dy = y + 0.5f - center
                val squared = dx * dx + dy * dy
                if (squared < 7.6f * 7.6f && squared > 3.1f * 3.1f) {
                    out.pixels[(TOP_PADDING + y + offset) * WIDTH + DEGREE_X + x + offset] = argb
                }
            }
        }
    }

    private fun buildGlyphs(): Array<BooleanArray> {
        val six = listOf(
            line(18f, 4f, 11f, 4f, 4f, 13f, 4f, 36.5f, 9f, 41.5f, 14.5f, 41.5f, 19.5f, 36.5f, 19.5f, 26f, 14.5f, 21f, 9f, 21f, 4f, 26f),
        )
        val nine = six.map { points ->
            FloatArray(points.size) { if (it % 2 == 0) 23.5f - points[it] else 45.5f - points[it] }
        }
        val strokes = listOf(
            listOf(line(9f, 4f, 14.5f, 4f, 19.5f, 9f, 19.5f, 36.5f, 14.5f, 41.5f, 9f, 41.5f, 4f, 36.5f, 4f, 9f, 9f, 4f)),
            listOf(line(6f, 10f, 12.5f, 4f, 12.5f, 41.5f), line(5f, 41.5f, 19.5f, 41.5f)),
            listOf(line(4f, 11f, 4f, 9f, 9f, 4f, 14.5f, 4f, 19.5f, 9f, 19.5f, 17f, 4f, 37f, 4f, 41.5f, 19.5f, 41.5f)),
            listOf(
                line(4f, 9f, 9f, 4f, 14.5f, 4f, 19.5f, 9f, 19.5f, 17f, 14.5f, 22f, 10f, 22f),
                line(14.5f, 22f, 19.5f, 27f, 19.5f, 36.5f, 14.5f, 41.5f, 9f, 41.5f, 4f, 36.5f),
            ),
            listOf(line(15.5f, 41.5f, 15.5f, 4f, 13.5f, 4f, 4f, 28f, 4f, 31f, 19.5f, 31f)),
            listOf(line(19f, 4f, 4.5f, 4f, 4.5f, 20f, 14.5f, 20f, 19.5f, 25f, 19.5f, 36.5f, 14.5f, 41.5f, 9f, 41.5f, 4f, 36.5f)),
            six,
            listOf(line(4f, 8f, 4f, 4f, 19.5f, 4f, 19.5f, 10f, 10f, 41.5f)),
            listOf(
                line(9f, 4f, 14.5f, 4f, 19f, 8.5f, 19f, 17f, 14.5f, 21.5f, 9f, 21.5f, 4.5f, 17f, 4.5f, 8.5f, 9f, 4f),
                line(9f, 21.5f, 14.5f, 21.5f, 19.5f, 27f, 19.5f, 36.5f, 14.5f, 41.5f, 9f, 41.5f, 4f, 36.5f, 4f, 27f, 9f, 21.5f),
            ),
            nine,
            emptyList(),
            listOf(line(9f, 23f, 19.5f, 23f)),
        )
        return Array(strokes.size) { rasterize(strokes[it]) }
    }

    private fun line(vararg points: Float): FloatArray = points

    private fun rasterize(strokes: List<FloatArray>): BooleanArray {
        val mask = BooleanArray(GLYPH_WIDTH * GLYPH_HEIGHT)
        for (y in 0 until GLYPH_HEIGHT) {
            for (x in 0 until GLYPH_WIDTH) {
                mask[y * GLYPH_WIDTH + x] = strokes.any { points ->
                    (0 until points.size / 2 - 1).any { i ->
                        distanceToSegment(
                            x + 0.5f, y + 0.5f,
                            points[2 * i], points[2 * i + 1], points[2 * i + 2], points[2 * i + 3],
                        ) < STROKE_RADIUS
                    }
                }
            }
        }
        return mask
    }

    private fun distanceToSegment(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val vx = bx - ax
        val vy = by - ay
        val lengthSquared = vx * vx + vy * vy
        val t = if (lengthSquared == 0f) 0f else min(1f, max(0f, ((px - ax) * vx + (py - ay) * vy) / lengthSquared))
        val dx = px - (ax + t * vx)
        val dy = py - (ay + t * vy)
        return sqrt(dx * dx + dy * dy)
    }
}
