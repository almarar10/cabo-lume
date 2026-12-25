package com.pixelweather.app.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.pixelweather.app.R
import com.pixelweather.app.model.Advice
import com.pixelweather.app.model.CurrentWeather
import com.pixelweather.app.model.DayForecast
import com.pixelweather.app.model.Tip
import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.ScenePhase

@Composable
internal fun skyText(condition: WeatherCondition, phase: ScenePhase, forecast: DayForecast, formats: Formats): String =
    when (condition) {
        WeatherCondition.CLEAR -> when (phase) {
            ScenePhase.DAWN -> stringResource(R.string.sunrise_at, formats.clock(forecast.sunriseHour))
            ScenePhase.DAY -> stringResource(R.string.sky_sunny)
            ScenePhase.DUSK -> stringResource(R.string.sunset_at, formats.clock(forecast.sunsetHour))
            ScenePhase.NIGHT -> stringResource(R.string.sky_clear_night)
        }
        WeatherCondition.PARTLY_CLOUDY -> stringResource(R.string.sky_partly_cloudy)
        WeatherCondition.CLOUDY -> stringResource(R.string.sky_cloudy)
        WeatherCondition.FOG -> stringResource(R.string.sky_fog)
        WeatherCondition.RAIN -> stringResource(R.string.sky_rain)
        WeatherCondition.THUNDERSTORM -> stringResource(R.string.sky_thunderstorm)
        WeatherCondition.SNOW -> stringResource(R.string.sky_snow)
    }

/** What the puffin says. */
internal fun adviceText(advice: Advice, formats: Formats, text: (Int) -> String): String {
    val (now, later) = when (advice.tip) {
        Tip.STORM -> R.string.advice_storm to R.string.advice_storm_at
        Tip.SNOW -> R.string.advice_snow to R.string.advice_snow_at
        Tip.UMBRELLA -> R.string.advice_umbrella to R.string.advice_umbrella_at
        Tip.BEST_HOUR -> R.string.advice_go_now to R.string.advice_best_hour
        Tip.HEAT -> R.string.advice_heat to null
        Tip.COAT -> R.string.advice_coat to null
        Tip.JACKET -> R.string.advice_jacket to null
        Tip.LIGHT_CLOTHES -> R.string.advice_light_clothes to null
    }
    val hour = advice.hour
    return if (hour == null || later == null) text(now) else text(later).format(formats.locale, formats.hour(hour))
}

/** Age of a saved forecast, or its day if it is not today. */
@Composable
internal fun savedText(saved: SavedData, formats: Formats): String {
    val data = if (saved.pastDate != null) {
        stringResource(R.string.data_of_day, formats.date(saved.pastDate))
    } else {
        val hours = saved.age.toHours().toInt()
        when {
            hours < 1 -> stringResource(R.string.data_minutes_old, saved.age.toMinutes().toInt())
            hours < 24 -> stringResource(R.string.data_hours_old, hours)
            else -> pluralStringResource(R.plurals.data_days_old, hours / 24, hours / 24)
        }
    }
    return if (saved.refreshFailed) stringResource(R.string.not_updated, data) else data.replaceFirstChar(Char::uppercase)
}

/** Sky of a city in the list, without the times of its sun. */
@Composable
internal fun skyText(weather: CurrentWeather): String = skyText(weather.condition, weather.isDay)

@Composable
internal fun skyText(condition: WeatherCondition, isDay: Boolean = true): String = stringResource(skyName(condition, isDay))

@StringRes
internal fun skyName(condition: WeatherCondition, isDay: Boolean): Int = when (condition) {
    WeatherCondition.CLEAR -> if (isDay) R.string.sky_sunny else R.string.sky_clear_night
    WeatherCondition.PARTLY_CLOUDY -> R.string.sky_partly_cloudy
    WeatherCondition.CLOUDY -> R.string.sky_cloudy
    WeatherCondition.FOG -> R.string.sky_fog
    WeatherCondition.RAIN -> R.string.sky_rain
    WeatherCondition.THUNDERSTORM -> R.string.sky_thunderstorm
    WeatherCondition.SNOW -> R.string.sky_snow
}
