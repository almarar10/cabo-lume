package com.pixelweather.app.scene

import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/** Where the sun and the moon are, in fractions of the scene width and of the sky height. */
internal object CelestialPath {
    /** Below this altitude the body and its light are gone. */
    const val MIN_ALTITUDE = -0.2f

    private const val SUN_START_X = 0.16f
    private const val SUN_END_X = 0.50f
    private const val MOON_START_X = 0.15f
    private const val MOON_END_X = 0.50f
    private const val SINK_PER_HOUR = 0.13f

    fun sunX(hour: Float, sunrise: Float, sunset: Float): Float =
        lerp(SUN_START_X, SUN_END_X, ((hour - sunrise) / (sunset - sunrise)).coerceIn(0f, 1f))

    /** 1 at midday, 0 on the horizon, negative below it. */
    fun sunAltitude(hour: Float, sunrise: Float, sunset: Float): Float = when {
        hour < sunrise -> (hour - sunrise) * SINK_PER_HOUR
        hour > sunset -> (sunset - hour) * SINK_PER_HOUR
        else -> arc((hour - sunrise) / (sunset - sunrise), 1f)
    }

    fun moonX(hour: Float, sunrise: Float, sunset: Float): Float =
        lerp(MOON_START_X, MOON_END_X, nightProgress(hour, sunrise, sunset).coerceIn(0f, 1f))

    fun moonAltitude(hour: Float, sunrise: Float, sunset: Float): Float {
        val progress = nightProgress(hour, sunrise, sunset)
        return if (progress > 1f) -1f else arc(progress, 0.6f)
    }

    private fun nightProgress(hour: Float, sunrise: Float, sunset: Float): Float {
        val sinceSunset = if (hour >= sunset) hour - sunset else hour + 24f - sunset
        return sinceSunset / (24f - sunset + sunrise)
    }

    private fun arc(progress: Float, power: Float): Float =
        sin(PI.toFloat() * progress).coerceAtLeast(0f).pow(power)
}
