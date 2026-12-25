package com.pixelweather.app.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetPicturesTest {

    /** The phone where a widget was rejected: it uses 1440 x 3216, but Android counts with its other resolution. */
    private val screens = listOf(1080L * 2412, 1440L * 3216)
    private val realLimit = 15_629_760L

    @Test
    fun theLimitComesFromTheSmallestResolution() {
        assertEquals(realLimit, 1080L * 2412 * 6)
        assertEquals(realLimit * 9 / 10, WidgetPictures.limit(screens))
        assertEquals(realLimit * 9 / 10, WidgetPictures.limit(screens.reversed()))
    }

    @Test
    fun everySizeFitsInThatPhoneUpToTheWholeScreen() {
        val limit = WidgetPictures.limit(screens)
        for (width in 150 * 4..1440 step 8) for (height in 110 * 4..3216 step 8) for (animated in listOf(true, false)) {
            val attempts = WidgetPictures.attempts(width, height, animated, limit)
            assertTrue("$width x $height: ${attempts.first()}", attempts.first().bytes(width, height) <= limit)
            val sizes = attempts.map { it.bytes(width, height) }
            assertEquals("each attempt takes less", sizes.sortedDescending().distinct(), sizes)
        }
    }

    @Test
    fun aLargerWidgetHasFewerPicturesAndTheLargestOneFewerShades() {
        fun first(width: Int, height: Int, animated: Boolean = true) =
            WidgetPictures.attempts(width, height, animated, WidgetPictures.limit(screens)).first()
        assertEquals(WidgetPictures(4), first(600, 440))
        // The size that was rejected with four pictures: 15 814 656 bytes.
        assertEquals(WidgetPictures(3), first(1248, 792))
        assertEquals(WidgetPictures(2), first(1248, 1392))
        assertEquals(WidgetPictures(1), first(1248, 2000))
        assertEquals(WidgetPictures(1, fullColour = false), first(1440, 3216))
        assertEquals(WidgetPictures(1), first(600, 440, animated = false))
    }

    @Test
    fun ifItIsRejectedItTriesWithLess() {
        assertEquals(
            listOf(WidgetPictures(4), WidgetPictures(2), WidgetPictures(1), WidgetPictures(1, fullColour = false)),
            WidgetPictures.attempts(600, 440, animated = true, Long.MAX_VALUE),
        )
    }
}
