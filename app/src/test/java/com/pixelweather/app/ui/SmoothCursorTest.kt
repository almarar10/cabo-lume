package com.pixelweather.app.ui

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
class SmoothCursorTest {
    private val clock = BroadcastFrameClock()
    private val cursor = SmoothCursor(0f)
    private var finger by mutableFloatStateOf(0f)
    private var now = 0L

    private fun TestScope.follow(context: CoroutineContext = EmptyCoroutineContext): Job {
        val job = launch(clock + context) { cursor.follow { finger } }
        runCurrent()
        return job
    }

    /** As on a phone: the touch arrives first, and then the frame. */
    private fun TestScope.frame(position: Float = finger) {
        finger = position
        Snapshot.sendApplyNotifications()
        runCurrent()
        now += FRAME_NANOS
        clock.sendFrame(now)
        runCurrent()
    }

    /** With a touch before every frame, the animation used to start again each time and never moved. */
    @Test
    fun followsAFingerThatMovesInEveryFrame() = runTest {
        val job = follow()
        val step = LAST_HOUR / DRAG_FRAMES
        for (index in 1..DRAG_FRAMES) {
            val before = cursor.value
            frame(index * step)
            if (index > 2) assertTrue("still at $before in frame $index", cursor.value > before)
            assertEquals("frame $index", finger, cursor.value, 1f)
        }
        job.cancel()
    }

    @Test
    fun arrivesWithoutGoingPastTheFingerAndRests() = runTest {
        val job = follow()
        repeat(40) {
            frame(5f)
            assertTrue("${cursor.value}", cursor.value in 0f..5f)
        }
        assertEquals(5f, cursor.value, 0f)
        assertFalse("asks for frames at rest", clock.hasAwaiters)
        repeat(40) { frame(3f) }
        assertEquals(3f, cursor.value, 0f)
        job.cancel()
    }

    @Test
    fun jumpsWhenThePhoneHasNoAnimations() = runTest {
        val job = follow(object : MotionDurationScale {
            override val scaleFactor = 0f
        })
        repeat(2) { frame(5f) }
        assertEquals(5f, cursor.value, 0f)
        job.cancel()
    }

    private companion object {
        const val FRAME_NANOS = 16_666_667L
        const val DRAG_FRAMES = 120
        const val LAST_HOUR = 23f
    }
}
