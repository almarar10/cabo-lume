package com.pixelweather.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixelweather.app.R
import com.pixelweather.app.data.Settings
import com.pixelweather.app.data.TemperatureUnit
import com.pixelweather.app.data.WindUnit
import com.pixelweather.app.scene.ScenePalette

@Composable
internal fun SettingsScreen(
    settings: Settings,
    palette: ScenePalette,
    onChanged: (Settings) -> Unit,
    onClose: () -> Unit,
) {
    val yesNo = listOf(true to stringResource(R.string.yes), false to stringResource(R.string.no))
    FullScreen(stringResource(R.string.settings), palette, onClose) {
        SectionTitle(stringResource(R.string.settings_units), palette)
        Choice(
            label = stringResource(R.string.setting_temperature),
            options = listOf(TemperatureUnit.CELSIUS to "°C", TemperatureUnit.FAHRENHEIT to "°F"),
            selected = settings.temperature,
            palette = palette,
        ) { onChanged(settings.copy(temperature = it)) }
        Choice(
            label = stringResource(R.string.setting_wind),
            options = listOf(
                WindUnit.KMH to "km/h",
                WindUnit.MS to "m/s",
                WindUnit.MPH to "mph",
                WindUnit.KNOTS to stringResource(R.string.knots),
            ),
            selected = settings.wind,
            palette = palette,
        ) { onChanged(settings.copy(wind = it)) }
        Choice(
            label = stringResource(R.string.setting_clock),
            options = listOf(true to "24\u00A0h", false to "12\u00A0h"),
            selected = settings.clock24h,
            palette = palette,
        ) { onChanged(settings.copy(clock24h = it)) }

        SectionTitle(stringResource(R.string.settings_behaviour), palette)
        Choice(
            label = stringResource(R.string.setting_animations),
            note = stringResource(R.string.setting_animations_note),
            options = yesNo,
            selected = settings.animations,
            palette = palette,
        ) { onChanged(settings.copy(animations = it)) }
        Choice(
            label = stringResource(R.string.setting_haptics),
            note = stringResource(R.string.setting_haptics_note),
            options = yesNo,
            selected = settings.haptics,
            palette = palette,
        ) { onChanged(settings.copy(haptics = it)) }

        val context = LocalContext.current
        val version = remember(context) {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        }
        Text(
            stringResource(R.string.version, version),
            color = Color(palette.light),
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun <T> Choice(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    palette: ScenePalette,
    note: String? = null,
    onSelected: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = Color(palette.glow), fontSize = 18.sp)
        if (note != null) Text(note, color = Color(palette.light), fontSize = 14.sp)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(PixelCorners)
                .background(Color(palette.shade))
                .selectableGroup()
                .semantics { contentDescription = label },
        ) {
            for ((value, text) in options) {
                val isSelected = value == selected
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = TOUCH_SIZE)
                        .clip(PixelCorners)
                        .background(if (isSelected) Color(palette.glow) else Color.Transparent)
                        .selectable(isSelected, role = Role.RadioButton) { onSelected(value) }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text,
                        color = Color(if (isSelected) palette.ink else palette.glow),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
