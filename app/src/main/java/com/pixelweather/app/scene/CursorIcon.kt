package com.pixelweather.app.scene

import com.pixelweather.app.model.WeatherCondition

/** Icon that rides on the selected bar. Shapes live on a [SIZE] x [SIZE] grid. */
enum class CursorIcon {
    SUN,
    MOON,
    CLOUD,
    DROP,
    ;

    fun covers(x: Int, y: Int): Boolean {
        if (x !in 0 until SIZE || y !in 0 until SIZE) return false
        val cx = x + 0.5f - SIZE / 2f
        val cy = y + 0.5f - SIZE / 2f
        return when (this) {
            SUN -> disc(cx, cy, 7.6f)
            MOON -> disc(cx, cy, 7.6f) && !disc(cx - 4f, cy + 3f, 6.8f)
            CLOUD -> cy < 5f &&
                (disc(cx + 4f, cy - 1.5f, 4.2f) || disc(cx - 0.5f, cy + 1.5f, 5.4f) || disc(cx - 5f, cy - 2f, 3.4f))
            DROP -> disc(cx, cy - 2f, 5.8f) || (cy in -8.5f..0f && kotlin.math.abs(cx) < (cy + 9f) * 0.62f)
        }
    }

    companion object {
        const val SIZE = 17

        fun of(condition: WeatherCondition, phase: ScenePhase): CursorIcon = when {
            condition.isWet -> DROP
            condition == WeatherCondition.CLOUDY || condition == WeatherCondition.FOG -> CLOUD
            phase == ScenePhase.NIGHT -> MOON
            else -> SUN
        }

        private fun disc(x: Float, y: Float, radius: Float) = x * x + y * y < radius * radius
    }
}
