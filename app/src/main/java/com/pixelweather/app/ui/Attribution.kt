package com.pixelweather.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixelweather.app.R

private const val SOURCE_URL = "https://open-meteo.com/"
private const val PLACES_URL = "https://www.geonames.org/"
private const val LICENSE_URL = "https://creativecommons.org/licenses/by/4.0/deed.es"

/** Credit that the licence of the weather asks for. */
@Composable
internal fun Attribution(color: Color, arrangement: Arrangement.Horizontal, modifier: Modifier = Modifier) =
    Credit(stringResource(R.string.data_source), stringResource(R.string.open_source_site), SOURCE_URL, color, arrangement, modifier)

/** The same for the cities of the search, which Open-Meteo takes from GeoNames. */
@Composable
internal fun PlacesAttribution(color: Color) =
    Credit(stringResource(R.string.places_source), stringResource(R.string.open_places_site), PLACES_URL, color, Arrangement.Start)

@Composable
private fun Credit(
    source: String,
    action: String,
    url: String,
    color: Color,
    arrangement: Arrangement.Horizontal,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = arrangement, verticalAlignment = Alignment.CenterVertically) {
        Link(source, action, url, color)
        Link(
            text = stringResource(R.string.data_license),
            action = stringResource(R.string.open_license),
            url = LICENSE_URL,
            color = color,
        )
    }
}

@Composable
private fun Link(text: String, action: String, url: String, color: Color) {
    val uriHandler = LocalUriHandler.current
    Box(
        Modifier
            .heightIn(min = TOUCH_SIZE)
            .clickable(role = Role.Button, onClickLabel = action) {
                try {
                    uriHandler.openUri(url)
                } catch (_: IllegalArgumentException) {
                    // The phone has no browser.
                }
            }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, fontSize = 12.sp, textDecoration = TextDecoration.Underline, maxLines = 1)
    }
}
