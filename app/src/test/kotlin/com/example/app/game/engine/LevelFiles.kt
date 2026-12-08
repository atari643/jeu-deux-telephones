package com.example.app.game.engine

import java.io.File

/** Lecture des niveaux texte de `src/main/assets/levels/` depuis les tests JVM (05-niveaux CA2). */
object LevelFiles {

    private val dir = File("src/main/assets/${GameConfig.LEVELS_ASSET_DIR}")

    fun text(id: String): String = File(dir, "$id.txt").readText()

    fun level(id: String): Level = LevelParser.parse(text(id))

    /** Le catalogue de l'application, lu comme sur le téléphone. */
    fun catalog(): LevelCatalog = LevelCatalog.fromTexts(GameConfig.LEVEL_IDS.map { it to text(it) })
}
