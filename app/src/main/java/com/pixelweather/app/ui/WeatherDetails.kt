package com.pixelweather.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixelweather.app.R
import com.pixelweather.app.data.City
import com.pixelweather.app.model.DayForecast
import com.pixelweather.app.model.HourlyWeather
import com.pixelweather.app.model.Moon
import com.pixelweather.app.scene.ScenePalette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

/** Four figures of the selected hour at the foot of the card. Opens the rest. */
@Composable
internal fun StatsRow(
    hour: HourlyWeather,
    formats: Formats,
    palette: ScenePalette,
    cell: Dp,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val details = hour.details
    val none = stringResource(R.string.no_value)
    Row(
        modifier
            .clip(PixelCorners)
            .background(Color(palette.shade))
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.open_details), onClick = onClick)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val stats = listOf(
            R.string.stat_feels_like to details.feelsLikeCelsius?.let { "${formats.degrees(it)}°" },
            R.string.humidity to details.humidityPercent?.let(formats::percent),
            R.string.stat_rain to details.precipitationPercent?.let(formats::percent),
            R.string.wind to details.windKmh?.let(formats::wind),
        )
        for ((label, value) in stats) {
            // The unit of the wind needs the room that the rain leaves.
            val share = when (label) {
                R.string.wind -> 1.25f
                R.string.stat_rain -> 0.75f
                else -> 1f
            }
            Column(Modifier.weight(share)) {
                Text(stringResource(label), Modifier.fixedLine(13.sp), color = Color(palette.glow), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(value ?: none, Modifier.fixedLine(18.sp), color = Color(palette.glow), fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        // Arrow to the right: one column of cells less on each side as it goes.
        Canvas(Modifier.size(cell * 4, cell * 7)) {
            val side = size.height / 7
            for (column in 0..3) {
                drawRect(Color(palette.glow), Offset(column * side, column * side), Size(side, (7 - 2 * column) * side))
            }
        }
    }
}

private class Detail(val label: String, val value: String?, val note: String? = null)

@Composable
internal fun DetailsScreen(
    city: City,
    forecast: DayForecast,
    selectedHour: Int,
    date: LocalDate,
    today: LocalDate,
    now: Instant,
    zone: ZoneId?,
    formats: Formats,
    palette: ScenePalette,
    onClose: () -> Unit,
) {
    val hour = forecast.hours[selectedHour]
    val details = hour.details
    val directions = stringArrayResource(R.array.wind_directions)
    val direction = details.windDegrees?.let { directions[(it / 45f).roundToInt() % directions.size] }

    FullScreen(city.name, palette, onClose) {
        SectionTitle(stringResource(R.string.details_at, dayText(date, today, formats, long = true), formats.clock(selectedHour.toFloat())), palette)
        Tiles(
            palette,
            Detail(stringResource(R.string.temperature), "${formats.degrees(hour.exactCelsius)}°"),
            Detail(stringResource(R.string.feels_like), details.feelsLikeCelsius?.let { "${formats.degrees(it)}°" }),
            Detail(stringResource(R.string.humidity), details.humidityPercent?.let(formats::percent)),
            Detail(
                stringResource(R.string.dew_point),
                details.dewPointCelsius?.let { "${formats.degrees(it)}°" },
            ),
            Detail(
                stringResource(R.string.rain_probability),
                details.precipitationPercent?.let(formats::percent),
            ),
            Detail(
                stringResource(R.string.precipitation),
                details.precipitationMm?.let(formats::millimeters),
                stringResource(R.string.precipitation_note),
            ),
            Detail(
                stringResource(R.string.wind),
                details.windKmh?.let(formats::wind),
                direction?.let { stringResource(R.string.wind_from, it) },
            ),
            Detail(stringResource(R.string.gusts), details.gustsKmh?.let(formats::wind)),
            Detail(
                stringResource(R.string.uv_index),
                details.uvIndex?.let(formats::decimal),
                details.uvIndex?.let { stringResource(uvText(it)) },
            ),
            Detail(
                stringResource(R.string.pressure),
                details.pressureHpa?.let(formats::pressure),
                stringResource(R.string.pressure_note),
            ),
            Detail(stringResource(R.string.visibility), details.visibilityMeters?.let(formats::distance)),
            Detail(stringResource(R.string.cloud_cover), details.cloudPercent?.let(formats::percent)),
        )

        SectionTitle(stringResource(R.string.details_day), palette)
        val daylight = forecast.sunsetHour - forecast.sunriseHour
        // The mapper marks the days without sunrise or sunset with these lengths.
        val neverUp = daylight < 0.05f
        val alwaysUp = daylight > 23.9f
        val minutes = (daylight * 60).roundToInt()
        val moon = Moon.on(date)
        Tiles(
            palette,
            Detail(
                stringResource(R.string.maximum),
                "${formats.degrees(forecast.maxCelsius)}°",
            ),
            Detail(
                stringResource(R.string.minimum),
                "${formats.degrees(forecast.minCelsius)}°",
            ),
            Detail(
                stringResource(R.string.sunrise),
                if (neverUp || alwaysUp) null else formats.clock(forecast.sunriseHour),
            ),
            Detail(
                stringResource(R.string.sunset),
                if (neverUp || alwaysUp) null else formats.clock(forecast.sunsetHour),
            ),
            Detail(
                stringResource(R.string.daylight),
                when {
                    neverUp -> stringResource(R.string.polar_night)
                    alwaysUp -> stringResource(R.string.polar_day)
                    else -> stringResource(R.string.hours_minutes, minutes / 60, minutes % 60)
                },
            ),
            Detail(
                stringResource(R.string.moon),
                stringArrayResource(R.array.moon_phases)[moon.phase.ordinal],
                stringResource(R.string.moon_lit, moon.illuminatedPercent),
            ),
        )

        SectionTitle(stringResource(R.string.details_place), palette)
        Tiles(
            palette,
            Detail(
                stringResource(R.string.local_time),
                zone?.let { formats.clock(now.atZone(it).toLocalTime()) },
                zone?.let { "UTC" + it.rules.getOffset(now).id.let { id -> if (id == "Z") "" else " $id" } },
            ),
            Detail(
                stringResource(R.string.elevation),
                forecast.elevationMeters?.let(formats::elevation),
                stringResource(R.string.elevation_note),
            ),
            Detail(
                stringResource(R.string.coordinates),
                coordinate(city.latitude, "N", "S", formats) + "\n" + coordinate(
                    city.longitude, stringResource(R.string.east_initial), stringResource(R.string.west_initial), formats,
                ),
            ),
            Detail(
                stringResource(R.string.place),
                city.country ?: city.region,
                city.region.takeIf { city.country != null },
            ),
        )
    }
}

private fun coordinate(value: Double, positive: String, negative: String, formats: Formats): String =
    String.format(formats.locale, "%.2f° %s", abs(value), if (value < 0) negative else positive)

/** Bands of the World Health Organization. */
private fun uvText(index: Double): Int = when (index.roundToInt()) {
    in 0..2 -> R.string.uv_low
    in 3..5 -> R.string.uv_moderate
    in 6..7 -> R.string.uv_high
    in 8..10 -> R.string.uv_very_high
    else -> R.string.uv_extreme
}

@Composable
private fun Tiles(palette: ScenePalette, vararg details: Detail) {
    for (pair in details.toList().chunked(2)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (detail in pair) Tile(detail, palette, Modifier.weight(1f).fillMaxHeight())
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Tile(detail: Detail, palette: ScenePalette, modifier: Modifier) {
    val color = Color(palette.glow)
    Column(
        modifier
            .clip(PixelCorners)
            .background(Color(palette.shade))
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(detail.label, color = color, fontSize = 14.sp)
        Text(
            detail.value ?: stringResource(R.string.no_value),
            color = color,
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium,
        )
        if (detail.note != null) Text(detail.note, color = color, fontSize = 12.sp)
    }
}
