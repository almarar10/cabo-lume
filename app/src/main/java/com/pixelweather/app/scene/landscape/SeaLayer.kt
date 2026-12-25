package com.pixelweather.app.scene.landscape

import com.pixelweather.app.scene.Noise
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.SceneStyle
import com.pixelweather.app.scene.lerp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Waves and the reflection of the sun or the moon. */
internal class SeaLayer(geometry: SceneGeometry) : SceneLayer {
    private val width = geometry.width
    private val scale = geometry.scale
    private val horizon = geometry.horizon
    private val groundY = geometry.groundY

    /** Cells of a row between the first and the last that neither the headland nor the dunes cover. */
    private val visible = Array(groundY - horizon) { row ->
        val cells = (0 until width).filter { x ->
            val y = horizon + row
            y < geometry.ground[x] && (y < geometry.cliffTop[x] || y >= geometry.shore[x])
        }
        if (cells.isEmpty()) 0..-1 else cells.first()..cells.last()
    }
    /** Places of the cells of each row in the noises: the waves are longer near the viewer. */
    private val swellColumns = columns(0.045f)
    private val chopColumns = columns(0.16f)
    private val rippleColumns = columns(0.13f)
    private val swell = FloatArray(width)
    private val chop = FloatArray(width)
    private val ripple = FloatArray(width)
    private val glow = FloatArray(width)
    private val tones = FloatArray(width)

    /** The last sea, kept until its clock, the look or the light change. */
    private val still = SceneCanvas(width, groundY - horizon)
    private var stillStyle: SceneStyle? = null
    private var stillSeconds = 0f
    private var stillX = 0f
    private var stillLight = 0f

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        val isKept = stillStyle === frame.style && stillSeconds == frame.seaSeconds &&
            stillX == frame.bodyX && stillLight == frame.light
        if (!isKept) paintStill(frame)
        canvas.putRows(horizon, still)
    }

    private fun paintStill(frame: SceneFrame) {
        val style = frame.style
        val t = frame.seaSeconds
        val light = frame.light
        val depthRows = (groundY - horizon).toFloat()
        for (y in horizon until groundY) {
            val row = y - horizon
            val from = visible[row].first
            val until = visible[row].last + 1
            if (from >= until) continue
            val d = row / depthRows
            val spread = spread(row)
            val base = lerp(style.seaFar, style.seaNear, d.pow(0.75f))
            val rowNoise = Noise.value(y * 0.55f, t * 0.9f, 53)
            val pathHalf = scale * (3.5f + d * 21f) * (0.62f + 0.6f * rowNoise)
            val pathCenter = frame.bodyX + (Noise.value(y * 0.23f, t * 0.5f, 59) - 0.5f) * 9f * d * scale
            Noise.fillRow(swell, from, until, swellColumns[row], t * 0.12f, y * 0.42f / spread - t * 0.35f, 61)
            Noise.fillRow(chop, from, until, chopColumns[row], -t * 0.2f, y * 0.95f + t * 0.25f, 67)
            if (light > 0f) {
                val left = max(from, (pathCenter - pathHalf).toInt() - 1)
                val right = min(until, (pathCenter + pathHalf).toInt() + 1)
                if (left < right) Noise.fillRow(ripple, left, right, rippleColumns[row], 0f, y * 0.8f - t * 1.5f, 73)
                fillGlow(from, until, pathCenter, 12f * scale + 40f * d)
            }
            for (x in from until until) {
                var tone = base + (swell[x] - 0.5f) * 1.5f
                if (chop[x] > 0.76f) tone += 0.75f else if (chop[x] < 0.2f) tone -= 0.6f
                if (y == horizon) tone -= 0.8f
                if (light > 0f) {
                    tone += 0.75f * light * glow[x]
                    val fromPath = abs(x + 0.5f - pathCenter)
                    if (fromPath < pathHalf) {
                        val edge = fromPath / pathHalf
                        if (ripple[x] > 0.24f + 0.42f * edge * edge + 0.6f * (1f - light)) tone = 4f
                    }
                }
                tones[x] = if (tone == 4f) 4f else min(tone, 3.3f)
            }
            still.putRow(row, y, tones, from, until)
        }
        stillStyle = style
        stillSeconds = t
        stillX = frame.bodyX
        stillLight = light
    }

    /** Light around the path, that fades with the distance: from one cell to the next, always by the same factor. */
    private fun fillGlow(from: Int, until: Int, center: Float, fade: Float) {
        val step = exp(-1.0 / fade)
        val middle = ceil(center - 0.5f).toInt().coerceIn(from, until)
        var light = exp(-(middle + 0.5 - center) / fade)
        for (x in middle until until) {
            glow[x] = light.toFloat()
            light *= step
        }
        light = exp(-(center - middle + 0.5) / fade)
        for (x in middle - 1 downTo from) {
            glow[x] = light.toFloat()
            light *= step
        }
    }

    private fun spread(row: Int) = 0.22f + row / (groundY - horizon).toFloat() * 1.15f

    private fun columns(scale: Float) = Array(groundY - horizon) { row -> FloatArray(width) { x -> x * scale / spread(row) } }
}
