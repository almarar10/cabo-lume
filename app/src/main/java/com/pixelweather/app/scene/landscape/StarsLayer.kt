package com.pixelweather.app.scene.landscape

import com.pixelweather.app.scene.Noise
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import kotlin.math.pow
import kotlin.math.sin

/** Twinkling stars, away from the city name. */
internal class StarsLayer(geometry: SceneGeometry) : SceneLayer {
    private val width = geometry.width
    private val scale = geometry.scale
    private val horizon = geometry.horizon

    private val starX = IntArray(STAR_COUNT) { i -> (Noise.hash(i, 1, 71) * width).toInt() }
    private val starY = IntArray(STAR_COUNT) { i -> (Noise.hash(i, 2, 71).pow(1.3f) * horizon * 0.86f).toInt() }

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        if (!frame.style.stars) return
        val t = frame.timeSeconds
        for (i in 0 until STAR_COUNT) {
            val x = starX[i]
            val y = starY[i]
            if (x < SceneGeometry.HEADING_RIGHT * scale && y < SceneGeometry.HEADING_BOTTOM * scale) continue
            val twinkle = sin(t * (0.6f + Noise.hash(i, 3, 71) * 1.6f) + i * 2.1f)
            when {
                i < SPARKLE_COUNT -> {
                    canvas.set(x, y, 4)
                    if (twinkle > -0.2f) {
                        canvas.set(x - 1, y, 3); canvas.set(x + 1, y, 3); canvas.set(x, y - 1, 3); canvas.set(x, y + 1, 3)
                    }
                }
                twinkle > -0.55f -> canvas.set(x, y, if (Noise.hash(i, 4, 71) > 0.55f) 4 else 3)
                else -> canvas.set(x, y, 2)
            }
        }
    }

    private companion object {
        const val STAR_COUNT = 95
        const val SPARKLE_COUNT = 5
    }
}
