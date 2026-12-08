package com.example.app.game.engine

import com.example.app.game.contract.GameState
import com.example.app.game.contract.Inputs
import com.example.app.game.contract.PlayerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CA4 : `worldAngleDeg = 90` -> la gravité est tournée de 90° (le joueur
 * « tombe » sur le côté). Le niveau ne bouge pas : seul le vecteur gravité
 * tourne ([Gravity.vector]).
 */
class GameEngineRotationTest {

    private val engine = GameEngine(TestLevels.withWallColumn)

    private fun run(state: GameState, inputs: Inputs, steps: Int): GameState =
        (1..steps).fold(state) { s, _ -> engine.step(s, inputs) }

    /** Joueur en l'air au-dessus du ravin : aucune paroi verticale avant x = 9. */
    private val airborne = TestLevels.startFor(TestLevels.withWallColumn).copy(
        player = PlayerState(x = 4.5, y = 1.5, vx = 0.0, vy = 0.0, onGround = false)
    )

    @Test
    fun `gravity vector follows the world angle (CA4)`() {
        assertEquals("à 0° la gravité est nulle sur x", 0.0, Gravity.vector(0.0).x, 1e-9)
        assertEquals("à 0° la gravité est pleine vers le bas", GameConfig.GRAVITY, Gravity.vector(0.0).y, 1e-9)
        assertEquals("à 90° la gravité est pleine vers la droite", GameConfig.GRAVITY, Gravity.vector(90.0).x, 1e-9)
        assertEquals("à 90° la gravité est nulle sur y", 0.0, Gravity.vector(90.0).y, 1e-9)
        assertEquals("à 180° la gravité est vers le haut", -GameConfig.GRAVITY, Gravity.vector(180.0).y, 1e-9)
    }

    @Test
    fun `when worldAngleDeg 90 then player falls to the side (CA4)`() {
        val after = run(airborne, Inputs(worldAngleDeg = 90.0), steps = 30)
        assertTrue(
            "à 90° la gravité pousse vers la droite : x augmente",
            after.player.x > airborne.player.x + 2.0
        )
        assertEquals(
            "à 90° la composante verticale de la gravité est nulle : y ne change pas",
            airborne.player.y,
            after.player.y,
            0.01
        )
    }

    @Test
    fun `when worldAngleDeg 90 then fall to the side is stopped by the wall (CA4)`() {
        val after = run(airborne, Inputs(worldAngleDeg = 90.0), steps = 120)
        assertTrue("le joueur ne doit pas traverser le mur (x = 9)", after.player.x <= 9.0)
        assertEquals("le joueur doit rester collé au mur", 9.0, after.player.x, 0.01)
    }

    /** Boîte fermée, sortie loin des murs : un joueur en l'air au milieu, rangée 1. */
    private val box = Level(
        listOf(
            "##########",
            "#........#",
            "#........#",
            "#S......E#",
            "##########"
        )
    )
    private val boxEngine = GameEngine(box)
    private val inTheBox = TestLevels.startFor(box).copy(
        player = PlayerState(x = 4.5, y = 1.5, vx = 0.0, vy = 0.0, onGround = false)
    )

    private fun runBox(state: GameState, inputs: Inputs, steps: Int): GameState =
        (1..steps).fold(state) { s, _ -> boxEngine.step(s, inputs) }

    @Test
    fun `step copies the world angle into the state that the screen draws (CA4)`() {
        val after = engine.step(airborne, Inputs(worldAngleDeg = 90.0))
        assertEquals(90.0, after.worldAngleDeg, 1e-9)
    }

    @Test
    fun `when the side wall stops the fall at 90 degrees then the player stands on it without moving up (CA4)`() {
        val after = runBox(inTheBox, Inputs(worldAngleDeg = 90.0), steps = 120)
        assertTrue("le mur sous la gravité sert de sol", after.player.onGround)
        assertEquals("y ne saute pas au bord de la tuile", inTheBox.player.y, after.player.y, 0.01)
    }

    @Test
    fun `at 90 degrees a jump pushes the player away from the wall, against gravity (CA4)`() {
        val onWall = runBox(inTheBox, Inputs(worldAngleDeg = 90.0), steps = 120)
        val after = runBox(onWall, Inputs(worldAngleDeg = 90.0, jump = true), steps = 5)
        assertTrue("le saut part vers la gauche du niveau", after.player.x < onWall.player.x - 0.5)
    }

    @Test
    fun `at 90 degrees running goes to the right of the screen, up the level (CA4)`() {
        val onWall = runBox(inTheBox, Inputs(worldAngleDeg = 90.0), steps = 120)
        val after = runBox(onWall, Inputs(worldAngleDeg = 90.0, moveX = 1.0), steps = 5)
        assertTrue("à 90° la droite de l'écran est le haut du niveau", after.player.y < onWall.player.y)
        assertEquals("la gravité garde le joueur contre le mur", onWall.player.x, after.player.x, 0.01)
    }

    @Test
    fun `at 180 degrees the player stands on the ceiling and walks along it (CA4)`() {
        val tall = GameEngine(TestLevels.tall)
        val start = TestLevels.startFor(TestLevels.tall).copy(
            player = PlayerState(x = 4.5, y = 2.5, vx = 0.0, vy = 0.0, onGround = false)
        )
        val onCeiling = (1..60).fold(start) { s, _ -> tall.step(s, Inputs(worldAngleDeg = 180.0)) }
        assertTrue("le plafond sert de sol", onCeiling.player.onGround)
        assertEquals("pieds sous le plafond (rangée 0)", 1.0, onCeiling.player.y, 0.01)

        val walked = (1..10).fold(onCeiling) { s, _ -> tall.step(s, Inputs(worldAngleDeg = 180.0, moveX = 1.0)) }
        assertEquals("à 180° la droite de l'écran est la gauche du niveau", onCeiling.player.x - 1.0, walked.player.x, 0.05)
        assertEquals("le joueur reste contre le plafond", 1.0, walked.player.y, 0.01)
    }

    @Test
    fun `when worldAngleDeg 0 then gravity stays vertical (CA4)`() {
        val after = run(airborne, Inputs(), steps = 5)
        assertEquals(
            "à 0° la gravité ne pousse pas sur x : x ne change pas",
            airborne.player.x,
            after.player.x,
            0.001
        )
        assertTrue("à 0° le joueur tombe toujours vers le bas (y augmente)", after.player.y > airborne.player.y)
    }
}
