package com.pixelweather.app.scene

/** Fixed-size ARGB image, reused between frames. */
class PixelBuffer(val width: Int, val height: Int) {
    val pixels = IntArray(width * height)

    operator fun get(x: Int, y: Int): Int = pixels[y * width + x]
}
