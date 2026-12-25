package com.pixelweather.app.scene.precipitation

import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.Noise
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.smoothstep
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Snow lying on the headland, the rocks, the roof and the lighthouse. It never moves. */
internal class CoverLayer(private val geometry: SceneGeometry, private val landmarks: Landmarks) : SceneLayer {
    private val width = geometry.width
    private val scale = geometry.scale
    private val cliffTop = geometry.cliffTop
    private val shore = geometry.shore

    private val houseLeft = geometry.houseLeft
    private val houseWidth = geometry.houseWidth
    private val houseBase = geometry.houseBaseY
    private val eaves = geometry.eavesY
    private val roofRows = geometry.roofHeight
    private val houseGap = (4 * scale).roundToInt()

    /** Snow on the headland, by cell from [coverTop]: 0 bare, 1 lit. */
    private val coverTop = cliffTop.min()
    private val cover = FloatArray(width * (shore.max() - coverTop)) { i -> coverAt(i % width, coverTop + i / width) }

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        if (frame.condition != WeatherCondition.SNOW) return
        val bright = if (frame.look.isNight) 3f else 4f
        for (i in cover.indices) {
            if (cover[i] > 0f) settle(canvas, i % width, coverTop + i / width, bright - 1.4f * (1f - cover[i]))
        }
        drawRoof(canvas, bright)
        drawTower(canvas, bright)
        drawRocks(canvas, bright)
    }

    private fun coverAt(x: Int, y: Int): Float {
        val depth = y - cliffTop[x]
        if (depth < 0 || y >= shore[x] - 3) return 0f
        if (landmarks.onTower(x, y)) return 0f
        // Bare ground around the house, or its white roof and walls would melt into the hill.
        if (y <= houseBase + 1 && x in houseLeft - houseGap..houseLeft + houseWidth + houseGap) return 0f
        val u = geometry.headlandProgress(x)
        // Thick on the flat top, with tongues that run down the gullies.
        val tongue = Noise.value(x * 0.30f / scale, 0f, 421)
        val thick = (2.5f + 5f * u + 7f * tongue * tongue) * scale
        if (depth < thick) return 1f - 0.6f * smoothstep(0.35f, 1f, depth / thick)
        // Below, only on ledges: thin, broken and fewer towards the water.
        val slant = y - x * 0.12f
        val ledge = Noise.value(x * 0.13f / scale, slant * 0.30f / scale, 431)
        val limit = 0.76f + 0.14f * depth / (shore[x] - cliffTop[x])
        return if (ledge > limit) 0.35f + 0.65f * smoothstep(limit, limit + 0.12f, ledge) else 0f
    }

    private fun drawRoof(canvas: SceneCanvas, bright: Float) {
        for (row in roofRows / 2 until roofRows) {
            for (x in houseLeft - 1 + row / 2..houseLeft + houseWidth - row / 2) {
                // The lower edge of the roof shows where the snow has slid.
                if (row == roofRows / 2 && Noise.hash(x / 2, 0, 441) < 0.5f) continue
                settle(canvas, x, eaves - row, bright)
            }
        }
    }

    /** On the dome, the gallery and around the base. The lamp and the bands stay clean. */
    private fun drawTower(canvas: SceneCanvas, bright: Float) {
        val x0 = geometry.towerX
        val lamp = geometry.lampHalf
        val gallery = geometry.towerTop - 1
        // The first row of the dome stays dark, to keep the lamp apart.
        for (row in 2..geometry.domeRows) {
            val half = lamp + 1 - row
            for (x in x0 - half..x0 + half) settle(canvas, x, geometry.lampRoomTop - 1 - row, if (x > x0) bright - 1f else bright)
        }
        for (dx in lamp + 2..geometry.galleryHalf) {
            settle(canvas, x0 - dx, gallery, bright)
            settle(canvas, x0 + dx, gallery, bright)
        }
        val mound = (8 * scale).roundToInt()
        for (dx in -mound..mound) {
            val tall = ((1f - abs(dx) / (mound + 1f)) * 3f * scale + Noise.hash(dx, 0, 443)).toInt()
            for (row in 0 until tall) {
                settle(canvas, x0 + dx, geometry.towerBaseY + 1 - row, if (dx > mound / 3) bright - 0.5f else bright)
            }
        }
    }

    /** Caps of the rocks, narrower than their tops. */
    private fun drawRocks(canvas: SceneCanvas, bright: Float) {
        for (i in geometry.rocks.indices) {
            val rock = geometry.rocks[i]
            val cx = rock.centerX.roundToInt()
            val half = (rock.half * 0.4f).toInt()
            val top = rock.baseY - rock.tall.toInt()
            for (dx in -half..half) {
                settle(canvas, cx + dx, top, bright)
                if (Noise.hash(dx, i * 4, 445) > 0.35f) settle(canvas, cx + dx, top + 1, bright - 0.5f)
            }
        }
    }

    /** On short cards the headland reaches the temperature: the snow there must not match the digits. */
    private fun settle(canvas: SceneCanvas, x: Int, y: Int, tone: Float) {
        canvas.put(x, y, if (y < landmarks.textBottom) min(tone, 2f) else tone)
    }
}
