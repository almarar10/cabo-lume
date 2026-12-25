package com.pixelweather.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import com.pixelweather.app.model.WeatherCondition
import com.pixelweather.app.scene.CardBounds
import com.pixelweather.app.scene.SceneLook
import com.pixelweather.app.scene.ScenePhase
import com.pixelweather.app.ui.CardMetrics
import com.pixelweather.app.ui.SceneAnimator
import com.pixelweather.app.ui.SceneTarget
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class SceneAnimatorTest {

    @Test
    fun aStillSceneOnlyWorksWhenSomethingChanges() = runBlocking {
        val clear = SceneLook(ScenePhase.DAY, WeatherCondition.CLEAR)
        var target by mutableStateOf(SceneTarget(12f, clear, 7f, 19f, animated = false))
        val metrics = CardMetrics.fit(1080, 1800)!!
        val animator = SceneAnimator(
            metrics, CardBounds(2, 2, metrics.columns, metrics.rows, 4), clear, metrics.columns + 4, metrics.rows + 4,
        )
        val reads = AtomicInteger()
        val loop = launch {
            animator.run {
                reads.incrementAndGet()
                target
            }
        }
        delay(1_000)
        val still = reads.get()
        delay(1_000)
        assertEquals("reads without any change", 0, reads.get() - still)

        // It wakes up, finishes the change of look and stops again.
        val before = animator.scene.buffer.pixels.copyOf()
        target = target.copy(look = SceneLook(ScenePhase.NIGHT, WeatherCondition.CLEAR), hour = 23f)
        Snapshot.sendApplyNotifications()
        delay(1_500)
        assertTrue("the scene has changed", !before.contentEquals(animator.scene.buffer.pixels))
        val done = reads.get()
        assertTrue("the change has several frames: ${done - still}", done - still > 4)
        delay(1_000)
        assertEquals("reads after the change", 0, reads.get() - done)
        loop.cancel()
    }
}
