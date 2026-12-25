package com.pixelweather.app.scene.landscape

import com.pixelweather.app.scene.PuffinPose
import com.pixelweather.app.scene.PuffinSpot
import com.pixelweather.app.scene.SceneCanvas
import com.pixelweather.app.scene.SceneFrame
import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer
import com.pixelweather.app.scene.ScenePalette

/** The puffin of the dune. It keeps its size in cells in any scene, or its face would be lost. */
internal class PuffinLayer(geometry: SceneGeometry) : SceneLayer {
    private val left = PuffinSpot.left(geometry.width)
    private val feet = PuffinSpot.feet(geometry.groundY, geometry.scale)

    override fun draw(frame: SceneFrame, canvas: SceneCanvas) {
        val t = frame.timeSeconds
        when (frame.look.puffin) {
            null -> return
            PuffinPose.RESTING -> stand(STANDING, t, canvas)
            PuffinPose.COAT -> stand(IN_COAT, t, canvas)
            PuffinPose.UMBRELLA -> {
                UMBRELLA.draw(canvas, left - 5, feet - STANDING.height - 11, eyesOpen = true)
                stand(STANDING, t, canvas)
            }
            PuffinPose.ASLEEP -> {
                stand(ASLEEP, t, canvas)
                drawSnore(canvas, t)
            }
            PuffinPose.SHELTERED -> IN_BURROW.draw(canvas, left - 5, feet - IN_BURROW.height, eyesOpen(t))
        }
    }

    private fun stand(sprite: Sprite, t: Float, canvas: SceneCanvas) =
        sprite.draw(canvas, left, feet - sprite.height, eyesOpen(t))

    /** One blink every few seconds. Never at 0, where the scene stays when it does not move. */
    private fun eyesOpen(t: Float) = t % BLINK_SECONDS !in 1.7f..1.95f

    /** Up to three letters Z, each one higher, that come one by one. */
    private fun drawSnore(canvas: SceneCanvas, t: Float) {
        val shown = 1 + (t / SNORE_SECONDS).toInt() % 3
        for (i in 0 until shown) {
            val size = 3 + i
            val x = left + 23 + i * 5
            val y = feet - ASLEEP.height - 2 - i * 6
            for (step in 0 until size) {
                canvas.set(x + step, y - size + 1, GLOW)
                canvas.set(x + size - 1 - step, y - size + 1 + step, GLOW)
                canvas.set(x + step, y, GLOW)
            }
        }
    }

    /** Cells of a drawing, with an outline of ink that keeps it apart from the sea. */
    private class Sprite(vararg rows: String) {
        val height = rows.size
        private val columns = rows[0].length + 2
        private val cells = ByteArray(columns * (height + 1))

        init {
            fun mark(x: Int, y: Int) = rows.getOrNull(y)?.getOrNull(x) ?: '.'
            for (y in -1 until height) for (x in -1..rows[0].length) {
                val tone = when (mark(x, y)) {
                    '#' -> INK
                    '+' -> 1
                    'm' -> 2
                    's' -> 3
                    'w' -> GLOW
                    'o' -> ScenePalette.ACCENT_INDEX
                    'e' -> EYE
                    else -> {
                        val beside = mark(x - 1, y) != '.' || mark(x + 1, y) != '.' || mark(x, y - 1) != '.' || mark(x, y + 1) != '.'
                        if (beside) INK else EMPTY
                    }
                }
                cells[(y + 1) * columns + x + 1] = tone.toByte()
            }
        }

        fun draw(canvas: SceneCanvas, left: Int, top: Int, eyesOpen: Boolean) {
            for (i in cells.indices) {
                val tone = cells[i].toInt()
                if (tone == EMPTY) continue
                val shown = if (tone != EYE) tone else if (eyesOpen) INK else GLOW
                canvas.set(left - 1 + i % columns, top - 1 + i / columns, shown)
            }
        }
    }

    /**
     * The marks go from ink to light: # + m s w. An o is the colour of the puffin and an e, the part of
     * the eye that shuts.
     */
    private companion object {
        const val INK = 0
        const val GLOW = 4
        const val EMPTY = -1
        const val EYE = 6
        const val BLINK_SECONDS = 4.3f
        const val SNORE_SECONDS = 1.2f

        val STANDING = Sprite(
            "........#######.............",
            "......###########...........",
            ".....#############..........",
            "....###############.........",
            "....#####wwwwww####mo.......",
            "...#####wwwwwwwww##mwooo....",
            "...####wwww##wwwww#mwoowoo..",
            "...####wwweeewwwww#mmwoowoo.",
            "...####wwwlllwwwww#mmwoowooo",
            "...####wwwwwwwwwww#mmwoowooo",
            "...#####wwwwwwwwww#mmwoowoo.",
            "....#####wwwwwwww##mwoowoo..",
            "....#######wwwwww##mwoow....",
            "....###############mwo......",
            "...##################.......",
            "..####++#######wwwwww.......",
            "..###++++#####wwwwwwww......",
            ".####+++++###wwwwwwwwww.....",
            ".####++++++##wwwwwwwwww.....",
            ".####++++++##wwwwwwwwwww....",
            ".####++++++##wwwwwwwwwww....",
            ".#####+++++##wwwwwwwwwws....",
            ".#####+++++##wwwwwwwwwws....",
            "..#####++++##wwwwwwwwws.....",
            "..#####++++###wwwwwwwss.....",
            ".#######+++###wwwwwwss......",
            "####.####++####wwwsss.......",
            "##.....##########ss.........",
            ".........oo.....oo..........",
            ".........oo.....oo..........",
            "........oooo...oooo.........",
        )
        val IN_COAT = Sprite(
            "..........ww................",
            ".........wwww...............",
            ".........oooo...............",
            ".......oooooooo.............",
            "......oooooooooo............",
            ".....oooooooooooo...........",
            "....wwwwwwwwwwwwwww.........",
            "....wswswswswswswsw.mo......",
            "....###wwww##wwww##mwooo....",
            "...####wwweeewwwww#mwoowoo..",
            "...####wwwlllwwwww#mmwoowoo.",
            "...####wwwwwwwwwww#mmwoowooo",
            "...#####wwwwwwwwww#mmwoowoo.",
            "....#####wwwwwwww##mwoowo...",
            "....oooooooooooooo#mwoo.....",
            "...oowoowoowoowooooo........",
            "...ooooooooooooooooo........",
            "..mmmmmmmmmmmooowmmmm.......",
            ".mmmm+mmmmmmmowoommmmm......",
            ".mmmm+mmmmmmmoooommmmm......",
            "mmmmm+mmmmmmmwowommmmmm.....",
            "mmmmmm+mmmmmmmmm+wmmmmm.....",
            "mmmmmm+mmmmmmmmm+mmmmmm.....",
            "mmmmmm+mmmmmmmmm+mmmmmm.....",
            ".mmmmmm+mmmmmmmm+wmmmmm.....",
            ".mmmmmm+mmmmmmmm+mmmmmm.....",
            "..####++mmmmmmmm+mmmmm......",
            "....mmmmmmmmmmmm+wmmm.......",
            "....wwwwwwwwwwwwwwww........",
            ".........oo.....oo..........",
            ".........oo.....oo..........",
            "........oooo...oooo.........",
        )
        val UMBRELLA = Sprite(
            "................#..............",
            "...............o#o.............",
            "............ooowwwooo..........",
            "..........oooowwwwwoooo........",
            "........wwooowwwwwwwoooww......",
            "......wwwwooowwwwwwwooowwww....",
            ".....wwwwooowwwwwwwwwooowwww...",
            "....wwwwwooowwwwwwwwwooowwwww..",
            "...wwwwwwooowwwwwwwwwooowwwwww.",
            "...wwwwwooowwwwwwwwwwwooowwwww.",
            "..wwwwwwooowwwwwwwwwwwooowwwwww",
            "..ww.www.oo.www.#.www.oo.www.ww",
            "..w...w...o..w..#..w..o...w...w",
            "................#..............",
            "................#..............",
        )
        val ASLEEP = Sprite(
            "........#######.............",
            "......###########...........",
            ".....#############..........",
            "....#####wwwwwww###.........",
            "...#####wwwwwwwwww##........",
            "...####wwwwwwwwwww##mo......",
            "...####wwwwwwwwwwww#mwooo...",
            "...####wwwlwwwlwwww#mwoowoo.",
            "...####wwwwlllwwwww#mmwoowo.",
            "...#####wwwwwwwwww##mmwoowoo",
            "....######wwwwwww###mwoowoo.",
            "..#################.mwoowo..",
            ".####################mwoo...",
            ".####+++#########wwwwmo.....",
            "####++++++######wwwwwww.....",
            "####+++++++####wwwwwwwww....",
            "####++++++++##wwwwwwwwww....",
            "#####++++++++#wwwwwwwwws....",
            ".#####+++++++##wwwwwwwss....",
            ".######++++++##wwwwwwss.....",
        )
        val IN_BURROW = Sprite(
            ".................mmm#ssss.................",
            ".............ss#mmmm#ssss#sss.............",
            "...........sssssmmmm#ssss#ssss#...........",
            "..........s#ssss#mmm#sssssssssmm..........",
            "........sss#ssss#mm####ssssss#mmmm........",
            ".......sssss#ss############ssmmmmm#.......",
            "......##ssss#################mmmm#ss......",
            ".....mm#ssss##################mmm#sss.....",
            ".....mmm#s####wwwwww####mo#######ssss.....",
            "....mmmmm####wwwwwwwww##mwooo####sssss....",
            "...#mmmmm###wwww##wwwww#mwoowoo##sss##s...",
            "...s##mm####wwweeewwwww#mmwoowoo##m#mmm...",
            "..ssss######wwwlllwwwww#mmwoowooo##mmmmm..",
            "..sssss#####wwwwwwwwwww#mmwoowooo##mmmmm..",
            ".sssss#######wwwwwwwwww#mmwoowoo####mmm##.",
            ".##sss########wwwwwwww##mwoowoo#####m##mm.",
            ".sss############wwwwww##mwoow########mmmm.",
            ".ssss###################mwo##########mmmm.",
            "sssss################################mmmmm",
            "sssss######++#######wwwwww###########mm###",
            "##########++++#####wwwwwwww##########mmmmm",
            "mmmm######+++++###wwwwwwwwww##########mmmm",
            "ssss######++++++##wwwwwwwwww##########mmmm",
            "ssss######++++++##wwwwwwwwwww#########mmmm",
        )
    }
}
