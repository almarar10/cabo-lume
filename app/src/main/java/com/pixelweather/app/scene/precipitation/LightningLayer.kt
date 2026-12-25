package com.pixelweather.app.scene.precipitation

import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.Dither
import com.pixelweather.app.scene.Noise
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.lerp
import com.pixelweather.app.scene.smoothstep
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Soft lightning for storms. A bolt lights up once and fades, with a glow only on the clouds around
 * it. It never flickers, and two bolts are always more than three seconds apart.
 */
internal class LightningLayer(geometry: SceneGeometry, landmarks: Landmarks) : SceneLayer {
    private val width = geometry.width
    private val scale = geometry.scale
    private val horizon = geometry.horizon
    private val top = landmarks.textBottom + 2
    private val joint = max(3, (5 * scale).roundToInt())

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        if (frame.condition != WeatherCondition.THUNDERSTORM) return
        val slot = floor(frame.timeSeconds / SLOT_SECONDS).toInt()
        val start = Noise.hash(slot, 0, 451) * MAX_DELAY_SECONDS
        val age = frame.timeSeconds - slot * SLOT_SECONDS - start
        if (age < 0f || age >= FLASH_SECONDS) return
        val power = smoothstep(0f, RISE_SECONDS, age) * (1f - smoothstep(RISE_SECONDS, FLASH_SECONDS, age))
        drawGlow(canvas, slot, power)
        if (power > 0.15f) drawBolt(canvas, slot, power)
    }

    private fun drawGlow(canvas: SceneCanvas, slot: Int, power: Float) {
        val radius = 34f * scale
        for (y in top until horizon) {
            val center = boltX(slot, y)
            // Strongest at the cloud that the bolt leaves; nothing next to the texts.
            val rows = smoothstep(0f, 10f, (y - top).toFloat()) * lerp(1f, 0.35f, (y - top).toFloat() / (horizon - top))
            for (x in max(0, center - radius.toInt())..min(width - 1, center + radius.toInt())) {
                val near = 1f - abs(x - center) / radius
                // Shifted pattern: the usual one would only brighten cells that are already light.
                if (Dither.covers(0.8f * power * rows * near * near, x + 1, y)) {
                    canvas.set(x, y, max(canvas[x, y], min(3, canvas[x, y] + 1)))
                }
            }
        }
    }

    private fun drawBolt(canvas: SceneCanvas, slot: Int, power: Float) {
        // It fades from the ground up.
        val bright = top + ((horizon - top) * smoothstep(0.3f, 0.95f, power)).toInt()
        var last = boltX(slot, top)
        for (y in top until horizon) {
            val x = boltX(slot, y)
            for (cell in min(last, x)..max(last, x)) canvas.set(cell, y, if (y < bright) 4 else 3)
            last = x
        }
        if (power < 0.3f) return
        for (branch in 0 until 2) {
            val from = top + joint * (2 + branch * 3 + (Noise.hash(slot, branch, 457) * 2f).toInt())
            val side = if (Noise.hash(slot, 0, 459) < 0.5f == (branch == 0)) 1 else -1
            var x = boltX(slot, from)
            for (row in 1..joint * 2) {
                val step = if (Noise.hash(slot * 8 + branch, row / 3, 461) < 0.6f) 1 else 0
                if (from + row >= horizon) break
                x += side * step
                canvas.set(x, from + row, 3)
            }
        }
    }

    /** Column of the bolt in a row: a long zigzag with a short one on top. */
    private fun boltX(slot: Int, y: Int): Int {
        val row = y - top
        val sway = (zigzag(slot, row, joint * 3, 453) * 20f + zigzag(slot, row, joint, 454) * 6f) * scale
        // To the left of the lighthouse.
        val start = width * (0.12f + 0.38f * Noise.hash(slot, 0, 455))
        val lean = (Noise.hash(slot, 1, 455) - 0.5f) * 0.3f
        return (start + sway + lean * row).roundToInt()
    }

    /** From -0.5 to 0.5: straight stretches of [length] rows between random points. */
    private fun zigzag(slot: Int, row: Int, length: Int, seed: Int): Float {
        val i = row / length
        val from = Noise.hash(slot, i, seed)
        val to = Noise.hash(slot, i + 1, seed)
        return lerp(from, to, (row % length) / length.toFloat()) - 0.5f
    }

    private companion object {
        /** One bolt for each slot, delayed by up to [MAX_DELAY_SECONDS]: at least 3.5 s apart. */
        const val SLOT_SECONDS = 6f
        const val MAX_DELAY_SECONDS = 2.5f
        const val RISE_SECONDS = 0.14f
        const val FLASH_SECONDS = 0.8f
    }
}
