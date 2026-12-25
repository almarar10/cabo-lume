package com.pixelweather.app.data

import com.pixelweather.app.model.DayForecast
import com.pixelweather.app.model.HourlyWeather
import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.model.WeatherCondition.CLEAR
import com.pixelweather.app.model.WeatherCondition.CLOUDY
import com.pixelweather.app.model.WeatherCondition.FOG
import com.pixelweather.app.model.WeatherCondition.PARTLY_CLOUDY
import com.pixelweather.app.model.WeatherCondition.RAIN
import com.pixelweather.app.model.WeatherCondition.SNOW
import com.pixelweather.app.model.WeatherCondition.THUNDERSTORM

/** Made-up days to try the app without network. */
enum class FakeDay {
    /** The default: clear for most of the day, with a spell of each weather but snow. */
    VARIED,
    SNOW,
    STORM,
    /** Temperatures below zero all day, down to two digits. */
    FREEZING,
}

/** Fixed days. The place is made up. */
class FakeWeatherRepository(private val day: FakeDay = FakeDay.VARIED) : WeatherRepository {

    override suspend fun getTodayForecast(): DayForecast = DayForecast(
        cityName = "Cabo Lume",
        sunriseHour = 6.6f,
        sunsetHour = 19.9f,
        hours = samples().mapIndexed { hour, (temperature, condition) ->
            HourlyWeather(hour, temperature, condition)
        },
    )

    private fun samples(): List<Pair<Int, WeatherCondition>> = when (day) {
        FakeDay.VARIED -> SAMPLE_HOURS
        FakeDay.SNOW -> SNOW_HOURS
        FakeDay.STORM -> STORM_HOURS
        FakeDay.FREEZING -> FREEZING_HOURS
    }

    private companion object {
        val SAMPLE_HOURS: List<Pair<Int, WeatherCondition>> = listOf(
            10 to CLEAR, // 00
            9 to CLEAR,
            9 to PARTLY_CLOUDY,
            8 to PARTLY_CLOUDY,
            8 to FOG,
            7 to FOG,
            8 to CLEAR, // 06
            9 to CLEAR,
            11 to CLEAR,
            13 to CLEAR,
            16 to CLEAR,
            18 to CLEAR,
            20 to CLEAR, // 12
            21 to CLEAR,
            20 to CLOUDY,
            17 to RAIN,
            15 to THUNDERSTORM,
            16 to CLOUDY,
            16 to CLEAR, // 18
            15 to CLEAR,
            14 to CLEAR,
            12 to CLEAR,
            11 to CLEAR,
            10 to CLEAR,
        )

        val SNOW_HOURS: List<Pair<Int, WeatherCondition>> = listOf(
            -1 to CLOUDY,
            -2 to CLOUDY,
            -2 to CLOUDY,
            -3 to CLOUDY,
            -3 to SNOW,
            -3 to SNOW,
            -2 to SNOW,
            -2 to SNOW,
            -1 to SNOW,
            0 to SNOW,
            0 to SNOW,
            1 to SNOW,
            1 to SNOW,
            2 to SNOW,
            1 to SNOW,
            1 to CLOUDY,
            0 to CLOUDY,
            0 to CLOUDY,
            -1 to SNOW,
            -1 to SNOW,
            -2 to SNOW,
            -2 to SNOW,
            -3 to CLEAR,
            -3 to CLEAR,
        )

        val STORM_HOURS: List<Pair<Int, WeatherCondition>> = listOf(
            17 to CLOUDY,
            17 to CLOUDY,
            16 to CLOUDY,
            16 to CLOUDY,
            16 to CLOUDY,
            15 to CLOUDY,
            15 to CLOUDY,
            16 to CLOUDY,
            17 to PARTLY_CLOUDY,
            19 to PARTLY_CLOUDY,
            21 to PARTLY_CLOUDY,
            23 to PARTLY_CLOUDY,
            24 to CLOUDY,
            23 to THUNDERSTORM,
            19 to THUNDERSTORM,
            17 to THUNDERSTORM,
            16 to THUNDERSTORM,
            16 to THUNDERSTORM,
            17 to RAIN,
            17 to RAIN,
            16 to RAIN,
            16 to THUNDERSTORM,
            15 to THUNDERSTORM,
            15 to THUNDERSTORM,
        )

        val FREEZING_HOURS: List<Pair<Int, WeatherCondition>> = listOf(
            -12 to CLEAR,
            -13 to CLEAR,
            -14 to CLEAR,
            -14 to CLEAR,
            -15 to CLEAR,
            -16 to FOG,
            -15 to FOG,
            -13 to FOG,
            -11 to FOG,
            -9 to CLEAR,
            -7 to CLEAR,
            -5 to CLEAR,
            -3 to CLEAR,
            -2 to CLEAR,
            -2 to CLEAR,
            -3 to PARTLY_CLOUDY,
            -5 to PARTLY_CLOUDY,
            -7 to PARTLY_CLOUDY,
            -8 to SNOW,
            -9 to SNOW,
            -10 to SNOW,
            -11 to CLEAR,
            -11 to CLEAR,
            -12 to CLEAR,
        )
    }
}
