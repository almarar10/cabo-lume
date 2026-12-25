package com.pixelweather.app

import com.pixelweather.app.data.City
import com.pixelweather.app.data.CityWeatherRepository
import com.pixelweather.app.data.ForecastResult
import com.pixelweather.app.data.LocationResult
import com.pixelweather.app.data.LocationSource
import com.pixelweather.app.data.Settings
import com.pixelweather.app.data.SettingsRepository
import com.pixelweather.app.model.CurrentWeather
import com.pixelweather.app.model.DatedForecast
import com.pixelweather.app.model.DayForecast
import com.pixelweather.app.model.HourDetails
import com.pixelweather.app.model.HourlyWeather
import com.pixelweather.app.model.WeatherCondition
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.abs

val TOKYO = City(1850147, "Tokio", 35.69, 139.69, "Asia/Tokyo", "Japón", "Tokio")
val LONG_NAME = City(9, "San Cristóbal de La Laguna", 28.49, -16.32, "Atlantic/Canary", "España", "Canarias")

/** 2:40 in Madrid and 10:40 in Tokyo, on Thursday 24 December 2026. */
val NOW: Instant = Instant.parse("2026-12-24T01:40:00Z")
val FIXED_CLOCK: Clock = Clock.fixed(NOW, ZoneOffset.UTC)

class FakeSettings(initial: Settings = Settings(animations = false)) : SettingsRepository {
    override val settings = MutableStateFlow(initial)
    override suspend fun save(settings: Settings) {
        this.settings.value = settings
    }
}

class FakeLocation(var result: LocationResult = LocationResult.Failed) : LocationSource {
    override suspend fun locate() = result
}

/** Sixteen days: the third one is rainy and the rest are clear. */
class FakeCities(city: City = City.DEFAULT) : CityWeatherRepository {
    var online = true
    var condition: WeatherCondition? = null
    override val selectedCity = MutableStateFlow(city)
    override val favourites = MutableStateFlow(emptyList<City>())

    override suspend fun setFavourite(city: City, favourite: Boolean) {
        favourites.value = favourites.value.filter { it.id != city.id } + listOfNotNull(city.takeIf { favourite })
    }

    override suspend fun currentWeather(cities: List<City>) =
        if (online) {
            Result.success(cities.associate { it.id to CurrentWeather(8.4, WeatherCondition.CLEAR, isDay = true) })
        } else {
            Result.failure(IOException())
        }

    override suspend fun searchCities(query: String): Result<List<City>> =
        if (online) {
            Result.success(listOf(TOKYO, LONG_NAME, City.DEFAULT).filter { it.name.startsWith(query, ignoreCase = true) })
        } else {
            Result.failure(IOException())
        }

    override suspend fun selectCity(city: City) {
        selectedCity.value = city
    }

    override suspend fun getForecast(): ForecastResult {
        val city = selectedCity.value
        if (!online) return ForecastResult.Unavailable(city, IOException())
        val zone = ZoneId.of(city.timezone)
        val today = NOW.atZone(zone).toLocalDate()
        val days = List(16) { DatedForecast(today.plusDays(it.toLong()), day(city.name, it)) }
        return ForecastResult.Available(city, days, zone, NOW, Duration.ZERO, refreshFailed = false)
    }

    override suspend fun getTodayForecast(): DayForecast = error("Not used")

    private fun day(name: String, index: Int) = DayForecast(
        cityName = name,
        sunriseHour = 8.6f,
        sunsetHour = 17.9f,
        hours = List(24) { hour ->
            val celsius = 13 - abs(hour - 14) + index % 3
            HourlyWeather(
                hour, celsius, condition ?: if (index == 2) WeatherCondition.RAIN else WeatherCondition.CLEAR,
                HourDetails(
                    temperatureCelsius = celsius.toDouble(), feelsLikeCelsius = celsius - 2.0, dewPointCelsius = 1.0,
                    humidityPercent = 89, precipitationPercent = if (index == 2) 100 else 0,
                    precipitationMm = if (index == 2) 0.5 else 0.0, pressureHpa = 1020.0, visibilityMeters = 38_000.0,
                    uvIndex = 1.2, cloudPercent = 100, windKmh = 104.0, gustsKmh = 120.0, windDegrees = 270,
                ),
            )
        },
        elevationMeters = 651.0,
    )
}
