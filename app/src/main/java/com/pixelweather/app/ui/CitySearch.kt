package com.pixelweather.app.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixelweather.app.R
import com.pixelweather.app.data.City
import com.pixelweather.app.model.CurrentWeather
import com.pixelweather.app.scene.ScenePalette
import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneId

/** Takes the whole screen, on the ink of the panel. */
@Composable
internal fun CitySearch(
    state: SearchState,
    palette: ScenePalette,
    favourites: List<City>,
    weather: Map<Long, CurrentWeather>,
    now: Instant,
    formats: Formats,
    /** True to start typing at once; false to look at the favourites first. */
    startsTyping: Boolean,
    location: LocationState,
    onLocationRequested: (Boolean) -> Unit,
    onFavouriteChanged: (City, Boolean) -> Unit,
    onTextChanged: (String) -> Unit,
    onRetry: () -> Unit,
    onChosen: (City) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val text = rememberTextFieldState()
    val textChanged by rememberUpdatedState(onTextChanged)
    // Also asks again for a text restored after the system closed the app.
    LaunchedEffect(text) { snapshotFlow { text.text.toString() }.collect { textChanged(it) } }
    val title = stringResource(R.string.search_title)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(palette.ink))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .semantics { paneTitle = title },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxSize().padding(horizontal = 16.dp)) {
            Row(
                Modifier.padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SearchField(text, palette, startsTyping, Modifier.weight(1f))
                CloseButton(palette, onClose)
            }
            when (state) {
                SearchState.Idle -> LazyColumn(Modifier.fillMaxSize()) {
                    item { LocationRow(location, palette, onLocationRequested) }
                    item {
                        if (favourites.isEmpty()) {
                            SearchMessage(stringResource(R.string.favourites_empty), palette)
                        } else {
                            SectionTitle(stringResource(R.string.favourites), palette)
                        }
                    }
                    items(favourites, key = { it.id }) { city ->
                        CityRow(city, palette, true, onFavouriteChanged, onChosen) {
                            FavouriteWeather(city, weather[city.id], now, formats, palette)
                        }
                    }
                }
                SearchState.Searching -> SearchMessage(stringResource(R.string.search_running), palette)
                SearchState.NoMatches -> SearchMessage(stringResource(R.string.search_no_matches), palette)
                is SearchState.Failed -> SearchMessage(
                    stringResource(if (state.offline) R.string.search_offline else R.string.search_failed),
                    palette,
                    onRetry,
                )
                is SearchState.Found -> LazyColumn(Modifier.fillMaxSize()) {
                    items(state.cities, key = { it.id }) { city ->
                        CityRow(city, palette, favourites.any { it.id == city.id }, onFavouriteChanged, onChosen)
                    }
                    item { PlacesAttribution(Color(palette.light)) }
                }
            }
        }
    }
}

@Composable
private fun SearchField(text: TextFieldState, palette: ScenePalette, startsTyping: Boolean, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { if (startsTyping) focus.requestFocus() }
    val label = stringResource(R.string.search_label)
    BasicTextField(
        state = text,
        modifier = modifier.focusRequester(focus),
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = LocalTextStyle.current.merge(color = Color(palette.glow), fontSize = 20.sp),
        cursorBrush = SolidColor(Color(palette.glow)),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Search,
        ),
        onKeyboardAction = { keyboard?.hide() },
        decorator = { field ->
            Box(
                Modifier
                    .heightIn(min = TOUCH_SIZE)
                    .clip(PixelCorners)
                    .background(Color(palette.shade))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (text.text.isEmpty()) {
                    // TalkBack reads it as part of the field.
                    Text(label, color = Color(palette.glow), fontSize = 20.sp, maxLines = 1)
                }
                field()
            }
        },
    )
}

/** Asks for the permission when touched, never before. */
@Composable
private fun LocationRow(state: LocationState, palette: ScenePalette, onRequested: (Boolean) -> Unit) {
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), onRequested)
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = TOUCH_SIZE)
                .clip(PixelCorners)
                .background(Color(palette.shade))
                .clickable(enabled = state != LocationState.LOCATING, role = Role.Button) {
                    // Answers at once if it is already granted.
                    permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelImage(PixelIcon.PIN, Color(palette.glow))
            Text(
                stringResource(if (state == LocationState.LOCATING) R.string.locating else R.string.use_location),
                color = Color(palette.glow),
                fontSize = 18.sp,
            )
        }
        val problem = when (state) {
            LocationState.DENIED -> R.string.location_denied
            LocationState.DISABLED -> R.string.location_disabled
            LocationState.FAILED -> R.string.location_failed
            else -> null
        }
        if (problem != null) SearchMessage(stringResource(problem), palette)
    }
}

@Composable
private fun SearchMessage(text: String, palette: ScenePalette, onRetry: (() -> Unit)? = null) {
    Column(
        Modifier.padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text,
            color = Color(palette.light),
            fontSize = 16.sp,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (onRetry != null) PixelButton(stringResource(R.string.retry), palette, onRetry)
    }
}

/** Region and country tell apart the cities with the same name. */
@Composable
private fun CityRow(
    city: City,
    palette: ScenePalette,
    favourite: Boolean,
    onFavouriteChanged: (City, Boolean) -> Unit,
    onChosen: (City) -> Unit,
    extra: @Composable () -> Unit = {},
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = TOUCH_SIZE)
                .clickable(role = Role.Button) { onChosen(city) }
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(city.name, color = Color(palette.glow), fontSize = 20.sp)
                val place = listOfNotNull(city.region, city.country).joinToString(", ")
                if (place.isNotEmpty()) {
                    Text(place, color = Color(palette.light), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
            extra()
        }
        val description = stringResource(R.string.favourite_toggle, city.name)
        Box(
            Modifier
                .size(TOUCH_SIZE)
                .clip(PixelCorners)
                .toggleable(favourite, role = Role.Switch) { onFavouriteChanged(city, it) }
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            PixelImage(if (favourite) PixelIcon.STAR_FILLED else PixelIcon.STAR, Color(palette.glow))
        }
    }
}

/** Temperature and sky now, with the time there. */
@Composable
private fun FavouriteWeather(
    city: City,
    weather: CurrentWeather?,
    now: Instant,
    formats: Formats,
    palette: ScenePalette,
) {
    val time = remember(city.timezone, now, formats) {
        try {
            city.timezone?.let { formats.clock(now.atZone(ZoneId.of(it)).toLocalTime()) }
        } catch (_: DateTimeException) {
            null
        }
    }
    Column(horizontalAlignment = Alignment.End) {
        val temperature = weather?.let { "${formats.degrees(it.temperatureCelsius)}°" }
        Text(
            listOfNotNull(time, temperature).joinToString(" · "),
            color = Color(palette.glow),
            fontSize = 20.sp,
        )
        if (weather != null) {
            Text(skyText(weather), color = Color(palette.light), fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}
