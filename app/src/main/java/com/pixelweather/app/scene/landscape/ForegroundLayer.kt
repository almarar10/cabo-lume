package com.pixelweather.app.scene.landscape

import com.pixelweather.app.scene.Noise
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.lerp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Dunes, grass and fence: one ink shape that runs into the panel, where no layer paints. */
internal class ForegroundLayer(geometry: SceneGeometry) : SceneLayer {
    private val width = geometry.width
    private val groundY = geometry.groundY
    private val scale = geometry.scale
    private val ground = geometry.ground

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        val t = frame.timeSeconds
        for (x in 0 until width) {
            for (y in ground[x] until groundY) canvas.set(x, y, 0)
        }
        // Short grass, denser near the left dune.
        for (x in 0 until width) {
            val blade = Noise.hash(x, 0, 163)
            val tall = (2f + blade * blade * 11f) * scale
            drawBlade(canvas, x.toFloat(), ground[x], tall, (Noise.hash(x, 1, 163) - 0.4f) * 5f, t, false)
        }
        for (i in STALKS.indices step 3) {
            val x = STALKS[i] * width
            drawBlade(canvas, x, ground[x.toInt()], STALKS[i + 1] * scale, STALKS[i + 2], t, true)
        }
        drawFence(canvas)
    }

    private fun drawBlade(canvas: SceneCanvas, x0: Float, y0: Int, tall: Float, lean: Float, t: Float, seeds: Boolean) {
        val sway = sin(t * 1.2f + x0 * 0.09f) * tall * 0.05f
        val rows = tall.toInt()
        for (row in 0..rows) {
            val rise = row / tall
            val x = (x0 + (lean * scale + sway) * rise * rise).roundToInt()
            canvas.set(x, y0 - row, 0)
            if (seeds && rise > 0.66f) {
                // Loose seed head: wide in the middle, thin at the tip.
                if (rise < 0.92f) canvas.set(x + 1, y0 - row, 0)
                if (rise in 0.70f..0.86f && row % 2 == 0) canvas.set(x - 1, y0 - row, 0)
            }
        }
    }

    private fun drawFence(canvas: SceneCanvas) {
        var lastX = -1
        var lastY = 0
        for (i in FENCE.indices step 2) {
            val x = (FENCE[i] * width).roundToInt()
            val tall = (FENCE[i + 1] * scale).roundToInt()
            val top = ground[min(x, width - 1)] - tall
            for (y in top..ground[min(x, width - 1)]) {
                canvas.set(x, y, 0); canvas.set(x + 1, y, 0)
            }
            if (lastX >= 0) {
                for (rx in lastX..x) {
                    val f = (rx - lastX).toFloat() / (x - lastX)
                    val sag = 4f * f * (1f - f) * 4f * scale
                    canvas.set(rx, (lerp(lastY + 2f, top + 2f, f) + sag).roundToInt(), 0)
                }
            }
            lastX = x
            lastY = top
        }
    }

    private companion object {
        /** Triples of x (share of the width), height and lean. */
        val STALKS = floatArrayOf(
            0.02f, 30f, 7f,
            0.05f, 38f, 9f,
            0.075f, 27f, -5f,
            0.10f, 34f, 11f,
            0.135f, 24f, 8f,
            0.19f, 20f, 7f,
            0.96f, 22f, -8f,
            0.985f, 28f, -6f,
        )

        /** Pairs of x (share of the width) and post height. */
        val FENCE = floatArrayOf(0.60f, 15f, 0.73f, 18f, 0.87f, 21f, 1.03f, 25f)
    }
}
