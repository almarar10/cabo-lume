package com.pixelweather.app.data

import com.pixelweather.app.model.WeatherCondition

/** Translates the WMO weather codes listed by Open-Meteo. Unknown codes read as cloudy. */
internal fun weatherConditionOf(wmoCode: Int?): WeatherCondition = when (wmoCode) {
    0, 1 -> WeatherCondition.CLEAR
    2 -> WeatherCondition.PARTLY_CLOUDY
    3 -> WeatherCondition.CLOUDY
    45, 48 -> WeatherCondition.FOG
    // Drizzle, rain and showers, freezing or not.
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> WeatherCondition.RAIN
    71, 73, 75, 77, 85, 86 -> WeatherCondition.SNOW
    95, 96, 97, 99 -> WeatherCondition.THUNDERSTORM
    else -> WeatherCondition.CLOUDY
}
