package com.pixelweather.app.data

import java.time.LocalDate
import java.time.ZoneId

/** Real responses saved on 2026-12-24, and made-up ones for the days the data cannot show yet. */
internal object OpenMeteoSamples {

    /** Madrid from 2026-12-23 to 2026-12-25. */
    val madridForecast: String get() = resource("forecast-madrid.json")

    /** Tokyo on 2026-12-24, with every detail the app asks for. */
    val detailedForecast: String get() = resource("forecast-tokyo.json")

    val madridSearch: String get() = resource("geocoding-madrid.json")

    private fun resource(name: String): String =
        checkNotNull(javaClass.getResource("/openmeteo/$name")) { name }.readText()

    /**
     * A response for [date] with one reading per real hour from the day before to the day after,
     * as the server sends them. The temperature of a reading is its local hour.
     */
    fun forecast(
        date: LocalDate,
        zone: ZoneId,
        utcOffsetSeconds: Int,
        temperature: (index: Int, hour: Int) -> Double? = { _, hour -> hour.toDouble() },
        sunrise: (midnight: Long) -> Long = { it + 7 * 3600 },
        sunset: (midnight: Long) -> Long = { it + 19 * 3600 },
        daylightSeconds: Double = 43_200.0,
        precipitation: (index: Int) -> Double = { 0.0 },
    ): String {
        val start = date.minusDays(1).atStartOfDay(zone).toEpochSecond()
        val end = date.plusDays(2).atStartOfDay(zone).toEpochSecond()
        val times = (start until end step 3600).toList()
        val temperatures = times.mapIndexed { index, time ->
            temperature(index, java.time.Instant.ofEpochSecond(time).atZone(zone).hour)
        }
        val days = listOf(date.minusDays(1), date, date.plusDays(1))
        val midnights = days.map { it.atStartOfDay(zone).toEpochSecond() }
        return """
            {"utc_offset_seconds":$utcOffsetSeconds,"timezone":"${zone.id}",
             "hourly":{"time":$times,"temperature_2m":$temperatures,"weather_code":${times.map { 0 }},
              "precipitation":${times.indices.map(precipitation)}},
             "daily":{"time":${days.map { it.toEpochDay() * 86_400 - utcOffsetSeconds }},
              "sunrise":${midnights.map(sunrise)},"sunset":${midnights.map(sunset)},
              "daylight_duration":${days.map { daylightSeconds }}}}
        """.trimIndent()
    }
}
