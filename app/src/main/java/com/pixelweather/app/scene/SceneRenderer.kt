package com.pixelweather.app.scene

import com.pixelweather.app.scene.clouds.CloudLayers
import com.pixelweather.app.scene.landscape.BoatLayer
import com.pixelweather.app.scene.landscape.CelestialLayer
import com.pixelweather.app.scene.landscape.CottageLayer
import com.pixelweather.app.scene.landscape.FarLandLayer
import com.pixelweather.app.scene.landscape.ForegroundLayer
import com.pixelweather.app.scene.landscape.GullsLayer
import com.pixelweather.app.scene.landscape.HeadlandLayer
import com.pixelweather.app.scene.landscape.LighthouseLayer
import com.pixelweather.app.scene.landscape.PuffinLayer
import com.pixelweather.app.scene.landscape.SeaLayer
import com.pixelweather.app.scene.landscape.SkyLayer
import com.pixelweather.app.scene.landscape.StacksLayer
import com.pixelweather.app.scene.landscape.StarsLayer
import com.pixelweather.app.scene.precipitation.PrecipitationLayers

internal const val FULL_MOON = 0.5f

/** Everything a frame depends on. */
data class SceneInput(
    /** Continuous local hour; moves the sun and the moon. */
    val hour: Float,
    val sunriseHour: Float,
    val sunsetHour: Float,
    val timeSeconds: Float,
    val look: SceneLook,
    val previousLook: SceneLook = look,
    /** Change from [previousLook] to [look]. */
    val wipe: PaletteWipe = PaletteWipe.DONE,
    /** First row free of text at the left of the sky: the sun and the moon stay under it. */
    val textBottom: Int = 0,
    /** Shape of the moon: 0 is new, 0.25 is lit on the right, 0.5 is full and 0.75 is lit on the left. */
    val moonCycle: Float = FULL_MOON,
    /** Clock of the waves, the dearest part of a frame. They move so slowly that they can skip some frames. */
    val seaSeconds: Float = timeSeconds,
)

/**
 * Draws the coast into a pixel buffer. Depends only on its input, so equal inputs give equal
 * frames. Not thread-safe: it reuses its own buffers.
 *
 * @param groundY row where the scene ends and the solid controls panel starts.
 * @param scale size of the landscape; smaller in wide and short scenes, or the lighthouse would not fit.
 */
class SceneRenderer(
    private val width: Int,
    private val height: Int,
    groundY: Int,
    scale: Float = width / 200f,
) {

    private val geometry = SceneGeometry(width, height, groundY, scale)
    private val frame = SceneFrame()
    private val current = SceneCanvas(width, height)
    private val previous = SceneCanvas(width, height)

    private val clouds = CloudLayers(geometry)
    private val precipitation = PrecipitationLayers(geometry)
    private val celestial = CelestialLayer(geometry)

    private val skyBack = arrayOf(SkyLayer(geometry), StarsLayer(geometry))
    private val sunBehindClouds = arrayOf(celestial, clouds.fair)

    // A dark cloud over the moon only looks like a bite, so the moon goes on top.
    private val moonBeforeClouds = arrayOf(clouds.fair, celestial)
    private val rest = arrayOf(
        clouds.overcast,
        precipitation.lightning,
        GullsLayer(geometry),
        FarLandLayer(geometry),
        SeaLayer(geometry),
        precipitation.water,
        StacksLayer(geometry),
        clouds.farFog,
        HeadlandLayer(geometry),
        CottageLayer(geometry),
        LighthouseLayer(geometry),
        precipitation.cover,
        BoatLayer(geometry),
        clouds.nearFog,
        ForegroundLayer(geometry),
        precipitation.falling,
        // Over the rain, or the drops would cross it under its umbrella.
        PuffinLayer(geometry),
    )

    /** First row free under the lighthouse. */
    val towerBottom: Int get() = geometry.towerBaseY + 1

    fun render(input: SceneInput, out: PixelBuffer) {
        require(out.width == width && out.height == height) { "Buffer size does not match the scene" }
        val palette = ScenePalette.of(input.look)
        drawScene(input, input.look, current)
        current.copyTo(out, palette, geometry.groundY)
        if (input.wipe.isDone || input.previousLook == input.look) return
        drawScene(input, input.previousLook, previous)
        val previousPalette = ScenePalette.of(input.previousLook)
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (!input.wipe.reached(x, y)) out.pixels[y * width + x] = previousPalette.color(previous[x, y])
            }
        }
    }

    private fun drawScene(input: SceneInput, look: SceneLook, canvas: SceneCanvas) {
        frame.update(input, look, geometry)
        drawAll(skyBack, canvas)
        drawAll(if (frame.isMoon) moonBeforeClouds else sunBehindClouds, canvas)
        drawAll(rest, canvas)
    }

    private fun drawAll(layers: Array<out SceneLayer>, canvas: SceneCanvas) {
        for (layer in layers) layer.draw(frame, canvas)
    }
}
