package com.pixelweather.app.scene.precipitation

import com.pixelweather.app.scene.SceneGeometry
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** Where the weather must not paint: the texts at the top, the lighthouse and the boat. */
internal class Landmarks(private val geometry: SceneGeometry) {
    /** Above this row go the city name and the temperature. The digits do not grow with the scene. */
    val textBottom = max(DIGITS_BOTTOM, (SceneGeometry.HEADING_BOTTOM * geometry.scale).roundToInt())

    private val towerTop = geometry.towerTop
    private val roomTop = geometry.lampRoomTop
    private val lamp = geometry.lampHalf

    /** Half width of the tower, outline included, for each row from [towerTop]. */
    private val towerHalf = IntArray(geometry.towerHeight + 1) { row ->
        geometry.towerHalf(towerTop + row).roundToInt() + 1
    }

    fun onTower(x: Int, y: Int): Boolean {
        val dx = abs(x - geometry.towerX)
        return when {
            y > geometry.towerBaseY || y < roomTop - 6 -> false
            y >= towerTop -> dx <= max(towerHalf[y - towerTop], if (y == towerTop) geometry.galleryHalf else 0)
            y >= roomTop -> dx <= if (y == towerTop - 2) geometry.galleryHalf else lamp + 1
            else -> dx <= max(0, lamp + 3 - (roomTop - y))
        }
    }

    /** [boatX] and [boatY] are the position of the boat in this frame. */
    fun onBoat(x: Int, y: Int, boatX: Int, boatY: Int): Boolean {
        val dx = x - boatX
        if (y in boatY..boatY + 3) return dx >= -geometry.hullHalf && dx <= geometry.hullHalf + 1
        val row = boatY - 2 - y
        if (row < -1 || row > geometry.mastHeight) return false
        val sail = max(row, 0)
        return dx <= geometry.mainSail(sail) + 1 && dx >= -max(geometry.jib(sail) + 1, 0)
    }

    private companion object {
        const val DIGITS_BOTTOM = 64
    }
}
