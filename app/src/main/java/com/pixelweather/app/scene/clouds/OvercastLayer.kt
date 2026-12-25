package com.pixelweather.app.scene.clouds

import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.lerp
import com.pixelweather.app.scene.smoothstep
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Closed cloud deck for cloudy, rain, storm and snow, in three planes. The one overhead is the
 * nearest: the largest, the fastest and the darkest.
 */
internal class OvercastLayer(private val geometry: SceneGeometry) : SceneLayer {
    private val width = geometry.width
    private val scale = geometry.scale
    private val horizon = geometry.horizon

    private val far = Plane(top = 0.50f, bottom = 0.86f, radius = 9f, speed = 0.5f, seed = 211)
    private val middle = Plane(top = 0.22f, bottom = 0.62f, radius = 16f, speed = 1.1f, seed = 223)
    private val near = Plane(top = -0.16f, bottom = 0.37f, radius = 25f, speed = 2f, seed = 227)

    /** 1 where the city name goes, fading to 0 around it. */
    private val heading = FloatArray(width * horizon) { i ->
        val right = SceneGeometry.HEADING_RIGHT * scale
        val bottom = SceneGeometry.HEADING_BOTTOM * scale
        (1f - smoothstep(right, right + 26f * scale, (i % width).toFloat())) *
            (1f - smoothstep(bottom, bottom + 16f * scale, (i / width).toFloat()))
    }

    /** 1 behind the lighthouse, fading to 0 around it. */
    private val tower = FloatArray(width * horizon) { i ->
        val dx = abs(i % width - geometry.towerX).toFloat()
        val above = (geometry.lanternY - i / width).toFloat()
        (1f - smoothstep(9f * scale, 42f * scale, dx)) * (1f - smoothstep(8f * scale, 26f * scale, above))
    }

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        val sky = when (frame.condition) {
            WeatherCondition.CLOUDY -> CLOUDY
            WeatherCondition.RAIN -> RAIN
            WeatherCondition.THUNDERSTORM -> STORM
            WeatherCondition.SNOW -> SNOW
            WeatherCondition.CLEAR, WeatherCondition.PARTLY_CLOUDY, WeatherCondition.FOG -> return
        }
        val style = frame.style
        drawPlane(far, sky, style.cloudTop + 0.1f, style.cloudBase - 0.2f, frame, canvas)
        drawPlane(middle, sky, style.cloudTop - 0.3f, style.cloudBase - 0.7f, frame, canvas)
        // Overhead the shapes are cut out in dark, so that they also read behind the city name.
        drawPlane(near, sky, style.skyTop + 0.1f, style.skyTop - 1f, frame, canvas)
    }

    private fun drawPlane(plane: Plane, sky: Sky, top: Float, base: Float, frame: SceneFrame, canvas: SceneCanvas) {
        val style = frame.style
        val bank = if (sky.closed) plane.closed else plane.open
        val drift = (frame.timeSeconds * plane.speed * sky.speed * scale).mod(bank.width.toFloat()).toInt()
        val firstRow = ((plane.top + sky.drop) * horizon).roundToInt()
        val dark = lerp(top, base, sky.contrast)
        val headingLimit = min(style.skyTop, 2f)
        // The white tower needs something darker behind it.
        val towerLimit = style.wallLit - 1f
        for (y in max(0, firstRow)..min(horizon - 1, firstRow + bank.height - 1)) {
            val beam = if (geometry.beamStart(y) < geometry.beamLength(frame.beamAngle)) style.beam else 0f
            for (x in 0 until width) {
                val u = (x - drift).mod(bank.width)
                val cover = bank.cover(u, y - firstRow)
                if (cover == 0f) continue
                var tone = lerp(top, dark, bank.shade(u, y - firstRow))
                val behindTower = tower[y * width + x]
                if (behindTower > 0f) tone = min(tone, lerp(style.cloudTop, towerLimit, behindTower))
                if (beam > 0f) tone += geometry.beamTone(x, y, frame.beamAngle) * beam
                val behindName = heading[y * width + x]
                if (behindName > 0f) tone = min(tone, lerp(style.cloudTop, headingLimit, behindName))
                canvas.put(x, y, if (cover < 1f) lerp(canvas[x, y].toFloat(), tone, cover) else tone)
            }
        }
    }

    /** [top] and [bottom] are shares of the sky; [speed] is in cells per second, before scaling. */
    private inner class Plane(
        val top: Float,
        bottom: Float,
        radius: Float,
        val speed: Float,
        seed: Int,
    ) {
        private val rows = ((bottom - top) * horizon).roundToInt()
        val open = CloudBank((width * 1.7f).toInt(), rows, radius * scale, 0.66f, seed)
        val closed = CloudBank((width * 1.7f).toInt(), rows, radius * scale, 1f, seed)
    }

    /** How each weather uses the planes. [drop] lowers them, as a share of the sky. */
    private class Sky(val closed: Boolean, val speed: Float, val drop: Float, val contrast: Float)

    private companion object {
        val CLOUDY = Sky(closed = false, speed = 1f, drop = 0f, contrast = 1f)
        val RAIN = Sky(closed = true, speed = 1.4f, drop = 0.02f, contrast = 1f)
        val STORM = Sky(closed = true, speed = 2.2f, drop = 0.04f, contrast = 1.25f)
        val SNOW = Sky(closed = true, speed = 0.7f, drop = 0.02f, contrast = 0.7f)
    }
}
