package com.pixelweather.app.scene

import com.pixelweather.app.model.WeatherCondition

/**
 * Light of a scene in palette tones: 0 ink, 1 shade, 2 mid, 3 light, 4 glow.
 * Fractions are dithered between the two nearest colours.
 */
internal data class SceneStyle(
    val skyTop: Float,
    val skyHorizon: Float,
    /** Share of the sky, from the top, that stays flat. */
    val skyFlat: Float,
    /** Tone added around the sun or the moon. */
    val halo: Float,
    val haloRadius: Float,
    /** Strength of the sun or the moon, 0 to 1. At 0 it is hidden, with its halo and reflection. */
    val bodyLight: Float,
    val seaFar: Float,
    val seaNear: Float,
    val farLand: Float,
    val cliff: Float,
    val cliffContrast: Float,
    val grass: Float,
    val cloudTop: Float,
    val cloudBase: Float,
    val wallLit: Float,
    val wallShaded: Float,
    val wallBand: Float,
    val foam: Float,
    val sail: Float,
    val lampOn: Boolean,
    val windowsLit: Boolean,
    val beam: Float,
    val stars: Boolean,
    val gulls: Boolean,
) {
    companion object {
        fun of(look: SceneLook): SceneStyle = when (look.condition) {
            WeatherCondition.CLEAR, WeatherCondition.PARTLY_CLOUDY -> look.phase.pick(NIGHT, DAWN, DAY, DUSK)
            WeatherCondition.CLOUDY -> look.phase.pick(CLOUDY_NIGHT, CLOUDY_DAWN, CLOUDY_DAY, CLOUDY_DUSK)
            WeatherCondition.FOG -> look.phase.pick(FOG_NIGHT, FOG_DAWN, FOG_DAY, FOG_DUSK)
            WeatherCondition.RAIN -> look.phase.pick(RAIN_NIGHT, RAIN_DAWN, RAIN_DAY, RAIN_DUSK)
            WeatherCondition.THUNDERSTORM -> look.phase.pick(STORM_NIGHT, STORM_DAWN, STORM_DAY, STORM_DUSK)
            WeatherCondition.SNOW -> look.phase.pick(SNOW_NIGHT, SNOW_DAWN, SNOW_DAY, SNOW_DUSK)
        }

        private val DAWN = SceneStyle(
            skyTop = 2f, skyHorizon = 3.05f, skyFlat = 0.30f, halo = 0.95f, haloRadius = 80f, bodyLight = 1f,
            seaFar = 2.75f, seaNear = 1.75f,
            farLand = 2.25f, cliff = 1.75f, cliffContrast = 2.1f, grass = 0.8f,
            cloudTop = 3.5f, cloudBase = 2.6f,
            wallLit = 4f, wallShaded = 2.7f, wallBand = 1f, foam = 3.4f, sail = 4f,
            lampOn = true, windowsLit = false, beam = 0f, stars = false, gulls = true,
        )
        private val DAY = SceneStyle(
            skyTop = 2f, skyHorizon = 3.05f, skyFlat = 0.34f, halo = 1.0f, haloRadius = 62f, bodyLight = 1f,
            seaFar = 2.75f, seaNear = 1.7f,
            farLand = 2.3f, cliff = 2.75f, cliffContrast = 2.6f, grass = 1.3f,
            cloudTop = 4.2f, cloudBase = 3.05f,
            wallLit = 4f, wallShaded = 3f, wallBand = 1f, foam = 4f, sail = 4f,
            lampOn = false, windowsLit = false, beam = 0f, stars = false, gulls = true,
        )
        private val DUSK = SceneStyle(
            skyTop = 2f, skyHorizon = 3.1f, skyFlat = 0.30f, halo = 0.9f, haloRadius = 85f, bodyLight = 1f,
            seaFar = 2.7f, seaNear = 1.5f,
            farLand = 1.7f, cliff = 1.05f, cliffContrast = 1.9f, grass = 0.35f,
            cloudTop = 3.75f, cloudBase = 2.2f,
            wallLit = 2.9f, wallShaded = 1.6f, wallBand = 0.4f, foam = 2.8f, sail = 3.4f,
            lampOn = true, windowsLit = true, beam = 0f, stars = false, gulls = true,
        )
        private val NIGHT = SceneStyle(
            skyTop = 0.05f, skyHorizon = 1.6f, skyFlat = 0.10f, halo = 1.35f, haloRadius = 70f, bodyLight = 1f,
            seaFar = 1.35f, seaNear = 0.35f,
            farLand = 0.6f, cliff = 0.7f, cliffContrast = 1.5f, grass = 0.15f,
            cloudTop = 1.75f, cloudBase = 1.1f,
            wallLit = 3f, wallShaded = 1.6f, wallBand = 0.5f, foam = 2.1f, sail = 2.8f,
            lampOn = true, windowsLit = true, beam = 1.7f, stars = true, gulls = false,
        )

        // Bad weather hides the sun, softens the light and turns the lamp on. No stars or gulls.
        private val CLOUDY_DAY = DAY.copy(
            skyTop = 1.9f, skyHorizon = 2.8f, bodyLight = 0f,
            seaFar = 2.5f, seaNear = 1.5f,
            farLand = 2f, cliff = 2.2f, cliffContrast = 1.9f, grass = 1f,
            cloudTop = 3.3f, cloudBase = 2.4f,
            wallLit = 3.7f, wallShaded = 2.7f, foam = 3.5f, sail = 3.8f, lampOn = true,
        )
        private val FOG_DAY = CLOUDY_DAY.copy(
            skyTop = 2f, skyHorizon = 3.2f, skyFlat = 0.26f, halo = 0.6f, bodyLight = 0.35f,
            seaFar = 3.1f, seaNear = 2.1f,
            farLand = 2.8f, cliff = 2.3f, cliffContrast = 1.2f, grass = 1.5f,
            foam = 3.3f, gulls = false,
        )
        private val RAIN_DAY = CLOUDY_DAY.copy(
            skyTop = 1.6f, skyHorizon = 2.6f,
            seaFar = 2.3f, seaNear = 1.3f,
            farLand = 1.8f, cliff = 1.7f, cliffContrast = 1.7f, grass = 0.7f,
            cloudTop = 2.8f, cloudBase = 1.8f,
            wallLit = 3f, wallShaded = 2.2f, foam = 3.3f, windowsLit = true, gulls = false,
        )
        private val STORM_DAY = RAIN_DAY.copy(
            skyTop = 1.1f, skyHorizon = 2.4f,
            seaFar = 2f, seaNear = 0.9f,
            farLand = 1.4f, cliff = 1.3f, grass = 0.5f,
            cloudTop = 2.4f, cloudBase = 1.2f,
            wallShaded = 1.9f,
        )
        // Dark clouds: against them the flakes, the tower and the roof read as white.
        private val SNOW_DAY = CLOUDY_DAY.copy(
            skyTop = 1.7f, skyHorizon = 2.6f,
            seaFar = 2.4f, seaNear = 1.4f,
            farLand = 2.3f, cliff = 2.1f, cliffContrast = 2.2f, grass = 1.6f,
            cloudTop = 2.05f, cloudBase = 1.6f,
            wallLit = 4f, wallShaded = 3f, gulls = false,
        )

        // The first and the last light come in low, under the clouds.
        private fun SceneStyle.atDawn() = copy(skyHorizon = skyHorizon + 0.25f, seaFar = seaFar + 0.15f)
        private fun SceneStyle.atDusk() = copy(
            skyHorizon = skyHorizon + 0.2f,
            seaNear = seaNear - 0.2f, farLand = farLand - 0.2f, cliff = cliff - 0.4f, grass = grass - 0.3f,
            wallShaded = wallShaded - 0.4f, windowsLit = true, gulls = false,
        )
        private val CLOUDY_DAWN = CLOUDY_DAY.atDawn()
        private val CLOUDY_DUSK = CLOUDY_DAY.atDusk()
        private val FOG_DAWN = FOG_DAY.atDawn()
        private val FOG_DUSK = FOG_DAY.atDusk()
        private val RAIN_DAWN = RAIN_DAY.atDawn()
        private val RAIN_DUSK = RAIN_DAY.atDusk()
        private val STORM_DAWN = STORM_DAY.atDawn()
        private val STORM_DUSK = STORM_DAY.atDusk()
        private val SNOW_DAWN = SNOW_DAY.atDawn()
        private val SNOW_DUSK = SNOW_DAY.atDusk()

        private val CLOUDY_NIGHT = NIGHT.copy(
            skyTop = 0.5f, skyHorizon = 1.7f, bodyLight = 0f,
            seaFar = 1.3f, seaNear = 0.4f,
            cloudTop = 2f, cloudBase = 1.3f, stars = false,
        )
        private val FOG_NIGHT = CLOUDY_NIGHT.copy(
            skyTop = 0.9f, skyHorizon = 2.1f, halo = 0.8f, bodyLight = 0.35f,
            seaFar = 1.9f, seaNear = 0.9f,
            farLand = 1.5f, cliff = 1.1f, cliffContrast = 0.9f, grass = 0.5f, beam = 1.9f,
        )
        private val RAIN_NIGHT = CLOUDY_NIGHT.copy(
            skyTop = 0.4f, skyHorizon = 1.5f,
            cloudTop = 1.7f, cloudBase = 0.9f,
        )
        private val STORM_NIGHT = RAIN_NIGHT.copy(
            skyTop = 0.3f, skyHorizon = 1.4f,
            seaFar = 1.1f, seaNear = 0.3f,
            cloudTop = 1.6f, cloudBase = 0.7f,
        )
        private val SNOW_NIGHT = CLOUDY_NIGHT.copy(
            skyTop = 0.7f, skyHorizon = 2f,
            farLand = 1.4f, cliff = 1f, cliffContrast = 1.7f, grass = 0.7f,
            cloudTop = 2.2f, cloudBase = 1.5f,
        )
    }
}
