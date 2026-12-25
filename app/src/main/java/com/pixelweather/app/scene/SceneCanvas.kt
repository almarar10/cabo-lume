package com.pixelweather.app.scene

/**
 * Palette tones of one frame, from 0 (ink) to 4 (glow). Writes outside the canvas are ignored, so
 * layers do not need to clip.
 */
internal class SceneCanvas(val width: Int, val height: Int) {
    private val tones = ByteArray(width * height)

    /** Tone index of a cell inside the canvas. */
    operator fun get(x: Int, y: Int): Int = tones[y * width + x].toInt()

    /** Copies the canvas in the colours of [palette]. From [inkRow] down it is all ink. */
    fun copyTo(out: PixelBuffer, palette: ScenePalette, inkRow: Int) {
        for (i in 0 until inkRow * width) out.pixels[i] = palette.color(tones[i].toInt())
        out.pixels.fill(palette.ink, inkRow * width)
    }

    /** Paints a tone; fractions are dithered between the two nearest colours. */
    fun put(x: Int, y: Int, tone: Float) {
        if (x < 0 || y < 0 || x >= width || y >= height) return
        tones[y * width + x] = Dither.quantize(tone, x, y, ScenePalette.MAX_INDEX).toByte()
    }

    /** The same for the cells of a row from [from] to [until], all inside the canvas. [y] is their row in the scene. */
    fun putRow(row: Int, y: Int, values: FloatArray, from: Int, until: Int) {
        val start = row * width
        for (x in from until until) tones[start + x] = Dither.quantize(values[x], x, y, ScenePalette.MAX_INDEX).toByte()
    }

    /** Copies [part], as wide as this canvas, from [firstRow] down. */
    fun putRows(firstRow: Int, part: SceneCanvas) {
        part.tones.copyInto(tones, firstRow * width)
    }

    /** Paints a palette index, without dithering. */
    fun set(x: Int, y: Int, index: Int) {
        if (x < 0 || y < 0 || x >= width || y >= height) return
        tones[y * width + x] = index.toByte()
    }

    /** Lowers the tone already there. A negative [amount] lightens it. */
    fun darken(x: Int, y: Int, amount: Float) {
        if (x < 0 || y < 0 || x >= width || y >= height) return
        val i = y * width + x
        tones[i] = Dither.quantize(tones[i] - amount, x, y, ScenePalette.MAX_INDEX).toByte()
    }
}
