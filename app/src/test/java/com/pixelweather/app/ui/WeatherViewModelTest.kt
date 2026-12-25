package com.pixelweather.app.ui

import com.pixelweather.app.data.City
import com.pixelweather.app.data.CityWeatherRepository
import com.pixelweather.app.data.FakeDay
import com.pixelweather.app.data.FakeWeatherRepository
import com.pixelweather.app.data.ForecastResult
import com.pixelweather.app.data.LocationResult
import com.pixelweather.app.data.LocationSource
import com.pixelweather.app.data.Settings
import com.pixelweather.app.data.SettingsRepository
import com.pixelweather.app.data.TemperatureUnit
import com.pixelweather.app.model.CurrentWeather
import com.pixelweather.app.model.DatedForecast
import com.pixelweather.app.model.DayForecast
import com.pixelweather.app.model.WeatherCondition
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private var now = Instant.parse("2026-12-24T11:20:00Z")
    private val clock = object : Clock() {
        override fun instant() = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId) = this
    }
    private val repository = ControlledRepository()
    private val settings = MemorySettings()
    private var located: LocationResult = LocationResult.Failed
    private val locationSource = object : LocationSource {
        override suspend fun locate() = located
    }
    private val viewModel by lazy { WeatherViewModel(repository, settings, locationSource, clock) }

    private val state get() = viewModel.state.value
    private val content get() = state.content

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** Hides the app at the end: runTest waits until nothing is scheduled, and the refresh never ends. */
    private fun test(body: TestScope.() -> Unit) = runTest(dispatcher) {
        try {
            body()
        } finally {
            viewModel.onHidden()
        }
    }

    private fun TestScope.open(result: ForecastResult = available(City.DEFAULT)) {
        viewModel.onShown()
        runCurrent()
        repository.forecasts.last().complete(result)
        runCurrent()
    }

    @Test
    fun loadsTheSavedCityAtItsCurrentHour() = test {
        assertEquals(WeatherContent.Loading(null), content)

        viewModel.onShown()
        runCurrent()
        assertEquals(WeatherContent.Loading(City.DEFAULT), content)
        assertEquals("the hour is known before the forecast", 12, state.selectedHour)

        repository.forecasts.single().complete(available(City.DEFAULT))
        runCurrent()
        assertEquals(WeatherContent.Ready(City.DEFAULT, days(LocalDate.of(2026, 12, 24)), saved = null), content)
        assertEquals(12f, state.position)
    }

    @Test
    fun errorsSayIfThereIsNoNetworkAndCanBeRetried() = test {
        open(ForecastResult.Unavailable(City.DEFAULT, IOException()))
        assertEquals(WeatherContent.Failed(City.DEFAULT, offline = true), content)

        viewModel.onRetry()
        assertEquals(WeatherContent.Loading(City.DEFAULT), content)
        runCurrent()
        repository.forecasts.last().complete(ForecastResult.Unavailable(City.DEFAULT, IllegalStateException()))
        runCurrent()
        assertEquals(WeatherContent.Failed(City.DEFAULT, offline = false), content)

        viewModel.onRetry()
        runCurrent()
        repository.forecasts.last().complete(available(City.DEFAULT))
        runCurrent()
        assertTrue(content is WeatherContent.Ready)
        assertEquals(3, repository.forecasts.size)
    }

    @Test
    fun savedDataCarriesItsAge() = test {
        open(available(City.DEFAULT, age = Duration.ofHours(2), refreshFailed = true))

        val saved = (content as WeatherContent.Ready).saved
        assertEquals(SavedData(Duration.ofHours(2), pastDate = null, refreshFailed = true), saved)
    }

    @Test
    fun savedDataOfAnotherDaySaysWhich() = test {
        val date = LocalDate.of(2026, 12, 20)
        open(available(City.DEFAULT, Duration.ofDays(4), refreshFailed = true, date = date))

        assertEquals(date, (content as WeatherContent.Ready).saved?.pastDate)
    }

    @Test
    fun aFailedRefreshKeepsTheForecastOnScreen() = test {
        open()
        viewModel.onHidden()
        now += Duration.ofHours(1)
        viewModel.onShown()
        runCurrent()
        assertTrue("no loading over a forecast", content is WeatherContent.Ready)

        repository.forecasts.last().complete(ForecastResult.Unavailable(City.DEFAULT, IOException()))
        runCurrent()
        val ready = content as WeatherContent.Ready
        assertEquals(SavedData(Duration.ofHours(1), null, refreshFailed = true), ready.saved)
    }

    @Test
    fun comingBackRefreshesAndGoesToTheCurrentHour() = test {
        open()
        viewModel.onScrub(3f)
        viewModel.onScrubEnd()

        // A rotation shows the screen again without hiding the app.
        viewModel.onShown()
        runCurrent()
        assertEquals(3, state.selectedHour)
        assertEquals(1, repository.forecasts.size)

        viewModel.onHidden()
        now += Duration.ofHours(2)
        viewModel.onShown()
        assertEquals(14, state.selectedHour)
        runCurrent()
        assertEquals(2, repository.forecasts.size)
    }

    @Test
    fun whileOnScreenTheAgeAndTheForecastAreKeptUpToDate() = test {
        open()
        now += Duration.ofMinutes(1)
        advanceTimeBy(MINUTE)
        assertEquals("asks once a minute", 2, repository.forecasts.size)
        repository.forecasts.last().complete(available(City.DEFAULT, age = Duration.ofMinutes(1)))
        runCurrent()
        assertEquals(Duration.ofMinutes(1), (content as WeatherContent.Ready).saved?.age)

        // From 12:21 to 14:00 in Madrid the cursor moves on, unless the user has put it somewhere.
        now += Duration.ofMinutes(99)
        advanceTimeBy(MINUTE)
        repository.forecasts.last().complete(available(City.DEFAULT))
        runCurrent()
        assertNull("downloaded again", (content as WeatherContent.Ready).saved)
        assertEquals(14, state.selectedHour)

        viewModel.onScrub(3f)
        viewModel.onScrubEnd()
        advanceTimeBy(MINUTE)
        repository.forecasts.last().complete(available(City.DEFAULT))
        runCurrent()
        assertEquals(3, state.selectedHour)
    }

    @Test
    fun aSlowRefreshIsNotStartedAgain() = test {
        open()
        advanceTimeBy(5 * MINUTE)
        assertEquals(2, repository.forecasts.size)
    }

    @Test
    fun inTheBackgroundNothingIsRefreshed() = test {
        open()
        viewModel.onHidden()
        now += Duration.ofHours(3)
        advanceTimeBy(180 * MINUTE)
        assertEquals(1, repository.forecasts.size)

        viewModel.onShown()
        runCurrent()
        assertEquals(2, repository.forecasts.size)
    }

    @Test
    fun aFailedCityComesBackByItself() = test {
        open(ForecastResult.Unavailable(City.DEFAULT, IOException()))
        advanceTimeBy(MINUTE)
        assertTrue("the error stays until there is an answer", content is WeatherContent.Failed)
        repository.forecasts.last().complete(available(City.DEFAULT))
        runCurrent()
        assertTrue(content is WeatherContent.Ready)
    }

    @Test
    fun anAnswerDoesNotMoveTheCursorFromTheFinger() = test {
        open()
        viewModel.onHidden()
        viewModel.onShown()
        runCurrent()

        viewModel.onScrub(5.3f)
        repository.forecasts.last().complete(available(City.DEFAULT))
        runCurrent()
        assertEquals(5.3f, state.position)

        // Nor does coming back with the finger down.
        viewModel.onHidden()
        viewModel.onShown()
        runCurrent()
        repository.forecasts.last().complete(available(City.DEFAULT))
        runCurrent()
        assertEquals(5.3f, state.position)
    }

    @Test
    fun changingCityLoadsItAtItsOwnHour() = test {
        open()
        viewModel.onScrub(3f)
        viewModel.onScrubEnd()

        viewModel.onCityChosen(TOKYO)
        assertEquals(WeatherContent.Loading(TOKYO), content)
        assertEquals(20, state.selectedHour)
        runCurrent()
        assertEquals(TOKYO, repository.selectedCity.value)

        repository.forecasts.last().complete(available(TOKYO))
        runCurrent()
        assertEquals(TOKYO, content.city)
        assertEquals(20, state.selectedHour)
    }

    @Test
    fun aCityWithoutZoneTakesTheOneOfTheForecast() = test {
        open()
        val city = TOKYO.copy(timezone = null)
        viewModel.onCityChosen(city)
        runCurrent()
        repository.forecasts.last().complete(available(city, zone = ZoneId.of("Asia/Tokyo")))
        runCurrent()
        assertEquals(20, state.selectedHour)
    }

    @Test
    fun aLateForecastOfThePreviousCityIsDropped() = test {
        open()
        viewModel.onCityChosen(TOKYO)
        runCurrent()
        viewModel.onCityChosen(LIMA)
        runCurrent()
        val (tokyo, lima) = repository.forecasts.takeLast(2)

        lima.complete(available(LIMA))
        runCurrent()
        tokyo.complete(available(TOKYO))
        runCurrent()

        assertEquals(LIMA, content.city)
        assertEquals(LIMA, repository.selectedCity.value)
        assertEquals(6, state.selectedHour)
    }

    @Test
    fun aLateErrorOfThePreviousCityIsDropped() = test {
        viewModel.onShown()
        runCurrent()
        viewModel.onCityChosen(LIMA)
        runCurrent()

        repository.forecasts.first().complete(ForecastResult.Unavailable(City.DEFAULT, IOException()))
        runCurrent()
        assertEquals(WeatherContent.Loading(LIMA), content)
    }

    @Test
    fun searchWaitsForAPauseInTheTyping() = test {
        viewModel.onSearchTextChanged("T")
        assertEquals(SearchState.Idle, viewModel.search.value)
        viewModel.onSearchTextChanged("To")
        advanceTimeBy(200)
        viewModel.onSearchTextChanged("Tok")
        assertEquals(SearchState.Searching, viewModel.search.value)
        advanceTimeBy(351)

        assertEquals(listOf("Tok"), repository.searches.keys.toList())
        repository.searches.getValue("Tok").complete(Result.success(listOf(TOKYO)))
        runCurrent()
        assertEquals(SearchState.Found(listOf(TOKYO)), viewModel.search.value)
    }

    @Test
    fun aLateSearchDoesNotReplaceTheLastOne() = test {
        viewModel.onSearchTextChanged("Tokio")
        advanceTimeBy(351)
        viewModel.onSearchTextChanged("Lima")
        advanceTimeBy(351)

        repository.searches.getValue("Lima").complete(Result.success(listOf(LIMA)))
        runCurrent()
        repository.searches.getValue("Tokio").complete(Result.success(listOf(TOKYO)))
        runCurrent()
        assertEquals(SearchState.Found(listOf(LIMA)), viewModel.search.value)
    }

    @Test
    fun searchTellsNoMatchesFromNoNetwork() = test {
        viewModel.onSearchTextChanged("Xyzzy")
        advanceTimeBy(351)
        repository.searches.getValue("Xyzzy").complete(Result.success(emptyList()))
        runCurrent()
        assertEquals(SearchState.NoMatches, viewModel.search.value)

        viewModel.onSearchTextChanged("Lima")
        advanceTimeBy(351)
        repository.searches.getValue("Lima").complete(Result.failure(IOException()))
        runCurrent()
        assertEquals(SearchState.Failed(offline = true), viewModel.search.value)

        viewModel.onSearchRetry()
        runCurrent()
        repository.searches.getValue("Lima").complete(Result.success(listOf(LIMA)))
        runCurrent()
        assertEquals(SearchState.Found(listOf(LIMA)), viewModel.search.value)

        viewModel.onSearchClosed()
        assertEquals(SearchState.Idle, viewModel.search.value)
    }

    @Test
    fun aJustDownloadedForecastHasNoNotice() = test {
        open()
        assertNull((content as WeatherContent.Ready).saved)
    }

    @Test
    fun theCurrentTimeOfTheCityIsShownOnItsHour() = test {
        open()
        assertEquals(LocalTime.of(12, 20), state.currentTime)
        now += Duration.ofMinutes(1)
        advanceTimeBy(MINUTE)
        assertEquals("moves on without waiting for the answer", LocalTime.of(12, 21), state.currentTime)

        viewModel.onScrub(3f)
        viewModel.onScrubEnd()
        assertNull(state.currentTime)

        viewModel.onCityChosen(TOKYO)
        assertNull("no forecast yet", state.currentTime)
        runCurrent()
        repository.forecasts.last().complete(available(TOKYO))
        runCurrent()
        assertEquals(LocalTime.of(20, 21), state.currentTime)
    }

    @Test
    fun playingGoesThroughEveryHourAndComesBackToTheCurrentOne() = test {
        open()
        viewModel.onPlay()
        val hours = mutableListOf(state.selectedHour)
        while (state.playing) {
            advanceTimeBy(50)
            runCurrent()
            if (state.playing && state.selectedHour != hours.last()) hours += state.selectedHour
        }
        assertEquals((0..23).toList(), hours)
        assertEquals(12f, state.position)

        // It still follows the clock.
        now = now.plus(Duration.ofHours(1))
        advanceTimeBy(60_001)
        assertEquals(13f, state.position)
    }

    @Test
    fun playingEndsWhereTheUserStopsItOrTouches() = test {
        open()
        viewModel.onPlay()
        advanceTimeBy(3_300)
        viewModel.onPlay()
        assertEquals(false, state.playing)
        assertEquals(5f, state.position)

        viewModel.onPlay()
        advanceTimeBy(1_000)
        viewModel.onScrub(20.4f)
        viewModel.onScrubEnd()
        advanceTimeBy(5_000)
        assertEquals(false, state.playing)
        assertEquals(20f, state.position)

        viewModel.onPlay()
        advanceTimeBy(1_000)
        viewModel.onDaySelected(2)
        advanceTimeBy(5_000)
        assertEquals("the hour chosen before stays", 20f, state.position)

        viewModel.onPlay()
        advanceTimeBy(1_000)
        viewModel.onHidden()
        assertEquals(false, state.playing)
    }

    @Test
    fun withoutAForecastThereIsNothingToPlay() = test {
        open(ForecastResult.Unavailable(City.DEFAULT, IOException()))
        viewModel.onPlay()
        assertEquals(false, state.playing)
    }

    @Test
    fun anOldForecastHasNoCurrentTime() = test {
        open(available(City.DEFAULT, Duration.ofDays(4), refreshFailed = true, date = LocalDate.of(2026, 12, 20)))
        assertNull(state.currentTime)
    }

    @Test
    fun goingBackToTheCurrentHourFollowsTheClockAgain() = test {
        open()
        viewModel.onScrub(3f)
        viewModel.onScrubEnd()
        viewModel.onScrub(12.2f)
        viewModel.onScrubEnd()
        now += Duration.ofHours(1)
        advanceTimeBy(MINUTE)
        assertEquals(13, state.selectedHour)
    }

    @Test
    fun theFavouritesOnScreenHaveTheirWeather() = test {
        viewModel.onFavouriteChanged(TOKYO, true)
        runCurrent()
        assertEquals(listOf(TOKYO), viewModel.favourites.value)
        assertTrue(viewModel.favouriteWeather.value.isEmpty())

        viewModel.onFavouritesShown()
        runCurrent()
        assertEquals(setOf(TOKYO.id), viewModel.favouriteWeather.value.keys)
        viewModel.onFavouriteChanged(LIMA, true)
        runCurrent()
        assertEquals(setOf(TOKYO.id, LIMA.id), viewModel.favouriteWeather.value.keys)

        viewModel.onFavouritesHidden()
        assertTrue(viewModel.favouriteWeather.value.isEmpty())
        viewModel.onFavouriteChanged(TOKYO, false)
        runCurrent()
        assertEquals(listOf(LIMA), viewModel.favourites.value)
    }

    @Test
    fun anotherDayOpensInTheAfternoonAndTodayAtTheCurrentHour() = test {
        open()
        viewModel.onDaySelected(2)
        assertEquals(LocalDate.of(2026, 12, 26), (content as WeatherContent.Ready).date)
        assertEquals(14, state.selectedHour)
        assertNull("it is not now there", state.currentTime)

        // The clock does not move the cursor of another day.
        now += Duration.ofMinutes(1)
        advanceTimeBy(MINUTE)
        repository.forecasts.last().complete(available(City.DEFAULT))
        runCurrent()
        assertEquals(LocalDate.of(2026, 12, 26), (content as WeatherContent.Ready).date)
        assertEquals(14, state.selectedHour)

        viewModel.onDaySelected(0)
        assertEquals(LocalTime.of(12, 21), state.currentTime)
    }

    @Test
    fun aChosenHourStaysToCompareDays() = test {
        open()
        viewModel.onScrub(8f)
        viewModel.onScrubEnd()
        for (day in listOf(1, 5, 0)) {
            viewModel.onDaySelected(day)
            assertEquals(8, state.selectedHour)
        }
        // The hour of now, but on another day, is not now.
        viewModel.onDaySelected(1)
        viewModel.onScrub(12f)
        viewModel.onScrubEnd()
        now += Duration.ofHours(2)
        advanceTimeBy(MINUTE)
        assertEquals(12, state.selectedHour)
    }

    @Test
    fun theChosenDayOutlivesMidnightButNotLeavingTheApp() = test {
        open()
        viewModel.onDaySelected(3)
        now += Duration.ofDays(1)
        advanceTimeBy(MINUTE)
        repository.forecasts.last().complete(available(City.DEFAULT))
        runCurrent()
        val ready = content as WeatherContent.Ready
        assertEquals(2, ready.selected)
        assertEquals(LocalDate.of(2026, 12, 27), ready.date)

        viewModel.onHidden()
        viewModel.onShown()
        assertEquals(0, (content as WeatherContent.Ready).selected)
        assertEquals(12, state.selectedHour)
    }

    @Test
    fun theLocationBecomesTheCity() = test {
        open()
        viewModel.onLocationRequested(allowed = false)
        assertEquals(LocationState.DENIED, viewModel.location.value)

        located = LocationResult.Disabled
        viewModel.onLocationRequested(allowed = true)
        assertEquals(LocationState.LOCATING, viewModel.location.value)
        runCurrent()
        assertEquals(LocationState.DISABLED, viewModel.location.value)
        assertEquals(City.DEFAULT, content.city)

        val here = LIMA.copy(id = -5, timezone = null)
        located = LocationResult.Found(here)
        viewModel.onLocationRequested(allowed = true)
        runCurrent()
        assertEquals(LocationState.FOUND, viewModel.location.value)
        repository.forecasts.last().complete(available(here, zone = ZoneId.of("America/Lima")))
        runCurrent()
        assertEquals(here, content.city)

        // Saved with the zone of its forecast, to show its time in the list.
        viewModel.onFavouriteChanged(here, true)
        runCurrent()
        assertEquals(LIMA.copy(id = -5), viewModel.favourites.value.single())
        viewModel.onFavouritesHidden()
        assertEquals(LocationState.IDLE, viewModel.location.value)
    }

    @Test
    fun settingsAreSaved() = test {
        val changed = Settings(temperature = TemperatureUnit.FAHRENHEIT, animations = false)
        viewModel.onSettingsChanged(changed)
        runCurrent()
        assertEquals(changed, viewModel.settings.value)
    }

    private class MemorySettings : SettingsRepository {
        override val settings = MutableStateFlow(Settings())
        override suspend fun save(settings: Settings) {
            this.settings.value = settings
        }
    }

    private fun days(first: LocalDate) = List(16) { DatedForecast(first.plusDays(it.toLong()), forecast()) }

    private fun forecast(): DayForecast = runBlocking { FakeWeatherRepository(FakeDay.STORM).getTodayForecast() }

    private fun available(
        city: City,
        age: Duration = Duration.ZERO,
        refreshFailed: Boolean = false,
        zone: ZoneId = ZoneId.of(city.timezone),
        date: LocalDate = now.atZone(zone).toLocalDate(),
    ) = ForecastResult.Available(city, days(date), zone, now - age, age, refreshFailed)

    /** The test decides when each answer arrives. Like a slow server, it ignores cancellation. */
    private class ControlledRepository : CityWeatherRepository {
        override val selectedCity = MutableStateFlow(City.DEFAULT)
        val forecasts = mutableListOf<CompletableDeferred<ForecastResult>>()
        val searches = linkedMapOf<String, CompletableDeferred<Result<List<City>>>>()

        override val favourites = MutableStateFlow(emptyList<City>())

        override suspend fun setFavourite(city: City, favourite: Boolean) {
            favourites.value = if (favourite) favourites.value + city else favourites.value - city
        }

        override suspend fun currentWeather(cities: List<City>): Result<Map<Long, CurrentWeather>> =
            Result.success(cities.associate { it.id to CurrentWeather(8.0, WeatherCondition.CLEAR, true) })

        override suspend fun searchCities(query: String): Result<List<City>> {
            val answer = CompletableDeferred<Result<List<City>>>().also { searches[query] = it }
            return withContext(NonCancellable) { answer.await() }
        }

        override suspend fun selectCity(city: City) {
            selectedCity.value = city
        }

        override suspend fun getForecast(): ForecastResult {
            val answer = CompletableDeferred<ForecastResult>().also { forecasts += it }
            return withContext(NonCancellable) { answer.await() }
        }

        override suspend fun getTodayForecast(): DayForecast = error("The app must ask for getForecast")
    }

    private companion object {
        /** A little over the pause between refreshes. */
        const val MINUTE = 60_001L
        val TOKYO = City(1850147, "Tokio", 35.6895, 139.69171, "Asia/Tokyo", "Japón", "Tokio")
        val LIMA = City(3936456, "Lima", -12.04318, -77.02824, "America/Lima", "Perú", "Lima")
    }
}
