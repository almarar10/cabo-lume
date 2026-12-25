package com.pixelweather.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pixelweather.app.R
import com.pixelweather.app.data.OpenMeteoApi.Companion.configure
import com.pixelweather.app.model.CurrentWeather
import com.pixelweather.app.model.DayForecast
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant

internal val Context.weatherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "weather",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Forecasts from Open-Meteo. The city and the last response are kept for when there is no network. */
class OpenMeteoWeatherRepository internal constructor(
    private val api: OpenMeteoApi,
    private val store: DataStore<Preferences>,
    private val clock: Clock = Clock.systemUTC(),
) : CityWeatherRepository {

    /** So that two calls at once do not download twice. */
    private val mutex = Mutex()

    private val preferences: Flow<Preferences> = store.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    override val selectedCity: Flow<City> = preferences.map { it.city() }.distinctUntilChanged()

    override val favourites: Flow<List<City>> = preferences.map { it.favourites() }.distinctUntilChanged()

    override suspend fun setFavourite(city: City, favourite: Boolean) {
        store.edit { saved ->
            val others = saved.favourites()
            val cities = when {
                !favourite -> others.filter { it.id != city.id }
                others.any { it.id == city.id } -> others
                else -> others + city
            }
            saved[FAVOURITES] = Json.encodeToString(cities)
        }
    }

    override suspend fun currentWeather(cities: List<City>): Result<Map<Long, CurrentWeather>> =
        if (cities.isEmpty()) Result.success(emptyMap()) else request { api.currentWeather(cities) }

    override suspend fun searchCities(query: String): Result<List<City>> {
        val name = query.trim()
        // The server answers nothing below two characters.
        return if (name.length < 2) Result.success(emptyList()) else request { api.searchCities(name) }
    }

    private suspend fun <T> request(call: suspend () -> T): Result<T> =
        try {
            Result.success(call())
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        }

    override suspend fun selectCity(city: City) {
        store.edit { it[CITY] = Json.encodeToString(city) }
    }

    override suspend fun getForecast(): ForecastResult = mutex.withLock {
        val saved = preferences.first()
        val city = saved.city()
        val now = clock.instant()
        val cached = saved.cachedForecast(city, now)
        if (cached != null && cached.age < REFRESH_INTERVAL && cached.date == now.atZone(cached.zone).toLocalDate()) {
            return cached
        }
        try {
            download(city, now)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            cached?.copy(refreshFailed = true) ?: ForecastResult.Unavailable(city, error)
        }
    }

    override suspend fun getTodayForecast(): DayForecast = when (val result = getForecast()) {
        is ForecastResult.Available -> result.forecast
        is ForecastResult.Unavailable -> throw IOException("No forecast available", result.cause)
    }

    /** Today of the selected city as it was saved, without asking the server. Null if there is none. */
    suspend fun savedForecast(): ForecastResult.Available? {
        val saved = preferences.first()
        val now = clock.instant()
        return saved.cachedForecast(saved.city(), now)?.takeIf { it.date == now.atZone(it.zone).toLocalDate() }
    }

    private suspend fun download(city: City, now: Instant): ForecastResult.Available {
        val body = api.forecast(city)
        val result = withContext(Dispatchers.Default) {
            val response = api.parseForecast(body)
            val zone = response.zone()
            ForecastResult.Available(
                city = city,
                days = response.toDays(city.name, now.atZone(zone).toLocalDate()),
                zone = zone,
                fetchedAt = now,
                age = Duration.ZERO,
                refreshFailed = false,
            )
        }
        try {
            store.edit {
                it[FORECAST] = body
                OLD_FORECASTS.forEach(it::remove)
                it[FORECAST_CITY] = city.id
                it[FETCHED_AT] = now.toEpochMilli()
            }
        } catch (_: IOException) {
            // Not saved: the forecast is still good to show.
        }
        return result
    }

    /**
     * The saved response of [city]: today if it reaches that far, or else the day it was fetched.
     * Null if there is none or it cannot be read.
     */
    private suspend fun Preferences.cachedForecast(city: City, now: Instant): ForecastResult.Available? {
        if (this[FORECAST_CITY] != city.id) return null
        val body = this[FORECAST] ?: return null
        val fetchedAt = Instant.ofEpochMilli(this[FETCHED_AT] ?: return null)
        return withContext(Dispatchers.Default) {
            read(city, body, fetchedAt, now)
        }
    }

    private fun read(city: City, body: String, fetchedAt: Instant, now: Instant): ForecastResult.Available? =
        try {
            val response = api.parseForecast(body)
            val zone = response.zone()
            val today = now.atZone(zone).toLocalDate()
            val date = if (response.covers(today)) today else fetchedAt.atZone(zone).toLocalDate()
            // A negative age means the phone clock was moved back: take it as due.
            val age = Duration.between(fetchedAt, now).let { if (it.isNegative) REFRESH_INTERVAL else it }
            ForecastResult.Available(
                city = city,
                days = response.toDays(city.name, date),
                zone = zone,
                fetchedAt = fetchedAt,
                age = age,
                refreshFailed = false,
            )
        } catch (_: IllegalArgumentException) {
            // Includes SerializationException.
            null
        }

    private fun Preferences.city(): City {
        val saved = this[CITY] ?: return City.DEFAULT
        return try {
            Json.decodeFromString(saved)
        } catch (_: IllegalArgumentException) {
            City.DEFAULT
        }
    }

    private fun Preferences.favourites(): List<City> {
        val saved = this[FAVOURITES] ?: return emptyList()
        return try {
            Json.decodeFromString(saved)
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    companion object {
        private val REFRESH_INTERVAL: Duration = Duration.ofMinutes(30)

        private val CITY = stringPreferencesKey("city")
        private val FAVOURITES = stringPreferencesKey("favourites")

        /** The name changes when more data is requested, so that a response without it is not used. */
        private val FORECAST = stringPreferencesKey("forecast_16_days")
        private val OLD_FORECASTS = listOf(stringPreferencesKey("forecast"), stringPreferencesKey("forecast_details"))
        private val FORECAST_CITY = longPreferencesKey("forecast_city")
        private val FETCHED_AT = longPreferencesKey("forecast_fetched_at")

        @Volatile
        private var instance: OpenMeteoWeatherRepository? = null

        /** The same one for the app and its widgets, so that they never download the same twice at once. */
        fun get(context: Context): OpenMeteoWeatherRepository = instance ?: synchronized(this) {
            val app = context.applicationContext
            instance ?: OpenMeteoWeatherRepository(
                api = OpenMeteoApi(HttpClient(Android) { configure() }) { app.inAppLanguage().getString(R.string.language) },
                store = app.weatherDataStore,
            ).also { instance = it }
        }
    }
}
