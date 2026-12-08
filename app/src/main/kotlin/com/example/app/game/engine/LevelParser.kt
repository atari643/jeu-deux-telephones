package com.example.app.game.engine

/**
 * Lecture d'un niveau texte (05-niveaux CA1), une ligne = une rangée :
 * `#` mur, `.` vide, `S` départ, `E` sortie, `^` pics, `o` bloc d'ombre. Toutes les lignes ont la même longueur.
 * Fins de ligne Windows et lignes vides en fin de texte acceptées.
 */
object LevelParser {

    private const val ALLOWED = "#.SE^o"

    /** Niveau décrit par [text] ; texte invalide -> [LevelFormatException] (ligne et colonne, à partir de 1). */
    fun parse(text: String): Level {
        val rows = text.split('\n').map { it.removeSuffix("\r") }.dropLastWhile { it.isEmpty() }
        if (rows.isEmpty()) fail(1, 1, "niveau vide")
        val width = rows.first().length
        var start: Tile? = null
        var exit: Tile? = null
        rows.forEachIndexed { y, row ->
            if (row.length != width) fail(y + 1, minOf(row.length, width) + 1, "longueur ${row.length} au lieu de $width")
            row.forEachIndexed { x, c ->
                if (c !in ALLOWED) fail(y + 1, x + 1, "caractère inconnu '$c' (attendu : # . S E ^ o)")
                if (c == 'S') start = unique(start, Tile(x, y), "départ (S)")
                if (c == 'E') exit = unique(exit, Tile(x, y), "sortie (E)")
            }
        }
        if (start == null) fail(1, 1, "aucun départ (S)")
        if (exit == null) fail(1, 1, "aucune sortie (E)")
        return Level(rows)
    }

    private fun unique(previous: Tile?, found: Tile, what: String): Tile {
        if (previous != null) fail(found.y + 1, found.x + 1, "second $what")
        return found
    }

    private fun fail(line: Int, column: Int, reason: String): Nothing = throw LevelFormatException(line, column, reason)
}

/** Niveau texte invalide, à la [line] et la [column] données (comptées à partir de 1). */
class LevelFormatException(val line: Int, val column: Int, reason: String) :
    IllegalArgumentException("niveau invalide, ligne $line, colonne $column : $reason")
