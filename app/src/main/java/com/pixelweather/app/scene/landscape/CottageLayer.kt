package com.pixelweather.app.scene.landscape

import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import kotlin.math.roundToInt

/** House on the headland. */
internal class CottageLayer(geometry: SceneGeometry) : SceneLayer {
    private val scale = geometry.scale
    private val left = geometry.houseLeft
    private val wallWidth = geometry.houseWidth
    private val wallHeight = geometry.wallHeight
    private val base = geometry.houseBaseY
    private val eaves = geometry.eavesY
    private val roofHeight = geometry.roofHeight

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        val style = frame.style
        for (y in base - wallHeight..base) {
            for (x in left until left + wallWidth) {
                canvas.put(x, y, if (x < left + wallWidth * 0.3f) style.wallLit else style.wallShaded)
            }
        }
        for (row in 0 until roofHeight) {
            val y = eaves - row
            for (x in left - 1 + row / 2..left + wallWidth - row / 2) {
                canvas.put(x, y, if (row == 0) 0f else style.wallBand)
            }
        }
        val chimney = left + (wallWidth * 0.7f).toInt()
        for (y in eaves - roofHeight - 2..eaves - roofHeight + 1) {
            canvas.set(chimney, y, 0); canvas.set(chimney + 1, y, 0)
        }
        val window = if (style.windowsLit) 4 else 0
        for (i in 0..2) {
            val x = left + ((2.5f + i * 5f) * scale).roundToInt()
            for (dy in 2..4) {
                canvas.set(x, base - wallHeight + dy, window); canvas.set(x + 1, base - wallHeight + dy, window)
            }
        }
    }
}
