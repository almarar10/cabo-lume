package com.pixelweather.app.data

import com.pixelweather.app.model.DayForecast
import com.pixelweather.app.model.HourDetails
import com.pixelweather.app.model.WeatherCondition
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ForecastMapperTest {

    private val api = OpenMeteoApi(HttpClient(MockEngine { respondOk() }))
    private val madrid = ZoneId.of("Europe/Madrid")
    private val winter = 3600
    private val summer = 7200

    private fun map(body: String, date: LocalDate): DayForecast =
        api.parseForecast(body).toDayForecast("Madrid", date)

    private fun DayForecast.temperatures() = hours.map { it.temperatureCelsius }

    @Test
    fun readsTheRealResponseInLocalTime() {
        val day = map(OpenMeteoSamples.madridForecast, LocalDate.of(2026, 12, 24))

        assertEquals("Madrid", day.cityName)
        assertEquals(6, day.hours[0].temperatureCelsius)
        assertEquals(13, day.hours[16].temperatureCelsius)
        assertEquals(1, day.minTemperature)
        assertEquals(13, day.maxTemperature)
        assertEquals(WeatherCondition.CLEAR, day.hours[0].condition)
        assertEquals(WeatherCondition.FOG, day.hours[5].condition)
        assertEquals(8f + 35f / 60f, day.sunriseHour, 0.001f)
        assertEquals(17f + 53f / 60f, day.sunsetHour, 0.001f)
    }

    @Test
    fun readsTheDetailsOfEachHour() {
        val day = map(OpenMeteoSamples.detailedForecast, LocalDate.of(2026, 12, 24))

        assertEquals(43.0, day.elevationMeters)
        with(day.hours[8]) {
            assertEquals(5.5, exactCelsius, 0.0)
            assertEquals(4.0, details.feelsLikeCelsius)
            assertEquals(94, details.humidityPercent)
            assertEquals(37, details.precipitationPercent)
            assertEquals(1019.0, details.pressureHpa)
            assertEquals(34320.0, details.visibilityMeters)
            assertEquals(1.1, details.windKmh)
            assertEquals(360, details.windDegrees)
        }
    }

    @Test
    fun aResponseWithoutDetailsIsStillAForecast() {
        val hour = map(OpenMeteoSamples.madridForecast, LocalDate.of(2026, 12, 24)).hours[0]
        assertEquals(HourDetails(temperatureCelsius = hour.exactCelsius), hour.details)
    }

    @Test
    fun interpolatesTheHourSkippedInSpring() {
        val date = LocalDate.of(2027, 3, 28)
        // Asked at midday, so the fixed offset is already the summer one.
        val day = map(OpenMeteoSamples.forecast(date, madrid, summer), date)

        // 02:00 does not exist: it falls between 1 and 3 degrees.
        assertEquals((0..23).toList(), day.temperatures())
    }

    @Test
    fun keepsTheFirstOfTheHoursRepeatedInAutumn() {
        val date = LocalDate.of(2026, 10, 25)
        val body = OpenMeteoSamples.forecast(
            date, madrid, winter,
            // Readings carry their position, to tell the two 02:00 apart.
            temperature = { index, _ -> index.toDouble() },
        )
        val day = map(body, date)

        // The day before takes positions 0 to 23; 02:00 is at 26 and again at 27.
        assertEquals(24, day.hours[0].temperatureCelsius)
        assertEquals(26, day.hours[2].temperatureCelsius)
        assertEquals(28, day.hours[3].temperatureCelsius)
        assertEquals(48, day.hours[23].temperatureCelsius)
    }

    @Test
    fun theRainOfMidnightFellTheDayBefore() {
        val monday = LocalDate.of(2027, 1, 11)
        // Each value is what fell in the hour before. Tuesday at 00:00 is at 48.
        val response = api.parseForecast(OpenMeteoSamples.forecast(monday, madrid, winter, precipitation = { if (it == 48) 5.0 else 0.0 }))

        assertEquals(5.0, response.toDayForecast("Madrid", monday).precipitationMm)
        assertEquals(0.0, response.toDayForecast("Madrid", monday.plusDays(1)).precipitationMm)
    }

    @Test
    fun theHourSkippedInSpringDoesNotRepeatTheRain() {
        val date = LocalDate.of(2026, 3, 29)
        val day = map(OpenMeteoSamples.forecast(date, madrid, summer, precipitation = { if (it == 25) 3.0 else 0.0 }), date)

        assertEquals(24, day.hours.size)
        assertEquals(3.0, day.precipitationMm)
    }

    @Test
    fun theSecondOfTheRepeatedHoursCountsForTheDay() {
        val date = LocalDate.of(2026, 10, 25)
        val body = OpenMeteoSamples.forecast(
            date, madrid, winter,
            temperature = { index, _ -> if (index == 27) -2.0 else 9.0 },
            precipitation = { if (it == 27) 4.0 else 0.0 },
        )
        val day = map(body, date)

        assertEquals(24, day.hours.size)
        assertEquals(-2.0, day.minCelsius, 0.0)
        assertEquals(4.0, day.precipitationMm)
    }

    @Test
    fun fillsAnIsolatedMissingValueAndKeepsNegativeTemperatures() {
        val date = LocalDate.of(2027, 1, 10)
        val body = OpenMeteoSamples.forecast(
            date, madrid, winter,
            temperature = { _, hour -> if (hour == 0 || hour == 12) null else hour - 20.0 },
        )
        val day = map(body, date)

        assertEquals(-19, day.hours[0].temperatureCelsius)
        assertEquals(-8, day.hours[12].temperatureCelsius)
    }

    @Test
    fun givesTheDaysInARowThatAreComplete() {
        val response = api.parseForecast(OpenMeteoSamples.madridForecast)
        val first = LocalDate.of(2026, 12, 24)

        val days = response.toDays("Madrid", first)
        assertEquals(listOf(first, first.plusDays(1)), days.map { it.date })
        assertEquals(response.toDayForecast("Madrid", first.plusDays(1)), days[1].forecast)
        assertThrows(IllegalArgumentException::class.java) { response.toDays("Madrid", first.plusDays(5)) }
    }

    @Test
    fun rejectsAResponseWithoutTheDay() {
        val response = api.parseForecast(OpenMeteoSamples.madridForecast)
        val later = LocalDate.of(2027, 1, 1)

        assertFalse(response.covers(later))
        assertThrows(IllegalArgumentException::class.java) { response.toDayForecast("Madrid", later) }
    }

    @Test
    fun polarDaysAndNightsStillGiveOrderedSunHours() {
        val date = LocalDate.of(2027, 6, 21)
        val zone = ZoneId.of("Arctic/Longyearbyen")
        val alwaysUp = OpenMeteoSamples.forecast(
            date, zone, summer, sunrise = { it }, sunset = { it }, daylightSeconds = 86_400.0,
        )
        val neverUp = OpenMeteoSamples.forecast(
            date, zone, summer, sunrise = { it }, sunset = { it }, daylightSeconds = 0.0,
        )

        assertEquals(0f to 23.99f, map(alwaysUp, date).let { it.sunriseHour to it.sunsetHour })
        assertEquals(12f to 12.01f, map(neverUp, date).let { it.sunriseHour to it.sunsetHour })
    }

    @Test
    fun aSunsetPastMidnightStaysAtTheEndOfTheDay() {
        val date = LocalDate.of(2027, 6, 1)
        val body = OpenMeteoSamples.forecast(
            date, madrid, summer, sunrise = { it + 3600 }, sunset = { it + 25 * 3600 },
        )

        assertEquals(23.99f, map(body, date).sunsetHour)
    }
}
