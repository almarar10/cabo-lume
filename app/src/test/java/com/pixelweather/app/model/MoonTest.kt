package com.pixelweather.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MoonTest {

    @Test
    fun knowsTheMoonOfKnownDays() {
        // Total solar eclipses need a new moon; total lunar ones, a full moon.
        assertEquals(MoonPhase.NEW, Moon.on(LocalDate.of(2026, 8, 12)).phase)
        assertEquals(MoonPhase.NEW, Moon.on(LocalDate.of(2024, 4, 8)).phase)
        assertEquals(MoonPhase.FULL, Moon.on(LocalDate.of(2026, 3, 3)).phase)
        assertEquals(MoonPhase.FULL, Moon.on(LocalDate.of(2026, 12, 24)).phase)
        assertTrue(Moon.on(LocalDate.of(2026, 12, 24)).illuminatedPercent >= 98)
    }

    @Test
    fun theMoonIsUpsideDownInTheSouth() {
        val moon = Moon.on(LocalDate.of(2026, 8, 20))
        assertEquals(MoonPhase.FIRST_QUARTER, moon.phase)
        assertEquals(moon.cycle, moon.cycleFrom(40.4), 0f)
        assertEquals(1f - moon.cycle, moon.cycleFrom(-33.9), 0f)
    }

    @Test
    fun goesThroughEveryPhaseInOrder() {
        val phases = (0L until 30).map { Moon.on(LocalDate.of(2026, 8, 13).plusDays(it)).phase }.distinct()
        assertEquals(MoonPhase.entries.toSet(), phases.toSet())
        assertEquals(MoonPhase.FULL, phases[phases.indexOf(MoonPhase.WAXING_GIBBOUS) + 1])
    }
}
