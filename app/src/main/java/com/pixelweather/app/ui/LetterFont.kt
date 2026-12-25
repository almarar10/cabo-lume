package com.pixelweather.app.ui

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily as SystemFontFamily
import android.graphics.text.TextRunShaper
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

/**
 * Texts with all their lines equally tall. Some phones use a font without letters nor space, such as a pack of
 * emojis, and take each of them from a different font. Android makes a line as tall as the tallest font in it, also if
 * `lineHeight` is set, and a space from the font of another script almost doubles it.
 */
@Composable
internal fun LetterFont(content: @Composable () -> Unit) {
    val family = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) letterFamily(Typeface.DEFAULT) else null }
    val style = LocalTextStyle.current
    CompositionLocalProvider(LocalTextStyle provides if (family == null) style else style.copy(fontFamily = family), content)
}

/** [base] with the font of its letters first, so that the space comes from it too; null if it already does. */
@RequiresApi(Build.VERSION_CODES.S)
internal fun letterFamily(base: Typeface): FontFamily? {
    val fonts = listOf(FontWeight.Normal, FontWeight.Medium).map { weight ->
        val original = Typeface.create(base, weight.weight, false)
        val letters = original.fontOf("n")
        if (original.fontOf(" ") == letters) return null
        val typeface = Typeface.CustomFallbackBuilder(SystemFontFamily.Builder(letters).build())
            .setSystemFallback("sans-serif").build()
        LoadedFont(weight, typeface)
    }
    return FontFamily(fonts)
}

@RequiresApi(Build.VERSION_CODES.S)
private fun Typeface.fontOf(text: String): Font {
    val paint = Paint().also { it.typeface = this }
    return TextRunShaper.shapeTextRun(text, 0, text.length, 0, text.length, 0f, 0f, false, paint).getFont(0)
}

private class LoadedFont(override val weight: FontWeight, val typeface: Typeface) :
    AndroidFont(FontLoadingStrategy.Blocking, Loader, FontVariation.Settings()) {
    override val style = FontStyle.Normal

    private object Loader : TypefaceLoader {
        override fun loadBlocking(context: Context, font: AndroidFont) = (font as LoadedFont).typeface
        override suspend fun awaitLoad(context: Context, font: AndroidFont) = loadBlocking(context, font)
    }
}