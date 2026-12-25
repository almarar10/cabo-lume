package com.pixelweather.app

import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily as SystemFontFamily
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.pixelweather.app.data.City
import com.pixelweather.app.data.Settings
import com.pixelweather.app.data.TemperatureUnit
import com.pixelweather.app.data.WindUnit
import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.SceneLook
import com.pixelweather.app.scene.ScenePalette
import com.pixelweather.app.scene.ScenePhase
import com.pixelweather.app.ui.WeatherRoute
import com.pixelweather.app.ui.WeatherViewModel
import com.pixelweather.app.ui.letterFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Nothing on the main screen may be cut, whatever the size, the text scale and the font of the phone. */
class LayoutTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private data class Phone(val width: Int, val height: Int, val fontScale: Float)

    private val phones = listOf(
        Phone(360, 640, 1f), Phone(360, 640, 1.3f), Phone(360, 780, 1.3f), Phone(393, 851, 1f), Phone(411, 914, 1.3f),
        Phone(411, 914, 2f),
    )

    @Test
    fun nothingIsCutWithTheFontOfTheSystem() = check(FontFamily.Default, "es", "Humedad")

    @Test
    fun nothingIsCutInEnglish() = check(FontFamily.Default, "en", "Humidity")

    /**
     * Some phones have a font without space, or with it in another font. A line with a space is then
     * taller than the rest, also if its height is set.
     */
    @Test
    fun nothingIsCutWhenTheSpaceComesFromATallerFont() = check(FontFamily(tallSpaces()), "es", "Humedad")

    /** In those phones [letterFamily] takes the space from the font of the letters, so the lines are close again. */
    @Test
    fun aSpaceDoesNotMakeTheLinesTaller() {
        assertNull("this font needs no change", letterFamily(Typeface.SANS_SERIF))
        val families = listOf(FontFamily(tallSpaces()), letterFamily(tallSpaces())!!)
        val heights = mutableMapOf<Pair<Int, String>, Int>()
        val texts = listOf("a b\na b", "ab\nab")
        compose.setContent {
            Column {
                for ((i, family) in families.withIndex()) for (text in texts) {
                    Text(text, fontFamily = family, onTextLayout = { heights[i to text] = it.size.height })
                }
            }
        }
        compose.waitForIdle()
        val (before, after) = families.indices.map { heights.getValue(it to texts[0]) - heights.getValue(it to texts[1]) }
        assertTrue("the font of the test has no tall space: $heights", before > 0)
        assertEquals("$heights", 0, after)
    }

    private fun check(font: FontFamily, language: String, humidity: String) {
        var phone by mutableStateOf(phones.first())
        val settings = Settings(TemperatureUnit.FAHRENHEIT, WindUnit.KMH, clock24h = false, animations = false)
        val models = listOf(City.DEFAULT, LONG_NAME).map {
            WeatherViewModel(FakeCities(it), FakeSettings(settings), FakeLocation(), FIXED_CLOCK)
        }
        var model by mutableStateOf(models.first())
        compose.setContent {
            key(phone, model) {
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.ForcedSize(DpSize(phone.width.dp, phone.height.dp)) then
                        DeviceConfigurationOverride.FontScale(phone.fontScale) then
                        DeviceConfigurationOverride.Locales(LocaleList(language)),
                ) {
                    CompositionLocalProvider(LocalTextStyle provides TextStyle(fontFamily = font)) { WeatherRoute(model) }
                }
            }
        }
        val problems = mutableListOf<String>()
        for (next in models) for (size in phones) {
            model = next
            phone = size
            compose.waitUntil(5_000) { compose.onAllNodesWithText(humidity, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
            compose.waitForIdle()
            problems += textsCut().map { "$size: $it" }
            problems += unevenDays().map { "$size: $it" }
            Thread.sleep(SCENE_MILLIS)
            problems += headingProblems(next.state.value.content.city!!.name).map { "$size: $it" }
        }
        assertEquals("", problems.distinct().joinToString("\n"))
    }

    /** The same line of all the days is at the same height, with a space in its text or without it. */
    private fun unevenDays(): List<String> {
        val days = compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).fetchSemanticsNodes()
        val lines = days.map { day ->
            compose.onAllNodes(hasParent(SemanticsMatcher("is this day") { it.id == day.id }), useUnmergedTree = true)
                .fetchSemanticsNodes().mapNotNull { node -> node.layout()?.let { node.positionInRoot.y + it.firstBaseline } }
        }
        return if (lines.distinct().size > 1) listOf("the days are not in line: $lines") else emptyList()
    }

    /** The moon has the colour of the text, so it must not be behind it. Its lines must be close too. */
    private fun headingProblems(city: String): List<String> {
        val heading = compose.onNode(hasContentDescription("$city.", substring = true) and hasClickAction()).fetchSemanticsNode()
        val glow = ScenePalette.of(SceneLook(ScenePhase.NIGHT, WeatherCondition.CLEAR)).glow
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        val bounds = heading.boundsInRoot
        val density = compose.density.density
        var longest = 0
        for (y in bounds.top.toInt() until bounds.bottom.toInt()) {
            var run = 0
            for (x in bounds.left.toInt() until bounds.right.toInt()) {
                run = if (pixels[x, y].toArgb() == glow) run + 1 else 0
                longest = maxOf(longest, run)
            }
        }
        return buildList {
            if (longest > 16 * density) add("the moon is behind '$city'")
            // Two lines of name and two of sky, of 20 sp at most, at the largest scale.
            if (bounds.height > 4 * 20 * 1.3f * 1.2f * density) add("the lines of '$city' are too far apart: ${bounds.height / density} dp")
        }
    }

    private fun textsCut(): List<String> {
        val hasText = SemanticsMatcher("has text") { SemanticsProperties.Text in it.config }
        val texts = compose.onAllNodes(hasText, useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(texts.size > 10)
        return texts.flatMap { node ->
            val text = node.config[SemanticsProperties.Text].joinToString()
            val layout = node.layout() ?: return@flatMap emptyList()
            val button = node.clickableAncestor()
            buildList {
                // Letters go from about the size of the font over the baseline to a quarter of it below.
                val size = with(layout.layoutInput.density) { layout.layoutInput.style.fontSize.toPx() }
                val baseline = node.positionInRoot.y + layout.firstBaseline
                val lastBaseline = node.positionInRoot.y + layout.lastBaseline
                if (button != null) {
                    val bounds = button.boundsInRoot
                    if (baseline - 0.75f * size < bounds.top) add("'$text' is cut at the top")
                    if (lastBaseline + 0.15f * size > bounds.bottom) add("'$text' is cut at the bottom")
                }
                if (layout.isLineEllipsized(layout.lineCount - 1)) add("'$text' does not fit")
                if (layout.maxLines() == 1 && layout.getLineRight(0) > node.size.width + 2) add("'$text' is too wide")
            }
        }
    }

    private fun TextLayoutResult.maxLines() = layoutInput.maxLines

    private fun SemanticsNode.layout(): TextLayoutResult? {
        val results = mutableListOf<TextLayoutResult>()
        config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        return results.firstOrNull()
    }

    private fun SemanticsNode.clickableAncestor(): SemanticsNode? =
        generateSequence(this) { it.parent }.firstOrNull { SemanticsActions.OnClick in it.config }

    private companion object {
        /** Enough for the scene to draw the new size. */
        const val SCENE_MILLIS = 300L
    }

    private fun tallSpaces(): Typeface {
        // The first one has neither letters nor space, and the second one only the space: the letters come from Roboto.
        val (symbols, tall) = listOf("NotoSansSymbols-Regular-Subsetted.ttf", "NotoSansMyanmar-Regular.otf").map {
            SystemFontFamily.Builder(Font.Builder(File("/system/fonts/$it")).build()).build()
        }
        return Typeface.CustomFallbackBuilder(symbols).addCustomFallback(tall).build()
    }
}
