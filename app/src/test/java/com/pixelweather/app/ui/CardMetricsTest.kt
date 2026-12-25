package com.pixelweather.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class CardMetricsTest {

    private val track = HourTrack.fit(columns = 200, margin = CardMetrics.MARGIN)

    @Test
    fun touchingABarSelectsItsHour() {
        for (hour in 0..23) {
            val left = track.barLeft(hour)
            assertEquals(hour, track.positionAt(left + 0.1f).roundToInt())
            assertEquals(hour, track.positionAt(left + track.barWidth - 0.1f).roundToInt())
        }
    }

    @Test
    fun positionAndCentreAreInverse() {
        for (position in listOf(0f, 0.4f, 7f, 12.5f, 23f)) {
            assertEquals(position, track.positionAt(track.centerAt(position)), 0.001f)
        }
    }

    @Test
    fun touchesOutsideTheBarsAreClamped() {
        assertEquals(0f, track.positionAt(-50f), 0f)
        assertEquals(23f, track.positionAt(900f), 0f)
    }

    @Test
    fun cardFitsCommonPhones() {
        val phones = listOf(720 to 1200, 1080 to 1800, 1080 to 2200, 1216 to 2650, 1440 to 2900)
        for ((width, height) in phones) {
            val metrics = CardMetrics.fit(width, height)
            assertNotNull("$width x $height", metrics)
            metrics!!
            assertTrue(metrics.widthPx <= width && metrics.heightPx <= height)
            assertTrue("${metrics.columns} columns", metrics.columns in 180..224)
            assertTrue(metrics.track.barLeft(0) >= 8)
            assertTrue(metrics.track.barLeft(23) + metrics.track.barWidth <= metrics.columns - 8)
        }
    }

    @Test
    fun tinyWindowsHaveNoCard() {
        assertNull(CardMetrics.fit(100, 100))
    }
}
