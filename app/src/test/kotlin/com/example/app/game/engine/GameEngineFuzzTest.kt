package com.example.app.game.engine

import com.example.app.game.contract.GameState
import com.example.app.game.contract.GameStatus
import com.example.app.game.contract.Inputs
import kotlin.math.floor
import kotlin.random.Random
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Parties aléatoires (graine fixe, donc rejouables) sur chaque niveau : le moteur ne doit jamais
 * produire de NaN, mettre les pieds du joueur dans un mur, ni dépasser les vitesses bornées.
 */
class GameEngineFuzzTest {

    private val catalog = LevelFiles.catalog()
    private val engine = GameEngine(catalog)

    private fun randomInputs(random: Random): Inputs =
        Inputs(
            moveX = listOf(-1.0, 0.0, 1.0).random(random),
            jump = random.nextInt(JUMP_ONE_IN) == 0,
            worldAngleDeg = random.nextDouble(-MAX_ANGLE, MAX_ANGLE),
            darkWorld = random.nextBoolean()
        )

    private fun check(levelId: String, seed: Int, state: GameState) {
        val p = state.player
        val where = "niveau $levelId, graine $seed, tick ${state.tick} : $p"
        assertFalse("NaN $where", p.x.isNaN() || p.y.isNaN() || p.vx.isNaN() || p.vy.isNaN())
        if (state.status == GameStatus.RUNNING) {
            val level = catalog.level(levelId)
            // Posé sur une face (y entier), les pieds touchent la tuile sans y entrer.
            val col = floor(p.x).toInt()
            val row = floor(p.y).toInt()
            val onFace = p.y == floor(p.y) && !level.isSolid(col, row - 1)
            assertFalse("pieds dans un mur $where", level.isSolid(col, row) && !onFace)
        }
        assertTrue("vitesse non bornée $where", kotlin.math.hypot(p.vx, p.vy) <= MAX_SPEED)
    }

    @Test
    fun `random games never break the engine invariants`() {
        for (levelId in catalog.ids) {
            for (seed in 0 until SEEDS) {
                val random = Random(seed)
                var state = GameEngine.startState(catalog.level(levelId), levelId)
                var inputs = randomInputs(random)
                repeat(STEPS) { step ->
                    if (step % HOLD_STEPS == 0) inputs = randomInputs(random)
                    state = engine.step(state, inputs)
                    check(levelId, seed, state)
                }
            }
        }
    }

    private companion object {
        const val SEEDS = 40
        const val STEPS = 1_200
        const val HOLD_STEPS = 20
        const val JUMP_ONE_IN = 8
        const val MAX_ANGLE = 180.0

        /** Course + chute maximale, avec une marge. */
        val MAX_SPEED = GameConfig.RUN_SPEED + GameConfig.MAX_FALL_SPEED + 1.0
    }
}
