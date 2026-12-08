package com.example.app.game.engine

import com.example.app.game.contract.GameStatus
import com.example.app.game.contract.Inputs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Niveau de départ partagé (moteur, écran, simulateur) et état de départ. */
class LevelCatalogTest {

    private val level = LevelCatalog.start

    @Test
    fun `the start level is closed on every border`() {
        for (x in 0 until level.width) {
            assertTrue("bord haut, colonne $x", level.isSolid(x, 0))
            assertTrue("bord bas, colonne $x", level.isSolid(x, level.height - 1))
        }
        for (y in 0 until level.height) {
            assertTrue("bord gauche, rangée $y", level.isSolid(0, y))
            assertTrue("bord droit, rangée $y", level.isSolid(level.width - 1, y))
        }
    }

    @Test
    fun `the start level id gives the start level and an unknown id falls back to it`() {
        assertSame(level, LevelCatalog.demo.level(GameConfig.START_LEVEL_ID))
        assertSame(level, LevelCatalog.demo.level("inconnu"))
    }

    @Test
    fun `start state puts the player on the floor under the S tile`() {
        val state = GameEngine.startState(level, GameConfig.START_LEVEL_ID)
        assertEquals(level.start.x + GameConfig.START_X_OFFSET_TILES, state.player.x, 1e-9)
        assertEquals(level.start.y + GameConfig.START_FOOT_OFFSET_TILES, state.player.y, 1e-9)
        assertTrue(state.player.onGround)
        assertEquals(GameStatus.RUNNING, state.status)
        assertEquals(GameConfig.START_LEVEL_ID, state.levelId)
    }

    @Test
    fun `walking right on the start level reaches the exit`() {
        val engine = GameEngine(level)
        var state = GameEngine.startState(level, GameConfig.START_LEVEL_ID)
        repeat(120) { state = engine.step(state, Inputs(moveX = 1.0)) }
        assertEquals(GameStatus.WON, state.status)
    }
}
