package com.pixelweather.app.model

import java.time.LocalDate

const val HOURS_PER_DAY = 24

/** Below it, as it feels, it is time for a coat. */
const val COLD_CELSIUS = 8.0

enum class WeatherCondition {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    RAIN,
    THUNDERSTORM,
    SNOW,
    ;

    val isWet: Boolean
        get() = this == RAIN || this == THUNDERSTORM || this == SNOW
}

data class HourlyWeather(
    /** Local hour of the day, 0..23. */
    val hour: Int,
    val temperatureCelsius: Int,
    val condition: WeatherCondition,
    val details: HourDetails = HourDetails(),
) {
    /** With decimals if they are known, to convert it to other units. */
    val exactCelsius: Double get() = details.temperatureCelsius ?: temperatureCelsius.toDouble()
    val feelsLikeCelsius: Double get() = details.feelsLikeCelsius ?: exactCelsius
}

/** Everything else known about an hour. Null is a value the source did not give. */
data class HourDetails(
    val temperatureCelsius: Double? = null,
    val feelsLikeCelsius: Double? = null,
    val dewPointCelsius: Double? = null,
    val humidityPercent: Int? = null,
    val precipitationPercent: Int? = null,
    val precipitationMm: Double? = null,
    /** At sea level. */
    val pressureHpa: Double? = null,
    val visibilityMeters: Double? = null,
    val uvIndex: Double? = null,
    val cloudPercent: Int? = null,
    val windKmh: Double? = null,
    val gustsKmh: Double? = null,
    /** Where the wind comes from: 0 is north and 90 is east. */
    val windDegrees: Int? = null,
)

/** Weather of a city at this moment, for the list of favourites. */
data class CurrentWeather(
    val temperatureCelsius: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
)

data class DayForecast(
    val cityName: String,
    /** Local time as a decimal hour: 6.5 means 06:30. */
    val sunriseHour: Float,
    val sunsetHour: Float,
    /** What the bars show: exactly one entry per hour, ordered from 0 to 23. */
    val hours: List<HourlyWeather>,
    val elevationMeters: Double? = null,
    /** The hours the day really has, 23 or 25 when the clock changes. The figures of the day come from them. */
    private val realHours: List<HourlyWeather> = hours,
    /** The same for the rain. Each hour has what fell in the one before, so they go from 1:00 to midnight. */
    private val rainHours: List<HourlyWeather> = realHours,
) {
    init {
        require(hours.map { it.hour } == (0 until HOURS_PER_DAY).toList()) {
            "A day needs 24 ordered hours"
        }
        require(sunriseHour < sunsetHour) { "Sunrise must come before sunset" }
    }

    /** Of the bars. */
    val minTemperature: Int = hours.minOf { it.temperatureCelsius }
    val maxTemperature: Int = hours.maxOf { it.temperatureCelsius }
    val minCelsius: Double = realHours.minOf { it.exactCelsius }
    val maxCelsius: Double = realHours.maxOf { it.exactCelsius }

    /** Highest probability of the day. */
    val precipitationPercent: Int? = rainHours.mapNotNull { it.details.precipitationPercent }.maxOrNull()
    val precipitationMm: Double? = rainHours.mapNotNull { it.details.precipitationMm }.takeIf { it.isNotEmpty() }?.sum()

    /** The day in one word: what falls from the sky, if it lasts, or else the usual sky of the daytime. */
    val condition: WeatherCondition = run {
        fun hoursOf(condition: WeatherCondition) = rainHours.count { it.condition == condition }
        when {
            hoursOf(WeatherCondition.THUNDERSTORM) >= MIN_WET_HOURS -> WeatherCondition.THUNDERSTORM
            hoursOf(WeatherCondition.SNOW) >= MIN_WET_HOURS -> WeatherCondition.SNOW
            hoursOf(WeatherCondition.RAIN) >= MIN_WET_HOURS && !isRainNegligible() -> WeatherCondition.RAIN
            else -> realHours.filter { it.hour in 8..19 && !it.condition.isWet }.groupingBy { it.condition }.eachCount()
                .maxByOrNull { it.value }?.key ?: hours[12].condition
        }
    }

    /** A few drops that will probably not fall do not make a rainy day. */
    private fun isRainNegligible() =
        precipitationMm != null && precipitationMm < 1 && precipitationPercent != null && precipitationPercent < 40

    private companion object {
        const val MIN_WET_HOURS = 2
    }
}

data class DatedForecast(val date: LocalDate, val forecast: DayForecast)
