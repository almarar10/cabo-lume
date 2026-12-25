package com.pixelweather.app.scene

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** Shapes and positions that never change for a given size. Shared by every layer; read only. */
internal class SceneGeometry(
    val width: Int,
    val height: Int,
    /** Row where the scene ends and the solid controls panel starts. */
    val groundY: Int,
    /** Multiplier for sizes designed on a scene 200 cells wide. */
    val scale: Float = width / 200f,
) {
    /** First row of the sea. */
    val horizon = (groundY * 0.64f).roundToInt()

    /** Top row of the far hills, by column. */
    val farLandTop = IntArray(width) { x -> horizon - farLandHeight(x).roundToInt() }
    val headlandLeft = (width * 0.60f).roundToInt()

    /** Top row of the headland, by column; [height] where there is none. */
    val cliffTop = IntArray(width) { x -> if (x < headlandLeft) height else cliffTopAt(x) }

    /** Row where the headland meets the sea, by column; 0 where there is none. */
    val shore = IntArray(width) { x -> if (x < headlandLeft) 0 else shoreAt(x) }

    /** Top row of the dark dunes at the front, by column. */
    val ground = IntArray(width) { x -> groundAt(x) }

    val towerX = (width * 0.71f).roundToInt()
    val towerHeight = (43 * scale).roundToInt()
    val towerBaseY = cliffTop[towerX] + 2
    val towerTop = towerBaseY - towerHeight
    val lanternY = towerTop - 3

    /** Half widths of the balcony and of the lamp glass. */
    val galleryHalf = (5 * scale).roundToInt()
    val lampHalf = (2 * scale).roundToInt()

    /** First row of the lamp room. The dome goes on top, from one row above. */
    val lampRoomTop = towerTop - (6 * scale).roundToInt()
    val domeRows = (3 * scale).roundToInt()

    val houseLeft = (width * 0.80f).roundToInt()
    val houseWidth = (17 * scale).roundToInt()
    val houseBaseY = cliffTop[houseLeft + houseWidth / 2] + 2
    val wallHeight = (7 * scale).roundToInt()

    /** Lowest row of the roof. */
    val eavesY = houseBaseY - wallHeight - 1
    val roofHeight = (6 * scale).roundToInt()

    /** The rocks in the sea. */
    val rocks = arrayOf(
        Rock(centerX = 0.535f * width, half = 6f * scale, tall = 23f * scale, baseY = horizon + (6f * scale).roundToInt()),
        Rock(centerX = 0.475f * width, half = 3.5f * scale, tall = 11f * scale, baseY = horizon + (8f * scale).roundToInt()),
    )

    val mastHeight = (25 * scale).roundToInt()
    val hullHalf = (10 * scale).roundToInt()

    /** 0 at the tip of the headland, 1 at the right edge of the scene. */
    fun headlandProgress(x: Int) = (x - headlandLeft).toFloat() / (width - headlandLeft)

    /** Half width of the lighthouse in a row, from [towerTop] to [towerBaseY]. */
    fun towerHalf(y: Int): Float = lerp(5.6f, 3.4f, ((towerBaseY - y).toFloat() / towerHeight).pow(0.8f)) * scale

    /** Column of the mast. */
    fun boatX(time: Float): Int = (width * 0.33f + sin(time * 0.06f) * 7f * scale).roundToInt()

    /** Top row of the hull, four rows high. */
    fun boatY(time: Float): Int = horizon + (17 * scale).roundToInt() + (sin(time * 1.1f) * 0.9f).roundToInt()

    /** Width of the sails, to the right and to the left of the mast; [row] counts up from the boom. */
    fun mainSail(row: Int): Int = ((1f - row.toFloat() / mastHeight) * 10f * scale).roundToInt()
    fun jib(row: Int): Int = ((1f - row.toFloat() / mastHeight / 0.8f) * 7f * scale).roundToInt()

    /** Cells from the lighthouse to the end of the beam. */
    fun beamLength(angle: Float): Float = 110f * scale * abs(angle)

    /** Cells from the lighthouse to where the beam, that widens, can first touch a row. */
    fun beamStart(y: Int): Float = (abs(y - lanternY) - 1.2f) / 0.12f

    /** Light of the lighthouse beam in a cell, 0 to 1. [angle] is [SceneFrame.beamAngle]. */
    fun beamTone(x: Int, y: Int, angle: Float): Float {
        val dx = x - towerX
        val length = beamLength(angle)
        if (length < 6f || dx == 0) return 0f
        val along = abs(dx) / length
        if (along >= 1f) return 0f
        val across = abs(y - lanternY - dx * 0.03f) / (1.2f + abs(dx) * 0.09f)
        if (across >= 1f) return 0f
        // The lamp has two opposite lenses; the one facing away is dimmer.
        val strength = if ((dx > 0) == (angle > 0f)) 1f else 0.45f
        return strength * (1f - along) * (1f - across * across)
    }

    private fun farLandHeight(x: Int): Float {
        val left = x / (width * 0.40f)
        val fromLeft = if (left < 1f) (1f - left).pow(0.65f) * 13f else 0f
        val right = (x - width * 0.44f) / (width * 0.30f)
        val fromRight = if (right > 0f) min(1f, right).pow(0.7f) * 15f else 0f
        val height = max(fromLeft, fromRight)
        return if (height == 0f) 0f else (height + (Noise.value(x * 0.13f, 0f, 41) - 0.5f) * 5f).coerceAtLeast(0f) * scale
    }

    private fun cliffTopAt(x: Int): Int {
        val u = headlandProgress(x)
        val nose = smoothstep(-0.02f, 0.13f, u) * 32f
        val hill = smoothstep(0.45f, 1f, u) * 15f
        val rough = (Noise.value(x * 0.21f, 0f, 101) - 0.5f) * if (u < 0.12f) 6f else 2.2f
        return horizon - ((nose + hill + rough) * scale).roundToInt()
    }

    private fun shoreAt(x: Int): Int {
        val u = headlandProgress(x)
        return horizon + ((4f + u.pow(1.25f) * 33f + (Noise.value(x * 0.19f, 0f, 103) - 0.5f) * 6f) * scale).roundToInt()
    }

    private fun groundAt(x: Int): Int {
        val left = 21f * exp(-(x / (34f * scale)).pow(2))
        val right = 9f * exp(-((width - x) / (40f * scale)).pow(2))
        val rough = (Noise.value(x * 0.09f, 0f, 157) - 0.5f) * 6f
        return groundY - ((9f + left + right + rough) * scale).roundToInt()
    }

    /** Everything in cells. [half] is half of the width at the base, and [baseY] the row of its foam. */
    class Rock(val centerX: Float, val half: Float, val tall: Float, val baseY: Int)

    companion object {
        /** Area under the city name, for a scene 200 cells wide: multiply by [scale]. */
        const val HEADING_RIGHT = 88
        const val HEADING_BOTTOM = 40
    }
}
