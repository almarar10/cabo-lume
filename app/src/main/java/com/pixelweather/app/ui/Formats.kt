package com.pixelweather.app.ui

import com.pixelweather.app.data.Settings
import com.pixelweather.app.data.TemperatureUnit
import com.pixelweather.app.data.WindUnit
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Numbers, hours and dates in the units the user has chosen and in the [locale] of the texts. The spaces before a
 * unit do not break, so that a line never ends in «16» with the «h» on the next one.
 */
internal class Formats(private val settings: Settings, val locale: Locale) {

    private val isSpanish = locale.language == "es"
    private val shortDay = DateTimeFormatter.ofPattern("EEE d", locale)
    private val longDay = DateTimeFormatter.ofPattern("EEEE d", locale)
    private val shortDate = DateTimeFormatter.ofPattern(if (isSpanish) "d MMM" else "MMM d", locale)

    fun degrees(celsius: Double): Int = when (settings.temperature) {
        TemperatureUnit.CELSIUS -> celsius
        TemperatureUnit.FAHRENHEIT -> celsius * 9 / 5 + 32
    }.roundToInt()

    fun wind(kmh: Double): String = when (settings.wind) {
        WindUnit.KMH -> "${kmh.roundToInt()}${NBSP}km/h"
        WindUnit.MS -> "${decimal(kmh / 3.6)}${NBSP}m/s"
        WindUnit.MPH -> "${(kmh / 1.609344).roundToInt()}${NBSP}mph"
        WindUnit.KNOTS -> "${(kmh / 1.852).roundToInt()}${NBSP}kn"
    }

    fun clock(time: LocalTime): String {
        if (settings.clock24h) return String.format(Locale.ROOT, "%d:%02d", time.hour, time.minute)
        return String.format(Locale.ROOT, "%d:%02d$NBSP%s", hour12(time.hour), time.minute, half(time.hour))
    }

    /** Decimal hour: 6.5 becomes 6:30. */
    fun clock(hour: Float): String {
        val minutes = (hour * 60).roundToInt().coerceIn(0, 24 * 60 - 1)
        return clock(LocalTime.of(minutes / 60, minutes % 60))
    }

    /** Short hour, for the axis. */
    fun hour(hour: Int): String = when {
        !settings.clock24h -> "${hour12(hour)}$NBSP${half(hour)}"
        isSpanish -> "$hour${NBSP}h"
        else -> "$hour:00"
    }

    /** Day of the week with its number. */
    fun day(date: LocalDate, long: Boolean): String =
        date.format(if (long) longDay else shortDay).replace(".", "").replaceFirstChar(Char::uppercase)

    fun date(date: LocalDate): String = date.format(shortDate)

    fun percent(value: Int): String = if (isSpanish) "$value$NBSP%" else "$value%"

    fun decimal(value: Double): String = String.format(locale, "%.1f", value)

    fun millimeters(value: Double): String = "${decimal(value)}${NBSP}mm"

    fun pressure(hpa: Double): String = "${hpa.roundToInt()}${NBSP}hPa"

    fun elevation(meters: Double): String = "${meters.roundToInt()}${NBSP}m"

    /** In miles for those who measure the wind in miles per hour. */
    fun distance(meters: Double): String {
        val (value, unit) = if (settings.wind == WindUnit.MPH) meters / 1609.344 to "mi" else meters / 1000 to "km"
        return when {
            unit == "km" && value < 1 -> "${meters.roundToInt()}${NBSP}m"
            value < 10 -> "${decimal(value)}$NBSP$unit"
            else -> "${value.roundToInt()}$NBSP$unit"
        }
    }

    private fun hour12(hour: Int) = if (hour % 12 == 0) 12 else hour % 12

    private fun half(hour: Int) = when {
        isSpanish -> if (hour < 12) "a.m." else "p.m."
        else -> if (hour < 12) "AM" else "PM"
    }

    private companion object {
        const val NBSP = '\u00A0'
    }
}
