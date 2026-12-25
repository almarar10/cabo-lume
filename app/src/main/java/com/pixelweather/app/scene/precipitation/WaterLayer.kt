package com.pixelweather.app.scene.precipitation

import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.Dither
import com.pixelweather.app.scene.Noise
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Rain and storm on the sea: each drop splashes and leaves a ring that widens and breaks up. */
internal class WaterLayer(geometry: SceneGeometry) : SceneLayer {
    private val width = geometry.width
    private val scale = geometry.scale
    private val horizon = geometry.horizon
    private val groundY = geometry.groundY

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        val count = when (frame.condition) {
            WeatherCondition.RAIN -> 75
            WeatherCondition.THUNDERSTORM -> 110
            else -> return
        }
        val night = frame.look.isNight
        for (i in 0 until (count * scale * scale).toInt()) {
            val life = frame.timeSeconds / RING_SECONDS + Noise.hash(i, 0, 401)
            val cycle = floor(life).toInt()
            val age = life - cycle
            val depth = Noise.hash(i, cycle, 403).pow(1.2f)
            val x = (Noise.hash(i, cycle, 402) * width).toInt()
            val y = horizon + 2 + (depth * (groundY - horizon - 3)).toInt()
            val radius = (2f + 7f * depth) * scale
            drawRing(canvas, x, y, radius * (0.25f + 0.75f * age), age, if (night) 2 else 3)
            if (age < SPLASH_AGE) drawSplash(canvas, x, y, depth, age / SPLASH_AGE, if (night) 3 else 4)
        }
    }

    private fun drawRing(canvas: SceneCanvas, cx: Int, cy: Int, radiusX: Float, age: Float, tone: Int) {
        val radiusY = radiusX * 0.34f
        val rows = radiusY.roundToInt()
        val solid = min(1f, 1.5f * (1f - age))
        for (row in -rows..rows) {
            val outer = halfWidth(row, rows, radiusX)
            // Up to the next row outwards, so that the outline has no gaps.
            val inner = if (abs(row) == rows) 0 else min(outer, halfWidth(abs(row) + 1, rows, radiusX) + 1)
            for (dx in inner..outer) {
                ripple(canvas, cx - dx, cy + row, solid, tone)
                ripple(canvas, cx + dx, cy + row, solid, tone)
            }
        }
    }

    private fun halfWidth(row: Int, rows: Int, radiusX: Float): Int {
        val v = row / (rows + 0.2f)
        return (radiusX * sqrt(1f - v * v)).roundToInt()
    }

    private fun ripple(canvas: SceneCanvas, x: Int, y: Int, solid: Float, tone: Int) {
        if (y in horizon + 1 until groundY && Dither.covers(solid, x, y)) canvas.set(x, y, tone)
    }

    /** A drop that jumps up, with two smaller ones that open to the sides near the viewer. */
    private fun drawSplash(canvas: SceneCanvas, x: Int, y: Int, depth: Float, progress: Float, tone: Int) {
        val jump = 4f * progress * (1f - progress)
        val rise = 1 + (jump * (1f + 3f * depth) * scale).roundToInt()
        canvas.set(x, y - rise, tone)
        if (depth < 0.3f) return
        val side = 1 + (progress * 3f * depth * scale).roundToInt()
        canvas.set(x, y - rise + 1, tone)
        canvas.set(x - side, y - rise / 2 - 1, tone - 1)
        canvas.set(x + side, y - rise / 2 - 1, tone - 1)
    }

    private companion object {
        const val RING_SECONDS = 0.95f
        const val SPLASH_AGE = 0.3f
    }
}
