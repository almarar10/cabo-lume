package com.pixelweather.app.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import com.pixelweather.app.scene.ScenePalette
import com.pixelweather.app.scene.TemperatureRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

/** Pixel temperature that rolls through the values in between. */
@Composable
fun TemperatureDisplay(
    temperature: Int,
    palette: ScenePalette,
    cell: Int,
    modifier: Modifier = Modifier,
) {
    val surface = remember { PixelSurface(TemperatureRenderer.WIDTH, TemperatureRenderer.HEIGHT) }
    val shown = animateFloatAsState(
        targetValue = temperature.toFloat(),
        animationSpec = spring(Spring.DampingRatioNoBouncy, stiffness = 130f, visibilityThreshold = 0.01f),
        label = "temperature",
    )
    val colors = rememberUpdatedState(palette)
    LaunchedEffect(surface) {
        snapshotFlow { shown.value to colors.value }.conflate().collect { (value, current) ->
            withContext(Dispatchers.Default) {
                TemperatureRenderer.render(surface.buffer, value, current.glow, current.ink)
                surface.publish()
            }
        }
    }
    Canvas(modifier) { surface.draw(this, cell) }
}
