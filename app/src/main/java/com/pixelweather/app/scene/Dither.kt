package com.pixelweather.app.scene

/** Ordered 4x4 Bayer dithering. Tones are floats where each integer is one palette colour. */
object Dither {
    internal const val SIZE = 4
    private const val LEVELS = SIZE * SIZE

    private val BAYER = intArrayOf(
        0, 8, 2, 10,
        12, 4, 14, 6,
        3, 11, 1, 9,
        15, 7, 13, 5,
    )

    /** Use [threshold]. */
    internal val THRESHOLDS = FloatArray(LEVELS) { (BAYER[it] + 0.5f) / LEVELS }

    /** Threshold in (0, 1) for a cell. The pattern repeats every four cells. */
    fun threshold(x: Int, y: Int): Float = THRESHOLDS[(y and 3) * SIZE + (x and 3)]

    /** True for a share of the cells equal to [coverage]. */
    fun covers(coverage: Float, x: Int, y: Int): Boolean = coverage > threshold(x, y)

    /** Picks the palette index for [tone], mixing the two nearest colours. Inline: it runs for each cell of a frame. */
    @Suppress("NOTHING_TO_INLINE")
    internal inline fun quantize(tone: Float, x: Int, y: Int, maxIndex: Int): Int {
        if (tone <= 0f) return 0
        if (tone >= maxIndex) return maxIndex
        val base = tone.toInt()
        return if (tone - base > THRESHOLDS[(y and 3) * SIZE + (x and 3)]) base + 1 else base
    }
}
