package com.pixelweather.app.scene.landscape

import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sqrt

/** The sun or the moon. */
internal class CelestialLayer(geometry: SceneGeometry) : SceneLayer {
    private val scale = geometry.scale
    private val horizon = geometry.horizon

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        if (!frame.bodyVisible) return
        val moon = frame.isMoon
        val radius = scale * if (moon) 11.5f else lerp(16f, 13f, frame.bodyAltitude.coerceIn(0f, 1f))
        val cx = frame.bodyX
        val cy = frame.bodyY
        for (y in (cy - radius).toInt()..(cy + radius).toInt() + 1) {
            if (y >= horizon) break
            for (x in (cx - radius).toInt()..(cx + radius).toInt() + 1) {
                val dx = x + 0.5f - cx
                val dy = y + 0.5f - cy
                if (dx * dx + dy * dy >= radius * radius) continue
                val tone = when {
                    !moon -> 4
                    !isLit(dx / radius, dy / radius, frame.moonCycle) -> 1
                    isCrater(dx / radius, dy / radius) -> 3
                    else -> 4
                }
                canvas.set(x, y, tone)
            }
        }
    }

    /** Whether the sun reaches this point of the disc: the edge of the shadow is half an ellipse. */
    private fun isLit(x: Float, y: Float, cycle: Float): Boolean {
        val edge = cos(cycle * 2f * PI.toFloat()) * sqrt(1f - y * y)
        return if (cycle <= 0.5f) x >= edge else x <= -edge
    }

    private fun isCrater(x: Float, y: Float): Boolean {
        for (i in CRATERS.indices step 3) {
            val dx = x - CRATERS[i]
            val dy = y - CRATERS[i + 1]
            if (dx * dx + dy * dy < CRATERS[i + 2] * CRATERS[i + 2]) return true
        }
        return false
    }

    private companion object {
        /** Triples of x, y and radius, relative to the moon radius. */
        val CRATERS = floatArrayOf(
            -0.35f, -0.30f, 0.27f,
            -0.05f, -0.42f, 0.17f,
            0.32f, 0.22f, 0.24f,
            -0.25f, 0.48f, 0.15f,
            0.55f, -0.25f, 0.12f,
        )
    }
}
