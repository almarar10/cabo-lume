package com.pixelweather.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixelweather.app.scene.ScenePalette

/** Smallest side of anything that can be touched. */
internal val TOUCH_SIZE = 48.dp

/** Rectangle with corners cut in two steps, like a rounded shape drawn with big pixels. */
internal object PixelCorners : Shape {
    private val STEP = 2.dp

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val a = with(density) { STEP.toPx() }
        val b = a * 2
        val (w, h) = size
        return Outline.Generic(
            Path().apply {
                moveTo(b, 0f)
                lineTo(w - b, 0f)
                lineTo(w - b, a)
                lineTo(w - a, a)
                lineTo(w - a, b)
                lineTo(w, b)
                lineTo(w, h - b)
                lineTo(w - a, h - b)
                lineTo(w - a, h - a)
                lineTo(w - b, h - a)
                lineTo(w - b, h)
                lineTo(b, h)
                lineTo(b, h - a)
                lineTo(a, h - a)
                lineTo(a, h - b)
                lineTo(0f, h - b)
                lineTo(0f, b)
                lineTo(a, b)
                lineTo(a, a)
                lineTo(b, a)
                close()
            },
        )
    }
}

@Composable
internal fun PixelButton(text: String, palette: ScenePalette, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .heightIn(min = TOUCH_SIZE)
            .clip(PixelCorners)
            .background(Color(palette.glow))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color(palette.ink), fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}
