package com.pixelweather.app

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.espresso.Espresso.pressBack
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.text.intl.LocaleList
import com.pixelweather.app.data.LocationResult
import com.pixelweather.app.data.Settings
import com.pixelweather.app.data.TemperatureUnit
import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.ui.WeatherRoute
import com.pixelweather.app.ui.WeatherViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The app from end to end, as a user moves through it. Only the network, the disk and the clock are fake. */
class JourneyTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val cities = FakeCities()
    private val settings = FakeSettings()
    private val location = FakeLocation()

    private fun open() {
        val model = WeatherViewModel(cities, settings, location, FIXED_CLOCK)
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList("es-ES"))) { WeatherRoute(model) }
        }
        compose.waitForIdle()
    }

    private fun waitFor(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun click(text: String) = compose.onNode(hasText(text) and hasClickAction()).performClick()

    private fun assertHour(expected: String) = compose.onNodeWithContentDescription("Hora del día").assert(
        SemanticsMatcher("is at $expected") { it.config[SemanticsProperties.StateDescription].startsWith("$expected,") },
    )

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assert(matcher: SemanticsMatcher) =
        also { assertEquals(matcher.description, true, matcher.matches(it.fetchSemanticsNode())) }

    @Test
    fun opensAtTheHourOfTheCityAndTheBarsMoveIt() {
        open()
        compose.onNodeWithContentDescription("Madrid. Noche despejada", substring = true).assertIsDisplayed()
        assertHour("2:00")
        compose.onNodeWithContentDescription("Hora del día").performTouchInput {
            swipe(center.copy(x = width * 0.2f), center.copy(x = width * 0.93f), 400)
        }
        assertHour("23:00")
    }

    @Test
    fun goesThroughTheDaysAndTheirList() {
        open()
        compose.onNodeWithContentDescription("Sábado 26. Lluvia", substring = true).performClick().assertIsSelected()
        assertHour("14:00")
        compose.onNodeWithContentDescription("Madrid. Lluvia", substring = true).assertIsDisplayed()

        click("Días")
        compose.onNode(hasText("Sábado 26") and isSelected()).assertIsDisplayed().assertTextContains("Lluvia 100\u00A0% · 12,0\u00A0mm")
        compose.onNodeWithText("Orientativo").performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("Viernes 8")).performScrollTo().performClick()
        waitFor("Previsión orientativa")
        compose.onNode(hasContentDescription("Viernes 8.", substring = true) and isSelected()).assertIsDisplayed()

        click("Días")
        compose.onNode(hasText("Hoy")).performScrollTo().performClick()
        assertHour("2:00")
        compose.onAllNodesWithText("Previsión orientativa").assertCountEquals(0)
    }

    @Test
    fun savesAFavouriteAndComesBackToIt() {
        open()
        compose.onNodeWithText("Guardar").assertIsOff().performClick()
        compose.onNodeWithText("Guardada").assertIsOn()
        compose.onNodeWithContentDescription("Madrid.", substring = true).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("tok")
        waitFor("Japón")
        compose.onNodeWithText("Lugares de GeoNames").assertIsDisplayed()
        compose.onNodeWithContentDescription("Tokio en favoritos").assertIsOff().performClick().assertIsOn()
        click("Tokio")
        compose.onNodeWithContentDescription("Tokio. Amanecer 8:36", substring = true).assertIsDisplayed()
        assertHour("10:00")

        click("Favoritos")
        waitFor("10:40 · 8°")
        compose.onNodeWithText("2:40 · 8°", substring = true).assertExists()
        click("Madrid")
        assertHour("2:00")
        click("Favoritos")
        compose.onNodeWithContentDescription("Madrid en favoritos").performClick()
        compose.onAllNodesWithText("Madrid").assertCountEquals(0)
        pressBack()
        compose.onNodeWithText("Guardar").assertIsOff()
    }

    @Test
    fun searchSaysWhenThereIsNothingOrNoNetwork() {
        open()
        compose.onNodeWithContentDescription("Madrid.", substring = true).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("xyz")
        waitFor("Sin resultados")
        cities.online = false
        compose.onNode(hasSetTextAction()).performTextInput("w")
        waitFor("Sin conexión")
        click("Cerrar")
        compose.onNodeWithContentDescription("Madrid.", substring = true).assertIsDisplayed()
    }

    @Test
    fun theSettingsChangeTheCardAtOnce() {
        open()
        click("Ajustes")
        click("°F")
        click("m/s")
        click("12\u00A0h")
        assertEquals(TemperatureUnit.FAHRENHEIT, settings.settings.value.temperature)
        pressBack()
        assertHour("2:00\u00A0a.m.")
        compose.onNodeWithText("28,9\u00A0m/s", substring = true).assertExists()
        compose.onNodeWithContentDescription("34\u00A0grados", substring = true).assertExists()
    }

    @Test
    fun theDetailsShowEveryFigure() {
        open()
        click("Humedad")
        for (text in listOf("Hoy a las 2:00", "1020\u00A0hPa", "del oeste", "9\u00A0h 18\u00A0min", "Llena", "651\u00A0m", "UTC +01:00")) {
            compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
        pressBack()
        compose.onNodeWithContentDescription("Hora del día").assertIsDisplayed()
    }

    @Test
    fun thePuffinGivesAnAdviceForEachDay() {
        open()
        compose.onNodeWithText("Hace frío. Ponte el abrigo").assertIsDisplayed()
        compose.onNodeWithContentDescription("Sábado 26. Lluvia", substring = true).performClick()
        compose.onNodeWithText("Lluvia: 8\u00A0h. Lleva paraguas").assertIsDisplayed()
    }

    @Test
    fun playsTheDayAndStops() {
        open()
        compose.onNodeWithContentDescription("Reproducir el día").performClick()
        // While it plays the screen is never idle, and the test would wait until the end.
        compose.mainClock.autoAdvance = false
        Thread.sleep(3_000)
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithContentDescription("Parar").performClick()
        compose.mainClock.autoAdvance = true
        compose.onNodeWithContentDescription("Reproducir el día").assertIsDisplayed()
        val stopped = hour()
        assertTrue("stopped at $stopped", stopped in 3..20)
        Thread.sleep(1_000)
        assertEquals(stopped, hour())
    }

    private fun hour() = compose.onNodeWithContentDescription("Hora del día").fetchSemanticsNode()
        .config[SemanticsProperties.StateDescription].substringBefore(':').toInt()

    @Test
    fun recoversFromAFailure() {
        cities.online = false
        open()
        compose.onNodeWithText("Sin conexión ni datos guardados.").assertIsDisplayed()
        cities.online = true
        click("Reintentar")
        waitFor("Humedad")
        assertHour("2:00")
    }

    @Test
    fun usesTheLocationOrSaysWhyNot() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.grantRuntimePermission(compose.activity.packageName, Manifest.permission.ACCESS_COARSE_LOCATION)
        open()
        click("Favoritos")
        location.result = LocationResult.Disabled
        click("Usar mi ubicación")
        waitFor("está apagada")
        location.result = LocationResult.Found(LONG_NAME)
        click("Usar mi ubicación")
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasContentDescription(LONG_NAME.name, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        assertHour("1:00")
    }

    /** The animation on, through every weather by day and by night. */
    @Test
    fun drawsEveryWeather() {
        settings.settings.value = Settings()
        for (condition in WeatherCondition.entries) {
            cities.condition = condition
            if (condition == WeatherCondition.entries.first()) open() else reload()
            for (x in listOf(0.2f, 0.6f, 0.93f)) {
                compose.onNodeWithContentDescription("Hora del día").performTouchInput {
                    down(center.copy(x = width * x))
                    up()
                }
                Thread.sleep(300)
            }
        }
    }

    /** Another city and back, to ask for the forecast again. */
    private fun reload() {
        val next = if (cities.selectedCity.value.id == TOKYO.id) "Madrid" else "Tokio"
        compose.onNodeWithContentDescription("${cities.selectedCity.value.name}.", substring = true).performClick()
        compose.onNode(hasSetTextAction()).performTextInput(next)
        waitFor(if (next == "Tokio") "Japón" else "Comunidad")
        compose.onNode(hasText(next) and hasClickAction() and !hasSetTextAction()).performClick()
        waitFor("Humedad")
    }
}
