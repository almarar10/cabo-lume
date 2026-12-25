package com.pixelweather.app.scene.clouds

import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.lerp
import com.pixelweather.app.scene.smoothstep
import kotlin.math.max
import kotlin.math.min

/** Fog over the sea, the far land and the rocks: a veil that hides the horizon, and slow banks. */
internal class FarFogLayer(geometry: SceneGeometry) : SceneLayer {
    private val width = geometry.width
    private val scale = geometry.scale
    private val horizon = geometry.horizon
    private val groundY = geometry.groundY

    private val bands = arrayOf(
        band(row = -9f, half = 9f, speed = 0.5f, strength = 0.7f, seed = 307),
        band(row = 7f, half = 7f, speed = -0.7f, strength = 0.85f, seed = 311),
        band(row = 30f, half = 8f, speed = 1f, strength = 0.9f, seed = 313),
    )

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        if (frame.condition != WeatherCondition.FOG) return
        val tone = fogTone(frame)
        val above = 20f * scale
        val below = 26f * scale
        for (y in max(0, (horizon - above).toInt())..min(groundY - 1, (horizon + below).toInt())) {
            val distance = if (y < horizon) (horizon - y) / above else (y - horizon) / below
            val cover = 0.55f * (1f - smoothstep(0.1f, 1f, distance))
            for (x in 0 until width) canvas.put(x, y, lerp(canvas[x, y].toFloat(), tone, cover))
        }
        for (band in bands) band.draw(canvas, groundY, tone, frame.timeSeconds)
    }

    /** [row] counts from the horizon. Everything is in cells of a scene 200 wide. */
    private fun band(row: Float, half: Float, speed: Float, strength: Float, seed: Int) =
        FogBand(horizon + row * scale, half * scale, scale, speed * scale, strength, 0, seed)
}
