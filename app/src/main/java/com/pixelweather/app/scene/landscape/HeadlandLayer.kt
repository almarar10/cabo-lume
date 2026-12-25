package com.pixelweather.app.scene.landscape

import com.pixelweather.app.scene.Noise
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.SceneStyle
import com.pixelweather.app.scene.smoothstep
import kotlin.math.max
import kotlin.math.min

/** Cliff with its grass, foam and reflection. */
internal class HeadlandLayer(geometry: SceneGeometry) : SceneLayer {
    private val width = geometry.width
    private val height = geometry.height
    private val scale = geometry.scale
    private val groundY = geometry.groundY
    private val headlandLeft = geometry.headlandLeft
    private val cliffTop = geometry.cliffTop
    private val shore = geometry.shore
    private val progress = FloatArray(width) { x -> geometry.headlandProgress(x) }
    private val relief = buildRelief(geometry)

    /** Rows of reflection under the shore, by column, and the gaps that the waves open in it. */
    private val reflection = IntArray(width) { x -> ((shore[x] - cliffTop[x]) * 0.45f).toInt() }
    private val firstReflection = (headlandLeft until width).minOf { shore[it] }
    private val lastReflection = (headlandLeft until width).maxOf { shore[it] + reflection[it] }
    private val brokenColumns = FloatArray(width) { x -> x * 0.12f }
    private val broken = FloatArray(width)

    /** Grass and rock. They only change with the light, so they are kept for the next frames. */
    private val still = SceneCanvas(width, height)
    private var stillStyle: SceneStyle? = null

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        val style = frame.style
        val t = frame.timeSeconds
        if (stillStyle !== style) paintStill(style)
        for (x in headlandLeft until width) {
            for (y in cliffTop[x] until shore[x]) canvas.set(x, y, still[x, y])
        }
        for (y in firstReflection until min(lastReflection, groundY)) {
            Noise.fillRow(broken, headlandLeft, width, brokenColumns, 0f, y * 0.9f - t * 0.6f, 137)
            for (x in headlandLeft until width) {
                val row = y - shore[x]
                val length = reflection[x]
                if (row in 0 until length && broken[x] > 0.3f) canvas.darken(x, y, 1.3f * (1f - row / length.toFloat()))
            }
        }
        for (x in headlandLeft - 2 until width) {
            val y = shore[max(x, headlandLeft)]
            val wash = Noise.value(x * 0.22f + t * 0.35f, t * 0.45f, 139)
            if (wash > 0.38f) canvas.put(x, y, style.foam)
            if (wash > 0.55f) canvas.put(x, y + 1, style.foam - 0.2f)
            if (wash > 0.72f) canvas.put(x, y + 2, style.foam - 0.6f)
        }
    }

    private fun paintStill(style: SceneStyle) {
        for (x in headlandLeft until width) {
            val u = progress[x]
            val turf = (3f + 9f * u + Noise.value(x * 0.33f, 0f, 127) * 6f) * scale
            for (y in cliffTop[x] until shore[x]) {
                val depth = y - cliffTop[x]
                if (depth < turf) {
                    val tuft = Noise.value(x * 0.4f, y * 0.6f, 131) - 0.5f
                    still.put(x, y, style.grass + tuft * 1.1f + if (depth == 0) 0.6f else 0f)
                } else {
                    val shadow = if (depth < turf + 2) 0.7f else 0f
                    val wet = if (shore[x] - y <= 2) 1.2f else 0f
                    still.put(x, y, style.cliff + relief[y * width + x] * style.cliffContrast - shadow - wet)
                }
            }
        }
        stillStyle = style
    }

    /** Tone offsets for the rock face: vertical gullies, strata and a lit left side. */
    private fun buildRelief(geometry: SceneGeometry): FloatArray {
        val relief = FloatArray(width * height)
        for (x in headlandLeft until width) {
            val u = geometry.headlandProgress(x)
            for (y in max(0, cliffTop[x]) until min(height, shore[x])) {
                val v = (y - cliffTop[x]).toFloat() / max(1, shore[x] - cliffTop[x])
                // Warp the gullies so they read as broken rock instead of straight folds.
                val warp = (Noise.value(x * 0.09f / scale, y * 0.13f / scale, 105) - 0.5f) * 13f
                val lean = (x + v * 7f * scale) / scale + warp
                val gully = Noise.value(lean * 0.17f, y * 0.045f / scale, 107)
                val gullyRight = Noise.value((lean + 2.5f) * 0.17f, y * 0.045f / scale, 107)
                val crack = Noise.value(lean * 0.5f, y * 0.16f / scale, 109) - 0.5f
                val bed = Noise.value(x * 0.05f / scale, y * 0.42f / scale, 113)
                val strata = if (bed > 0.68f) -0.28f else if (bed < 0.25f) 0.12f else 0f
                val slope = (gully - gullyRight) * 1.5f
                val edgeLight = 0.35f * (1f - smoothstep(0f, 0.3f, u))
                relief[y * width + x] = slope + crack * 0.35f + strata + edgeLight - v * 0.22f
            }
        }
        return relief
    }
}
