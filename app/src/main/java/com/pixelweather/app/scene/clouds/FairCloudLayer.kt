package com.pixelweather.app.scene.clouds

import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.Noise
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.lerp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Drifting cumulus, only in fair weather: a few small ones in a clear sky, and also large ones, that
 * can hide the sun, in a partly cloudy one. The clear-sky reference frames include the small ones.
 */
internal class FairCloudLayer(geometry: SceneGeometry) : SceneLayer {
    private val width = geometry.width
    private val scale = geometry.scale
    private val horizon = geometry.horizon

    /** The light tops of the clouds stay under the name of the city. */
    private val highest = ceil(SceneGeometry.HEADING_BOTTOM * scale).toInt()

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        if (frame.condition != WeatherCondition.CLEAR && frame.condition != WeatherCondition.PARTLY_CLOUDY) return
        if (frame.condition == WeatherCondition.PARTLY_CLOUDY) drawAll(LARGE_CLOUDS, frame, canvas)
        drawAll(CLOUDS, frame, canvas)
    }

    private fun drawAll(clouds: Array<Cloud>, frame: SceneFrame, canvas: SceneCanvas) {
        val style = frame.style
        val t = frame.timeSeconds
        val span = width + 90f * scale
        for (cloud in clouds) {
            val centerX = (cloud.x * width + t * cloud.speed * scale).mod(span) - 45f * scale
            val baseY = horizon * cloud.y
            for (x in max(0, (centerX - 45 * scale).toInt())..min(width - 1, (centerX + 45 * scale).toInt())) {
                var top = Float.MAX_VALUE
                for (i in cloud.puffs.indices step 3) {
                    val dx = x + 0.5f - centerX - cloud.puffs[i] * scale
                    val r = cloud.puffs[i + 2] * scale
                    if (abs(dx) < r) top = min(top, baseY - cloud.puffs[i + 1] * scale - sqrt(r * r - dx * dx) * 0.8f)
                }
                if (top == Float.MAX_VALUE) continue
                val drift = x - centerX
                top += (Noise.value(drift * 0.35f, cloud.y * 50f, 23) - 0.5f) * 3f
                val bottom = baseY + (Noise.value(drift * 0.12f, cloud.y * 90f, 29) - 0.5f) * 5f
                for (y in max(highest, top.toInt())..min(horizon - 1, bottom.toInt())) {
                    val depth = (y - top) / max(6f * scale, bottom - top)
                    val lump = (Noise.value(drift * 0.16f, y * 0.24f, 31) - 0.5f) * 0.9f
                    canvas.put(x, y, lerp(style.cloudTop, style.cloudBase, depth) + lump * depth)
                }
            }
        }
    }

    /** Puffs are triples of offset x, height over the base and radius. */
    private class Cloud(val x: Float, val y: Float, val speed: Float, val puffs: FloatArray)

    private companion object {
        val CLOUDS = arrayOf(
            Cloud(0.24f, 0.66f, 0.9f, floatArrayOf(-20f, 0f, 9f, -8f, 4f, 12f, 6f, 1f, 11f, 20f, 0f, 8f)),
            Cloud(0.72f, 0.75f, 0.7f, floatArrayOf(-16f, 0f, 7f, -5f, 2f, 9f, 8f, 0f, 8f)),
            Cloud(1.12f, 0.70f, 0.8f, floatArrayOf(-24f, 0f, 9f, -10f, 5f, 11f, 5f, 7f, 13f, 19f, 1f, 10f, 30f, 0f, 6f)),
            Cloud(1.38f, 0.84f, 0.5f, floatArrayOf(-22f, 0f, 5f, -10f, 0f, 7f, 4f, 0f, 6f, 16f, 0f, 5f)),
        )
        val LARGE_CLOUDS = arrayOf(
            Cloud(0.28f, 0.52f, 1.5f, floatArrayOf(-34f, 0f, 8f, -22f, 4f, 13f, -6f, 9f, 16f, 11f, 6f, 15f, 25f, 1f, 11f, 36f, 0f, 7f)),
            Cloud(0.98f, 0.56f, 1.3f, floatArrayOf(-32f, 0f, 9f, -18f, 5f, 14f, 0f, 3f, 13f, 15f, 7f, 15f, 31f, 0f, 10f)),
            Cloud(1.30f, 0.64f, 1.1f, floatArrayOf(-30f, 0f, 8f, -16f, 3f, 11f, -1f, 6f, 13f, 15f, 1f, 12f, 28f, 0f, 8f)),
        )
    }
}
