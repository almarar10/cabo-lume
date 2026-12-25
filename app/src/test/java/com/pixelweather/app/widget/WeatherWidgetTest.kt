package com.pixelweather.app.widget

import com.pixelweather.app.R
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class WeatherWidgetTest {

    @Test
    fun theHourChangesWithTheClockOfTheCity() {
        fun next(now: String, zone: String) = nextHour(Instant.parse(now), ZoneId.of(zone)).toString()

        assertEquals("2026-12-24T12:00:00Z", next("2026-12-24T11:50:00Z", "Europe/Madrid"))
        // 11:50 in Delhi, 5:30 ahead, and in Kathmandu, 5:45 ahead.
        assertEquals("2026-12-24T06:30:00Z", next("2026-12-24T06:20:00Z", "Asia/Kolkata"))
        assertEquals("2026-12-24T06:15:00Z", next("2026-12-24T06:05:00Z", "Asia/Kathmandu"))
        // Exactly on the hour, the next one is an hour later.
        assertEquals("2026-12-24T07:30:00Z", next("2026-12-24T06:30:00Z", "Asia/Kolkata"))
        // The clock skips from 2 to 3, and later repeats 2.
        assertEquals("2026-03-29T01:00:00Z", next("2026-03-29T00:50:00Z", "Europe/Madrid"))
        assertEquals("2026-10-25T01:00:00Z", next("2026-10-25T00:50:00Z", "Europe/Madrid"))
        assertEquals("2026-10-25T02:00:00Z", next("2026-10-25T01:50:00Z", "Europe/Madrid"))
    }

    @Test
    fun withoutNetworkItDoesNotSayThatItIsLoading() {
        assertEquals(R.string.loading_forecast, messageWithoutForecast(download = true, online = true))
        assertEquals(R.string.error_offline, messageWithoutForecast(download = true, online = false))
        assertEquals(R.string.error_offline, messageWithoutForecast(download = false, online = false))
        assertEquals(R.string.no_data, messageWithoutForecast(download = false, online = true))
    }
}
