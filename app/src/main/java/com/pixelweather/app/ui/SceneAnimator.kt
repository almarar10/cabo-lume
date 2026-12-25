package com.pixelweather.app.ui

import androidx.compose.runtime.snapshotFlow
import com.pixelweather.app.scene.CardBounds
import com.pixelweather.app.scene.FULL_MOON
import com.pixelweather.app.scene.PageRenderer
import com.pixelweather.app.scene.PaletteWipe
import com.pixelweather.app.scene.ScenePalette
import com.pixelweather.app.scene.SceneInput
import com.pixelweather.app.scene.SceneLook
import com.pixelweather.app.scene.SceneRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.max

/** What the loop needs to know about the UI at the start of a frame. */
data class SceneTarget(
    /** Smoothed cursor position, in hours. */
    val hour: Float,
    val look: SceneLook,
    val sunriseHour: Float,
    val sunsetHour: Float,
    /** False stops the clock of the scene; it still follows the hour and the weather. */
    val animated: Boolean = true,
    /** See [SceneInput.textBottom]. */
    val textBottom: Int = 0,
    /** See [SceneInput.moonCycle]. */
    val moonCycle: Float = FULL_MOON,
)

/** Renders the card scene and the page behind it on a background thread at a low, steady rate. */
class SceneAnimator(
    private val metrics: CardMetrics,
    private val card: CardBounds,
    initialLook: SceneLook,
    pageColumns: Int,
    pageRows: Int,
) {
    val scene = PixelSurface(metrics.columns, metrics.rows)
    val page = PixelSurface(pageColumns, pageRows)

    private val renderer = SceneRenderer(metrics.columns, metrics.rows, metrics.groundY)
    private val originY = metrics.groundY + CURSOR_CENTER_ROW.toFloat()

    private val transition = LookTransition(initialLook)
    private var originX = 0f
    private var reach = 1f
    private var animationNanos = 0L
    private var seaNanos = 0L
    private var pageIsCurrent = false
    private var drawn: SceneTarget? = null

    /**
     * Runs until cancelled. Cancel it when the app is not visible. While the scene is still it waits for a change
     * in [target], which has to read its values from Compose states.
     */
    suspend fun run(target: () -> SceneTarget): Unit = withContext(Dispatchers.Default) {
        var last = System.nanoTime()
        while (isActive) {
            val start = System.nanoTime()
            val current = target()
            if (isStill(current)) {
                snapshotFlow(target).first { it != current }
                last = System.nanoTime()
                continue
            }
            step(current, (start - last).coerceAtMost(MAX_STEP_NANOS))
            last = start
            val spentMillis = (System.nanoTime() - start) / 1_000_000
            delay((FRAME_MILLIS - spentMillis).coerceAtLeast(1))
        }
    }

    /** Nothing moves and nothing has changed: the last frame is still good. */
    private fun isStill(target: SceneTarget) = !target.animated && target == drawn && transition.isDone && pageIsCurrent

    private fun step(target: SceneTarget, elapsedNanos: Long) {
        if (target.animated) animationNanos += elapsedNanos
        // Every other frame: the waves take about a second to move two cells.
        if (animationNanos - seaNanos > SEA_NANOS) seaNanos = animationNanos
        if (transition.advance(target.look, elapsedNanos)) startWipe(target.hour)
        val wipe = if (transition.isDone) {
            PaletteWipe.DONE
        } else {
            PaletteWipe(originX, originY, reach, transition.progress)
        }

        renderer.render(
            SceneInput(
                hour = target.hour,
                sunriseHour = target.sunriseHour,
                sunsetHour = target.sunsetHour,
                timeSeconds = animationNanos / 1_000_000_000f,
                look = transition.look,
                previousLook = transition.previous,
                wipe = wipe,
                textBottom = target.textBottom,
                moonCycle = target.moonCycle,
                seaSeconds = seaNanos / 1_000_000_000f,
            ),
            scene.buffer,
        )
        scene.publish()
        drawn = target

        // The page only changes with the palette.
        if (!pageIsCurrent) {
            PageRenderer.render(
                page.buffer, card, ScenePalette.of(transition.look), ScenePalette.of(transition.previous), wipe,
            )
            page.publish()
            pageIsCurrent = wipe.isDone
        }
    }

    private fun startWipe(hour: Float) {
        originX = metrics.track.centerAt(hour)
        val farthestX = max(originX + card.left, page.width - card.left - originX)
        val farthestY = max(originY + card.top, page.height - card.top - originY)
        reach = hypot(farthestX, farthestY)
        // When only the puffin changes, the page stays the same.
        if (ScenePalette.of(transition.look) != ScenePalette.of(transition.previous)) pageIsCurrent = false
    }

    companion object {
        private const val FRAME_MILLIS = 66L
        private const val SEA_NANOS = 100_000_000L
        private const val MAX_STEP_NANOS = 200_000_000L
    }
}
