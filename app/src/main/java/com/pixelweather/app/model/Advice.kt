package com.pixelweather.app.model

import kotlin.math.abs
import kotlin.math.max

enum class Tip { STORM, SNOW, UMBRELLA, HEAT, COAT, BEST_HOUR, JACKET, LIGHT_CLOTHES }

/** One short tip for a day. [hour] is when it matters; null is right now, or a tip without an hour. */
data class Advice(val tip: Tip, val hour: Int? = null) {
    /** The same tip for who is looking at another hour: "right now" becomes the hour that it is, [now]. */
    fun fromAnotherHour(now: Int?): Advice = copy(hour = hour ?: now)
}

private const val DAY_START = 8
private const val LAST_OUTING = 20
private const val HOT = 33.0
private const val MILD = 18.0
private const val IDEAL = 20.0

/** Below it, a few drops will probably not fall. */
private const val LIKELY_PERCENT = 30

/** Going out now is fine if no later hour is better than this. */
private const val WORTH_WAITING = 2.0

/**
 * What matters most from [now], an hour of today, or from the morning if the day is another one:
 * first what falls from the sky, then the heat and the cold, and in good weather the best hour to go out.
 */
fun DayForecast.advice(now: Int?): Advice {
    val ahead = hours.drop(now ?: DAY_START)
    fun first(tip: Tip, test: (HourlyWeather) -> Boolean) =
        ahead.firstOrNull(test)?.let { Advice(tip, it.hour.takeIf { hour -> hour != now }) }

    val wet = first(Tip.STORM) { it.condition == WeatherCondition.THUNDERSTORM }
        ?: first(Tip.SNOW) { it.condition == WeatherCondition.SNOW && it.isLikelyWet }
        ?: first(Tip.UMBRELLA) { it.condition == WeatherCondition.RAIN && it.isLikelyWet }
    if (wet != null) return wet

    val outings = ahead.filter { it.hour in DAY_START..LAST_OUTING }
    val typical = outings.ifEmpty { ahead }.map { it.feelsLikeCelsius }.average()
    if (outings.any { it.feelsLikeCelsius >= HOT }) return Advice(Tip.HEAT)
    if (typical < COLD_CELSIUS) return Advice(Tip.COAT)
    val best = outings.minByOrNull { it.discomfort } ?: return Advice(if (typical < MILD) Tip.JACKET else Tip.LIGHT_CLOTHES)
    val current = outings.firstOrNull { it.hour == now }
    val goNow = current != null && current.discomfort - best.discomfort < WORTH_WAITING
    return Advice(Tip.BEST_HOUR, if (goNow) null else best.hour)
}

private val HourlyWeather.isLikelyWet get() = (details.precipitationPercent ?: 100) >= LIKELY_PERCENT

/** Degrees away from the ideal, plus something for the wind and for a strong sun. */
private val HourlyWeather.discomfort
    get() = abs(feelsLikeCelsius - IDEAL) + (details.windKmh ?: 0.0) / 10 + max(0.0, (details.uvIndex ?: 0.0) - 5) * 2
