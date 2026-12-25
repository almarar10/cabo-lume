package com.pixelweather.app.scene.landscape

import com.pixelweather.app.scene.Noise
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.SceneStyle

/** Hazy hills on the horizon. */
internal class FarLandLayer(geometry: SceneGeometry) : SceneLayer {
    private val width = geometry.width
    private val scale = geometry.scale
    private val horizon = geometry.horizon
    private val farLandTop = geometry.farLandTop

    /** They only change with the light, so they are kept for the next frames. */
    private val still = SceneCanvas(width, horizon)
    private var stillStyle: SceneStyle? = null

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        if (stillStyle !== frame.style) paintStill(frame.style)
        for (x in 0 until width) {
            for (y in farLandTop[x] until horizon) canvas.set(x, y, still[x, y])
        }
    }

    private fun paintStill(style: SceneStyle) {
        for (x in 0 until width) {
            for (y in farLandTop[x] until horizon) {
                val haze = 0.55f * (y - farLandTop[x]) / (15f * scale)
                still.put(x, y, style.farLand + haze + (Noise.value(x * 0.2f, y * 0.35f, 43) - 0.5f) * 0.6f)
            }
        }
        stillStyle = style
    }
}