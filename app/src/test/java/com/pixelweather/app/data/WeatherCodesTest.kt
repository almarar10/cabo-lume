package com.pixelweather.app.data

import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.model.WeatherCondition.CLEAR
import com.pixelweather.app.model.WeatherCondition.CLOUDY
import com.pixelweather.app.model.WeatherCondition.FOG
import com.pixelweather.app.model.WeatherCondition.PARTLY_CLOUDY
import com.pixelweather.app.model.WeatherCondition.RAIN
import com.pixelweather.app.model.WeatherCondition.SNOW
import com.pixelweather.app.model.WeatherCondition.THUNDERSTORM
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherCodesTest {

    @Test
    fun everyDocumentedCodeHasItsCondition() {
        val expected: Map<WeatherCondition, List<Int>> = mapOf(
            CLEAR to listOf(0, 1),
            PARTLY_CLOUDY to listOf(2),
            CLOUDY to listOf(3),
            FOG to listOf(45, 48),
            RAIN to listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82),
            SNOW to listOf(71, 73, 75, 77, 85, 86),
            THUNDERSTORM to listOf(95, 96, 97, 99),
        )
        for ((condition, codes) in expected) {
            for (code in codes) assertEquals("code $code", condition, weatherConditionOf(code))
        }
    }

    @Test
    fun unknownOrMissingCodesReadAsCloudy() {
        for (code in listOf(-1, 4, 44, 50, 100, 9999, null)) {
            assertEquals("code $code", CLOUDY, weatherConditionOf(code))
        }
    }
}
