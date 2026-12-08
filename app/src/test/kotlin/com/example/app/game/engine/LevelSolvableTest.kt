package com.example.app.game.engine

import com.example.app.game.contract.GameState
import com.example.app.game.contract.GameStatus
import com.example.app.game.contract.Inputs
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * CA3 : chaque niveau est faisable avec sa suite d'Inputs ([LevelScripts]), et chaque mécanique est
 * obligatoire : rotation (niveaux 2, 3, 5), monde sombre (niveaux 4, 5), saut des pics (niveau 4).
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
    fun `every level is won by its script`() {
        assertEquals(GameConfig.LEVEL_IDS.toSet(), LevelScripts.winning.keys)
        for ((levelId, script) in LevelScripts.winning) {
            assertEquals(levelId, GameStatus.WON, play(levelId, script).status)
        }
    }

    @Test
    fun `level 2 is lost without rotating the world`() {
        val end = play("level2", listOf(3 * SECOND to Inputs(moveX = 1.0, jump = true)))

        assertEquals(GameStatus.LOST, end.status)
    }

    @Test
    fun `level 3 cannot be won by jumping at the high wall`() {
        val end = play("level3", listOf(3 * SECOND to Inputs(moveX = 1.0, jump = true)))

        assertEquals(GameStatus.RUNNING, end.status)
    }

    @Test
    fun `level 4 is lost without darkening the world, the shadow bridge is not there`() {
        val end = play("level4", listOf(3 * SECOND to Inputs(moveX = 1.0)))

        assertEquals(GameStatus.LOST, end.status)
    }

    @Test
    fun `level 4 is lost by walking into the spikes`() {
        val end = play("level4", listOf(3 * SECOND to Inputs(moveX = 1.0, darkWorld = true)))

        assertEquals(GameStatus.LOST, end.status)
    }

    @Test
    fun `level 5 is lost on the spikes without rotating, and through the ceiling hole without darkness`() {
        assertEquals(GameStatus.LOST, play("level5", listOf(3 * SECOND to Inputs(moveX = 1.0))).status)
        val noDark = LevelScripts.winning.getValue("level5").map { (steps, inputs) -> steps to inputs.copy(darkWorld = false) }
        assertEquals(GameStatus.LOST, play("level5", noDark).status)
    }

    private companion object {
        const val SECOND = 60
    }
}
