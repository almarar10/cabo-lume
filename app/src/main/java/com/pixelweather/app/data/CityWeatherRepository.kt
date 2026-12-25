package com.pixelweather.app.data

import com.pixelweather.app.model.CurrentWeather
import com.pixelweather.app.model.DatedForecast
import com.pixelweather.app.model.DayForecast
import kotlinx.coroutines.flow.Flow
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Weather of a city chosen by the user, which also says how old the data is. */
interface CityWeatherRepository : WeatherRepository {
    val selectedCity: Flow<City>

    /** Cities saved by the user, in the order they were added. */
    val favourites: Flow<List<City>>

    /** Adds or removes a favourite. Throws [java.io.IOException] if it cannot be saved. */
    suspend fun setFavourite(city: City, favourite: Boolean)

    /** Weather right now by city id. Fails if it cannot be downloaded. */
    suspend fun currentWeather(cities: List<City>): Result<Map<Long, CurrentWeather>>

    /** Cities matching [query], best first. Fails if the search cannot be made. */
    suspend fun searchCities(query: String): Result<List<City>>

    /** Saves the city. The next [getForecast] is for it. */
    suspend fun selectCity(city: City)

    /** Forecast of the selected city. Does not throw on network or data errors. */
    suspend fun getForecast(): ForecastResult
}

sealed interface ForecastResult {
    val city: City

    data class Available(
        override val city: City,
        /** Consecutive days, at least one. The first is today, or a past day if only an old forecast is saved. */
        val days: List<DatedForecast>,
        /** Time zone of the city, to find its current hour. */
        val zone: ZoneId,
        val fetchedAt: Instant,
        /** Time since the server was asked. */
        val age: Duration,
        /** True if a new forecast was due and could not be downloaded. */
        val refreshFailed: Boolean,
    ) : ForecastResult {
        val forecast: DayForecast get() = days.first().forecast
        val date: LocalDate get() = days.first().date
    }

    /** No forecast could be downloaded and none is saved for this city. */
    data class Unavailable(override val city: City, val cause: Throwable) : ForecastResult
}
