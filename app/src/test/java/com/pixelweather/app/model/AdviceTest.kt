package com.pixelweather.app.model

import com.pixelweather.app.model.WeatherCondition.CLEAR
import com.pixelweather.app.model.WeatherCondition.RAIN
import com.pixelweather.app.model.WeatherCondition.SNOW
import com.pixelweather.app.model.WeatherCondition.THUNDERSTORM
import org.junit.Assert.assertEquals
import org.junit.Test

class AdviceTest {

    private fun day(
        celsius: (Int) -> Int = { 18 },
        details: (Int) -> HourDetails = { HourDetails() },
        condition: (Int) -> WeatherCondition = { CLEAR },
    ) = DayForecast("Cabo Lume", 7f, 19f, List(24) { HourlyWeather(it, celsius(it), condition(it), details(it)) })

    @Test
    fun rainAsksForAnUmbrellaAtItsFirstHour() {
        val day = day { if (it in 15..17) RAIN else CLEAR }
        assertEquals(Advice(Tip.UMBRELLA, 15), day.advice(9))
        assertEquals(Advice(Tip.UMBRELLA, 15), day.advice(now = null))
        // Already raining.
        assertEquals(Advice(Tip.UMBRELLA, null), day.advice(16))
    }

    @Test
    fun rainThatHasPassedOrIsUnlikelyDoesNotCount() {
        assertEquals(Tip.BEST_HOUR, day { if (it < 12) RAIN else CLEAR }.advice(12).tip)
        val unlikely = day(details = { HourDetails(precipitationPercent = 20) }) { RAIN }
        assertEquals(Tip.BEST_HOUR, unlikely.advice(9).tip)
    }

    @Test
    fun theWorstWeatherGoesFirst() {
        val day = day(celsius = { 2 }) { if (it == 10) RAIN else if (it == 12) SNOW else if (it == 20) THUNDERSTORM else CLEAR }
        assertEquals(Advice(Tip.STORM, 20), day.advice(9))
        assertEquals(Advice(Tip.UMBRELLA, 10), day { if (it == 10) RAIN else CLEAR }.advice(9))
        assertEquals(Advice(Tip.SNOW, 12), day(celsius = { 2 }) { if (it == 12) SNOW else CLEAR }.advice(9))
    }

    @Test
    fun coldAndHeatAskForClothes() {
        assertEquals(Advice(Tip.COAT), day(celsius = { 5 }).advice(9))
        assertEquals(Advice(Tip.HEAT), day(celsius = { if (it == 16) 34 else 25 }).advice(9))
        // The heat is over.
        assertEquals(Tip.BEST_HOUR, day(celsius = { if (it == 16) 34 else 25 }).advice(18).tip)
        // What counts is how it feels.
        assertEquals(Advice(Tip.COAT), day(details = { HourDetails(feelsLikeCelsius = 3.0) }).advice(9))
    }

    @Test
    fun atNightThereIsNoOutingToChoose() {
        assertEquals(Advice(Tip.JACKET), day(celsius = { 14 }).advice(22))
        assertEquals(Advice(Tip.LIGHT_CLOTHES), day(celsius = { 24 }).advice(22))
        assertEquals(Advice(Tip.COAT), day(celsius = { 4 }).advice(23))
    }

    @Test
    fun goodWeatherLooksForTheBestHour() {
        val mildAfternoon = day(celsius = { if (it == 17) 20 else 12 })
        assertEquals(Advice(Tip.BEST_HOUR, 17), mildAfternoon.advice(9))
        assertEquals(Advice(Tip.BEST_HOUR, 17), mildAfternoon.advice(3))
        assertEquals(Advice(Tip.BEST_HOUR, null), mildAfternoon.advice(17))
        // An hour as good as the rest is not worth the wait.
        assertEquals(Advice(Tip.BEST_HOUR, null), day().advice(9))
        assertEquals(Advice(Tip.BEST_HOUR, 8), day().advice(now = null))
        val windyAndSunny = day(details = { HourDetails(windKmh = if (it < 12) 50.0 else 5.0, uvIndex = if (it in 12..15) 9.0 else 1.0) })
        assertEquals(Advice(Tip.BEST_HOUR, 16), windyAndSunny.advice(9))
    }

    @Test
    fun fromAnotherHourTheTipSaysWhen() {
        assertEquals(Advice(Tip.BEST_HOUR, 17), Advice(Tip.BEST_HOUR).fromAnotherHour(17))
        assertEquals(Advice(Tip.UMBRELLA, 20), Advice(Tip.UMBRELLA, 20).fromAnotherHour(17))
    }

    @Test
    fun everyHourOfAnyDayHasATip() {
        for (celsius in -20..45 step 5) for (condition in WeatherCondition.entries) for (now in listOf(null) + (0..23)) {
            val hour = day(celsius = { celsius }) { condition }.advice(now).hour
            assertEquals(true, hour == null || hour in (now ?: 0)..23)
        }
    }
}
