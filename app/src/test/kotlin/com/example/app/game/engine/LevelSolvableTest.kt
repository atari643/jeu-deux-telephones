package com.example.app.game.engine

import com.example.app.game.contract.GameState
import com.example.app.game.contract.GameStatus
import com.example.app.game.contract.Inputs
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * CA3 : chaque niveau est faisable avec une suite d'Inputs écrite ici, et le niveau 2 est perdu
 * sans rotation du monde (le ravin est plus large qu'un saut).
 */
class LevelSolvableTest {

    private val catalog = LevelFiles.catalog()
    private val engine = GameEngine(catalog)

    /** Joue [script] (nombre de pas, entrées) depuis le départ de [levelId] ; s'arrête dès la fin de partie. */
    private fun play(levelId: String, script: List<Pair<Int, Inputs>>): GameState {
        var state = GameEngine.startState(catalog.level(levelId), levelId)
        for ((steps, inputs) in script) {
            repeat(steps) {
                if (state.status != GameStatus.RUNNING) return state
                state = engine.step(state, inputs)
            }
        }
        return state
    }

    @Test
    fun `level 1 is won by tilting the world to the right then back`() {
        val end = play(
            "level1",
            listOf(
                SETTLE to Inputs(),
                2 * SECOND to Inputs(worldAngleDeg = 90.0),
                SECOND to Inputs(worldAngleDeg = 0.0)
            )
        )

        assertEquals(GameStatus.WON, end.status)
    }

    @Test
    fun `level 2 is won by crossing the ravine sideways then walking back to the exit`() {
        val end = play(
            "level2",
            listOf(
                SETTLE to Inputs(),
                2 * SECOND to Inputs(worldAngleDeg = 90.0),
                SECOND to Inputs(worldAngleDeg = 0.0),
                SECOND to Inputs(moveX = -1.0)
            )
        )

        assertEquals(GameStatus.WON, end.status)
    }

    @Test
    fun `level 2 is lost without rotating the world`() {
        val end = play("level2", listOf(3 * SECOND to Inputs(moveX = 1.0, jump = true)))

        assertEquals(GameStatus.LOST, end.status)
    }

    @Test
    fun `level 3 is won by walking on the ceiling over the high wall`() {
        val end = play(
            "level3",
            listOf(
                SETTLE to Inputs(),
                SECOND to Inputs(worldAngleDeg = 180.0),
                // Monde retourné : la droite de l'écran est la gauche du niveau.
                CEILING_WALK to Inputs(moveX = -1.0, worldAngleDeg = 180.0),
                SECOND to Inputs(worldAngleDeg = 0.0),
                SECOND to Inputs(moveX = 1.0)
            )
        )

        assertEquals(GameStatus.WON, end.status)
    }

    @Test
    fun `level 3 cannot be won by jumping at the high wall`() {
        val end = play("level3", listOf(3 * SECOND to Inputs(moveX = 1.0, jump = true)))

        assertEquals(GameStatus.RUNNING, end.status)
    }

    private companion object {
        const val SECOND = 60
        const val SETTLE = 10

        /** ~1,8 s de marche au plafond : de x = 1,5 à x ≈ 12,5 (au-delà du mur, avant le mur de droite). */
        const val CEILING_WALK = 110
    }
}
