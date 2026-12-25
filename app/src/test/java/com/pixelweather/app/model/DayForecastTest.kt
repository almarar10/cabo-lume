package com.pixelweather.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DayForecastTest {

    private fun day(details: (Int) -> HourDetails = { HourDetails() }, condition: (Int) -> WeatherCondition) =
        DayForecast("Cabo Lume", 7f, 19f, List(24) { HourlyWeather(it, 10, condition(it), details(it)) })

    @Test
    fun theSkyOfTheDayIsTheUsualOneInTheDaytime() {
        assertEquals(WeatherCondition.CLEAR, day { if (it < 9) WeatherCondition.FOG else WeatherCondition.CLEAR }.condition)
        assertEquals(WeatherCondition.CLOUDY, day { if (it in 8..15) WeatherCondition.CLOUDY else WeatherCondition.CLEAR }.condition)
    }

    @Test
    fun rainCountsAtAnyHourIfItLasts() {
        assertEquals(WeatherCondition.CLEAR, day { if (it == 12) WeatherCondition.RAIN else WeatherCondition.CLEAR }.condition)
        assertEquals(WeatherCondition.RAIN, day { if (it > 21) WeatherCondition.RAIN else WeatherCondition.CLEAR }.condition)
        assertEquals(
            WeatherCondition.THUNDERSTORM,
            day { if (it > 21) WeatherCondition.THUNDERSTORM else WeatherCondition.RAIN }.condition,
        )
    }

    @Test
    fun aFewUnlikelyDropsAreNotARainyDay() {
        fun drizzle(percent: Int, mm: Double) = day({ HourDetails(precipitationPercent = percent, precipitationMm = mm / 24) }) {
            if (it in 8..10) WeatherCondition.RAIN else WeatherCondition.CLOUDY
        }.condition
        assertEquals(WeatherCondition.CLOUDY, drizzle(percent = 13, mm = 0.4))
        assertEquals(WeatherCondition.RAIN, drizzle(percent = 60, mm = 0.4))
        assertEquals(WeatherCondition.RAIN, drizzle(percent = 15, mm = 2.5))
    }

    @Test
    fun addsUpTheRainOfTheDay() {
        val wet = day({ HourDetails(precipitationPercent = it, precipitationMm = if (it < 4) 0.5 else null) }) { WeatherCondition.RAIN }
        assertEquals(23, wet.precipitationPercent)
        assertEquals(2.0, wet.precipitationMm!!, 0.001)
        assertNull(day { WeatherCondition.CLEAR }.precipitationMm)
    }
}
