package com.example.app.game.engine

import com.example.app.game.contract.GameState
import com.example.app.game.contract.Inputs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bugs trouvés en jouant (test de jeu dessiné + parties aléatoires, 2026-12-08). */
class GameEngineRegressionTest {

    private val catalog = LevelFiles.catalog()
    private val engine = GameEngine(catalog)

    private fun start(levelId: String): GameState = GameEngine.startState(catalog.level(levelId), levelId)

    private fun run(from: GameState, inputs: Inputs, steps: Int): GameState {
        var state = from
        repeat(steps) { state = engine.step(state, inputs) }
        return state
    }

    @Test
    fun `when gravity flips while standing, the floor is not taken for a wall`() {
        // Niveau 1 : debout sur le sol du départ, le monde passe au-delà de 90°.
        val state = run(start("level1"), Inputs(moveX = 1.0, worldAngleDeg = -98.0), steps = 1)
        assertTrue("pas renvoyé dans le mur de gauche : x = ${state.player.x}", state.player.x >= 1.0)
    }

    @Test
    fun `running into a wall in a tilted world does not climb it`() {
        // Niveau 3 : mur haut en colonne 7, monde penché de 30°, course vers ce mur.
        val state = run(start("level3"), Inputs(moveX = 1.0, worldAngleDeg = 30.0), steps = 3 * SECOND)
        assertTrue("reste en bas du mur : y = ${state.player.y}", state.player.y > 7.0)
        assertTrue("ne passe pas le mur : x = ${state.player.x}", state.player.x < 7.5)
    }

    @Test
    fun `sensor noise of a few degrees does not make the player slide`() {
        val still = start("level1")
        val after = run(still, Inputs(worldAngleDeg = 5.0), steps = 2 * SECOND)
        assertEquals(still.player.x, after.player.x, 1e-9)
        assertEquals("l'écran dessine quand même l'angle reçu", 5.0, after.worldAngleDeg, 1e-9)
    }

    @Test
    fun `rising a hair from a face does not teleport the player under the tile`() {
        // Plaqué contre le mur de gauche du niveau 1 (gravité vers la gauche, un peu vers le haut).
        val onLeftWall = run(start("level1"), Inputs(worldAngleDeg = -98.0), steps = SECOND)
        val after = run(onLeftWall, Inputs(worldAngleDeg = -94.6), steps = SECOND)
        assertTrue("reste dans le niveau, au-dessus du sol : y = ${after.player.y}", after.player.y <= 5.0)
    }

    private companion object {
        const val SECOND = 60
    }
}
