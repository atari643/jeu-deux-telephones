package com.example.app.ui.game

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.example.app.game.contract.GameState
import com.example.app.game.contract.GameStatus
import com.example.app.game.contract.Inputs
import com.example.app.game.engine.GameEngine
import com.example.app.game.engine.LevelFiles
import com.example.app.game.engine.LevelScripts
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * Partie jouée en JVM puis DESSINÉE avec le vrai code de rendu : une planche d'images par niveau
 * dans `app/build/playtest/<niveau>.png` (une vignette tous les [FRAME_EVERY] pas), pour voir le jeu
 * tourner sans téléphone. Les suites d'entrées sont celles de [LevelScripts].
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GamePlaytestTest {

    private val catalog = LevelFiles.catalog()
    private val engine = GameEngine(catalog)

    private fun render(state: GameState): Bitmap {
        val image = ImageBitmap(THUMB, THUMB)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(THUMB.toFloat(), THUMB.toFloat())) {
            drawGame(
                catalog.level(state.levelId),
                state,
                state.worldAngleDeg,
                darkWorld =
                    state.levelId == "level4" || state.levelId == "level5"
            )
        }
        return image.asAndroidBitmap()
    }

    private fun sheet(frames: List<Bitmap>): Bitmap {
        val rows = (frames.size + COLUMNS - 1) / COLUMNS
        val out = Bitmap.createBitmap(COLUMNS * THUMB, rows * THUMB, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        canvas.drawColor(android.graphics.Color.BLACK)
        frames.forEachIndexed { i, frame ->
            canvas.drawBitmap(frame, (i % COLUMNS * THUMB).toFloat(), (i / COLUMNS * THUMB).toFloat(), null)
        }
        return out
    }

    private fun playAndSave(levelId: String, script: List<Pair<Int, Inputs>>): GameState {
        var state = GameEngine.startState(catalog.level(levelId), levelId)
        val frames = mutableListOf(render(state))
        for ((steps, inputs) in script) {
            repeat(steps) {
                if (state.status == GameStatus.RUNNING) {
                    state = engine.step(state, inputs)
                    if (state.tick % FRAME_EVERY == 0L || state.status != GameStatus.RUNNING) frames += render(state)
                }
            }
        }
        val dir = File("build/playtest").apply { mkdirs() }
        dir.resolve("$levelId.png").outputStream().use { sheet(frames).compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
        return state
    }

    @Test
    fun `every level is played to the end and drawn frame by frame`() {
        for ((levelId, script) in LevelScripts.winning) {
            assertEquals(levelId, GameStatus.WON, playAndSave(levelId, script).status)
        }
    }

    private companion object {
        const val THUMB = 240
        const val COLUMNS = 6
        const val FRAME_EVERY = 15L
        const val PNG_QUALITY = 100
    }
}
