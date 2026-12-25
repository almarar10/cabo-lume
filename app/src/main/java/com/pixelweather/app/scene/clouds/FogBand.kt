package com.pixelweather.app.scene.clouds

import com.pixelweather.app.scene.Noise
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.lerp
import com.pixelweather.app.scene.smoothstep
import kotlin.math.max
import kotlin.math.min

/** Close to a flat colour, so that the fog looks calm over the busy sea. */
internal fun fogTone(frame: SceneFrame): Float = frame.style.skyHorizon + if (frame.look.isNight) 0.05f else -0.2f

/**
 * A long bank of fog: soft above, loose below.
 *
 * @param row middle of the band, in cells.
 * @param half half of its thickness, in cells.
 * @param speed cells per second; negative goes left.
 * @param strength most it can hide, 0 to 1.
 * @param minRow first row it may touch.
 */
internal class FogBand(
    private val row: Float,
    private val half: Float,
    private val scale: Float,
    private val speed: Float,
    private val strength: Float,
    private val minRow: Int,
    private val seed: Int,
) {
    fun draw(canvas: SceneCanvas, maxRow: Int, tone: Float, time: Float) {
        val drift = time * speed
        for (x in 0 until canvas.width) {
            val along = (x - drift) / scale
            // Long banks that thin out to nothing between them.
            val body = smoothstep(0.18f, 0.62f, Noise.value(along * 0.011f, 0f, seed))
            if (body == 0f) continue
            val puff = Noise.value(along * 0.075f, 3f, seed) * 0.7f + Noise.value(along * 0.24f, 7f, seed) * 0.3f
            val top = row - half * body * (0.45f + 0.95f * puff)
            val bottom = row + half * (0.35f + 0.65f * body)
            for (y in max(minRow, top.toInt())..min(maxRow - 1, bottom.toInt())) {
                val rise = smoothstep(0f, 5f * scale, y + 1f - top)
                val fall = 1f - smoothstep(row + half * 0.2f, bottom, y.toFloat())
                val streak = 0.85f + 0.3f * Noise.value(along * 0.035f, y * 0.3f / scale, seed + 1)
                val cover = min(1f, strength * streak) * rise * fall * min(1f, body * 1.6f)
                canvas.put(x, y, lerp(canvas[x, y].toFloat(), tone, cover))
            }
        }
    }
}
