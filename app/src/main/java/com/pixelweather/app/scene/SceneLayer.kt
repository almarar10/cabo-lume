package com.pixelweather.app.scene

import com.pixelweather.app.model.WeatherCondition
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sqrt

/**
 * One slice of the scene. [SceneRenderer] calls the layers from back to front.
 *
 * Rules for every layer:
 * - The result depends only on [SceneFrame], [SceneGeometry] and what is already on the canvas.
 *   No clock, no unseeded randomness and no state kept between calls: during a transition the same
 *   layer draws two different looks for every frame. A layer may keep a drawing to reuse it, but only
 *   while everything it depends on is the same.
 * - No allocations in [draw]. Prepare tables and buffers in the constructor.
 * - Return at once when the look does not need the layer.
 * - Leave the area under the city name at tone 2 or darker, so that the text stays readable, and
 *   the panel, from [SceneGeometry.groundY] down, in ink.
 */
internal fun interface SceneLayer {
    fun draw(frame: SceneFrame, canvas: SceneCanvas)
}

/** The moment being drawn. The renderer fills and reuses it; layers only read it. */
internal class SceneFrame {
    var look = SceneLook(ScenePhase.DAY, WeatherCondition.CLEAR)
        private set
    var style = SceneStyle.of(look)
        private set

    /** Animation clock. It only goes forward and stops while the app is hidden. */
    var timeSeconds = 0f
        private set

    /** See [SceneInput.seaSeconds]. */
    var seaSeconds = 0f
        private set

    /** True when the body in the sky is the moon. */
    var isMoon = false
        private set
    var bodyX = 0f
        private set
    var bodyY = 0f
        private set

    /** 1 at the highest point, 0 on the horizon. */
    var bodyAltitude = 0f
        private set
    var bodyVisible = false
        private set

    /** See [SceneInput.moonCycle]. */
    var moonCycle = FULL_MOON
        private set

    /** Strength of the halo and of the reflection, 0 to 1. */
    var light = 0f
        private set

    /** Direction of the lighthouse beam: 1 right, -1 left, 0 towards the viewer. */
    var beamAngle = 0f
        private set

    val condition: WeatherCondition get() = look.condition
    val phase: ScenePhase get() = look.phase

    fun update(input: SceneInput, look: SceneLook, geometry: SceneGeometry) {
        this.look = look
        style = SceneStyle.of(look)
        timeSeconds = input.timeSeconds
        seaSeconds = input.seaSeconds
        beamAngle = cos(timeSeconds * 2f * PI.toFloat() / BEAM_PERIOD_SECONDS)

        val sunAltitude = CelestialPath.sunAltitude(input.hour, input.sunriseHour, input.sunsetHour)
        isMoon = sunAltitude <= CelestialPath.MIN_ALTITUDE || look.isNight
        bodyAltitude = if (isMoon) {
            CelestialPath.moonAltitude(input.hour, input.sunriseHour, input.sunsetHour)
        } else {
            sunAltitude
        }
        bodyX = geometry.width * if (isMoon) {
            CelestialPath.moonX(input.hour, input.sunriseHour, input.sunsetHour)
        } else {
            CelestialPath.sunX(input.hour, input.sunriseHour, input.sunsetHour)
        }
        bodyY = geometry.horizon - 2 - bodyAltitude * geometry.horizon * 0.54f
        // Only in short scenes: in the rest it never gets that high.
        if (input.textBottom > 0) bodyY = max(bodyY, input.textBottom + MAX_BODY_RADIUS * geometry.scale)
        bodyVisible = style.bodyLight > 0f && bodyAltitude > CelestialPath.MIN_ALTITUDE
        // Fades the halo and the reflection as the body sinks.
        light = style.bodyLight * ((bodyAltitude - CelestialPath.MIN_ALTITUDE) / 0.24f).coerceIn(0f, 1f)
        moonCycle = input.moonCycle
        // A thin moon hardly lights the sky and the sea.
        if (isMoon) light *= sqrt((1f - cos(moonCycle * 2f * PI.toFloat())) / 2f)
    }

    private companion object {
        /** Of the sun when it is high. */
        const val MAX_BODY_RADIUS = 14f
        const val BEAM_PERIOD_SECONDS = 7f
    }
}
