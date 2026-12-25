package com.pixelweather.app.ui

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.pixelweather.app.scene.PixelBuffer
import kotlin.math.roundToInt

/**
 * For what does not change with the scene. Each frame of it repaints the whole window; this is kept as an image
 * instead of drawing its texts and shapes again.
 */
internal val KEPT_AS_IMAGE = Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }

/**
 * Hands frames from a render thread to Compose. Three bitmaps take turns, so the one on screen is
 * never the one being written.
 */
class PixelSurface(val width: Int, val height: Int) {
    val buffer = PixelBuffer(width, height)

    private val bitmaps = Array(3) { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888) }
    private val images = Array(3) { bitmaps[it].asImageBitmap() }
    private var next = 0

    private var front: ImageBitmap? by mutableStateOf(null)

    /** Shows the current content of [buffer]. Call it from one thread at a time. */
    fun publish() {
        bitmaps[next].setPixels(buffer.pixels, 0, width, 0, 0, width, height)
        front = images[next]
        next = (next + 1) % images.size
    }

    /** Draws the last frame with hard pixel edges. */
    fun draw(scope: DrawScope, cell: Int, topLeft: Offset = Offset.Zero) {
        val image = front ?: return
        scope.drawImage(
            image = image,
            dstOffset = IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt()),
            dstSize = IntSize(width * cell, height * cell),
            filterQuality = FilterQuality.None,
        )
    }
}
