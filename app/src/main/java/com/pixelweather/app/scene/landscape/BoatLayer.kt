package com.pixelweather.app.scene.landscape

import com.pixelweather.app.scene.Noise
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.lerp
import kotlin.math.roundToInt

/** Sailing boat and its reflection. */
internal class BoatLayer(private val geometry: SceneGeometry) : SceneLayer {
    private val scale = geometry.scale
    private val mast = geometry.mastHeight
    private val hull = geometry.hullHalf

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        val style = frame.style
        val t = frame.timeSeconds
        val x0 = geometry.boatX(t)
        val y0 = geometry.boatY(t)
        for (row in 0 until mast) {
            val y = y0 - 2 - row
            val main = geometry.mainSail(row)
            val jib = geometry.jib(row)
            for (i in 1..main) canvas.put(x0 + i, y, lerp(style.sail, style.sail - 1.3f, i / (10f * scale)))
            for (i in 2..jib) canvas.put(x0 - i, y, style.sail - 0.7f)
            // Dark leech keeps the sails readable over the sun's reflection.
            if (main > 0) canvas.set(x0 + main + 1, y, 0)
            if (jib > 1) canvas.set(x0 - jib - 1, y, 0)
            canvas.set(x0, y, 0)
        }
        canvas.set(x0, y0 - 2 - mast, 0)
        for (row in 0..3) {
            for (x in x0 - hull + row * 2..x0 + hull + 1 - row) canvas.set(x, y0 + row, if (row == 1) 4 else 0)
        }
        for (row in 0 until (13 * scale).toInt()) {
            val y = y0 + 4 + row
            val sway = ((Noise.value(y * 0.7f, t * 1.1f, 149) - 0.5f) * 5f).roundToInt()
            val half = hull - 2 - row / 2
            for (x in x0 - half + sway..x0 + half + sway) {
                if (Noise.value(x * 0.2f, y * 0.9f - t, 151) > 0.42f) canvas.darken(x, y, 1.4f - row * 0.08f)
            }
        }
    }
}
