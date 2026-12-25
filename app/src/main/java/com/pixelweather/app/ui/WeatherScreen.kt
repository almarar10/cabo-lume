package com.pixelweather.app.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pixelweather.app.R
import com.pixelweather.app.data.City
import com.pixelweather.app.data.Settings
import com.pixelweather.app.model.DayForecast
import com.pixelweather.app.model.Moon
import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.model.advice
import com.pixelweather.app.scene.CardBounds
import com.pixelweather.app.scene.CursorIcon
import com.pixelweather.app.scene.FULL_MOON
import com.pixelweather.app.scene.PuffinPose
import com.pixelweather.app.scene.SceneLook
import com.pixelweather.app.scene.ScenePalette
import com.pixelweather.app.scene.ScenePhase
import com.pixelweather.app.scene.TemperatureRenderer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

private const val DIGITS_TOP_ROW = 14
private const val HEADING_TOP_ROW = DIGITS_TOP_ROW - 3
private const val CORNER_CELLS = 12
private const val CHEVRON_WIDTH = 7

/** The play button goes on the dark dune of the left. */
private const val PLAY_LEFT = 2

/** Panel rows under the axis. */
private const val NOTICE_TOP_ROW = 64
private const val NOTICE_ROWS = 12
private const val STATS_TOP_ROW = 77
private const val STATS_ROWS = 24
private const val STATS_MARGIN = 7

/** For the backdrop shown without a forecast. */
private const val DEFAULT_SUNRISE = 7f
private const val DEFAULT_SUNSET = 19f
private const val TYPICAL_TEMPERATURE = 10
private const val MAX_FONT_SCALE = 1.3f

/** Above it, black system icons stand out more than white ones. */
private const val LIGHT_PAGE_LUMINANCE = 0.18f
private val PAGE_MARGIN = 12.dp
private val MAX_CARD_WIDTH = 560.dp

/** Room the toolbar needs to go beside the card. */
private val TOOLBAR_WIDTH = 140.dp

private enum class Screen { WEATHER, SEARCH, FAVOURITES, SETTINGS, DETAILS, DAYS }

/** With less scene than this, the days leave their place to it and go behind a button. */
private const val MIN_SCENE_ROWS = 190

@Composable
fun WeatherRoute(viewModel: WeatherViewModel = viewModel(factory = WeatherViewModel.Factory)) {
    val state = viewModel.state.collectAsStateWithLifecycle()
    // The position changes with every touch event. Only the hour may trigger recomposition.
    val content by remember { derivedStateOf { state.value.content } }
    val selectedHour by remember { derivedStateOf { state.value.selectedHour } }

    val activity = LocalActivity.current
    LifecycleStartEffect(viewModel) {
        viewModel.onShown()
        onStopOrDispose { if (activity?.isChangingConfigurations != true) viewModel.onHidden() }
    }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val language = stringResource(R.string.language)
    val formats = remember(settings, language) { Formats(settings, Locale.forLanguageTag(language)) }
    val favourites by viewModel.favourites.collectAsStateWithLifecycle()
    val currentTime by remember { derivedStateOf { state.value.currentTime } }
    val now by remember { derivedStateOf { state.value.now } }
    val zone by remember { derivedStateOf { state.value.zone } }
    val playing by remember { derivedStateOf { state.value.playing } }

    val look = content.lookAt(selectedHour)
    val palette = ScenePalette.of(look)
    var screen by rememberSaveable { mutableStateOf(Screen.WEATHER) }
    if (screen == Screen.SETTINGS) {
        SystemBarIcons(dark = false)
        SettingsScreen(settings, palette, viewModel::onSettingsChanged) { screen = Screen.WEATHER }
        return
    }
    // Restored after the system closed the app, the details wait for the forecast on the card.
    val ready = content as? WeatherContent.Ready
    val today = now.atZone(zone ?: ZoneOffset.UTC).toLocalDate()
    if (screen == Screen.DAYS && ready != null) {
        SystemBarIcons(dark = false)
        DaysScreen(
            content = ready,
            today = today,
            formats = formats,
            palette = palette,
            onSelected = {
                viewModel.onDaySelected(it)
                screen = Screen.WEATHER
            },
            onClose = { screen = Screen.WEATHER },
        )
        return
    }
    if (screen == Screen.DETAILS && ready != null) {
        SystemBarIcons(dark = false)
        DetailsScreen(
            city = ready.city,
            forecast = ready.forecast,
            selectedHour = selectedHour,
            date = ready.date,
            today = today,
            now = now,
            zone = zone,
            formats = formats,
            palette = palette,
            onClose = { screen = Screen.WEATHER },
        )
        return
    }
    if (screen == Screen.SEARCH || screen == Screen.FAVOURITES) {
        val search by viewModel.search.collectAsStateWithLifecycle()
        val weather by viewModel.favouriteWeather.collectAsStateWithLifecycle()
        LifecycleStartEffect(viewModel) {
            viewModel.onFavouritesShown()
            onStopOrDispose { viewModel.onFavouritesHidden() }
        }
        val location by viewModel.location.collectAsStateWithLifecycle()
        LaunchedEffect(location) { if (location == LocationState.FOUND) screen = Screen.WEATHER }
        val close = {
            screen = Screen.WEATHER
            viewModel.onSearchClosed()
        }
        SystemBarIcons(dark = false)
        CitySearch(
            state = search,
            palette = palette,
            favourites = favourites,
            weather = weather,
            now = now,
            formats = formats,
            startsTyping = screen == Screen.SEARCH,
            location = location,
            onLocationRequested = viewModel::onLocationRequested,
            onFavouriteChanged = viewModel::onFavouriteChanged,
            onTextChanged = viewModel::onSearchTextChanged,
            onRetry = viewModel::onSearchRetry,
            onChosen = {
                screen = Screen.WEATHER
                viewModel.onCityChosen(it)
            },
            onClose = close,
        )
        return
    }

    CappedFontScale {
        WeatherScreen(
            content = content,
            look = look,
            selectedHour = selectedHour,
            position = remember { { state.value.position } },
            onScrub = viewModel::onScrub,
            onScrubEnd = viewModel::onScrubEnd,
            onRetry = viewModel::onRetry,
            onCityClick = { screen = Screen.SEARCH },
            settings = settings,
            formats = formats,
            currentTime = currentTime,
            favourite = favourites.any { it.id == content.city?.id },
            onFavouriteChanged = viewModel::onFavouriteChanged,
            onOpen = { screen = it },
            today = today,
            onDaySelected = viewModel::onDaySelected,
            advice = ready?.let {
                adviceText(it, now.atZone(zone ?: ZoneOffset.UTC).toLocalDateTime(), isOnNow = currentTime != null, formats)
            },
            playing = playing,
            onPlay = viewModel::onPlay,
        )
    }
}

/** For the day on the card. A forecast of a past day has no use. */
@Composable
private fun adviceText(content: WeatherContent.Ready, now: LocalDateTime, isOnNow: Boolean, formats: Formats): String? {
    val today = now.toLocalDate()
    if (content.date < today) return null
    val hour = now.hour.takeIf { content.date == today }
    val advice = remember(content.forecast, hour) { content.forecast.advice(hour) }
    val resources = LocalResources.current
    return adviceText(if (isOnNow) advice else advice.fromAnotherHour(hour), formats, resources::getString)
}

/** Without a forecast the scene is a clear sky at the current hour, as a backdrop. */
private fun WeatherContent.lookAt(hour: Int): SceneLook {
    if (this is WeatherContent.Ready) return SceneLook.of(forecast, hour)
    val phase = ScenePhase.of(hour.toFloat(), DEFAULT_SUNRISE, DEFAULT_SUNSET)
    return SceneLook(phase, WeatherCondition.CLEAR, PuffinPose.of(phase, WeatherCondition.CLEAR, isCold = false))
}

private val DayForecast?.sunrise: Float get() = this?.sunriseHour ?: DEFAULT_SUNRISE
private val DayForecast?.sunset: Float get() = this?.sunsetHour ?: DEFAULT_SUNSET

@Composable
private fun WeatherScreen(
    content: WeatherContent,
    look: SceneLook,
    selectedHour: Int,
    position: () -> Float,
    onScrub: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    onRetry: () -> Unit,
    onCityClick: () -> Unit,
    settings: Settings,
    formats: Formats,
    currentTime: LocalTime?,
    favourite: Boolean,
    onFavouriteChanged: (City, Boolean) -> Unit,
    onOpen: (Screen) -> Unit,
    today: LocalDate,
    onDaySelected: (Int) -> Unit,
    advice: String?,
    playing: Boolean,
    onPlay: () -> Unit,
) {
    val palette = ScenePalette.of(look)
    val page = Color(palette.page)
    val isLightPage = page.luminance() > LIGHT_PAGE_LUMINANCE
    SystemBarIcons(dark = isLightPage)
    // The background shows until the first frame of the page is ready.
    BoxWithConstraints(Modifier.fillMaxSize().background(page)) {
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        // Not safeDrawing: it includes the keyboard, which would resize the card.
        val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        val margin = with(density) { PAGE_MARGIN.roundToPx() }
        val left = insets.getLeft(density, direction) + margin
        val top = insets.getTop(density) + margin
        val freeWidth = constraints.maxWidth - left - margin - insets.getRight(density, direction)
        val freeHeight = constraints.maxHeight - top - margin - insets.getBottom(density)
        val maxWidth = with(density) { MAX_CARD_WIDTH.roundToPx() }
        // The credit goes under the card or, on wide screens, in the corner beside it.
        val isWide = freeWidth > freeHeight
        val creditHeight = with(density) { TOUCH_SIZE.roundToPx() }
        // The toolbar goes over the card, or in the other corner if it fits beside it.
        val besideWidth = (freeWidth - freeWidth.coerceAtMost(maxWidth)) / 2
        val toolbarBeside = isWide && besideWidth >= with(density) { TOOLBAR_WIDTH.roundToPx() }
        val toolbarHeight = if (toolbarBeside) 0 else creditHeight
        val cardHeight = (if (isWide) freeHeight else freeHeight - creditHeight) - toolbarHeight
        val cardWidth = freeWidth.coerceAtMost(maxWidth)
        val daysHeight = with(density) { DAYS_HEIGHT.roundToPx() }
        val besideDays = CardMetrics.fit(cardWidth, cardHeight - daysHeight)?.takeIf { it.groundY >= MIN_SCENE_ROWS }
        val metrics = besideDays ?: CardMetrics.fit(cardWidth, cardHeight) ?: return@BoxWithConstraints
        // Also without a forecast, so that the card does not move when it arrives.
        val cardTop = if (besideDays != null) daysHeight else 0
        val ready = content as? WeatherContent.Ready

        WeatherCard(
            content = content,
            selectedHour = selectedHour,
            position = position,
            look = look,
            metrics = metrics,
            origin = IntOffset(
                left + (freeWidth - metrics.widthPx) / 2,
                top + toolbarHeight + cardTop + (cardHeight - cardTop - metrics.heightPx) / 2,
            ),
            pageWidth = constraints.maxWidth,
            pageHeight = constraints.maxHeight,
            onScrub = onScrub,
            onScrubEnd = onScrubEnd,
            onRetry = onRetry,
            onCityClick = onCityClick,
            settings = settings,
            formats = formats,
            currentTime = currentTime,
            today = today,
            onDetails = { onOpen(Screen.DETAILS) },
            advice = advice,
            playing = playing,
            onPlay = onPlay,
        )

        val credit by animateColorAsState(Color(if (isLightPage) palette.ink else palette.glow), label = "credit")
        if (besideDays != null && ready != null) {
            DayStrip(
                days = ready.days,
                selected = ready.selected,
                today = today,
                formats = formats,
                color = credit,
                page = page,
                onSelected = onDaySelected,
                onList = { onOpen(Screen.DAYS) },
                modifier = Modifier
                    .absoluteOffset { IntOffset(left + (freeWidth - metrics.widthPx) / 2, top + toolbarHeight) }
                    .size(with(density) { metrics.widthPx.toDp() }, DAYS_HEIGHT)
                    .then(KEPT_AS_IMAGE),
            )
        }
        Toolbar(
            favourite = favourite,
            color = credit,
            inColumn = toolbarBeside,
            day = ready?.takeIf { besideDays == null }?.let { dayText(it.date, today, formats) },
            onDays = { onOpen(Screen.DAYS) },
            onFavouriteChanged = { saved -> content.city?.let { onFavouriteChanged(it, saved) } },
            onFavourites = { onOpen(Screen.FAVOURITES) },
            onSettings = { onOpen(Screen.SETTINGS) },
            modifier = Modifier
                .absoluteOffset { IntOffset(left, top) }
                .then(if (toolbarBeside) Modifier else Modifier.width(with(density) { freeWidth.toDp() }))
                .then(KEPT_AS_IMAGE),
        )
        Attribution(
            color = credit,
            modifier = Modifier
                .absoluteOffset { IntOffset(left, top + freeHeight - creditHeight) }
                .width(with(density) { freeWidth.toDp() })
                .then(KEPT_AS_IMAGE),
            arrangement = if (isWide) Arrangement.Start else Arrangement.Center,
        )
    }
}

@Composable
private fun WeatherCard(
    content: WeatherContent,
    selectedHour: Int,
    position: () -> Float,
    look: SceneLook,
    metrics: CardMetrics,
    origin: IntOffset,
    pageWidth: Int,
    pageHeight: Int,
    onScrub: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    onRetry: () -> Unit,
    onCityClick: () -> Unit,
    settings: Settings,
    formats: Formats,
    currentTime: LocalTime?,
    today: LocalDate,
    onDetails: () -> Unit,
    advice: String?,
    playing: Boolean,
    onPlay: () -> Unit,
) {
    val cell = metrics.cell
    val forecast = (content as? WeatherContent.Ready)?.forecast
    val palette = ScenePalette.of(look)
    val cursor = remember { SmoothCursor(position()) }
    LaunchedEffect(position) { cursor.follow(position) }

    // The page grid starts off-screen so that it lines up with the card grid.
    val pageLeft = origin.x % cell - cell
    val pageTop = origin.y % cell - cell
    val animator = remember(metrics, origin, pageWidth, pageHeight) {
        SceneAnimator(
            metrics = metrics,
            card = CardBounds(
                left = (origin.x - pageLeft) / cell,
                top = (origin.y - pageTop) / cell,
                width = metrics.columns,
                height = metrics.rows,
                cornerRadius = CORNER_CELLS,
            ),
            initialLook = look,
            pageColumns = pageWidth / cell + 3,
            pageRows = pageHeight / cell + 3,
        )
    }
    var headingHeight by remember { mutableIntStateOf(0) }
    val moonCycle = remember(content) {
        (content as? WeatherContent.Ready)?.let { Moon.on(it.date).cycleFrom(it.city.latitude) } ?: FULL_MOON
    }
    val target by rememberUpdatedState {
        SceneTarget(
            cursor.value, look, forecast.sunrise, forecast.sunset, settings.animations,
            textBottom = HEADING_TOP_ROW + headingHeight / cell + 1,
            moonCycle = moonCycle,
        )
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(animator, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { animator.run { target() } }
    }

    val pixels = LocalDensity.current
    fun cells(count: Int) = with(pixels) { (count * cell).toDp() }

    Canvas(Modifier.fillMaxSize()) {
        animator.page.draw(this, cell, Offset(pageLeft.toFloat(), pageTop.toFloat()))
    }
    Box(
        Modifier
            .absoluteOffset { origin }
            .size(cells(metrics.columns), cells(metrics.rows))
            .clip(RoundedCornerShape(cells(CORNER_CELLS)))
            .background(Color(palette.shade)),
    ) {
        // In a layer of its own, or each frame would also record the texts and the bars again.
        Canvas(Modifier.fillMaxSize().graphicsLayer()) { animator.scene.draw(this, cell) }

        val hour = forecast?.hours?.get(selectedHour)
        val degrees = hour?.let {
            pluralStringResource(R.plurals.degrees, abs(formats.degrees(it.exactCelsius)), formats.degrees(it.exactCelsius))
        }
        val sky = when (content) {
            is WeatherContent.Loading -> stringResource(R.string.loading)
            is WeatherContent.Failed -> stringResource(R.string.no_data)
            is WeatherContent.Ready -> skyText(content.forecast.hours[selectedHour].condition, look.phase, content.forecast, formats)
        }
        val digitsLeft = metrics.columns - CardMetrics.MARGIN + 2 - TemperatureRenderer.WIDTH
        // Room next to the widest temperature of the day, so that the name keeps its size along the hours.
        val widestDigits = remember(forecast, formats) {
            forecast?.hours?.minOf { TemperatureRenderer.contentLeft(formats.degrees(it.exactCelsius)) }
                ?: TemperatureRenderer.contentLeft(TYPICAL_TEMPERATURE)
        }
        Heading(
            city = content.city?.name.orEmpty(),
            sky = sky,
            temperature = degrees,
            color = Color(palette.glow),
            cell = cells(1),
            onClick = onCityClick,
            modifier = Modifier
                .absoluteOffset(cells(CardMetrics.MARGIN), cells(HEADING_TOP_ROW))
                .width(cells(max(digitsLeft + widestDigits - CardMetrics.MARGIN - 4, 1)))
                .onSizeChanged { headingHeight = it.height }
                .then(KEPT_AS_IMAGE),
        )
        if (hour != null) {
            TemperatureDisplay(
                temperature = formats.degrees(hour.exactCelsius),
                palette = palette,
                cell = cell,
                modifier = Modifier
                    .absoluteOffset(cells(digitsLeft), cells(DIGITS_TOP_ROW - TemperatureRenderer.TOP_PADDING))
                    .size(cells(TemperatureRenderer.WIDTH), cells(TemperatureRenderer.HEIGHT)),
            )
        }

        val panel = Modifier
            .absoluteOffset(0.dp, cells(metrics.groundY))
            .size(cells(metrics.columns), cells(CardMetrics.PANEL_ROWS))
            .then(KEPT_AS_IMAGE)
        when (content) {
            is WeatherContent.Loading -> PanelMessage(stringResource(R.string.loading_forecast), palette, panel)
            is WeatherContent.Failed -> PanelMessage(
                text = stringResource(if (content.offline) R.string.error_offline else R.string.error_server),
                palette = palette,
                modifier = panel,
                onRetry = onRetry,
            )
            is WeatherContent.Ready -> {
                HourBars(
                    forecast = content.forecast,
                    metrics = metrics,
                    selectedHour = selectedHour,
                    cursorPosition = { cursor.value },
                    palette = palette,
                    icon = CursorIcon.of(content.forecast.hours[selectedHour].condition, look.phase),
                    hourLabel = when {
                        currentTime != null -> stringResource(R.string.now_label, formats.clock(currentTime))
                        content.date == today -> formats.clock(selectedHour.toFloat())
                        else -> stringResource(
                            R.string.day_hour_label, dayText(content.date, today, formats), formats.clock(selectedHour.toFloat()),
                        )
                    },
                    formats = formats,
                    haptics = settings.haptics && !playing,
                    selectionDescription = stringResource(
                        R.string.selection, formats.clock(selectedHour.toFloat()), degrees.orEmpty(), sky,
                    ),
                    onScrub = onScrub,
                    onScrubEnd = onScrubEnd,
                    modifier = panel,
                )
                if (advice != null) PuffinBubble(advice, palette, metrics)
                PlayButton(
                    playing = playing,
                    color = Color(palette.glow),
                    onClick = onPlay,
                    modifier = Modifier.absoluteOffset(cells(PLAY_LEFT), cells(metrics.groundY) - TOUCH_SIZE),
                )
                StatsRow(
                    hour = content.forecast.hours[selectedHour],
                    formats = formats,
                    palette = palette,
                    cell = cells(1),
                    onClick = onDetails,
                    modifier = Modifier
                        .absoluteOffset(cells(STATS_MARGIN), cells(metrics.groundY + STATS_TOP_ROW))
                        .size(cells(metrics.columns - 2 * STATS_MARGIN), cells(STATS_ROWS))
                        .then(KEPT_AS_IMAGE),
                )
                val notice = when {
                    content.saved?.refreshFailed == true -> savedText(content.saved, formats)
                    content.selected >= FIRST_UNCERTAIN_DAY -> stringResource(R.string.uncertain_day)
                    else -> content.saved?.let { savedText(it, formats) }
                }
                if (notice != null) {
                    Notice(
                        text = notice,
                        // Read aloud when it appears or a refresh fails, not every minute.
                        kind = listOf(content.saved?.refreshFailed, content.selected >= FIRST_UNCERTAIN_DAY),
                        color = Color(palette.light),
                        modifier = Modifier
                            .absoluteOffset(0.dp, cells(metrics.groundY + NOTICE_TOP_ROW))
                            .size(cells(metrics.columns), cells(NOTICE_ROWS))
                            .then(KEPT_AS_IMAGE),
                    )
                }
            }
        }
    }
}

/** What fills the panel when there are no bars. */
@Composable
private fun PanelMessage(text: String, palette: ScenePalette, modifier: Modifier, onRetry: (() -> Unit)? = null) {
    Column(
        modifier.padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Text(
            text,
            color = Color(palette.glow),
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (onRetry != null) PixelButton(stringResource(R.string.retry), palette, onRetry)
    }
}

@Composable
private fun Notice(text: String, kind: Any, color: Color, modifier: Modifier) {
    val animated by animateColorAsState(color, label = "notice")
    val announced = remember(kind) { text }
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(
            text,
            color = animated,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (text == announced) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
        )
    }
}

/** City and sky; opens the search. TalkBack reads them with the temperature, as one button. */
@Composable
private fun Heading(
    city: String,
    sky: String,
    temperature: String?,
    color: Color,
    cell: Dp,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val animated by animateColorAsState(color, label = "heading")
    val description = listOfNotNull(city, sky, temperature).joinToString(". ")
    val changeCity = stringResource(R.string.change_city)
    Column(
        modifier
            .heightIn(min = TOUCH_SIZE)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick(changeCity) {
                    onClick()
                    true
                }
            },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(cell * 4)) {
            CityName(city, animated, Modifier.weight(1f, fill = false))
            Canvas(Modifier.size(cell * CHEVRON_WIDTH, cell * (CHEVRON_WIDTH / 2 + 1))) {
                // One row of cells less on each side as it goes down.
                val side = size.width / CHEVRON_WIDTH
                for (row in 0..CHEVRON_WIDTH / 2) {
                    drawRect(
                        color = animated,
                        topLeft = Offset(row * side, row * side),
                        size = Size((CHEVRON_WIDTH - 2 * row) * side, side),
                    )
                }
            }
        }
        BoxWithConstraints {
            val measurer = rememberTextMeasurer()
            val style = LocalTextStyle.current.merge(fontSize = 16.sp, fontWeight = FontWeight.Medium)
            val layout = measurer.measure(
                sky, style, TextOverflow.Ellipsis, maxLines = 2, constraints = Constraints(maxWidth = constraints.maxWidth),
            )
            EvenLines(layout, animated)
        }
    }
}

/** The name as large as it fits: first in one line and then in two, without breaking words. */
@Composable
private fun CityName(name: String, color: Color, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val textStyle = LocalTextStyle.current
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val layout = remember(name, width, measurer, textStyle) {
            val attempts = NAME_FITS.asSequence().map { fit ->
                measurer.measure(
                    text = name,
                    style = textStyle.merge(fontSize = fit.size),
                    overflow = TextOverflow.Ellipsis,
                    maxLines = fit.lines,
                    constraints = Constraints(maxWidth = width),
                )
            }
            attempts.firstOrNull { layout ->
                !layout.hasVisualOverflow && (0 until layout.lineCount - 1).all { line ->
                    !name[layout.getLineEnd(line) - 1].isLetterOrDigit()
                }
            } ?: attempts.last()
        }
        EvenLines(layout, color)
    }
}
private class NameFit(val size: TextUnit, val lines: Int)

private val NAME_FITS = listOf(
    NameFit(24.sp, 1),
    NameFit(22.sp, 1),
    NameFit(20.sp, 1),
    NameFit(20.sp, 2),
    NameFit(18.sp, 2),
    NameFit(16.sp, 2),
)
/** The card has a fixed grid, so very large font sizes are capped instead of overflowing. */
@Composable
private fun CappedFontScale(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MAX_FONT_SCALE)),
        content = content,
    )
}

@Composable
private fun SystemBarIcons(dark: Boolean) {
    val window = LocalActivity.current?.window ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = dark
            isAppearanceLightNavigationBars = dark
        }
    }
}
