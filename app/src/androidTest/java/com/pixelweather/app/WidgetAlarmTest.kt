package com.pixelweather.app

import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelweather.app.widget.WidgetUpdater
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Each widget has its own clock. The ids are made up: Android ignores what is painted in them. */
class WidgetAlarmTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val widgets = intArrayOf(900_001, 900_002)

    /** Before too: the tests with real widgets leave the alarm of the next hour. */
    @Before
    @After
    fun stop() {
        WidgetUpdater.forget(context, widgets)
        WidgetUpdater.stop(context)
    }

    @Test
    fun aWidgetDoesNotTakeTheAlarmOfAnother() = runBlocking {
        val (first, second) = widgets.map { intArrayOf(it) }
        WidgetUpdater.paint(context, first, hour = 20)
        assertEquals(1, alarms())
        // The return of the first one to the current hour, and the next hour of all.
        WidgetUpdater.paint(context, second)
        assertEquals(2, alarms())
        WidgetUpdater.paint(context, second, hour = 21)
        assertEquals(3, alarms())

        WidgetUpdater.forget(context, first)
        assertEquals(2, alarms())
    }

    private fun alarms(): Int {
        val output = instrumentation.uiAutomation.executeShellCommand("dumpsys alarm")
        val dump = ParcelFileDescriptor.AutoCloseInputStream(output).bufferedReader().use { it.readText() }
        return Regex("""RTC #\d+: Alarm\{[^}]* ${Regex.escape(context.packageName)}\}\s+tag=\S*REFRESH_WIDGETS""").findAll(dump).count()
    }
}
