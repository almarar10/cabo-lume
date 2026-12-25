package com.pixelweather.app.ui

import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.SceneLook
import com.pixelweather.app.scene.ScenePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTransitionTest {
    private val clear = SceneLook(ScenePhase.DAY, WeatherCondition.CLEAR)
    private val rain = SceneLook(ScenePhase.DAY, WeatherCondition.RAIN)
    private val storm = SceneLook(ScenePhase.DAY, WeatherCondition.THUNDERSTORM)

    @Test
    fun weatherChangesInTheSamePhase() {
        val transition = LookTransition(clear)
        assertFalse(transition.advance(clear, FRAME))
        assertTrue(transition.advance(rain, FRAME))
        assertEquals(clear, transition.previous)
        assertEquals(rain, transition.look)
        assertEquals(0f, transition.progress, 0f)
        var frames = 0
        while (!transition.isDone) {
            transition.advance(rain, FRAME)
            frames++
        }
        assertEquals(7, frames)
    }

    @Test
    fun aChangeHalfwayWaitsWithoutJumping() {
        val transition = LookTransition(clear)
        transition.advance(rain, FRAME)
        transition.advance(rain, FRAME)
        var last = transition.progress
        var frames = 0
        while (!transition.isDone) {
            assertFalse(transition.advance(storm, FRAME))
            // The two looks on screen do not change until the wipe ends.
            assertEquals(clear, transition.previous)
            assertEquals(rain, transition.look)
            assertTrue(transition.progress > last)
            last = transition.progress
            frames++
        }
        assertEquals("twice as fast", 3, frames)
        assertTrue(transition.advance(storm, FRAME))
        assertEquals(rain, transition.previous)
        assertEquals(storm, transition.look)
    }

    @Test
    fun goingBackHalfwayEndsWhereItStarted() {
        val transition = LookTransition(clear)
        transition.advance(rain, FRAME)
        transition.advance(rain, FRAME)
        repeat(20) { transition.advance(clear, FRAME) }
        assertTrue(transition.isDone)
        assertEquals(clear, transition.look)
    }

    private companion object {
        const val FRAME = 66_000_000L
    }
}
