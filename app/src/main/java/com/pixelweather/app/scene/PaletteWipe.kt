package com.pixelweather.app.scene

import kotlin.math.sqrt

/**
 * Dithered palette change that spreads from a point. Coordinates are cells, so every surface that
 * shares the same origin and reach stays in step.
 *
 * @param reach distance from the origin to the farthest cell that must change.
 * @param progress 0 shows the previous palette, 1 the new one.
 */
class PaletteWipe(
    private val originX: Float,
    private val originY: Float,
    private val reach: Float,
    private val progress: Float,
) {
    val isDone: Boolean get() = progress >= 1f

    /** True once the new palette has reached the cell. */
    fun reached(x: Int, y: Int): Boolean {
        if (progress >= 1f) return true
        if (progress <= 0f) return false
        val dx = x - originX
        val dy = y - originY
        val distance = sqrt(dx * dx + dy * dy) / reach
        val coverage = (progress * (1f + SOFTNESS) - distance) / SOFTNESS
        return Dither.covers(coverage, x, y)
    }

    companion object {
        val DONE = PaletteWipe(originX = 0f, originY = 0f, reach = 1f, progress = 1f)

        private const val SOFTNESS = 0.55f
    }
}
