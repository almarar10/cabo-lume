package com.pixelweather.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixelweather.app.R
import com.pixelweather.app.model.DatedForecast
import com.pixelweather.app.model.DayForecast
import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.ScenePalette
import java.time.LocalDate

/** From this position on, a forecast is only a hint. */
internal const val FIRST_UNCERTAIN_DAY = 7

internal val DAYS_HEIGHT = 68.dp

/** "Today", "Tomorrow" or the day of the week with its number. */
@Composable
internal fun dayText(date: LocalDate, today: LocalDate, formats: Formats, long: Boolean = false): String = when (date) {
    today -> stringResource(R.string.today)
    today.plusDays(1) -> stringResource(if (long) R.string.tomorrow else R.string.tomorrow_short)
    else -> formats.day(date, long)
}

private fun iconOf(condition: WeatherCondition): PixelIcon = when (condition) {
    WeatherCondition.CLEAR -> PixelIcon.SUN
    WeatherCondition.PARTLY_CLOUDY -> PixelIcon.SUN_CLOUD
    WeatherCondition.CLOUDY -> PixelIcon.CLOUD
    WeatherCondition.FOG -> PixelIcon.FOG
    WeatherCondition.RAIN -> PixelIcon.RAIN
    WeatherCondition.THUNDERSTORM -> PixelIcon.STORM
    WeatherCondition.SNOW -> PixelIcon.SNOW
}

private fun DayForecast.range(formats: Formats): String {
    return "${formats.degrees(maxCelsius)}° ${formats.degrees(minCelsius)}°"
}

/** The days in a row that moves sideways, after a button to see them as a list. */
@Composable
internal fun DayStrip(
    days: List<DatedForecast>,
    selected: Int,
    today: LocalDate,
    formats: Formats,
    color: Color,
    page: Color,
    onSelected: (Int) -> Unit,
    onList: () -> Unit,
    modifier: Modifier,
) {
    val list = rememberLazyListState()
    // The day before stays in view, to go back.
    LaunchedEffect(selected) { list.animateScrollToItem((selected - 1).coerceAtLeast(0)) }
    Row(modifier.padding(vertical = 2.dp)) {
        Chip(stringResource(R.string.days), PixelIcon.CALENDAR, "", color, Modifier.clickable(role = Role.Button, onClick = onList))
        LazyRow(Modifier.weight(1f).fillMaxHeight().selectableGroup(), list) {
            itemsIndexed(days, key = { _, day -> day.date.toEpochDay() }) { index, day ->
                val isSelected = index == selected
                val sky = skyText(day.forecast.condition)
                val name = dayText(day.date, today, formats, long = true)
                val range = day.forecast.range(formats)
                Chip(
                    text = dayText(day.date, today, formats),
                    icon = iconOf(day.forecast.condition),
                    note = range,
                    color = if (isSelected) page else color,
                    modifier = Modifier
                        .background(if (isSelected) color else Color.Transparent)
                        .selectable(isSelected, role = Role.Tab) { onSelected(index) }
                        .semantics { contentDescription = "$name. $sky. $range" },
                )
            }
        }
    }
}

@Composable
private fun Chip(text: String, icon: PixelIcon, note: String, color: Color, modifier: Modifier) {
    Column(
        Modifier.clip(PixelCorners).then(modifier).fillMaxHeight().widthIn(min = 56.dp).padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
    ) {
        Text(text, Modifier.fixedLine(14.sp), color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        PixelImage(icon, color)
        if (note.isNotEmpty()) {
            Text(note, Modifier.fixedLine(14.sp), color = color, fontSize = 12.sp, maxLines = 1)
        }
    }
}

/** All the days at a glance, to see when it will rain. */
@Composable
internal fun DaysScreen(
    content: WeatherContent.Ready,
    today: LocalDate,
    formats: Formats,
    palette: ScenePalette,
    onSelected: (Int) -> Unit,
    onClose: () -> Unit,
) {
    FullScreen(content.city.name, palette, onClose) {
        SectionTitle(stringResource(R.string.next_days), palette)
        content.days.forEachIndexed { index, day ->
            if (index == FIRST_UNCERTAIN_DAY) {
                SectionTitle(stringResource(R.string.uncertain_days), palette)
                Text(stringResource(R.string.uncertain_note), color = Color(palette.light), fontSize = 14.sp)
            }
            DayRow(day, index == content.selected, today, formats, palette) { onSelected(index) }
        }
    }
}

@Composable
private fun DayRow(
    day: DatedForecast,
    selected: Boolean,
    today: LocalDate,
    formats: Formats,
    palette: ScenePalette,
    onClick: () -> Unit,
) {
    val color = Color(if (selected) palette.ink else palette.glow)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = TOUCH_SIZE)
            .clip(PixelCorners)
            .background(Color(if (selected) palette.glow else palette.shade))
            .selectable(selected, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val forecast = day.forecast
        PixelImage(iconOf(forecast.condition), color)
        Column(Modifier.weight(1f)) {
            Text(dayText(day.date, today, formats, long = true), color = color, fontSize = 18.sp, fontWeight = FontWeight.Medium)
            Text(skyText(forecast.condition), color = color, fontSize = 14.sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(forecast.range(formats), color = color, fontSize = 18.sp, fontWeight = FontWeight.Medium)
            val chance = forecast.precipitationPercent
            if (chance != null) {
                val amount = forecast.precipitationMm?.takeIf { it >= 0.1 }?.let { " · ${formats.millimeters(it)}" }
                Text(stringResource(R.string.rain_chance, chance) + amount.orEmpty(), color = color, fontSize = 14.sp)
            }
        }
    }
}
