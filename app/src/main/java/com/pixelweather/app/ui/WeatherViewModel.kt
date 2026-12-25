package com.pixelweather.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pixelweather.app.data.City
import com.pixelweather.app.data.CityWeatherRepository
import com.pixelweather.app.data.DeviceLocation
import com.pixelweather.app.data.ForecastResult
import com.pixelweather.app.data.LocationResult
import com.pixelweather.app.data.LocationSource
import com.pixelweather.app.data.OpenMeteoWeatherRepository
import com.pixelweather.app.data.Settings
import com.pixelweather.app.data.SettingsRepository
import com.pixelweather.app.data.StoredSettings
import com.pixelweather.app.model.CurrentWeather
import com.pixelweather.app.model.DatedForecast
import com.pixelweather.app.model.DayForecast
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Clock
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.roundToInt

data class WeatherUiState(
    val content: WeatherContent = WeatherContent.Loading(null),
    /** Cursor position in hours. Fractional only while the finger is down or the day is playing. */
    val position: Float = 0f,
    /** The cursor is going through the whole day by itself. */
    val playing: Boolean = false,
    /** Updated every minute while the app is on screen. */
    val now: Instant = Instant.EPOCH,
    /** Null until the time zone of the city is known. */
    val zone: ZoneId? = null,
) {
    val selectedHour: Int get() = position.roundToInt()

    /** Time in the city, only if the cursor is on the current hour of a forecast of today. */
    val currentTime: LocalTime?
        get() {
            val isToday = (content as? WeatherContent.Ready)?.let { it.selected == 0 && it.saved?.pastDate == null } ?: false
            return zone?.let { now.atZone(it).toLocalTime() }?.takeIf { isToday && it.hour == selectedHour }
        }
}

sealed interface WeatherContent {
    /** Null only until the saved city is read. */
    val city: City?

    data class Loading(override val city: City?) : WeatherContent

    data class Ready(
        override val city: City,
        /** The first is today, or the day in [saved]. */
        val days: List<DatedForecast>,
        /** Null if the forecast has just been downloaded. */
        val saved: SavedData?,
        /** Position in [days] of the one on the card. */
        val selected: Int = 0,
    ) : WeatherContent {
        val forecast: DayForecast get() = days[selected].forecast
        val date: LocalDate get() = days[selected].date
    }

    data class Failed(override val city: City, val offline: Boolean) : WeatherContent
}

/** How old a saved forecast is. */
data class SavedData(
    val age: Duration,
    /** Day of the forecast, only if it is not today in the city. */
    val pastDate: LocalDate?,
    val refreshFailed: Boolean,
)

sealed interface SearchState {
    /** Not enough letters yet. */
    data object Idle : SearchState
    data object Searching : SearchState
    data class Found(val cities: List<City>) : SearchState
    data object NoMatches : SearchState
    data class Failed(val offline: Boolean) : SearchState
}

/** Search of the place where the phone is. */
enum class LocationState { IDLE, LOCATING, FOUND, DENIED, DISABLED, FAILED }

class WeatherViewModel(
    private val repository: CityWeatherRepository,
    private val settingsRepository: SettingsRepository,
    private val locationSource: LocationSource,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherUiState(position = hourIn(clock.zone), now = clock.instant()))
    val state: StateFlow<WeatherUiState> = _state.asStateFlow()

    private val _search = MutableStateFlow<SearchState>(SearchState.Idle)
    val search: StateFlow<SearchState> = _search.asStateFlow()

    val settings: StateFlow<Settings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    val favourites: StateFlow<List<City>> =
        repository.favourites.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** By city id. Empty while it loads and without network. */
    private val _favouriteWeather = MutableStateFlow<Map<Long, CurrentWeather>>(emptyMap())
    val favouriteWeather: StateFlow<Map<Long, CurrentWeather>> = _favouriteWeather.asStateFlow()

    private val _location = MutableStateFlow(LocationState.IDLE)
    val location: StateFlow<LocationState> = _location.asStateFlow()

    private var favouritesJob: Job? = null
    private var locationJob: Job? = null

    private var available: ForecastResult.Available? = null
    private var loadJob: Job? = null
    private var refreshJob: Job? = null
    private var searchJob: Job? = null
    private var searchedName = ""

    private var playJob: Job? = null

    private var visible = false
    private var scrubbing = false

    /** The cursor goes to the current hour until the user moves it. */
    private var followsClock = true

    /** Position of the cursor and [followsClock], to go back to them. */
    private var beforePlaying = 0f to true

    /** The app is on screen, for the first time or again. */
    fun onShown() {
        if (visible) return
        visible = true
        if (!scrubbing) {
            followsClock = true
            updateReady { it.copy(selected = 0) }
        }
        available?.let { placeCursor(it.zone) }
        refreshJob = viewModelScope.launch {
            while (isActive) {
                _state.value.zone?.let(::placeCursor)
                if (loadJob?.isActive != true) load()
                // On the minute, so that the time shown is not late.
                delay(REFRESH_MILLIS - Math.floorMod(clock.millis(), REFRESH_MILLIS))
            }
        }
    }

    /** The app left the screen. Do not call it when only the configuration changes. */
    fun onHidden() {
        visible = false
        refreshJob?.cancel()
        stopPlaying()
    }

    fun onRetry() {
        val content = _state.value.content as? WeatherContent.Failed ?: return
        _state.update { it.copy(content = WeatherContent.Loading(content.city)) }
        load()
    }

    fun onCityChosen(city: City) {
        onSearchClosed()
        // A failed city is tried again.
        val content = _state.value.content
        if (content.city == city && content !is WeatherContent.Failed) return
        available = null
        stopPlaying()
        followsClock = true
        _state.update { it.copy(content = WeatherContent.Loading(city), zone = null) }
        city.zone()?.let(::placeCursor)
        load(chosen = city)
    }

    /**
     * Shows another day of the forecast. Today goes to the current hour and other days to the early
     * afternoon, unless the user has chosen an hour: then it stays, to compare the days.
     */
    fun onDaySelected(index: Int) {
        stopPlaying()
        updateReady { it.copy(selected = index.coerceIn(it.days.indices)) }
        if (!followsClock) return
        if (isOnFirstDay()) {
            _state.value.zone?.let(::placeCursor)
        } else {
            _state.update { it.copy(position = OTHER_DAY_HOUR) }
        }
    }

    private fun updateReady(change: (WeatherContent.Ready) -> WeatherContent.Ready) = _state.update { state ->
        val ready = state.content as? WeatherContent.Ready ?: return@update state
        state.copy(content = change(ready))
    }

    private fun isOnFirstDay() = ((_state.value.content as? WeatherContent.Ready)?.selected ?: 0) == 0

    fun onScrub(position: Float) {
        stopPlaying()
        scrubbing = true
        followsClock = false
        _state.update { it.copy(position = position.coerceIn(0f, HourTrack.LAST_HOUR)) }
    }

    /** Rests the cursor on the nearest hour. On the current one, it goes on with the clock. */
    fun onScrubEnd() {
        scrubbing = false
        _state.update { it.copy(position = it.selectedHour.toFloat()) }
        followsClock = isOnFirstDay() && _state.value.let { state -> state.zone?.let(::hourIn) == state.position }
    }

    /** Goes through the day on the card, from 0 to 23 h, and comes back. If it is playing, stops at that hour. */
    fun onPlay() {
        if (_state.value.playing) {
            stopPlaying(comeBack = false)
            onScrubEnd()
            return
        }
        if (_state.value.content !is WeatherContent.Ready) return
        beforePlaying = _state.value.position to followsClock
        followsClock = false
        _state.update { it.copy(position = 0f, playing = true) }
        playJob = viewModelScope.launch {
            while (_state.value.position < HourTrack.LAST_HOUR) {
                delay(PLAY_STEP_MILLIS)
                _state.update {
                    it.copy(position = (it.position + PLAY_STEP_MILLIS / PLAY_HOUR_MILLIS).coerceAtMost(HourTrack.LAST_HOUR))
                }
            }
            delay(PLAY_END_MILLIS)
            stopPlaying()
        }
    }

    /** Leaves the cursor where it was before, on the current hour if it was following the clock. */
    private fun stopPlaying(comeBack: Boolean = true) {
        if (!_state.value.playing) return
        val (position, followed) = beforePlaying
        _state.update { it.copy(playing = false, position = if (comeBack) position else it.position) }
        if (comeBack) {
            followsClock = followed
            _state.value.zone?.let(::placeCursor)
        }
        playJob?.cancel()
    }

    fun onSettingsChanged(settings: Settings) {
        viewModelScope.launch {
            try {
                settingsRepository.save(settings)
            } catch (_: IOException) {
                // Not saved: the screen goes on showing the previous ones.
            }
        }
    }

    fun onFavouriteChanged(city: City, favourite: Boolean) {
        viewModelScope.launch {
            try {
                // A place without a zone takes the one of its forecast, to know its time in the list.
                val zone = _state.value.takeIf { it.content.city?.id == city.id }?.zone
                repository.setFavourite(city.copy(timezone = city.timezone ?: zone?.id), favourite)
            } catch (_: IOException) {
                // Not saved: the star does not change.
            }
        }
    }

    /** The list of favourites is on screen: asks for the weather of each, also of those added later. */
    fun onFavouritesShown() {
        favouritesJob?.cancel()
        favouritesJob = viewModelScope.launch {
            repository.favourites.collectLatest { cities ->
                val weather = repository.currentWeather(cities)
                ensureActive()
                weather.onSuccess { _favouriteWeather.value = it }
            }
        }
    }

    /** The weather is dropped, or it would be shown as current when coming back. */
    fun onFavouritesHidden() {
        favouritesJob?.cancel()
        _favouriteWeather.value = emptyMap()
        locationJob?.cancel()
        _location.value = LocationState.IDLE
    }

    /** The user wants the weather where they are and has answered about the permission. */
    fun onLocationRequested(allowed: Boolean) {
        locationJob?.cancel()
        if (!allowed) {
            _location.value = LocationState.DENIED
            return
        }
        _location.value = LocationState.LOCATING
        locationJob = viewModelScope.launch {
            val result = locationSource.locate()
            ensureActive()
            _location.value = when (result) {
                is LocationResult.Found -> {
                    onCityChosen(result.city)
                    LocationState.FOUND
                }
                LocationResult.Disabled -> LocationState.DISABLED
                LocationResult.Failed -> LocationState.FAILED
            }
        }
    }

    /** Searches after a short pause. A new text cancels the search of the previous one. */
    fun onSearchTextChanged(text: String) {
        val name = text.trim()
        if (name == searchedName) return
        search(name, SEARCH_PAUSE_MILLIS)
    }

    fun onSearchRetry() = search(searchedName, pauseMillis = 0)

    fun onSearchClosed() = search("", pauseMillis = 0)

    private fun search(name: String, pauseMillis: Long) {
        searchJob?.cancel()
        searchedName = name
        if (name.length < MIN_SEARCH_LETTERS) {
            _search.value = SearchState.Idle
            return
        }
        _search.value = SearchState.Searching
        searchJob = viewModelScope.launch {
            delay(pauseMillis)
            val result = repository.searchCities(name)
            ensureActive()
            _search.value = result.fold(
                onSuccess = { if (it.isEmpty()) SearchState.NoMatches else SearchState.Found(it) },
                onFailure = { SearchState.Failed(offline = it is IOException) },
            )
        }
    }

    /** Only the last load counts: it cancels the one before, whose answer is dropped if it arrives. */
    private fun load(chosen: City? = null) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (chosen != null) {
                try {
                    repository.selectCity(chosen)
                } catch (_: IOException) {
                    // Not saved: the repository answers for the previous city, and that is what is shown.
                }
            } else if (_state.value.content.city == null) {
                val city = repository.selectedCity.first()
                _state.update { it.copy(content = WeatherContent.Loading(city)) }
                city.zone()?.let(::placeCursor)
            }
            val result = repository.getForecast()
            ensureActive()
            show(result)
        }
    }

    private fun show(result: ForecastResult) {
        val shown = when (result) {
            is ForecastResult.Available -> result
            // Better the forecast already on screen than an error.
            is ForecastResult.Unavailable -> available?.takeIf { it.city == result.city }?.let {
                it.copy(age = Duration.between(it.fetchedAt, clock.instant()), refreshFailed = true)
            }
        }
        available = shown
        if (shown == null) {
            val offline = (result as ForecastResult.Unavailable).cause is IOException
            _state.update { it.copy(content = WeatherContent.Failed(result.city, offline)) }
            return
        }
        // A refresh keeps the day on screen. Today is still today after midnight.
        val before = _state.value.content as? WeatherContent.Ready
        val selected = if (before == null || before.selected == 0 || before.city != shown.city) {
            0
        } else {
            shown.days.indexOfFirst { it.date == before.date }.coerceAtLeast(0)
        }
        _state.update {
            it.copy(content = WeatherContent.Ready(shown.city, shown.days, shown.savedData(), selected))
        }
        placeCursor(shown.zone)
    }

    private fun ForecastResult.Available.savedData(): SavedData? {
        val pastDate = date.takeIf { it != clock.instant().atZone(zone).toLocalDate() }
        if (!refreshFailed && pastDate == null && age < Duration.ofMinutes(1)) return null
        return SavedData(age, pastDate, refreshFailed)
    }

    private fun placeCursor(zone: ZoneId) {
        val follows = followsClock && isOnFirstDay()
        _state.update {
            it.copy(now = clock.instant(), zone = zone, position = if (follows) hourIn(zone) else it.position)
        }
    }

    private fun hourIn(zone: ZoneId): Float = clock.instant().atZone(zone).hour.toFloat()

    private fun City.zone(): ZoneId? = try {
        timezone?.let(ZoneId::of)
    } catch (_: DateTimeException) {
        null
    }

    companion object {
        private const val SEARCH_PAUSE_MILLIS = 350L

        /** While the app is on screen. The repository only downloads if its data has expired. */
        private const val REFRESH_MILLIS = 60_000L

        private const val PLAY_STEP_MILLIS = 33L

        /** A bit more than the change of palette, so that every hour is seen. */
        private const val PLAY_HOUR_MILLIS = 600f

        /** Rest on the last hour. */
        private const val PLAY_END_MILLIS = 900L

        /** About the warmest hour. */
        private const val OTHER_DAY_HOUR = 14f

        /** The server answers nothing below it. */
        private const val MIN_SEARCH_LETTERS = 2

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                WeatherViewModel(OpenMeteoWeatherRepository.get(app), StoredSettings.create(app), DeviceLocation(app))
            }
        }
    }
}
