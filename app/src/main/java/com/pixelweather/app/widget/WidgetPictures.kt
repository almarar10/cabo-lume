package com.pixelweather.app.widget

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display

/** Pictures for a widget: how many and, only if a single one is still too much, with fewer shades. */
internal data class WidgetPictures(val count: Int, val fullColour: Boolean = true) {

    fun bytes(width: Int, height: Int): Long = count.toLong() * width * height * if (fullColour) 4 else 2

    companion object {
        const val MAX_COUNT = 4

        /**
         * What to try for a widget of [width] x [height] pixels, from best to worst. The first one fits in [limit], and the
         * others are for a device with a lower limit than expected. All of them have the size of the widget, so that
         * nothing scales the pixels.
         */
        fun attempts(width: Int, height: Int, animated: Boolean, limit: Long): List<WidgetPictures> {
            val room = limit / WidgetPictures(1).bytes(width, height).coerceAtLeast(1)
            val most = room.coerceAtMost(if (animated) MAX_COUNT.toLong() else 1L).toInt()
            return generateSequence(most) { it / 2 }.takeWhile { it > 0 }.map { WidgetPictures(it) }.toList() +
                WidgetPictures(1, fullColour = false)
        }

        /**
         * Bytes for the pictures of each widget. Android rejects the update over 1.5 screens of 4 bytes per pixel, but
         * does not say of which screen: in a phone with two resolutions it can be the one not in use. This takes the
         * smallest one and leaves a tenth free.
         */
        fun limit(context: Context): Long {
            val current = context.resources.displayMetrics.let { it.widthPixels.toLong() * it.heightPixels }
            val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
            val modes = display?.supportedModes.orEmpty().map { it.physicalWidth.toLong() * it.physicalHeight }
            return limit(modes + current)
        }

        /** @param screens pixels of each resolution. */
        fun limit(screens: List<Long>): Long = screens.min() * 6 * 9 / 10
    }
}
