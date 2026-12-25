package com.pixelweather.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.os.Bundle
import android.util.Log
import androidx.annotation.StringRes
import androidx.core.net.toUri
import com.pixelweather.app.R
import com.pixelweather.app.data.OpenMeteoWeatherRepository
import com.pixelweather.app.data.StoredSettings
import com.pixelweather.app.data.inAppLanguage
import com.pixelweather.app.model.advice
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * The coast on the home screen, with the city selected in the app. It paints what is saved and asks
 * for a new forecast apart, when there is network. Tapping a bar shows its hour for a while.
 */
class WeatherWidget : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SHOW_HOUR -> {
                val id = intent.getIntExtra(EXTRA_WIDGET, AppWidgetManager.INVALID_APPWIDGET_ID)
                val hour = intent.getIntExtra(EXTRA_HOUR, 0)
                paint { WidgetUpdater.paint(context, intArrayOf(id), hour) }
            }
            ACTION_REFRESH -> {
                val id = intent.getIntExtra(EXTRA_WIDGET, AppWidgetManager.INVALID_APPWIDGET_ID)
                val all = id == AppWidgetManager.INVALID_APPWIDGET_ID
                paint { WidgetUpdater.paint(context, if (all) WidgetUpdater.ids(context) else intArrayOf(id)) }
            }
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        paint { WidgetUpdater.paint(context, ids) }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        paint { WidgetUpdater.paint(context, intArrayOf(id)) }

    override fun onDeleted(context: Context, ids: IntArray) = WidgetUpdater.forget(context, ids)

    /** The last widget is gone. */
    override fun onDisabled(context: Context) = WidgetUpdater.stop(context)

    private fun paint(work: suspend () -> Unit) {
        val pending = goAsync()
        WidgetUpdater.scope.launch {
            try {
                work()
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_SHOW_HOUR = "io.github.almarar10.cabolume.SHOW_HOUR"
        const val ACTION_REFRESH = "io.github.almarar10.cabolume.REFRESH_WIDGETS"
        const val EXTRA_WIDGET = "widget"
        const val EXTRA_HOUR = "hour"
    }
}

/** Downloads the forecast for the widgets. Android runs it when there is network. */
class WidgetRefreshJob : JobService() {
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        work = WidgetUpdater.scope.launch {
            try {
                OpenMeteoWeatherRepository.get(applicationContext).getForecast()
                WidgetUpdater.paint(applicationContext, WidgetUpdater.ids(applicationContext), download = false)
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return true
    }
}

/** When the clock of the city changes hour. Some zones are not at whole hours from UTC. */
internal fun nextHour(now: Instant, zone: ZoneId): Instant =
    now.atZone(zone).truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant()

/** @param download whether a forecast is going to be asked for, which waits until there is network. */
@StringRes
internal fun messageWithoutForecast(download: Boolean, online: Boolean): Int = when {
    !online -> R.string.error_offline
    download -> R.string.loading_forecast
    else -> R.string.no_data
}

internal object WidgetUpdater {
    private const val TAG = "CaboLumeWidget"

    /** The widget shares the process with the app: a failure here is only noted down. */
    val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e -> Log.e(TAG, "The widget failed", e) },
    )

    /** Two updates at once could leave the older one on the screen. */
    private val mutex = Mutex()

    private const val JOB_ID = 1
    private val REFRESH_INTERVAL = Duration.ofMinutes(30)
    private val OTHER_HOUR_TIME = Duration.ofMinutes(1)

    fun ids(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, WeatherWidget::class.java))

    /** After a change in the app: another city, other units or a new forecast. */
    fun refresh(context: Context) {
        val app = context.applicationContext
        scope.launch { paint(app, ids(app)) }
    }

    /**
     * Paints the saved forecast at the [hour] chosen by the user or, if null, at the current one.
     * If it is old and [download] is true, asks for another.
     */
    suspend fun paint(context: Context, ids: IntArray, hour: Int? = null, download: Boolean = true) = mutex.withLock {
        if (ids.isEmpty()) return@withLock
        val saved = OpenMeteoWeatherRepository.get(context).savedForecast()
        val settings = StoredSettings.create(context).settings.first()
        val old = saved == null || saved.age >= REFRESH_INTERVAL
        val manager = AppWidgetManager.getInstance(context)
        val localized = context.inAppLanguage()
        val now = Instant.now()
        val online = context.getSystemService(ConnectivityManager::class.java).activeNetwork != null
        for (id in ids) {
            // One that fails does not stop the others nor the next update.
            runCatching {
                val (width, height) = size(context, manager.getAppWidgetOptions(id))
                val painter = WidgetPainter(localized, id, width, height, settings)
                if (saved == null) {
                    val message = localized.getString(messageWithoutForecast(download, online))
                    manager.updateAppWidget(id, painter.message(message))
                } else {
                    val local = now.atZone(saved.zone)
                    val advice = if (saved.date == local.toLocalDate()) saved.forecast.advice(local.hour) else null
                    val shown = if (hour == null) advice else advice?.fromAnotherHour(local.hour)
                    painter.show(manager, saved, hour ?: local.hour, isNow = hour == null, shown)
                }
            }.onFailure { Log.e(TAG, "Widget $id could not be painted", it) }
        }
        // Not while the user looks at another hour: the new forecast would take it away. It is asked for later.
        if (old && download && hour == null) askForForecast(context)
        if (hour == null) {
            paintAgainAt(context, nextHour(now, saved?.zone ?: ZoneId.systemDefault()), refreshIntent(context))
        } else {
            for (id in ids) paintAgainAt(context, now + OTHER_HOUR_TIME, refreshIntent(context, id))
        }
    }

    /** These widgets are gone. */
    fun forget(context: Context, ids: IntArray) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        for (id in ids) alarms.cancel(refreshIntent(context, id))
    }

    fun stop(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(refreshIntent(context))
        context.getSystemService(JobScheduler::class.java).cancel(JOB_ID)
    }

    /** Size in pixels. Android gives a range: a phone in portrait has the least width and the most height. */
    private fun size(context: Context, options: Bundle): Pair<Int, Int> {
        val portrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        val width = options.getInt(
            if (portrait) AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,
        )
        val height = options.getInt(
            if (portrait) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,
        )
        val density = context.resources.displayMetrics.density
        return Pair(
            ((if (width > 0) width else DEFAULT_WIDTH_DP) * density).roundToInt(),
            ((if (height > 0) height else DEFAULT_HEIGHT_DP) * density).roundToInt(),
        )
    }

    private fun askForForecast(context: Context) {
        val jobs = context.getSystemService(JobScheduler::class.java)
        // Asking again would stop the one that is running.
        if (jobs.getPendingJob(JOB_ID) != null) return
        jobs.schedule(
            JobInfo.Builder(JOB_ID, ComponentName(context, WidgetRefreshJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .build(),
        )
    }

    /** Without waking the phone: nobody is looking at the widget then. */
    private fun paintAgainAt(context: Context, instant: Instant, intent: PendingIntent) =
        context.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, instant.toEpochMilli(), intent)

    /** Of all the widgets or, with an [id], of that one alone: a new alarm only replaces the one with the same intent. */
    private fun refreshIntent(context: Context, id: Int? = null): PendingIntent {
        val refresh = Intent(context, WeatherWidget::class.java).setAction(WeatherWidget.ACTION_REFRESH)
        // The data makes each intent different; the extras do not count for that.
        if (id != null) refresh.setData("widget:$id".toUri()).putExtra(WeatherWidget.EXTRA_WIDGET, id)
        return PendingIntent.getBroadcast(context, 0, refresh, PendingIntent.FLAG_IMMUTABLE)
    }

    private const val DEFAULT_WIDTH_DP = 320
    private const val DEFAULT_HEIGHT_DP = 160
}
