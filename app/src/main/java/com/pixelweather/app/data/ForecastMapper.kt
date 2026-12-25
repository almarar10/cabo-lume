package com.pixelweather.app.data

import com.pixelweather.app.model.DatedForecast
import com.pixelweather.app.model.DayForecast
import com.pixelweather.app.model.HOURS_PER_DAY
import com.pixelweather.app.model.HourDetails
import com.pixelweather.app.model.HourlyWeather
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.roundToInt

/** A short day has 23 hours. More gaps than this mean the response is not about that day. */
private const val MAX_MISSING_HOURS = 2

private const val LAST_DECIMAL_HOUR = 23.99f
private const val SECONDS_PER_DAY = 86_400.0

internal fun ForecastResponse.zone(): ZoneId = try {
    ZoneId.of(timezone)
} catch (_: DateTimeException) {
    // A zone newer than the phone's database.
    ZoneOffset.ofTotalSeconds(utcOffsetSeconds)
}

/** Whether there are enough hours of [date] to build its forecast. */
internal fun ForecastResponse.covers(date: LocalDate): Boolean = date in Readings(this)

/** All the days in a row from [first], until one is not complete. Throws if there is none. */
internal fun ForecastResponse.toDays(cityName: String, first: LocalDate): List<DatedForecast> {
    val readings = Readings(this)
    val days = generateSequence(first) { it.plusDays(1) }
        .takeWhile { it in readings && dayIndex(it) >= 0 }
        .map { DatedForecast(it, dayForecast(cityName, it, readings)) }
        .toList()
    require(days.isNotEmpty()) { "The response does not cover $first" }
    return days
}

/** The 24 local hours of [date]. Throws if the response does not cover it. */
internal fun ForecastResponse.toDayForecast(cityName: String, date: LocalDate): DayForecast {
    val readings = Readings(this)
    require(date in readings) { "The response does not cover $date" }
    return dayForecast(cityName, date, readings)
}

private fun ForecastResponse.dayForecast(cityName: String, date: LocalDate, readings: Readings): DayForecast {
    val (sunrise, sunset) = sunHours(date, zone())
    val real = readings.byDay.getValue(date)
    // When the clock goes back, the first of the repeated hours stays.
    val byHour = real.asReversed().associateBy { it.hour }
    return DayForecast(
        cityName = cityName,
        sunriseHour = sunrise,
        sunsetHour = sunset,
        hours = List(HOURS_PER_DAY) { byHour[it] ?: interpolate(byHour, it) },
        elevationMeters = elevation,
        realHours = real,
        rainHours = readings.byDayOfRain[date].orEmpty(),
    )
}

/** The hours of a response that have a temperature, by local day. */
private class Readings(response: ForecastResponse) {
    private val all: List<Pair<ZonedDateTime, HourlyWeather>> = with(response) {
        val zone = zone()
        hourly.time.mapIndexedNotNull { index, time ->
            val temperature = hourly.temperature.getOrNull(index) ?: return@mapIndexedNotNull null
            val local = Instant.ofEpochSecond(time).atZone(zone)
            local to HourlyWeather(
                hour = local.hour,
                temperatureCelsius = temperature.roundToInt(),
                condition = weatherConditionOf(hourly.weatherCode.getOrNull(index)),
                details = hourly.detailsAt(index),
            )
        }
    }
    val byDay = all.groupBy({ it.first.toLocalDate() }, { it.second })

    /** By the day when their rain fell, which is that of the hour before each reading. */
    val byDayOfRain = all.groupBy({ it.first.minusHours(1).toLocalDate() }, { it.second })

    operator fun contains(date: LocalDate): Boolean =
        byDay[date].orEmpty().distinctBy { it.hour }.size >= HOURS_PER_DAY - MAX_MISSING_HOURS
}

private fun ForecastResponse.Hourly.detailsAt(index: Int) = HourDetails(
    temperatureCelsius = temperature.getOrNull(index),
    feelsLikeCelsius = feelsLike.getOrNull(index),
    dewPointCelsius = dewPoint.getOrNull(index),
    humidityPercent = humidity.getOrNull(index)?.roundToInt(),
    precipitationPercent = precipitationProbability.getOrNull(index)?.roundToInt(),
    precipitationMm = precipitation.getOrNull(index),
    pressureHpa = pressure.getOrNull(index),
    visibilityMeters = visibility.getOrNull(index),
    uvIndex = uvIndex.getOrNull(index),
    cloudPercent = cloudCover.getOrNull(index)?.roundToInt(),
    windKmh = windSpeed.getOrNull(index),
    gustsKmh = windGusts.getOrNull(index),
    windDegrees = windDirection.getOrNull(index)?.roundToInt(),
)

/** Fills the hour the clock skips, from its neighbours. All but the temperature is as in the hour before. */
private fun interpolate(readings: Map<Int, HourlyWeather>, hour: Int): HourlyWeather {
    val previous = (hour - 1 downTo 0).firstNotNullOfOrNull { readings[it] }
    val next = (hour + 1 until HOURS_PER_DAY).firstNotNullOfOrNull { readings[it] }
    if (previous == null || next == null) return (previous ?: next!!).copy(hour = hour)
    val share = (hour - previous.hour).toDouble() / (next.hour - previous.hour)
    val temperature = previous.exactCelsius + (next.exactCelsius - previous.exactCelsius) * share
    return previous.copy(
        hour = hour,
        temperatureCelsius = temperature.roundToInt(),
        details = previous.details.copy(temperatureCelsius = temperature),
    )
}

/** Position of [date] in the daily lists, or -1. Their times are midnights at the fixed offset of the response. */
private fun ForecastResponse.dayIndex(date: LocalDate): Int = daily.time.indexOfFirst {
    LocalDate.ofEpochDay(Math.floorDiv(it + utcOffsetSeconds, SECONDS_PER_DAY.toLong())) == date
}

/** Sunrise and sunset as decimal local hours, always in order, also near the poles. */
private fun ForecastResponse.sunHours(date: LocalDate, zone: ZoneId): Pair<Float, Float> {
    val day = dayIndex(date)
    require(day >= 0) { "The response has no sun times for $date" }

    fun decimalHour(epochSecond: Long): Float {
        val local = Instant.ofEpochSecond(epochSecond).atZone(zone)
        return when {
            local.toLocalDate() < date -> 0f
            local.toLocalDate() > date -> LAST_DECIMAL_HOUR
            else -> local.hour + local.minute / 60f
        }
    }

    val daylight = daily.daylightSeconds.getOrNull(day)
    val sunrise = daily.sunrise.getOrNull(day)?.let(::decimalHour)
    val sunset = daily.sunset.getOrNull(day)?.let(::decimalHour)
    if (sunrise != null && sunset != null && sunrise < sunset) return sunrise to sunset
    // Polar day or night: the sun does not cross the horizon.
    return if ((daylight ?: 0.0) > SECONDS_PER_DAY / 2) 0f to LAST_DECIMAL_HOUR else 12f to 12.01f
}
