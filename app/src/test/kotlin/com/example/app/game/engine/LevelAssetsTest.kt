package com.example.app.game.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** CA2 : les 3 fichiers de `assets/levels/` se lisent sans erreur et respectent la règle des bords. */
class LevelAssetsTest {

    @Test
    fun `the three level files parse without error`() {
        assertEquals(3, GameConfig.LEVEL_IDS.size)
        for (id in GameConfig.LEVEL_IDS) LevelFiles.level(id)
    }

    @Test
    fun `every level is closed at the top and on the sides`() {
        for (id in GameConfig.LEVEL_IDS) {
            val level = LevelFiles.level(id)
            for (x in 0 until level.width) assertTrue("$id : bord haut, colonne $x", level.isSolid(x, 0))
            for (y in 0 until level.height) {
                assertTrue("$id : bord gauche, rangée $y", level.isSolid(0, y))
                assertTrue("$id : bord droit, rangée $y", level.isSolid(level.width - 1, y))
            }
        }
    }

    @Test
    fun `the catalog keeps the files in order and ends after the last level`() {
        val catalog = LevelFiles.catalog()

        assertEquals(GameConfig.LEVEL_IDS, catalog.ids)
        assertEquals("level1", catalog.firstId)
        assertEquals("level2", catalog.nextId("level1"))
        assertEquals("level3", catalog.nextId("level2"))
        assertEquals(null, catalog.nextId("level3"))
    }
}
