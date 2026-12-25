package com.pixelweather.app.scene.clouds

import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer

/** Fog that crosses in front of the cliff and the boat, always below the house and the lighthouse. */
internal class NearFogLayer(geometry: SceneGeometry) : SceneLayer {
    private val scale = geometry.scale
    private val horizon = geometry.horizon
    private val groundY = geometry.groundY
    private val minRow = geometry.towerBaseY + 1

    private val bands = arrayOf(
        band(row = -8f, half = 8f, speed = 1.6f, strength = 0.8f, seed = 331),
        band(row = 17f, half = 10f, speed = 2.4f, strength = 0.55f, seed = 337),
        band(row = 58f, half = 13f, speed = 3.4f, strength = 0.95f, seed = 347),
    )

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        if (frame.condition != WeatherCondition.FOG) return
        val tone = fogTone(frame)
        for (band in bands) band.draw(canvas, groundY, tone, frame.timeSeconds)
    }

    /** [row] counts from the horizon. Everything is in cells of a scene 200 wide. */
    private fun band(row: Float, half: Float, speed: Float, strength: Float, seed: Int) =
        FogBand(horizon + row * scale, half * scale, scale, speed * scale, strength, minRow, seed)
}
