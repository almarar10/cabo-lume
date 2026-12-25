package com.pixelweather.app.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt

enum class MoonPhase {
    NEW,
    WAXING_CRESCENT,
    FIRST_QUARTER,
    WAXING_GIBBOUS,
    FULL,
    WANING_GIBBOUS,
    LAST_QUARTER,
    WANING_CRESCENT,
}

/** Mean moon of a day. It can be off by some hours, which does not matter for a name and a percentage. */
data class Moon(
    val phase: MoonPhase,
    val illuminatedPercent: Int,
    /** Position between two new moons: 0 is new and 0.5 is full. */
    val cycle: Float,
) {
    /**
     * [cycle] as it looks from a [latitude]. In the southern hemisphere the moon is upside down, so
     * the light grows from the left, as it does in the north when it wanes.
     */
    fun cycleFrom(latitude: Double): Float = if (latitude < 0) 1f - cycle else cycle

    companion object {
        private const val SYNODIC_DAYS = 29.530588853
        private const val SECONDS_PER_DAY = 86_400.0
        private val KNOWN_NEW_MOON: Instant = Instant.parse("2000-01-06T18:14:00Z")

        fun on(date: LocalDate): Moon {
            val noon = date.atTime(12, 0).toInstant(ZoneOffset.UTC)
            val cycles = (noon.epochSecond - KNOWN_NEW_MOON.epochSecond) / SECONDS_PER_DAY / SYNODIC_DAYS
            val share = cycles - floor(cycles)
            val phases = MoonPhase.entries
            return Moon(
                phase = phases[(share * phases.size).roundToInt() % phases.size],
                illuminatedPercent = ((1 - cos(2 * PI * share)) * 50).roundToInt(),
                cycle = share.toFloat(),
            )
        }
    }
}
