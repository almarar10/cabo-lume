package com.pixelweather.app

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.pixelweather.app.ui.LetterFont
import com.pixelweather.app.ui.WeatherRoute
import com.pixelweather.app.widget.WidgetUpdater

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Phones stay in portrait; tablets turn.
        val isPhone = resources.configuration.smallestScreenWidthDp < TABLET_WIDTH_DP
        requestedOrientation =
            if (isPhone) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        enableEdgeToEdge()
        setContent {
            LetterFont { WeatherRoute() }
        }
    }

    /** The city, the units or the forecast may be others now. */
    override fun onStop() {
        super.onStop()
        WidgetUpdater.refresh(this)
    }

    private companion object {
        const val TABLET_WIDTH_DP = 600
    }
}
