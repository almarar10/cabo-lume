package com.pixelweather.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixelweather.app.R

/** Icons drawn with cells, like the rest of the art. */
internal enum class PixelIcon(vararg val rows: String) {
    STAR(
        ".....#.....",
        "....#.#....",
        "....#.#....",
        "####...####",
        ".#.......#.",
        "..#.....#..",
        "..#.....#..",
        ".#...#...#.",
        ".#.##.##.#.",
        ".##.....##.",
        "...........",
    ),
    STAR_FILLED(
        ".....#.....",
        "....###....",
        "....###....",
        "###########",
        ".#########.",
        "..#######..",
        "..#######..",
        ".#########.",
        ".####.####.",
        ".##.....##.",
        "...........",
    ),
    LIST(
        "...........",
        "##.########",
        "##.########",
        "...........",
        "...........",
        "##.########",
        "##.########",
        "...........",
        "...........",
        "##.########",
        "##.########",
    ),
    SLIDERS(
        "...........",
        "..##.......",
        "###########",
        "..##.......",
        "...........",
        ".......##..",
        "###########",
        ".......##..",
        "...##......",
        "###########",
        "...##......",
    ),
    CALENDAR(
        "..#.....#..",
        "###########",
        "###########",
        "#.........#",
        "#.##.##.#.#",
        "#.........#",
        "#.##.##.#.#",
        "#.........#",
        "#.##......#",
        "#.........#",
        "###########",
    ),
    PLAY(
        ".##........",
        ".####......",
        ".######....",
        ".########..",
        ".#########.",
        ".##########",
        ".#########.",
        ".########..",
        ".######....",
        ".####......",
        ".##........",
    ),
    STOP(
        "...........",
        ".#########.",
        ".#########.",
        ".#########.",
        ".#########.",
        ".#########.",
        ".#########.",
        ".#########.",
        ".#########.",
        ".#########.",
        "...........",
    ),
    PIN(
        "...#####...",
        "..#######..",
        ".###...###.",
        ".##.....##.",
        ".##.....##.",
        ".###...###.",
        "..#######..",
        "...#####...",
        "....###....",
        ".....#.....",
        "...........",
    ),
    SUN(
        ".....#.....",
        ".#...#...#.",
        "..#.....#..",
        "....###....",
        "...#####...",
        "##.#####.##",
        "...#####...",
        "....###....",
        "..#.....#..",
        ".#...#...#.",
        ".....#.....",
    ),
    SUN_CLOUD(
        "...#.......",
        ".#...#.....",
        "...###.....",
        "#.####.....",
        "..###.###..",
        ".....#####.",
        "...########",
        "..#########",
        "..#########",
        "...#######.",
        "...........",
    ),
    CLOUD(
        "...........",
        "...........",
        "....###....",
        "...#####...",
        "..#######..",
        ".#########.",
        "###########",
        "###########",
        ".#########.",
        "...........",
        "...........",
    ),
    FOG(
        "...........",
        ".#########.",
        "...........",
        "###########",
        "...........",
        "..########.",
        "...........",
        "###########",
        "...........",
        ".########..",
        "...........",
    ),
    RAIN(
        "....###....",
        "..#######..",
        ".#########.",
        "###########",
        ".#########.",
        "...........",
        "..#..#..#..",
        "..#..#..#..",
        "...........",
        ".#..#..#...",
        ".#..#..#...",
    ),
    STORM(
        "....###....",
        "..#######..",
        ".#########.",
        "###########",
        ".#########.",
        ".....##....",
        "....##.....",
        "...#####...",
        ".....##....",
        "....##.....",
        "....#......",
    ),
    SNOW(
        ".....#.....",
        ".#..###..#.",
        "..#..#..#..",
        "...#.#.#...",
        ".#..###..#.",
        "###########",
        ".#..###..#.",
        "...#.#.#...",
        "..#..#..#..",
        ".#..###..#.",
        ".....#.....",
    ),
}

@Composable
internal fun PixelImage(icon: PixelIcon, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        // Whole pixels, or the cells would have gaps between them.
        val cell = (size.width / icon.rows.size).toInt().coerceAtLeast(1).toFloat()
        icon.rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, mark ->
                if (mark == '#') drawRect(color, Offset(x * cell, y * cell), Size(cell, cell))
            }
        }
    }
}

/** Over the card or, on wide screens, in the corner beside it. */
@Composable
internal fun Toolbar(
    favourite: Boolean,
    color: Color,
    inColumn: Boolean,
    /** Name of the day on the card, when the days are not beside it and need a button. Null if not. */
    day: String?,
    onFavouriteChanged: (Boolean) -> Unit,
    onDays: () -> Unit,
    onFavourites: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // In a row there is no room for the text of all.
    val showsText = inColumn || day == null
    val actions = @Composable {
        if (day != null) {
            Action(
                icon = PixelIcon.CALENDAR,
                text = day,
                color = color,
                modifier = Modifier.clickable(role = Role.Button, onClickLabel = stringResource(R.string.next_days), onClick = onDays),
            )
        }
        Action(
            icon = if (favourite) PixelIcon.STAR_FILLED else PixelIcon.STAR,
            text = stringResource(if (favourite) R.string.favourite_saved else R.string.favourite_save),
            color = color,
            modifier = Modifier.toggleable(favourite, role = Role.Switch, onValueChange = onFavouriteChanged),
            showsText = showsText,
        )
        Action(
            icon = PixelIcon.LIST,
            text = stringResource(R.string.favourites),
            color = color,
            modifier = Modifier.clickable(role = Role.Button, onClick = onFavourites),
            showsText = showsText,
        )
        Action(
            icon = PixelIcon.SLIDERS,
            text = stringResource(R.string.settings),
            color = color,
            modifier = Modifier.clickable(role = Role.Button, onClick = onSettings),
            showsText = showsText,
        )
    }
    if (inColumn) {
        Column(modifier) { actions() }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.SpaceBetween) { actions() }
    }
}

@Composable
private fun Action(icon: PixelIcon, text: String, color: Color, modifier: Modifier, showsText: Boolean = true) {
    val description = if (showsText) Modifier else Modifier.semantics { contentDescription = text }
    Row(
        Modifier.clip(PixelCorners).then(modifier).then(description).sizeIn(TOUCH_SIZE, TOUCH_SIZE).padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelImage(icon, color)
        if (showsText) Text(text, color = color, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}
