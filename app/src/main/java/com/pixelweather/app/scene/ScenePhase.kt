package com.pixelweather.app.scene

enum class ScenePhase {
    NIGHT,
    DAWN,
    DAY,
    DUSK,
    ;

    /** The value for this phase. */
    internal fun <T> pick(night: T, dawn: T, day: T, dusk: T): T = when (this) {
        NIGHT -> night
        DAWN -> dawn
        DAY -> day
        DUSK -> dusk
    }

    companion object {
        private const val DAWN_BEFORE_SUNRISE = 1f
        private const val DAWN_AFTER_SUNRISE = 1.5f
        private const val DUSK_BEFORE_SUNSET = 1.5f
        private const val DUSK_AFTER_SUNSET = 0.75f

        fun of(hour: Float, sunriseHour: Float, sunsetHour: Float): ScenePhase = when {
            hour < sunriseHour - DAWN_BEFORE_SUNRISE -> NIGHT
            hour < sunriseHour + DAWN_AFTER_SUNRISE -> DAWN
            hour < sunsetHour - DUSK_BEFORE_SUNSET -> DAY
            hour < sunsetHour + DUSK_AFTER_SUNSET -> DUSK
            else -> NIGHT
        }
    }
}
