package com.pixelweather.app.scene

import com.pixelweather.app.model.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Compares the clear-sky scenes, pixel by pixel, with frames saved before the renderer was split
 * into layers. If the clear scenes change on purpose, delete [REFERENCE] and run the test twice:
 * the first run writes the file again and fails.
 */
class SceneReferenceTest {

    private class Case(val name: String, val width: Int, val height: Int, val input: SceneInput)

    @Test
    fun clearScenesMatchTheSavedFrames() {
        val cases = cases()
        if (!REFERENCE.exists()) {
            REFERENCE.parentFile?.mkdirs()
            DataOutputStream(GZIPOutputStream(REFERENCE.outputStream()).buffered()).use { out ->
                for (case in cases) render(case).forEach(out::writeInt)
            }
            fail("Reference frames written to $REFERENCE. Run the test again.")
        }
        DataInputStream(GZIPInputStream(REFERENCE.inputStream()).buffered()).use { saved ->
            for (case in cases) {
                val changed = render(case).count { it != saved.readInt() }
                assertEquals("Pixels changed in ${case.name}", 0, changed)
            }
            assertEquals("Unread reference frames", -1, saved.read())
        }
    }

    private fun render(case: Case): IntArray {
        val buffer = PixelBuffer(case.width, case.height)
        SceneRenderer(case.width, case.height, case.height - PANEL).render(case.input, buffer)
        return buffer.pixels
    }

    private fun cases(): List<Case> = buildList {
        for (hour in listOf(0f, 7f, 7.6f, 13f, 19f, 20f, 22f)) {
            for (time in listOf(0f, 13.5f, 61.2f)) add(Case("$hour h at $time s", 200, 345, input(hour, time)))
        }
        for ((width, height) in listOf(180 to 230, 224 to 392)) {
            for (hour in listOf(7f, 13f, 19f, 22f)) {
                add(Case("$hour h in $width x $height", width, height, input(hour, 4.3f)))
            }
        }
        val wipe = PaletteWipe(originX = 160f, originY = 300f, reach = 340f, progress = 0.5f)
        add(
            Case(
                "dusk to night", 200, 345,
                input(20f, 13.5f).copy(look = clear(ScenePhase.NIGHT), previousLook = clear(ScenePhase.DUSK), wipe = wipe),
            ),
        )
    }

    private fun input(hour: Float, time: Float) =
        SceneInput(hour, SUNRISE, SUNSET, time, clear(ScenePhase.of(hour, SUNRISE, SUNSET)))

    private fun clear(phase: ScenePhase) = SceneLook(phase, WeatherCondition.CLEAR)

    private companion object {
        val REFERENCE = File("src/test/resources/clear-scenes.bin.gz")
        const val PANEL = 78
        const val SUNRISE = 6.6f
        const val SUNSET = 19.9f
    }
}
