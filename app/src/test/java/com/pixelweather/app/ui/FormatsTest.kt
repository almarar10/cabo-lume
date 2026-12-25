package com.pixelweather.app.ui

import com.pixelweather.app.data.Settings
import com.pixelweather.app.data.TemperatureUnit
import com.pixelweather.app.data.WindUnit
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

class FormatsTest {

    @Test
    fun convertsTemperatureBeforeRounding() {
        assertEquals(-5, Formats(Settings(), SPANISH).degrees(-4.6))
        val fahrenheit = Formats(Settings(temperature = TemperatureUnit.FAHRENHEIT), SPANISH)
        assertEquals(32, fahrenheit.degrees(0.0))
        assertEquals(24, fahrenheit.degrees(-4.6))
        assertEquals(104, fahrenheit.degrees(40.0))
    }

    @Test
    fun convertsWind() {
        val expected = mapOf(
            WindUnit.KMH to "36\u00A0km/h", WindUnit.MS to "10,0\u00A0m/s", WindUnit.MPH to "22\u00A0mph", WindUnit.KNOTS to "19\u00A0kn",
        )
        for ((unit, text) in expected) assertEquals(text, Formats(Settings(wind = unit), SPANISH).wind(36.0))
    }

    @Test
    fun writesHoursInBothClocks() {
        val long = Formats(Settings(), SPANISH)
        val short = Formats(Settings(clock24h = false), SPANISH)
        assertEquals("0:05", long.clock(LocalTime.of(0, 5)))
        assertEquals("12:05\u00A0a.m.", short.clock(LocalTime.of(0, 5)))
        assertEquals("12:00\u00A0p.m.", short.clock(12f))
        assertEquals("5:53\u00A0p.m.", short.clock(17f + 53 / 60f))
        assertEquals("23:59", long.clock(23.999f))
        assertEquals(listOf("0\u00A0h", "12\u00A0a.m."), listOf(long.hour(0), short.hour(0)))
    }

    @Test
    fun writesDistances() {
        assertEquals("850\u00A0m", Formats(Settings(), SPANISH).distance(850.0))
        assertEquals("2,2\u00A0km", Formats(Settings(), SPANISH).distance(2200.0))
        assertEquals("47\u00A0km", Formats(Settings(), SPANISH).distance(47_420.0))
    }

    @Test
    fun writesInEnglish() {
        val long = Formats(Settings(), Locale.ENGLISH)
        val short = Formats(Settings(wind = WindUnit.MPH, clock24h = false), Locale.ENGLISH)
        val day = LocalDate.of(2026, 12, 26)
        assertEquals(listOf("6:00", "6\u00A0AM", "6:30\u00A0PM"), listOf(long.hour(6), short.hour(6), short.clock(18.5f)))
        assertEquals(listOf("Sat 26", "Saturday 26", "Dec 26"), listOf(long.day(day, false), long.day(day, true), long.date(day)))
        assertEquals(listOf("52%", "2.2\u00A0km", "1.4\u00A0mi"), listOf(long.percent(52), long.distance(2200.0), short.distance(2200.0)))
    }

    @Test
    fun writesDatesInSpanish() {
        val formats = Formats(Settings(), SPANISH)
        val day = LocalDate.of(2026, 12, 26)
        assertEquals(listOf("Sáb 26", "Sábado 26", "26 dic"), listOf(formats.day(day, false), formats.day(day, true), formats.date(day)))
        assertEquals("52\u00A0%", formats.percent(52))
    }

    /** Or a line could end with the number and leave its unit on the next one. */
    @Test
    fun noTextSeparatesANumberFromItsUnit() {
        for (folder in listOf("values", "values-es")) {
            val lines = File("src/main/res/$folder/strings.xml").readLines()
            assertEquals(folder, emptyList<String>(), lines.filter { Regex("""%(\d\$)?d """) in it })
        }
        for (locale in listOf(SPANISH, Locale.ENGLISH)) for (wind in WindUnit.entries) for (clock24h in listOf(true, false)) {
            val formats = Formats(Settings(wind = wind, clock24h = clock24h), locale)
            val texts = listOf(
                formats.wind(36.0), formats.hour(16), formats.clock(16.5f), formats.percent(52), formats.distance(850.0),
                formats.distance(2200.0), formats.distance(47_420.0), formats.millimeters(1.2), formats.pressure(1020.0),
                formats.elevation(651.0),
            )
            assertEquals(emptyList<String>(), texts.filter { ' ' in it })
        }
    }

    private companion object {
        val SPANISH: Locale = Locale.forLanguageTag("es")
    }
}
