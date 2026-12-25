package com.pixelweather.app.data

import com.pixelweather.app.model.DayForecast
import com.pixelweather.app.model.WeatherCondition
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeWeatherRepositoryTest {

    private fun forecast(day: FakeDay): DayForecast =
        runBlocking { FakeWeatherRepository(day).getTodayForecast() }

    private fun DayForecast.conditions() = hours.map { it.condition }.toSet()

    @Test
    fun theDefaultDayIsTheVariedOne() {
        val default = runBlocking { FakeWeatherRepository().getTodayForecast() }

        assertEquals(forecast(FakeDay.VARIED), default)
        assertEquals(7, default.minTemperature)
        assertEquals(21, default.maxTemperature)
    }

    @Test
    fun theOtherDaysShowWhatTheyAreNamedAfter() {
        assertTrue(WeatherCondition.SNOW in forecast(FakeDay.SNOW).conditions())
        assertTrue(WeatherCondition.THUNDERSTORM in forecast(FakeDay.STORM).conditions())
        val freezing = forecast(FakeDay.FREEZING)
        assertTrue(freezing.maxTemperature < 0)
        assertTrue(freezing.minTemperature <= -10)
    }
}
