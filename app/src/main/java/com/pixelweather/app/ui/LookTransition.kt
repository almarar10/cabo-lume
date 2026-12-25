package com.pixelweather.app.ui

import com.pixelweather.app.scene.SceneLook

/**
 * Change between two looks, of time of day, weather or both. A look that arrives halfway waits for
 * the running change, which speeds up; only the latest one waiting is kept.
 */
internal class LookTransition(initial: SceneLook) {
    var previous = initial
        private set
    var look = initial
        private set

    /** 0 shows [previous], 1 shows [look]. */
    var progress = 1f
        private set
    val isDone: Boolean get() = progress >= 1f

    /** Moves towards [target]. Returns true on the frame where a new change starts. */
    fun advance(target: SceneLook, elapsedNanos: Long): Boolean {
        if (!isDone) {
            val speed = if (look == target) 1f else CATCH_UP_SPEED
            progress = (progress + speed * elapsedNanos / DURATION_NANOS).coerceAtMost(1f)
            return false
        }
        if (look == target) return false
        previous = look
        look = target
        progress = 0f
        return true
    }

    private companion object {
        const val DURATION_NANOS = 420_000_000f
        const val CATCH_UP_SPEED = 2f
    }
}
