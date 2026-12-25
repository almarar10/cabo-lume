package com.pixelweather.app.scene

import com.pixelweather.app.model.COLD_CELSIUS
import com.pixelweather.app.model.DayForecast
import com.pixelweather.app.model.WeatherCondition

/** What decides the colours and the layers of a scene: time of day and weather. */
data class SceneLook(
    val phase: ScenePhase,
    val condition: WeatherCondition,
    /** What the puffin is doing. Null leaves it out. */
    val puffin: PuffinPose? = null,
) {
    val isNight: Boolean get() = phase == ScenePhase.NIGHT

    companion object {
        /** The scene of an [hour] of a day, with its puffin. */
        fun of(forecast: DayForecast, hour: Int): SceneLook {
            val weather = forecast.hours[hour]
            val phase = ScenePhase.of(hour.toFloat(), forecast.sunriseHour, forecast.sunsetHour)
            val pose = PuffinPose.of(phase, weather.condition, isCold = weather.feelsLikeCelsius < COLD_CELSIUS)
            return SceneLook(phase, weather.condition, pose)
        }
    }
}

enum class PuffinPose {
    RESTING,
    UMBRELLA,
    COAT,
    ASLEEP,
    /** Inside its burrow. */
    SHELTERED,
    ;

    companion object {
        /** The weather comes before the hour: nobody sleeps in the rain. */
        fun of(phase: ScenePhase, condition: WeatherCondition, isCold: Boolean): PuffinPose = when {
            condition == WeatherCondition.THUNDERSTORM -> SHELTERED
            condition == WeatherCondition.RAIN -> UMBRELLA
            phase == ScenePhase.NIGHT -> ASLEEP
            isCold || condition == WeatherCondition.SNOW -> COAT
            else -> RESTING
        }
    }
}
