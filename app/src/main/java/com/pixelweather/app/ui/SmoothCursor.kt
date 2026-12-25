package com.pixelweather.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.exp

/**
 * Cursor position, in hours, that goes softly after the finger. Not an `Animatable`: each `animateTo` cancels the one
 * before and spends its first frame without moving, so with a touch in every frame the cursor would stand still.
 */
internal class SmoothCursor(initial: Float) {
    var value by mutableFloatStateOf(initial)
        private set

    /** Runs until cancelled. [target] has to read its value from Compose states. At rest it asks for no frames. */
    suspend fun follow(target: () -> Float) {
        val durationScale = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
        while (true) {
            snapshotFlow(target).first { it != value }
            var velocity = 0f
            var last = withFrameNanos { it }
            while (value != target()) {
                withFrameNanos { now ->
                    val seconds = if (durationScale > 0f) (now - last) / 1_000_000_000f / durationScale else Float.MAX_VALUE
                    last = now
                    velocity = step(target(), velocity, seconds)
                }
            }
        }
    }

    /** A spring without bounce, solved exactly for any [seconds]. Returns the new velocity. */
    private fun step(target: Float, velocity: Float, seconds: Float): Float {
        val distance = value - target
        val decay = exp(-STIFFNESS * seconds)
        val push = velocity + STIFFNESS * distance
        val left = if (decay > 0f) (distance + push * seconds) * decay else 0f
        val speed = if (decay > 0f) (velocity - STIFFNESS * push * seconds) * decay else 0f
        if (abs(left) < REST_DISTANCE && abs(speed) < REST_SPEED) {
            value = target
            return 0f
        }
        value = target + left
        return speed
    }

    private companion object {
        /** Natural frequency, per second: it stays about 2 / 30 s behind a finger with steady speed. */
        const val STIFFNESS = 30f

        /** In hours, less than a cell. */
        const val REST_DISTANCE = 0.005f
        const val REST_SPEED = 0.15f
    }
}
