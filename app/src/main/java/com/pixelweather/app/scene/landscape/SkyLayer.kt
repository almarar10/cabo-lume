package com.pixelweather.app.scene.landscape

import com.pixelweather.app.scene.Noise
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.SceneStyle
import com.pixelweather.app.scene.lerp
import com.pixelweather.app.scene.smoothstep
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/** Sky ramp, halo of the sun or the moon and lighthouse beam. */
internal class SkyLayer(private val geometry: SceneGeometry) : SceneLayer {
    private val width = geometry.width
    private val scale = geometry.scale
    private val horizon = geometry.horizon

    /** Faint bands of light. They never move. */
    private val streaks = FloatArray(width * horizon) { i ->
        (Noise.value(i % width * 0.018f, i / width * 0.11f, 11) - 0.5f) * 0.55f
    }

    /** The sky without the beam. It only changes with the look and the hour, so it is kept for the next frames. */
    private val tones = FloatArray(width * horizon)
    private val still = SceneCanvas(width, horizon)
    private var stillStyle: SceneStyle? = null
    private var stillX = 0f
    private var stillY = 0f
    private var stillLight = 0f

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        val isKept = stillStyle === frame.style && stillX == frame.bodyX && stillY == frame.bodyY && stillLight == frame.light
        if (!isKept) paintStill(frame)
        canvas.putRows(0, still)
        if (frame.style.beam > 0f) drawBeam(frame, canvas)
    }

    private fun paintStill(frame: SceneFrame) {
        val style = frame.style
        val radius = style.haloRadius * scale
        for (y in 0 until horizon) {
            val fraction = y.toFloat() / horizon
            val ramp = smoothstep(style.skyFlat, 1f, fraction)
            val base = lerp(style.skyTop, style.skyHorizon, ramp)
            // Keep the sky flat behind the city name.
            val headingFade = smoothstep(
                SceneGeometry.HEADING_BOTTOM * scale, (SceneGeometry.HEADING_BOTTOM + 16) * scale, y.toFloat(),
            )
            for (x in 0 until width) {
                var tone = base + streaks[y * width + x] * ramp
                val dx = x - frame.bodyX
                val dy = y - frame.bodyY
                val near = 1f - sqrt(dx * dx + dy * dy) / radius
                if (near > 0f) tone += style.halo * frame.light * near * (0.45f + 0.55f * near) * headingFade
                tones[y * width + x] = tone
                still.put(x, y, min(tone, BRIGHTEST))
            }
        }
        stillStyle = style
        stillX = frame.bodyX
        stillY = frame.bodyY
        stillLight = frame.light
    }

    private fun drawBeam(frame: SceneFrame, canvas: SceneCanvas) {
        val length = geometry.beamLength(frame.beamAngle)
        for (y in 0 until horizon) {
            val start = geometry.beamStart(y)
            if (start >= length) continue
            for (x in 0 until width) {
                val far = abs(x - geometry.towerX)
                if (far < start || far >= length) continue
                val lit = geometry.beamTone(x, y, frame.beamAngle)
                if (lit > 0f) canvas.put(x, y, min(tones[y * width + x] + lit * frame.style.beam, BRIGHTEST))
            }
        }
    }

    private companion object {
        const val BRIGHTEST = 3.45f
    }
}