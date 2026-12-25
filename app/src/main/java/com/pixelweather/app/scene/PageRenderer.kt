package com.pixelweather.app.scene

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Card position inside the page, in cells. */
data class CardBounds(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
    val cornerRadius: Int,
)

/** Flat page behind the card, with the card's dithered shadow. */
object PageRenderer {
    private const val OFFSET_X = 2f
    private const val OFFSET_Y = 5f
    private const val SPREAD = 13f
    private const val DENSITY = 0.8f

    fun render(
        out: PixelBuffer,
        card: CardBounds,
        palette: ScenePalette,
        previous: ScenePalette,
        wipe: PaletteWipe,
    ) {
        for (y in 0 until out.height) {
            for (x in 0 until out.width) {
                val colors = if (wipe.reached(x - card.left, y - card.top)) palette else previous
                val coverage = DENSITY * (1f - distanceToShadow(x, y, card) / SPREAD)
                val shaded = coverage > 0f && Dither.covers(coverage, x - card.left, y - card.top)
                out.pixels[y * out.width + x] = if (shaded) colors.pageShadow else colors.page
            }
        }
    }

    private fun distanceToShadow(x: Int, y: Int, card: CardBounds): Float {
        val r = card.cornerRadius.toFloat()
        val left = card.left + OFFSET_X + r
        val top = card.top + OFFSET_Y + r
        val right = card.left + card.width + OFFSET_X - r
        val bottom = card.top + card.height + OFFSET_Y - r
        val dx = x + 0.5f - min(max(x + 0.5f, left), right)
        val dy = y + 0.5f - min(max(y + 0.5f, top), bottom)
        return max(0f, sqrt(dx * dx + dy * dy) - r)
    }
}
