package com.example.app.game.engine

import com.example.app.game.contract.GameState
import com.example.app.game.contract.Inputs
import com.example.app.game.contract.PlayerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CA1 : `moveX = 1` pendant 60 pas -> x augmente d'environ `RUN_SPEED` ;
 * contre un mur, x ne dépasse pas le mur.
 */
class GameEngineMoveTest {

    private val engine = GameEngine(TestLevels.flat)
    private val engineWithWall = GameEngine(TestLevels.withWall)

    private fun run(engine: GameEngine, state: GameState, inputs: Inputs, steps: Int): GameState =
        (1..steps).fold(state) { s, _ -> engine.step(s, inputs) }

    @Test
    fun `when moveX 1 for 60 steps then x increases by about RUN_SPEED (CA1)`() {
        val start = TestLevels.startFor(TestLevels.flat)
        val after = run(engine, start, Inputs(moveX = 1.0), steps = 60)
        assertEquals(
            "x doit avoir augmenté d'environ RUN_SPEED",
            start.player.x + GameConfig.RUN_SPEED,
            after.player.x,
            0.1
        )
    }

    @Test
    fun `when moving right into a wall then x does not pass the wall (CA1)`() {
        val start = TestLevels.startFor(TestLevels.withWall)
        val after = run(engineWithWall, start, Inputs(moveX = 1.0), steps = 120)
        assertTrue("x ne doit jamais dépasser la face gauche du mur", after.player.x <= 4.0)
        assertEquals("le joueur doit rester collé au mur", 4.0, after.player.x, 0.01)
    }

    @Test
    fun `when falling against a wall on the right then the player never enters it and keeps falling (CA1)`() {
        val airborne = TestLevels.startFor(TestLevels.withWall).copy(
            player = PlayerState(x = 3.5, y = 1.5, vx = 0.0, vy = 0.0, onGround = false)
        )
        val pushing = run(engineWithWall, airborne, Inputs(moveX = 1.0), steps = 30)
        assertTrue("le point des pieds reste hors de la colonne du mur", pushing.player.x < 4.0)
        assertEquals("le joueur retombe sur le sol au lieu de coller au mur", 2.0, pushing.player.y, 0.01)

        val released = run(engineWithWall, pushing, Inputs(), steps = 60)
        assertEquals("touche lâchée : le joueur reste au sol", 2.0, released.player.y, 0.01)
    }

    @Test
    fun `when standing against a wall on the right then a jump does not climb it (CA1)`() {
        val start = TestLevels.startFor(TestLevels.withWall)
        val againstWall = run(engineWithWall, start, Inputs(moveX = 1.0), steps = 120)
        val jumped = run(engineWithWall, againstWall, Inputs(moveX = 1.0, jump = true), steps = 120)
        assertTrue("le joueur ne passe pas de l'autre côté du mur", jumped.player.x < 4.0)
    }
}
