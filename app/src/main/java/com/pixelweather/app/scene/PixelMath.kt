package com.pixelweather.app.scene

import kotlin.math.floor

internal fun lerp(from: Float, to: Float, fraction: Float): Float = from + (to - from) * fraction

internal fun smoothstep(edge0: Float, edge1: Float, value: Float): Float {
    val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Seeded noise. The same coordinates always give the same value. */
internal object Noise {

    /** Uniform value in [0, 1) for a lattice point. */
    fun hash(x: Int, y: Int, seed: Int): Float {
        var h = x * 374761393 + y * 668265263 + seed * 1274126177
        h = (h xor (h ushr 13)) * 1103515245
        h = h xor (h ushr 16)
        return (h and 0xFFFFFF) / 16777216f
    }

    /** Smooth value noise in [0, 1). */
    fun value(x: Float, y: Float, seed: Int): Float {
        val fx = floor(x)
        val fy = floor(y)
        val ix = fx.toInt()
        val iy = fy.toInt()
        val tx = (x - fx).let { it * it * (3f - 2f * it) }
        val ty = (y - fy).let { it * it * (3f - 2f * it) }
        val top = lerp(hash(ix, iy, seed), hash(ix + 1, iy, seed), tx)
        val bottom = lerp(hash(ix, iy + 1, seed), hash(ix + 1, iy + 1, seed), tx)
        return lerp(top, bottom, ty)
    }

    /**
     * [value] for the cells of a row from [from] to [until], each one at [columns] + [shift]. Neighbours share the corners
     * of the lattice, so these are only worked out when they change. [columns] has to grow, and the row to have cells.
     */
    fun fillRow(out: FloatArray, from: Int, until: Int, columns: FloatArray, shift: Float, y: Float, seed: Int) {
        val fy = floor(y)
        val iy = fy.toInt()
        val ty = (y - fy).let { it * it * (3f - 2f * it) }
        var cell = from
        var column = floor(columns[from] + shift).toInt()
        var right = lerp(hash(column, iy, seed), hash(column, iy + 1, seed), ty)
        while (true) {
            var x = columns[cell] + shift
            val fx = floor(x)
            val ix = fx.toInt()
            val left = if (ix == column) right else lerp(hash(ix, iy, seed), hash(ix, iy + 1, seed), ty)
            column = ix + 1
            right = lerp(hash(column, iy, seed), hash(column, iy + 1, seed), ty)
            val rise = right - left
            while (x < fx + 1f) {
                val t = x - fx
                out[cell] = left + rise * (t * t * (3f - 2f * t))
                if (++cell == until) return
                x = columns[cell] + shift
            }
        }
    }
}
