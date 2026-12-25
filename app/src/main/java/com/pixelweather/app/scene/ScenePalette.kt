package com.pixelweather.app.scene

import com.pixelweather.app.model.WeatherCondition

/** Five scene colours from dark to light, the one of the puffin, and the page behind the card. Opaque ARGB. */
class ScenePalette(
    val ink: Int,
    val shade: Int,
    val mid: Int,
    val light: Int,
    val glow: Int,
    val page: Int,
    val pageShadow: Int,
    /** Beak, feet and clothes of the puffin. Nothing else in the scene uses it. */
    val accent: Int = argb(0xF07A2C),
) {
    private val ramp = intArrayOf(ink, shade, mid, light, glow, accent)

    /** Colour for a tone index, 0 (ink) to [MAX_INDEX] (glow), or [ACCENT_INDEX]. */
    fun color(index: Int): Int = ramp[index]

    companion object {
        const val MAX_INDEX = 4
        const val ACCENT_INDEX = 5

        /** Every weather follows the time of day. In bad weather, dawn and dusk only tint its colours. */
        fun of(look: SceneLook): ScenePalette = when (look.condition) {
            WeatherCondition.CLEAR, WeatherCondition.PARTLY_CLOUDY -> look.phase.pick(NIGHT, DAWN, DAY, DUSK)
            WeatherCondition.CLOUDY -> look.phase.pick(CLOUDY_NIGHT, CLOUDY_DAWN, CLOUDY_DAY, CLOUDY_DUSK)
            WeatherCondition.FOG -> look.phase.pick(FOG_NIGHT, FOG_DAWN, FOG_DAY, FOG_DUSK)
            WeatherCondition.RAIN -> look.phase.pick(RAIN_NIGHT, RAIN_DAWN, RAIN_DAY, RAIN_DUSK)
            WeatherCondition.THUNDERSTORM -> look.phase.pick(STORM_NIGHT, STORM_DAWN, STORM_DAY, STORM_DUSK)
            WeatherCondition.SNOW -> look.phase.pick(SNOW_NIGHT, SNOW_DAWN, SNOW_DAY, SNOW_DUSK)
        }

        private val DAWN = ScenePalette(
            ink = argb(0x2B2A4C),
            shade = argb(0x74375A),
            mid = argb(0xB04157),
            light = argb(0xF6A07C),
            glow = argb(0xFFEBC6),
            page = argb(0xF3C9A9),
            pageShadow = argb(0xE3A48C),
        )
        private val DAY = ScenePalette(
            ink = argb(0x0E3548),
            shade = argb(0x115578),
            mid = argb(0x1672A6),
            light = argb(0x7CCAD2),
            glow = argb(0xFEF5DC),
            page = argb(0xEAE2C2),
            pageShadow = argb(0xC3CBB8),
        )
        private val DUSK = ScenePalette(
            ink = argb(0x2A1623),
            shade = argb(0x66202C),
            mid = argb(0xAB342B),
            light = argb(0xF2933B),
            glow = argb(0xFFE09A),
            page = argb(0xEFB470),
            pageShadow = argb(0xD78F56),
        )
        private val NIGHT = ScenePalette(
            ink = argb(0x081328),
            shade = argb(0x1A385E),
            mid = argb(0x336690),
            light = argb(0x74AABF),
            glow = argb(0xF8E7B6),
            page = argb(0x182E48),
            pageShadow = argb(0x0E1F35),
            accent = argb(0xC9693A),
        )
        private val CLOUDY_DAY = ScenePalette(
            ink = argb(0x17303D),
            shade = argb(0x2F4F60),
            mid = argb(0x4F7183),
            light = argb(0xA3BDC2),
            glow = argb(0xF6F1DF),
            page = argb(0xCFD3C8),
            pageShadow = argb(0xAEB8B2),
        )
        private val CLOUDY_NIGHT = ScenePalette(
            ink = argb(0x0B1422),
            shade = argb(0x1D3146),
            mid = argb(0x3B566C),
            light = argb(0x83A0AE),
            glow = argb(0xEDE3C6),
            page = argb(0x1F2F40),
            pageShadow = argb(0x131F2E),
            accent = argb(0xC9693A),
        )
        private val FOG_DAY = ScenePalette(
            ink = argb(0x2C3A40),
            shade = argb(0x4A5D62),
            mid = argb(0x607375),
            light = argb(0xB9C4BD),
            glow = argb(0xFBF6E6),
            page = argb(0xDAD9CB),
            pageShadow = argb(0xBCC1B6),
        )
        private val FOG_NIGHT = ScenePalette(
            ink = argb(0x121A24),
            shade = argb(0x2A3843),
            mid = argb(0x485A64),
            light = argb(0x94A5A8),
            glow = argb(0xEFE8D2),
            page = argb(0x2B3842),
            pageShadow = argb(0x1C2630),
            accent = argb(0xC9693A),
        )
        private val RAIN_DAY = ScenePalette(
            ink = argb(0x10222C),
            shade = argb(0x24424F),
            mid = argb(0x3B6370),
            light = argb(0x86AAA9),
            glow = argb(0xEEE8CD),
            page = argb(0x9DB0A8),
            pageShadow = argb(0x7D948F),
        )
        private val RAIN_NIGHT = ScenePalette(
            ink = argb(0x07111C),
            shade = argb(0x142C3D),
            mid = argb(0x2A4B5E),
            light = argb(0x6C92A0),
            glow = argb(0xE6E0C4),
            page = argb(0x142531),
            pageShadow = argb(0x0B1722),
            accent = argb(0xC9693A),
        )
        private val STORM_DAY = ScenePalette(
            ink = argb(0x14162A),
            shade = argb(0x2B2F4C),
            mid = argb(0x474C70),
            light = argb(0x9498B0),
            glow = argb(0xFFF1B8),
            page = argb(0x8E92A6),
            pageShadow = argb(0x6F7390),
        )
        private val STORM_NIGHT = ScenePalette(
            ink = argb(0x080817),
            shade = argb(0x1B1B38),
            mid = argb(0x35355C),
            light = argb(0x7F82A6),
            glow = argb(0xFBE9A8),
            page = argb(0x191A30),
            pageShadow = argb(0x0E0E20),
            accent = argb(0xC9693A),
        )
        private val SNOW_DAY = ScenePalette(
            ink = argb(0x22384F),
            shade = argb(0x41607D),
            mid = argb(0x54748F),
            light = argb(0xBFD6E3),
            glow = argb(0xFBFBF6),
            page = argb(0xE3EAEC),
            pageShadow = argb(0xC2D0D8),
        )
        private val SNOW_NIGHT = ScenePalette(
            ink = argb(0x0E1830),
            shade = argb(0x243A5C),
            mid = argb(0x40608A),
            light = argb(0x9DB9D6),
            glow = argb(0xF7F6EE),
            page = argb(0x26395A),
            pageShadow = argb(0x17243D),
            accent = argb(0xC9693A),
        )

        private val CLOUDY_DAWN = ScenePalette(
            ink = argb(0x1F2E43),
            shade = argb(0x49465E),
            mid = argb(0x745F72),
            light = argb(0xCBAFA0),
            glow = argb(0xF9EFD6),
            page = argb(0xE0CEB9),
            pageShadow = argb(0xC8AEA0),
        )
        private val FOG_DAWN = ScenePalette(
            ink = argb(0x2C3544),
            shade = argb(0x575160),
            mid = argb(0x78646C),
            light = argb(0xD1B6A4),
            glow = argb(0xFCF3DC),
            page = argb(0xE4D3BE),
            pageShadow = argb(0xCBB6A6),
        )
        private val RAIN_DAWN = ScenePalette(
            ink = argb(0x182436),
            shade = argb(0x3C3F52),
            mid = argb(0x5F5968),
            light = argb(0xB2A697),
            glow = argb(0xF3E9CB),
            page = argb(0xBFBAA8),
            pageShadow = argb(0xA59A8E),
        )
        private val STORM_DAWN = ScenePalette(
            ink = argb(0x1B1C34),
            shade = argb(0x413150),
            mid = argb(0x674968),
            light = argb(0xBA9B9C),
            glow = argb(0xFFEFBC),
            page = argb(0xB5A8A7),
            pageShadow = argb(0x9C868E),
        )
        private val SNOW_DAWN = ScenePalette(
            ink = argb(0x25344E),
            shade = argb(0x505473),
            mid = argb(0x6E657F),
            light = argb(0xD3C2BD),
            glow = argb(0xFCF6E8),
            page = argb(0xE9DED3),
            pageShadow = argb(0xCEC0BC),
        )
        private val CLOUDY_DUSK = ScenePalette(
            ink = argb(0x1B212C),
            shade = argb(0x3D3442),
            mid = argb(0x674D53),
            light = argb(0xB4936C),
            glow = argb(0xFAEAC2),
            page = argb(0xC5AB87),
            pageShadow = argb(0xAC8F72),
        )
        private val FOG_DUSK = ScenePalette(
            ink = argb(0x262830),
            shade = argb(0x4A3F46),
            mid = argb(0x6B5251),
            light = argb(0xB99A74),
            glow = argb(0xFCEECC),
            page = argb(0xC8B190),
            pageShadow = argb(0xB0977B),
        )
        private val RAIN_DUSK = ScenePalette(
            ink = argb(0x161A24),
            shade = argb(0x34303B),
            mid = argb(0x56494E),
            light = argb(0x9F8D6A),
            glow = argb(0xF4E5BC),
            page = argb(0xAA9C7E),
            pageShadow = argb(0x918068),
        )
        private val STORM_DUSK = ScenePalette(
            ink = argb(0x181323),
            shade = argb(0x382539),
            mid = argb(0x5D3C4E),
            light = argb(0xA6846E),
            glow = argb(0xFFEBAE),
            page = argb(0xA28E7D),
            pageShadow = argb(0x8A7068),
        )
        private val SNOW_DUSK = ScenePalette(
            ink = argb(0x20283A),
            shade = argb(0x434358),
            mid = argb(0x615563),
            light = argb(0xBAA58E),
            glow = argb(0xFCF3DA),
            page = argb(0xCCBBA5),
            pageShadow = argb(0xB2A191),
        )

        private fun argb(rgb: Int): Int = rgb or (0xFF shl 24)
    }
}
