package com.pixelweather.app.scene.landscape

import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.lerp
import kotlin.math.abs
import kotlin.math.roundToInt

/** Lighthouse and the flash of its lamp. */
internal class LighthouseLayer(private val geometry: SceneGeometry) : SceneLayer {
    private val scale = geometry.scale
    private val towerX = geometry.towerX
    private val towerHeight = geometry.towerHeight
    private val towerBaseY = geometry.towerBaseY
    private val lanternY = geometry.lanternY

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        val style = frame.style
        val top = geometry.towerTop
        for (y in top..towerBaseY) {
            val rise = (towerBaseY - y).toFloat() / towerHeight
            val half = geometry.towerHalf(y)
            val band = rise in 0.20f..0.38f || rise in 0.58f..0.76f
            val left = (towerX - half).roundToInt()
            val right = (towerX + half).roundToInt()
            for (x in left..right) {
                val side = (x - left).toFloat() / (right - left)
                val tone = when {
                    band -> style.wallBand + if (side < 0.35f) 0.9f else 0f
                    side < 0.42f -> style.wallLit
                    else -> lerp(style.wallLit, style.wallShaded - 0.5f, (side - 0.3f) / 0.7f)
                }
                canvas.put(x, y, tone)
            }
            // Edges keep the white tower apart from the clouds.
            canvas.set(left - 1, y, 1)
            canvas.set(right + 1, y, 0)
        }
        val gallery = geometry.galleryHalf
        for (x in towerX - gallery..towerX + gallery) {
            canvas.set(x, top, 0)
            if ((x - towerX) % 2 == 0) canvas.set(x, top - 2, 0)
        }
        val lantern = geometry.lampHalf
        val roomTop = geometry.lampRoomTop
        for (y in roomTop until top) {
            for (x in towerX - lantern - 1..towerX + lantern + 1) {
                val isFrame = abs(x - towerX) == lantern + 1
                canvas.set(x, y, if (isFrame) 0 else if (style.lampOn) 4 else 3)
            }
        }
        for (row in 0..geometry.domeRows) {
            val half = lantern + 2 - row
            for (x in towerX - half..towerX + half) canvas.set(x, roomTop - 1 - row, 0)
        }
        canvas.set(towerX, roomTop - 5, 0)
        canvas.set(towerX, roomTop - 6, 0)
        if (style.windowsLit) {
            canvas.set(towerX, towerBaseY - (towerHeight * 0.48f).toInt(), 4)
            canvas.set(towerX, towerBaseY - (towerHeight * 0.48f).toInt() - 1, 4)
        }
        if (style.beam > 0f) drawLampFlash(canvas, frame.beamAngle)
    }

    /** Short star burst when a lens points at the viewer. */
    private fun drawLampFlash(canvas: SceneCanvas, beamAngle: Float) {
        val facing = 1f - abs(beamAngle)
        val length = ((facing - 0.6f) * 20f * scale).toInt()
        for (i in 1..length) {
            canvas.set(towerX - i, lanternY, 4); canvas.set(towerX + i, lanternY, 4)
            if (i <= length / 2) {
                canvas.set(towerX, lanternY - i, 4); canvas.set(towerX, lanternY + i, 4)
            }
        }
    }
}
