package com.pixelweather.app.scene.landscape

import com.pixelweather.app.scene.Noise
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Gulls over the horizon in good weather. */
internal class GullsLayer(geometry: SceneGeometry) : SceneLayer {
    private val width = geometry.width
    private val scale = geometry.scale
    private val horizon = geometry.horizon

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        if (!frame.style.gulls) return
        val t = frame.timeSeconds
        for (i in 0 until GULL_COUNT) {
            val phase = Noise.hash(i, 5, 83) * 6.28f
            val x = (width * (0.40f + 0.055f * i) + sin(t * 0.23f + phase) * 9f * scale).roundToInt()
            val y = (horizon * (0.60f + 0.05f * (i % 3)) + sin(t * 0.41f + phase * 2f) * 3f).roundToInt()
            val wing = sin(t * 5f + phase * 3f)
            val lift = if (wing > 0.3f) 2 else if (wing > -0.4f) 1 else 0
            canvas.set(x, y, 0)
            canvas.set(x - 1, y - min(1, lift), 0); canvas.set(x + 1, y - min(1, lift), 0)
            canvas.set(x - 2, y - lift, 0); canvas.set(x + 2, y - lift, 0)
            if (i % 2 == 0) {
                val tip = if (lift == 2) lift else lift - 1
                canvas.set(x - 3, y - tip, 0); canvas.set(x + 3, y - tip, 0)
            }
        }
    }

    private companion object {
        const val GULL_COUNT = 5
    }
}
