package com.pixelweather.app.scene.clouds

import com.pixelweather.app.scene.Noise
import com.pixelweather.app.scene.smoothstep
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sqrt

/**
 * A strip of cloud that repeats sideways, painted once: overlapping puffs, each one lit from
 * above. It holds no colours, so one bank serves every look. Read only after construction.
 *
 * @param radius size of the puffs, in cells.
 * @param density share of the puffs that exist. Below 1 the sky shows through.
 */
internal class CloudBank(val width: Int, val height: Int, radius: Float, density: Float, seed: Int) {
    private val shades = FloatArray(width * height)
    private val covers = FloatArray(width * height)

    init {
        val size = radius.coerceAtMost(height * 0.42f)
        val columns = max(3, ceil(width / (size * 0.95f)).toInt())
        // From the back, at the top, to the front.
        for (row in 0 until PUFF_ROWS) {
            for (column in 0 until columns) {
                val id = row * columns + column
                // Neighbours share the first value, so that gaps open between groups of puffs.
                val gap = 0.6f * Noise.hash(column / 3, 0, seed) + 0.4f * Noise.hash(id, 1, seed)
                if (gap > density) continue
                val r = size * (0.7f + 0.5f * Noise.hash(id, 2, seed))
                val x = (column + 0.5f * (row % 2) + 0.7f * Noise.hash(id, 3, seed)) * width / columns
                val rise = (Noise.hash(id, 4, seed) - 0.5f) * 0.34f
                val y = size * 0.8f + (height - size * 1.45f) * (row / (PUFF_ROWS - 1f) + rise).coerceIn(0f, 1f)
                paintPuff(x, y, r, id, seed)
            }
        }
    }

    /** 0 on the lit top of a puff, 1 on its dark base. */
    fun shade(x: Int, y: Int): Float = shades[y * width + x]

    /** 0 where there is no cloud, 1 where nothing shows through. */
    fun cover(x: Int, y: Int): Float = covers[y * width + x]

    private fun paintPuff(cx: Float, cy: Float, r: Float, id: Int, seed: Int) {
        val reach = r.toInt() + 2
        for (dx in -reach..reach) {
            val x = (cx.toInt() + dx).mod(width)
            for (dy in -reach..reach) {
                val y = cy.toInt() + dy
                if (y < 0 || y >= height) continue
                // Flatter below than above, with a bumpy outline.
                val v = dy / (r * if (dy < 0) 0.78f else 0.5f)
                val u = dx / r
                val bump = (Noise.value(dx * 0.32f + id * 7f, dy * 0.32f, seed + 1) - 0.5f) * 0.3f
                val distance = sqrt(u * u + v * v) + bump
                if (distance >= 1f) continue
                val depth = y.toFloat() / height
                val grain = (Noise.value(dx * 0.17f + id * 5f, dy * 0.26f, seed + 2) - 0.5f) * 0.4f
                val i = y * width + x
                shades[i] = smoothstep(0.12f, 0.88f, 0.36f * (v + 1f) + 0.3f * depth + 0.12f * u + grain)
                covers[i] = max(covers[i], 1f - smoothstep(0.72f, 1f, depth) * 0.75f)
            }
        }
    }

    private companion object {
        const val PUFF_ROWS = 4
    }
}
