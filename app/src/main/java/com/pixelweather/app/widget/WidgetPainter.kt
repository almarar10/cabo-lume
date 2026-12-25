package com.pixelweather.app.widget

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.text.LineBreaker
import android.net.Uri
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.Log
import android.widget.RemoteViews
import androidx.core.graphics.withTranslation
import com.pixelweather.app.MainActivity
import com.pixelweather.app.R
import com.pixelweather.app.data.ForecastResult
import com.pixelweather.app.data.Settings
import com.pixelweather.app.model.Advice
import com.pixelweather.app.model.Moon
import com.pixelweather.app.scene.PuffinSpot
import com.pixelweather.app.scene.ScenePalette
import com.pixelweather.app.scene.ScenePhase
import com.pixelweather.app.scene.SpeechBubble
import com.pixelweather.app.scene.TemperatureRenderer
import com.pixelweather.app.ui.Formats
import com.pixelweather.app.ui.adviceText
import com.pixelweather.app.ui.skyName
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

/** Turns a forecast into the views of a widget of [width] x [height] pixels. */
internal class WidgetPainter(
    private val context: Context,
    private val id: Int,
    private val width: Int,
    private val height: Int,
    private val settings: Settings,
) {
    private val resources = context.resources
    /** Pixels in a dp. Not "density": inside a [TextPaint] that is the one of the paint, always 1. */
    private val dp = resources.displayMetrics.density
    private val formats = Formats(settings, Locale.forLanguageTag(context.getString(R.string.language)))

    /** Before the first forecast, or if there is none. */
    fun message(text: String) = RemoteViews(context.packageName, R.layout.widget_message).apply {
        setTextViewText(R.id.widget_text, text)
        setOnClickPendingIntent(android.R.id.background, openApp())
    }

    /**
     * Shows the best version of the widget that Android accepts, and returns its pictures.
     *
     * @param isNow false if the user is looking at another hour.
     * @param advice what the puffin says, if there is room for it.
     */
    fun show(
        manager: AppWidgetManager, result: ForecastResult.Available, hour: Int, isNow: Boolean, advice: Advice?,
        limit: Long = WidgetPictures.limit(context),
    ): WidgetPictures {
        val attempts = WidgetPictures.attempts(width, height, settings.animations, limit)
        for (pictures in attempts.dropLast(1)) {
            try {
                manager.updateAppWidget(id, forecast(result, hour, isNow, advice, pictures))
                return pictures
            } catch (e: RuntimeException) {
                Log.w(TAG, "Widget of $width x $height rejected with $pictures", e)
            } catch (e: OutOfMemoryError) {
                Log.w(TAG, "No memory for a widget of $width x $height with $pictures", e)
            }
        }
        manager.updateAppWidget(id, forecast(result, hour, isNow, advice, attempts.last()))
        return attempts.last()
    }

    fun forecast(
        result: ForecastResult.Available, hour: Int, isNow: Boolean, advice: Advice?, pictures: WidgetPictures,
    ): RemoteViews {
        val day = result.forecast
        val look = WidgetRenderer.look(day, hour)
        val palette = ScenePalette.of(look)
        val metrics = WidgetMetrics.fit(width, height)
        val degrees = formats.degrees(day.hours[hour].exactCelsius)
        val time = if (isNow) context.getString(R.string.widget_now) else formats.hour(hour)
        val sky = context.getString(skyName(look.condition, look.phase != ScenePhase.NIGHT))
        val age = result.age.toHours().toInt().takeIf { it >= OLD_HOURS }
            ?.let { context.getString(R.string.data_hours_old, it).replaceFirstChar(Char::uppercase) }

        val tip = advice?.let { adviceText(it, formats, context::getString) }

        val renderer = WidgetRenderer(metrics)
        val left = (metrics.cell * textLeft(degrees)).toFloat()
        val lines = lines(Texts(day.cityName, time, sky, age), palette, left, metrics)
        val textBottom = max(WidgetRenderer.DIGITS_BOTTOM, ceil(lines.last().bottom / metrics.cell).toInt())
        val moonCycle = Moon.on(result.date).cycleFrom(result.city.latitude)
        val bitmaps = WidgetRenderer.times(look, pictures.count).map { seconds ->
            renderer.render(day, hour, degrees, moonCycle, seconds, textBottom)
            picture(renderer, metrics, pictures.fullColour) { canvas ->
                for (line in lines) canvas.drawText(line.text, left, line.baseline, line.paint)
                if (tip != null && renderer.fitsPuffin(textBottom)) {
                    drawBubble(canvas, tip, palette, metrics, highest = max(textBottom, renderer.towerBottom))
                }
            }
        }

        return RemoteViews(context.packageName, R.layout.widget_weather).apply {
            removeAllViews(R.id.widget_scene)
            for (index in WidgetRenderer.order(look, bitmaps.size)) {
                val frame = RemoteViews(context.packageName, R.layout.widget_frame)
                frame.setImageViewBitmap(R.id.widget_image, bitmaps[index])
                addView(R.id.widget_scene, frame)
            }
            setInt(R.id.widget_scene, "setFlipInterval", if (look.isNight) NIGHT_FLIP_MILLIS else DAY_FLIP_MILLIS)
            val temperature = resources.getQuantityString(R.plurals.degrees, degrees, degrees)
            setContentDescription(
                android.R.id.background,
                "${day.cityName}. " + context.getString(R.string.selection, time, temperature, sky) +
                    tip?.let { ". $it" }.orEmpty(),
            )
            setOnClickPendingIntent(android.R.id.background, openApp())
            addHours(result, metrics)
        }
    }

    /** One zone for each bar, that shows its hour. */
    private fun RemoteViews.addHours(result: ForecastResult.Available, metrics: WidgetMetrics) {
        val track = metrics.track
        val gap = (track.stride - track.barWidth) / 2
        val left = (track.barLeft(0) - gap) * metrics.cell
        val right = width - left - track.stride * result.forecast.hours.size * metrics.cell
        setViewPadding(R.id.widget_hours, left.coerceAtLeast(0), 0, right.coerceAtLeast(0), 0)
        removeAllViews(R.id.widget_hours)
        for (entry in result.forecast.hours) {
            val zone = RemoteViews(context.packageName, R.layout.widget_hour)
            val show = Intent(context, WeatherWidget::class.java)
                .setAction(WeatherWidget.ACTION_SHOW_HOUR)
                // The data makes each intent different; the extras do not count for that.
                .setData(Uri.parse("widget:$id/${entry.hour}"))
                .putExtra(WeatherWidget.EXTRA_WIDGET, id)
                .putExtra(WeatherWidget.EXTRA_HOUR, entry.hour)
            zone.setOnClickPendingIntent(R.id.widget_hour, PendingIntent.getBroadcast(context, 0, show, FLAGS))
            zone.setContentDescription(R.id.widget_hour, formats.hour(entry.hour))
            addView(R.id.widget_hours, zone)
        }
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS,
    )

    /** First column free at the right of the temperature. */
    private fun textLeft(degrees: Int) =
        WidgetMetrics.MARGIN + TemperatureRenderer.WIDTH - TemperatureRenderer.contentLeft(degrees) + TEXT_GAP

    private class Texts(val city: String, val time: String, val sky: String, val age: String?)

    private class Line(val text: String, val paint: TextPaint, val baseline: Float) {
        val bottom get() = baseline + paint.fontMetrics.descent
    }

    private fun picture(renderer: WidgetRenderer, metrics: WidgetMetrics, fullColour: Boolean, drawOver: (Canvas) -> Unit): Bitmap {
        val columns = metrics.columns
        val rows = metrics.rows
        val small = Bitmap.createBitmap(renderer.buffer.pixels, columns, rows, Bitmap.Config.ARGB_8888)
        val picture = Bitmap.createBitmap(width, height, if (fullColour) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565)
        val canvas = Canvas(picture)
        val cells = Rect(0, 0, columns * metrics.cell, rows * metrics.cell)
        canvas.drawBitmap(small, null, cells, Paint().apply { isFilterBitmap = false; isDither = false })
        drawOver(canvas)
        // With fewer shades there is no transparency: the home screen rounds the corners, since Android 12.
        if (fullColour) clearCorners(canvas)
        return picture
    }

    /** @param share of the height of the digits. */
    private fun paint(share: Float, minimum: Float, color: Int, metrics: WidgetMetrics) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        val digits = (WidgetRenderer.DIGITS_ROWS * metrics.cell).toFloat()
        val fontScale = resources.configuration.fontScale.coerceIn(1f, MAX_FONT_SCALE)
        textSize = (digits * share).coerceIn(minimum * dp, 2 * minimum * dp) * fontScale
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        this.color = color
    }

    /** City, hour, sky and age of the data, one under the other. */
    private fun lines(texts: Texts, palette: ScenePalette, left: Float, metrics: WidgetMetrics): List<Line> {
        val title = paint(0.38f, 14f, palette.glow, metrics).apply { setShadowLayer(dp, dp, dp, palette.ink) }
        val body = paint(BODY_SHARE, BODY_MINIMUM, palette.glow, metrics).apply { setShadowLayer(dp, dp, dp, palette.ink) }
        val room = width - left - WidgetMetrics.MARGIN * metrics.cell

        val together = context.getString(R.string.widget_line, texts.time, texts.sky)
        val lines = buildList {
            add(texts.city to title)
            if (body.measureText(together) <= room) add(together to body) else {
                add(texts.time to body)
                add(texts.sky to body)
            }
            if (texts.age != null) add(texts.age to body)
        }
        var top = (WidgetRenderer.DIGITS_TOP * metrics.cell).toFloat()
        return lines.map { (text, paint) ->
            val font = paint.fontMetrics
            val short = TextUtils.ellipsize(text, paint, room, TextUtils.TruncateAt.END).toString()
            Line(short, paint, baseline = top - font.ascent).also { top += font.descent - font.ascent }
        }
    }

    /** At the right of the puffin and never over [highest], a row. Without room for it, there is no bubble. */
    @SuppressLint("InlinedApi") // The constant is copied when compiling: it also works before Android 10.
    private fun drawBubble(canvas: Canvas, text: String, palette: ScenePalette, metrics: WidgetMetrics, highest: Int) {
        val cell = metrics.cell
        val left = PuffinSpot.right(metrics.columns) + SpeechBubble.TAIL
        val room = (metrics.columns - left - WidgetMetrics.MARGIN - 2 * SpeechBubble.PADDING) * cell
        val paint = paint(BODY_SHARE, BODY_MINIMUM, palette.ink, metrics)
        if (text.split(' ').any { paint.measureText(it) > room }) return
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, room)
            .setBreakStrategy(LineBreaker.BREAK_STRATEGY_BALANCED).setIncludePad(false).build()
        val textWidth = (0 until layout.lineCount).maxOf { layout.getLineWidth(it) }
        val columns = ceil(textWidth / cell).toInt() + 2 * SpeechBubble.PADDING
        val rows = max(ceil(layout.height.toFloat() / cell).toInt() + 2 * (SpeechBubble.PADDING - 1), SpeechBubble.MIN_ROWS)
        val top = metrics.puffinFeet - PuffinSpot.TAIL_ROW + SpeechBubble.TAIL_TO_BOTTOM - rows
        if (top < highest) return
        val fill = Paint()
        SpeechBubble.draw(columns, rows) { x, y, width, height, outline ->
            fill.color = if (outline) palette.ink else palette.glow
            val (cellX, cellY) = (left + x) * cell to (top + y) * cell
            canvas.drawRect(Rect(cellX, cellY, cellX + width * cell, cellY + height * cell), fill)
        }
        val textTop = top * cell + (rows * cell - layout.height) / 2f
        canvas.withTranslation(((left + SpeechBubble.PADDING) * cell).toFloat(), textTop) { layout.draw(this) }
    }

    private fun clearCorners(canvas: Canvas) {
        val radius = resources.getDimension(R.dimen.widget_radius)
        val corners = Path().apply {
            fillType = Path.FillType.INVERSE_WINDING
            addRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, Path.Direction.CW)
        }
        val eraser = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
        canvas.drawPath(corners, eraser)
    }

    private companion object {
        const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        const val TAG = "CaboLumeWidget"
        const val DAY_FLIP_MILLIS = 450
        const val NIGHT_FLIP_MILLIS = 1200
        const val TEXT_GAP = 6
        const val BODY_SHARE = 0.29f
        const val BODY_MINIMUM = 12f
        const val MAX_FONT_SCALE = 1.3f

        /** From this age on, the widget says how old the data is. */
        const val OLD_HOURS = 3
    }
}
