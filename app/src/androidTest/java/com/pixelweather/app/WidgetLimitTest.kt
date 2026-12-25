package com.pixelweather.app

import android.Manifest
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Bitmap
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelweather.app.data.City
import com.pixelweather.app.data.ForecastResult
import com.pixelweather.app.data.Settings
import com.pixelweather.app.model.advice
import com.pixelweather.app.widget.WeatherWidget
import com.pixelweather.app.widget.WidgetMetrics
import com.pixelweather.app.widget.WidgetPainter
import com.pixelweather.app.widget.WidgetPictures
import com.pixelweather.app.widget.WidgetUpdater
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** With real widgets: here Android does reject the ones with too many pictures. */
class WidgetLimitTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val manager = AppWidgetManager.getInstance(context)
    private val host = AppWidgetHost(context, 53)
    private val screen = context.resources.displayMetrics
    private lateinit var ids: List<Int>

    /** From the smallest widget to the whole screen. */
    private val sizes = buildList {
        val least = Pair((150 * screen.density).toInt(), (110 * screen.density).toInt())
        for (i in 0..3) for (j in 0..3) {
            add(Pair(least.first + (screen.widthPixels - least.first) * i / 3, least.second + (screen.heightPixels - least.second) * j / 3))
        }
    }

    @Before
    fun addThreeWidgets() {
        instrumentation.uiAutomation.adoptShellPermissionIdentity(Manifest.permission.BIND_APPWIDGET)
        ids = List(3) { host.allocateAppWidgetId() }
        for (id in ids) assertTrue(manager.bindAppWidgetIdIfAllowed(id, ComponentName(context, WeatherWidget::class.java)))
    }

    @After
    fun removeThem() {
        host.deleteHost()
        instrumentation.uiAutomation.dropShellPermissionIdentity()
    }

    @Test
    fun everySizeIsAcceptedAtOnceInAllTheWidgets() {
        val limit = WidgetPictures.limit(context)
        val forecast = forecast()
        for ((width, height) in sizes) for (id in ids) {
            val expected = WidgetPictures.attempts(width, height, animated = true, limit).first()
            assertEquals("$width x $height", expected, painter(id, width, height).show(manager, forecast, 13, true, forecast.forecast.advice(13)))
        }
    }

    @Test
    fun ifAndroidRejectsItTheWidgetIsShownWithLess() {
        val (width, height) = screen.widthPixels to screen.heightPixels
        val tooMuch = RemoteViews(context.packageName, R.layout.widget_weather).apply {
            repeat(2) {
                val frame = RemoteViews(context.packageName, R.layout.widget_frame)
                frame.setImageViewBitmap(R.id.widget_image, createBitmap(width, height))
                addView(R.id.widget_scene, frame)
            }
        }
        assertThrows(IllegalArgumentException::class.java) { manager.updateAppWidget(ids[0], tooMuch) }
        val shown = painter(ids[0], width, height).show(manager, forecast(), 13, true, null, limit = Long.MAX_VALUE)
        assertEquals("$shown", 1, shown.count)
    }

    /** Each picture has the size of the widget, so nothing scales it, and each cell only one colour. */
    @Test
    fun thePixelsStaySharp() {
        for ((width, height) in sizes) for (fullColour in listOf(true, false)) {
            val views = painter(ids[0], width, height).forecast(forecast(), 13, true, null, WidgetPictures(1, fullColour))
            val picture = instrumentation.run { lateinit var it: Bitmap; runOnMainSync { it = views.picture() }; it }
            assertEquals(width to height, picture.width to picture.height)
            val metrics = WidgetMetrics.fit(width, height)
            // The bars: there is no text over them. Without the round corners.
            for (row in metrics.groundY until metrics.rows - 1) for (column in metrics.columns / 5 until metrics.columns * 4 / 5) {
                val (left, top) = column * metrics.cell to row * metrics.cell
                val color = picture.getPixel(left, top)
                for (y in 0 until metrics.cell) for (x in 0 until metrics.cell) {
                    if (picture.getPixel(left + x, top + y) != color) throw AssertionError("$width x $height: cell $column, $row")
                }
            }
        }
    }

    /** Without a handler, this would close the app and with it the test. */
    @Test
    fun aFailureOfTheWidgetDoesNotCloseTheApp() = runBlocking {
        WidgetUpdater.scope.launch { error("Made up by the test") }.join()
        WidgetUpdater.scope.launch { throw OutOfMemoryError("Made up by the test") }.join()
        assertTrue(WidgetUpdater.scope.launch {}.also { it.join() }.isCompleted)
    }

    private fun painter(id: Int, width: Int, height: Int) = WidgetPainter(context, id, width, height, Settings())

    private fun forecast() = runBlocking { FakeCities(City.DEFAULT).getForecast() as ForecastResult.Available }

    private fun RemoteViews.picture(): Bitmap {
        val scene = apply(context, FrameLayout(context)).findViewById<ViewGroup>(R.id.widget_scene)
        return scene.getChildAt(0).findViewById<ImageView>(R.id.widget_image).drawable.toBitmap()
    }
}
