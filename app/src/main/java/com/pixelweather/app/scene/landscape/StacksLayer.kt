package com.pixelweather.app.scene.landscape

import com.pixelweather.app.scene.Noise
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.SceneStyle
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Rocks in the sea, with their foam and reflection. */
internal class StacksLayer(geometry: SceneGeometry) : SceneLayer {
    private val rocks = geometry.rocks
    private val groundY = geometry.groundY

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        val style = frame.style
        val t = frame.timeSeconds
        for (i in rocks.indices) {
            val rock = rocks[i]
            val cx = rock.centerX
            val half = rock.half
            val tall = rock.tall
            val baseY = rock.baseY
            for (row in 0..tall.toInt()) {
                val y = baseY - row
                val rise = row / tall
                val rough = (Noise.value(row * 0.45f, i * 4f, 79) - 0.5f) * 1.6f
                val rowHalf = half * (1f - 0.52f * rise.pow(1.6f)) + rough
                for (x in (cx - rowHalf).roundToInt()..(cx + rowHalf).roundToInt()) {
                    val side = (x - cx) / half
                    val grain = Noise.value(x * 0.5f, y * 0.2f, 87) - 0.5f
                    val cap = if (rise > 0.88f) -0.7f else 0f
                    canvas.put(x, y, min(style.cliff, 1.9f) - side * 0.9f + grain * 1.2f + cap)
                }
            }
            drawReflection(canvas, (cx - half).toInt(), (cx + half).toInt(), baseY + 1, (tall * 0.55f).toInt(), t)
            drawFoam(canvas, (cx - half - 2).toInt(), (cx + half + 2).toInt(), baseY, style, t)
        }
    }

    private fun drawReflection(canvas: SceneCanvas, left: Int, right: Int, top: Int, length: Int, t: Float) {
        for (row in 0 until length) {
            val y = top + row
            if (y >= groundY) return
            val sway = ((Noise.value(y * 0.6f, t * 0.8f, 89) - 0.5f) * (2f + row * 0.35f)).roundToInt()
            for (x in left + sway..right + sway) {
                canvas.darken(x, y, 1.25f * (1f - row / length.toFloat()))
            }
        }
    }

    private fun drawFoam(canvas: SceneCanvas, left: Int, right: Int, y: Int, style: SceneStyle, t: Float) {
        for (x in left..right) {
            val wash = Noise.value(x * 0.3f + t * 0.3f, t * 0.5f, 97)
            if (wash > 0.42f) canvas.put(x, y, style.foam)
            if (wash > 0.62f) canvas.put(x, y + 1, style.foam - 0.4f)
        }
    }
}
