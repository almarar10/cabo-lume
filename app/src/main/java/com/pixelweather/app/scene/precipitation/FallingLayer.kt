package com.pixelweather.app.scene.precipitation

import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.Noise
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Falling rain and snow in three planes: the nearer, the larger, the faster and the brighter.
 * It passes behind the lighthouse and the boat, and stays dim behind the texts.
 */
internal class FallingLayer(private val geometry: SceneGeometry, private val landmarks: Landmarks) : SceneLayer {
    private val width = geometry.width
    private val scale = geometry.scale
    private val horizon = geometry.horizon
    private val groundY = geometry.groundY

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        when (frame.condition) {
            WeatherCondition.RAIN -> for (plane in RAIN) drawRain(plane, 0.22f, frame, canvas)
            WeatherCondition.THUNDERSTORM -> for (plane in STORM) drawRain(plane, 0.38f, frame, canvas)
            WeatherCondition.SNOW -> for (plane in SNOW) drawSnow(plane, frame, canvas)
            else -> return
        }
    }

    private fun drawRain(plane: Plane, slant: Float, frame: SceneFrame, canvas: SceneCanvas) {
        val t = frame.timeSeconds
        val tone = if (frame.look.isNight) 3 else plane.tone
        val length = (plane.size * scale).roundToInt()
        val span = groundY + length
        val boatX = geometry.boatX(t)
        val boatY = geometry.boatY(t)
        for (i in 0 until count(plane)) {
            val fall = fall(plane, i, t, span)
            val cycle = floor(fall).toInt()
            val head = ((fall - cycle) * span).toInt()
            val landing = landing(plane, i, cycle)
            val x0 = Noise.hash(i, cycle, plane.seed + 1) * (width + slant * groundY)
            val clear = clearRow(plane, i, cycle)
            for (y in head - length + 1..min(head, landing)) {
                plot(canvas, (x0 - slant * y).toInt(), y, if (y < clear) TEXT_TONE else tone, plane.boost, boatX, boatY)
            }
        }
    }

    private fun drawSnow(plane: Plane, frame: SceneFrame, canvas: SceneCanvas) {
        val t = frame.timeSeconds
        val size = plane.size.toInt()
        val span = groundY + size
        val tone = if (frame.look.isNight) 3 else plane.tone
        val boatX = geometry.boatX(t)
        val boatY = geometry.boatY(t)
        for (i in 0 until count(plane)) {
            val fall = fall(plane, i, t, span)
            val cycle = floor(fall).toInt()
            val top = ((fall - cycle) * span).toInt() - size
            if (top > landing(plane, i, cycle)) continue
            val turn = Noise.hash(i, 0, plane.seed + 3)
            val sway = sin(t * (0.7f + turn) + turn * 40f) * (1f + size) * 1.5f * scale
            val drift = top * WIND
            val left = (Noise.hash(i, cycle, plane.seed + 1) * (width + groundY * WIND) - drift + sway).roundToInt()
            val clear = clearRow(plane, i, cycle)
            for (y in top until top + size) for (x in left until left + size) {
                plot(canvas, x, y, if (top < clear) TEXT_TONE else tone, plane.boost, boatX, boatY)
            }
            // White on a white cloud needs an edge.
            if (size > 1) for (dx in 1..size) shade(canvas, left + dx, top + size, boatX, boatY)
        }
    }

    private fun count(plane: Plane) = (plane.count * scale * scale).toInt()

    /** Falls done by a particle: the whole part numbers them, the fraction is how far it is. */
    private fun fall(plane: Plane, i: Int, t: Float, span: Int): Float {
        val speed = plane.speed * (0.85f + 0.3f * Noise.hash(i, 0, plane.seed + 2)) * scale
        return t * speed / span + Noise.hash(i, 0, plane.seed)
    }

    /** Last row reached. The far plane ends somewhere on the sea. */
    private fun landing(plane: Plane, i: Int, cycle: Int): Int =
        if (plane.far) horizon + (Noise.hash(i, cycle, plane.seed + 4) * (groundY - horizon)).toInt() else groundY

    /** First row at full strength: a different one for each particle, so that no line shows under the texts. */
    private fun clearRow(plane: Plane, i: Int, cycle: Int): Int =
        landmarks.textBottom + (Noise.hash(i, cycle, plane.seed + 5) * 26f * scale).toInt()

    private fun plot(canvas: SceneCanvas, x: Int, y: Int, tone: Int, boost: Int, boatX: Int, boatY: Int) {
        if (x < 0 || x >= width || y < 0 || y >= groundY) return
        if (landmarks.onTower(x, y) || landmarks.onBoat(x, y, boatX, boatY)) return
        val behind = canvas[x, y]
        val lit = min(tone, behind + boost)
        if (lit > behind) {
            canvas.set(x, y, lit)
        } else if (tone == TEXT_TONE && boost > 1) {
            // Behind the texts nothing can be lighter than a pale sky, so it is cut out in dark.
            canvas.set(x, y, TEXT_TONE - 1)
        }
    }

    private fun shade(canvas: SceneCanvas, x: Int, y: Int, boatX: Int, boatY: Int) {
        if (x < 0 || x >= width || y < landmarks.textBottom || y >= groundY) return
        if (landmarks.onTower(x, y) || landmarks.onBoat(x, y, boatX, boatY)) return
        if (canvas[x, y] >= 3) canvas.set(x, y, 2)
    }

    /**
     * [count] is for a scene 200 cells wide and [speed] is in cells per second. A particle adds
     * [boost] tones to what is behind it, up to [tone].
     */
    private class Plane(
        val count: Int,
        val speed: Float,
        val size: Float,
        val tone: Int,
        val boost: Int,
        val seed: Int,
        val far: Boolean = false,
    )

    private companion object {
        /** Highest tone behind the city name and the temperature. */
        const val TEXT_TONE = 2
        const val WIND = 0.12f

        val RAIN = arrayOf(
            Plane(count = 190, speed = 110f, size = 4f, tone = 3, boost = 1, seed = 301, far = true),
            Plane(count = 120, speed = 160f, size = 7f, tone = 3, boost = 1, seed = 311),
            Plane(count = 42, speed = 230f, size = 11f, tone = 4, boost = 2, seed = 321),
        )
        val STORM = arrayOf(
            Plane(count = 230, speed = 140f, size = 5f, tone = 3, boost = 1, seed = 331, far = true),
            Plane(count = 150, speed = 200f, size = 8f, tone = 3, boost = 1, seed = 341),
            Plane(count = 58, speed = 280f, size = 13f, tone = 3, boost = 2, seed = 351),
        )
        val SNOW = arrayOf(
            Plane(count = 320, speed = 10f, size = 1f, tone = 4, boost = 1, seed = 361, far = true),
            Plane(count = 300, speed = 17f, size = 1f, tone = 4, boost = 3, seed = 371),
            Plane(count = 160, speed = 27f, size = 2f, tone = 4, boost = 3, seed = 381),
        )
    }
}
