package com.example.app.game.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** CA1 : texte -> Level ; erreurs explicites avec ligne et colonne. */
class LevelParserTest {

    private val valid =
        """
        #####
        #S.E#
        #####
        """.trimIndent()

    @Test
    fun `a valid text gives the level with its walls, start and exit`() {
        val level = LevelParser.parse(valid)

        assertEquals(5, level.width)
        assertEquals(3, level.height)
        assertEquals(Tile(1, 1), level.start)
        assertEquals(Tile(3, 1), level.exit)
        assertTrue(level.isSolid(0, 0))
        assertFalse(level.isSolid(2, 1))
    }

    @Test
    fun `windows line endings and a final empty line are accepted`() {
        val level = LevelParser.parse(valid.replace("\n", "\r\n") + "\r\n")

        assertEquals(5, level.width)
        assertEquals(3, level.height)
    }

    @Test
    fun `an unknown character is reported with its line and column`() {
        val error = assertThrows(LevelFormatException::class.java) {
            LevelParser.parse("#####\n#S.E#\n##x##")
        }

        assertEquals(3, error.line)
        assertEquals(3, error.column)
        assertTrue(error.message.orEmpty(), error.message.orEmpty().contains("'x'"))
    }

    @Test
    fun `a row of a different length is reported with its line`() {
        val error = assertThrows(LevelFormatException::class.java) {
            LevelParser.parse("#####\n#S.E##\n#####")
        }

        assertEquals(2, error.line)
        assertEquals(6, error.column)
    }

    @Test
    fun `an empty text is an error`() {
        assertThrows(LevelFormatException::class.java) { LevelParser.parse("\n\n") }
    }

    @Test
    fun `a missing or doubled start or exit is an error`() {
        assertThrows(LevelFormatException::class.java) { LevelParser.parse("#####\n#..E#\n#####") }
        assertThrows(LevelFormatException::class.java) { LevelParser.parse("#####\n#S..#\n#####") }
        assertThrows(LevelFormatException::class.java) { LevelParser.parse("#####\n#SSE#\n#####") }
    }

    @Test
    fun `spikes and shadow blocks are read, and shadow blocks are solid only in the dark world`() {
        val level = LevelParser.parse(listOf("######", "#S^oE#", "######").joinToString("\n"))

        assertTrue(level.isSpike(2, 1))
        assertFalse(level.isSolid(2, 1))
        assertTrue(level.isShadow(3, 1))
        assertFalse(level.isSolid(3, 1))
        assertTrue(level.dark.isSolid(3, 1))
        assertTrue("les pics restent dans le monde sombre", level.dark.isSpike(2, 1))
    }
}
