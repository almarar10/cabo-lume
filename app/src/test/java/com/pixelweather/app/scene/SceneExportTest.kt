package com.pixelweather.app.scene

import com.pixelweather.app.model.DayForecast
import com.pixelweather.app.model.HourlyWeather
import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.widget.WidgetMetrics
import com.pixelweather.app.widget.WidgetRenderer
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import kotlin.math.abs

/**
 * Writes scenes as PNG to build/scene-previews, to review the art without a device. The
 * `exportScenes` Gradle task passes the hours, the weather and the instants; see AGENTS.md.
 */
class SceneExportTest {

    @Test
    fun exportsScenes() {
        val hours = option("sceneHour", "7,13,19,22").map { it.toFloat() }
        val conditions = option("sceneWeather", "all").flatMap(::conditions)
        val times = option("sceneTime", "13.5").map { it.toFloat() }
        val scale = option("sceneScale", "3").single().toInt()
        val moon = option("sceneMoon", "0.5").single().toFloat()
        val cold = option("sceneCold", "false").single().toBoolean()
        require(hours.all { it in 0f..23f }) { "sceneHour goes from 0 to 23" }
        require(scale in 1..8) { "sceneScale goes from 1 to 8" }

        val directory = File("build/scene-previews").apply { mkdirs() }
        val renderer = SceneRenderer(WIDTH, HEIGHT, GROUND)
        val buffer = PixelBuffer(WIDTH, HEIGHT)
        for (hour in hours) for (condition in conditions) for (time in times) {
            val phase = ScenePhase.of(hour, SUNRISE, SUNSET)
            val look = SceneLook(phase, condition, PuffinPose.of(phase, condition, cold))
            renderer.render(SceneInput(hour, SUNRISE, SUNSET, time, look, moonCycle = moon), buffer)
            drawTemperature(buffer, ScenePalette.of(look))
            val name = String.format(
                Locale.ROOT, "%s_%05.2fh_%07.2fs.png", condition.name.lowercase(Locale.ROOT), hour, time,
            )
            val file = File(directory, name)
            file.writeBytes(png(buffer, scale))
            assertTrue(file.length() > 0)
        }
    }

    /** Widgets of 4x2, 2x2 and 4x3 cells of a phone with density 3. */
    @Test
    fun exportsWidgets() {
        val hours = option("sceneHour", "7,13,19,22").map { it.toFloat().toInt() }
        val directory = File("build/scene-previews").apply { mkdirs() }
        for ((width, height) in listOf(1080 to 540, 510 to 540, 1080 to 860)) {
            val metrics = WidgetMetrics.fit(width, height)
            val renderer = WidgetRenderer(metrics)
            for (hour in hours) for (condition in option("sceneWeather", "all").flatMap(::conditions)) {
                val day = DayForecast("Madrid", SUNRISE, SUNSET, List(24) { HourlyWeather(it, 20 - abs(it - 14), condition) })
                val time = option("sceneTime", "13.5").first().toFloat()
                renderer.render(day, hour, day.hours[hour].temperatureCelsius, 0.5f, time)
                val name = "widget${width}x${height}_${condition.name.lowercase(Locale.ROOT)}_%02dh.png".format(Locale.ROOT, hour)
                File(directory, name).writeBytes(png(renderer.buffer, metrics.cell))
            }
        }
    }

    private fun option(name: String, default: String): List<String> =
        (System.getProperty(name) ?: default).split(',').map { it.trim() }

    private fun conditions(name: String): List<WeatherCondition> =
        if (name.equals("all", ignoreCase = true)) {
            WeatherCondition.entries
        } else {
            listOf(WeatherCondition.valueOf(name.uppercase(Locale.ROOT)))
        }

    private fun drawTemperature(target: PixelBuffer, palette: ScenePalette) {
        val digits = PixelBuffer(TemperatureRenderer.WIDTH, TemperatureRenderer.HEIGHT)
        TemperatureRenderer.render(digits, 18f, palette.glow, palette.ink)
        val left = target.width - 11 - digits.width
        val top = 14 - TemperatureRenderer.TOP_PADDING
        for (y in 0 until digits.height) for (x in 0 until digits.width) {
            val color = digits[x, y]
            if (color != 0) target.pixels[(y + top) * target.width + left + x] = color
        }
    }

    /** Minimal RGB encoder: javax.imageio is not on the Android compile classpath. */
    private fun png(buffer: PixelBuffer, scale: Int): ByteArray {
        val width = buffer.width * scale
        val height = buffer.height * scale
        val data = ByteArrayOutputStream()
        DeflaterOutputStream(data, Deflater()).use { out ->
            val row = ByteArray(1 + width * 3)
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val color = buffer[x / scale, y / scale]
                    row[1 + x * 3] = (color shr 16).toByte()
                    row[2 + x * 3] = (color shr 8).toByte()
                    row[3 + x * 3] = color.toByte()
                }
                out.write(row)
            }
        }
        val header = ByteArrayOutputStream()
        DataOutputStream(header).run {
            writeInt(width)
            writeInt(height)
            // 8 bits per channel, RGB, default compression and filter, not interlaced.
            write(byteArrayOf(8, 2, 0, 0, 0))
        }
        val file = ByteArrayOutputStream()
        DataOutputStream(file).run {
            write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
            chunk("IHDR", header.toByteArray())
            chunk("IDAT", data.toByteArray())
            chunk("IEND", ByteArray(0))
        }
        return file.toByteArray()
    }

    private fun DataOutputStream.chunk(type: String, content: ByteArray) {
        val name = type.toByteArray(Charsets.US_ASCII)
        val crc = CRC32().apply { update(name); update(content) }
        writeInt(content.size)
        write(name)
        write(content)
        writeInt(crc.value.toInt())
    }

    private companion object {
        /** Same proportions as the card on a tall phone. */
        const val WIDTH = 200
        const val HEIGHT = 345
        const val GROUND = HEIGHT - 78
        const val SUNRISE = 6.6f
        const val SUNSET = 19.9f
    }
}
