package com.pixelweather.app.scene

/** Where the puffin stands, between the boat and the fence, and where its bubble fits. In cells. */
object PuffinSpot {
    /** Rows over the feet of the tallest pose, the one with the umbrella. */
    const val HEIGHT = 43

    /** Row, over the feet, of the tail of the bubble: beside the beak in every pose. */
    const val TAIL_ROW = 16

    private const val CENTER = 0.43f

    fun left(columns: Int): Int = (columns * CENTER).toInt() - 14

    /** First column free at its right in every pose, burrow included. */
    fun right(columns: Int): Int = left(columns) + 38

    /** Row under the feet: a little into the dune. */
    fun feet(groundY: Int, scale: Float): Int = groundY - (6 * scale).toInt()
}

/** Speech bubble drawn with cells, for the app and the widget. The tail comes out at the left. */
object SpeechBubble {
    /** Cells of the tail, out of the box. */
    const val TAIL = 3

    /** Rows from the middle of the tail to the bottom of the box. */
    const val TAIL_TO_BOTTOM = 6
    const val MIN_ROWS = 13

    /** Cells between the text and the edge. */
    const val PADDING = 4

    /** Calls [fill] with left, top, width, height and true for the outline or false for the inside. */
    inline fun draw(columns: Int, rows: Int, fill: (Int, Int, Int, Int, Boolean) -> Unit) {
        fill(1, 0, columns - 2, rows, true)
        fill(0, 1, columns, rows - 2, true)
        val middle = rows - TAIL_TO_BOTTOM
        for (i in 1..TAIL) fill(-i, middle - TAIL + i - 1, 1, 2 * (TAIL - i) + 3, true)
        fill(2, 1, columns - 4, rows - 2, false)
        fill(1, 2, columns - 2, rows - 4, false)
        for (i in 0 until TAIL) fill(-i, middle - TAIL + i + 1, 1, 2 * (TAIL - i) - 1, false)
    }
}
