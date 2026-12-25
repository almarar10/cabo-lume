package com.pixelweather.app

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.pixelweather.app.data.Settings
import com.pixelweather.app.model.Advice
import com.pixelweather.app.model.Tip
import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.SceneLook
import com.pixelweather.app.scene.ScenePalette
import com.pixelweather.app.scene.ScenePhase
import com.pixelweather.app.ui.CardMetrics
import com.pixelweather.app.ui.Formats
import com.pixelweather.app.ui.PuffinBubble
import com.pixelweather.app.ui.adviceText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/** The hour in the bubble stays whole: «16» never goes on one line and «h» on the next. */
class BubbleTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private data class Bubble(val text: String, val width: Int, val fontScale: Float)

    @Test
    fun noLineEndsBetweenTheHourAndItsUnit() {
        val bubbles = texts().flatMap { text ->
            listOf(360, 393, 411).flatMap { width -> listOf(1f, 1.3f).map { Bubble(text, width, it) } }
        }
        val palette = ScenePalette.of(SceneLook(ScenePhase.DAY, WeatherCondition.CLEAR))
        val density = compose.density.density
        var bubble by mutableStateOf(bubbles.first())
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density, bubble.fontScale)) {
                val width = ((bubble.width - 24) * density).toInt()
                PuffinBubble(bubble.text, palette, CardMetrics.fit(width, width * 2)!!)
            }
        }
        val split = bubbles.filter {
            bubble = it
            val layouts = mutableListOf<TextLayoutResult>()
            val node = compose.onNodeWithText(it.text).fetchSemanticsNode()
            check(node.config[SemanticsActions.GetTextLayoutResult].action!!(layouts))
            val layout = layouts.single()
            (0 until layout.lineCount - 1).any { line -> it.text.substring(0, layout.getLineEnd(line)).trimEnd().last().isDigit() }
        }
        assertEquals(emptyList<Bubble>(), split)
    }

    /** Every tip with an hour, in the two languages and the two clocks. */
    private fun texts() = listOf("es", "en").flatMap { language ->
        val locale = Locale.forLanguageTag(language)
        val configuration = Configuration(compose.activity.resources.configuration).apply { setLocale(locale) }
        val context = compose.activity.createConfigurationContext(configuration)
        listOf(true, false).flatMap { clock24h ->
            val formats = Formats(Settings(clock24h = clock24h), locale)
            listOf(Tip.STORM, Tip.SNOW, Tip.UMBRELLA, Tip.BEST_HOUR).flatMap { tip ->
                listOf(8, 16).map { adviceText(Advice(tip, it), formats, context::getString) }
            }
        }
    }.distinct()
}
