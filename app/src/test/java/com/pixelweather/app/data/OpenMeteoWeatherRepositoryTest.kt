package com.pixelweather.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.pixelweather.app.data.OpenMeteoApi.Companion.configure
import com.pixelweather.app.model.CurrentWeather
import com.pixelweather.app.model.WeatherCondition
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class OpenMeteoWeatherRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val requests = mutableListOf<HttpRequestData>()
    private var online = true
    private var status = HttpStatusCode.OK
    private var body = OpenMeteoSamples.madridForecast
    private var now = Instant.parse("2026-12-24T11:00:00Z")

    private val clock = object : Clock() {
        override fun instant() = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId) = this
    }

    private val api = OpenMeteoApi(
        HttpClient(
            MockEngine { request ->
                requests += request
                if (!online) throw IOException("No network")
                respond(body, status)
            },
        ) { configure() },
        language = { "es" },
    )

    private val store = MemoryStore()

    private fun repository(store: DataStore<Preferences> = this.store) =
        OpenMeteoWeatherRepository(api, store, clock)

    private fun OpenMeteoWeatherRepository.available() =
        runBlocking { getForecast() } as ForecastResult.Available

    private fun later(minutes: Long) {
        now += Duration.ofMinutes(minutes)
    }

    @Test
    fun asksForTheForecastInTheZoneOfThePlace() {
        val result = repository().available()

        val url = requests.single().url
        assertEquals("api.open-meteo.com", url.host)
        assertEquals("/v1/forecast", url.encodedPath)
        assertEquals("Europe/Madrid", url.parameters["timezone"])
        assertEquals("unixtime", url.parameters["timeformat"])
        val hourly = url.parameters["hourly"].orEmpty().split(",")
        assertTrue(hourly.containsAll(listOf("temperature_2m", "weather_code", "relative_humidity_2m", "uv_index")))
        assertEquals("sunrise,sunset,daylight_duration", url.parameters["daily"])
        assertEquals("1", url.parameters["past_days"])
        assertEquals("16", url.parameters["forecast_days"])
        assertEquals(listOf(24, 25), result.days.map { it.date.dayOfMonth })
        assertEquals("Madrid", result.forecast.cityName)
        assertEquals(LocalDate.of(2026, 12, 24), result.date)
        assertEquals(ZoneId.of("Europe/Madrid"), result.zone)
        assertEquals(Duration.ZERO, result.age)
    }

    @Test
    fun refreshesAtMostEveryThirtyMinutes() {
        val repository = repository()
        repository.available()

        later(29)
        val cached = repository.available()
        assertEquals(1, requests.size)
        assertEquals(Duration.ofMinutes(29), cached.age)
        assertEquals(false, cached.refreshFailed)

        later(1)
        assertEquals(Duration.ZERO, repository.available().age)
        assertEquals(2, requests.size)
    }

    @Test
    fun withoutNetworkGivesTheSavedForecastAndItsAge() {
        val fresh = repository().available()
        online = false
        later(120)

        // A new repository, as after closing the app.
        val saved = repository().available()

        assertEquals(fresh.forecast, saved.forecast)
        assertEquals(Duration.ofHours(2), saved.age)
        assertEquals(true, saved.refreshFailed)
    }

    @Test
    fun theSavedResponseAlsoServesTheNextDay() {
        val repository = repository()
        repository.available()
        online = false

        later(24 * 60)
        assertEquals(LocalDate.of(2026, 12, 25), repository.available().date)

        // Further than it reaches, the day it was fetched is all there is.
        later(5 * 24 * 60)
        val old = repository.available()
        assertEquals(LocalDate.of(2026, 12, 24), old.date)
        assertEquals(Duration.ofDays(6), old.age)
    }

    @Test
    fun withoutNetworkOrSavedForecastIsUnavailable() {
        online = false

        val result = runBlocking { repository().getForecast() }

        assertTrue(result is ForecastResult.Unavailable)
        assertEquals(City.DEFAULT, result.city)
        assertThrows(IOException::class.java) { runBlocking { repository().getTodayForecast() } }
    }

    @Test
    fun serverErrorsAndStrangeBodiesDoNotReplaceTheSavedForecast() {
        val repository = repository()
        val fresh = repository.available()
        later(31)

        status = HttpStatusCode.InternalServerError
        assertEquals(fresh.forecast, repository.available().forecast)

        status = HttpStatusCode.OK
        body = """{"error":true,"reason":"Something else"}"""
        val kept = repository.available()
        assertEquals(fresh.forecast, kept.forecast)
        assertEquals(true, kept.refreshFailed)
    }

    @Test
    fun searchesCitiesInSpanish() {
        body = OpenMeteoSamples.madridSearch

        val cities = runBlocking { repository().searchCities("  Madrid ") }.getOrThrow()

        val url = requests.single().url
        assertEquals("geocoding-api.open-meteo.com", url.host)
        assertEquals("Madrid", url.parameters["name"])
        assertEquals("es", url.parameters["language"])
        assertEquals(10, cities.size)
        val first = cities.first()
        assertEquals(City.DEFAULT.id, first.id)
        assertEquals("Madrid", first.name)
        assertEquals("Europe/Madrid", first.timezone)
        assertEquals("España", first.country)
    }

    @Test
    fun searchHandlesNoMatchesShortQueriesAndFailures() {
        val repository = repository()
        body = """{"generationtime_ms":0.5}"""
        assertEquals(emptyList<City>(), runBlocking { repository.searchCities("Xyzzy") }.getOrThrow())

        assertEquals(emptyList<City>(), runBlocking { repository.searchCities(" a ") }.getOrThrow())
        assertEquals(1, requests.size)

        online = false
        assertTrue(runBlocking { repository.searchCities("Madrid") }.isFailure)
    }

    @Test
    fun anotherCityNeverShowsTheForecastOfTheFirst() {
        val repository = repository()
        repository.available()
        val other = City(1, "Elsewhere", 1.0, 2.0)

        runBlocking { repository.selectCity(other) }
        online = false
        val result = runBlocking { repository.getForecast() }

        assertTrue(result is ForecastResult.Unavailable)
        assertEquals(other, result.city)
        assertEquals("auto", requests.last().url.parameters["timezone"])
    }

    @Test
    fun theChosenCityIsKeptInAFile() = runBlocking {
        val file = File(folder.root, "weather.preferences_pb")
        val city = City(2, "Cabo Lume", 43.0, -9.0, "Europe/Madrid", "España", "Galicia")

        val job = Job()
        repository(PreferenceDataStoreFactory.create(scope = CoroutineScope(job)) { file }).selectCity(city)
        job.cancelAndJoin()

        val reopened = Job()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(reopened)) { file }
        assertEquals(city, repository(store).selectedCity.first())
        reopened.cancelAndJoin()
    }

    @Test
    fun favouritesKeepTheirOrderAndAreNotRepeated() = runBlocking {
        val repository = repository()
        val other = City(1, "Elsewhere", 1.0, 2.0)
        assertEquals(emptyList<City>(), repository.favourites.first())

        repository.setFavourite(other, true)
        repository.setFavourite(City.DEFAULT, true)
        repository.setFavourite(other, true)
        // A new repository, as after closing the app.
        assertEquals(listOf(other, City.DEFAULT), repository().favourites.first())

        repository.setFavourite(other, false)
        assertEquals(listOf(City.DEFAULT), repository.favourites.first())
    }

    @Test
    fun asksForTheWeatherOfAllTheFavouritesAtOnce() {
        val other = City(1, "Elsewhere", 1.0, -2.0)
        body = """[{"current":{"temperature_2m":4.9,"weather_code":0,"is_day":0}},
            {"current":{"temperature_2m":-3.2,"weather_code":71,"is_day":1}}]"""
        val weather = runBlocking { repository().currentWeather(listOf(City.DEFAULT, other)) }.getOrThrow()

        assertEquals("40.4165,1.0", requests.single().url.parameters["latitude"])
        assertEquals("-3.70256,-2.0", requests.single().url.parameters["longitude"])
        assertEquals(CurrentWeather(4.9, WeatherCondition.CLEAR, isDay = false), weather[City.DEFAULT.id])
        assertEquals(CurrentWeather(-3.2, WeatherCondition.SNOW, isDay = true), weather[1L])

        // For only one place the server does not send a list.
        body = """{"current":{"temperature_2m":4.9,"weather_code":0,"is_day":0}}"""
        assertEquals(1, runBlocking { repository().currentWeather(listOf(other)) }.getOrThrow().size)
        online = false
        assertTrue(runBlocking { repository().currentWeather(listOf(other)) }.isFailure)
    }

    @Test
    fun settingsSurviveUnknownOptions() = runBlocking {
        val settings = StoredSettings(store)
        assertEquals(Settings(), settings.settings.first())
        val changed = Settings(wind = WindUnit.KNOTS, clock24h = false)
        settings.save(changed)
        assertEquals(changed, StoredSettings(store).settings.first())

        store.edit { it[stringPreferencesKey("settings")] = """{"wind":"BEAUFORT","haptics":false,"other":1}""" }
        assertEquals(Settings(haptics = false), settings.settings.first())
    }

    @Test
    fun startsWithTheUnitsOfTheCountry() = runBlocking {
        val american = StoredSettings(store) { defaultSettings("US", clock24h = false) }
        assertEquals(Settings(TemperatureUnit.FAHRENHEIT, WindUnit.MPH, clock24h = false), american.settings.first())
        assertEquals(Settings(wind = WindUnit.MPH), defaultSettings("GB", clock24h = true))
        assertEquals(Settings(), defaultSettings("ES", clock24h = true))

        // What the user has saved wins.
        american.save(Settings())
        assertEquals(Settings(), american.settings.first())
    }

    /** DataStore without a file: on Windows the JVM cannot replace one that already exists. */
    private class MemoryStore : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(data.value).also { data.value = it }
    }
}
