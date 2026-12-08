package com.example.app.ui.game

import android.content.res.AssetManager
import com.example.app.game.engine.GameConfig
import com.example.app.game.engine.LevelCatalog

/**
 * Catalogue des niveaux de l'application, lu depuis `assets/levels/<id>.txt` pour chaque
 * identifiant de [GameConfig.LEVEL_IDS] (05-niveaux). Seul endroit qui touche aux assets :
 * le moteur reste pur Kotlin.
 */
fun loadLevelCatalog(assets: AssetManager): LevelCatalog =
    LevelCatalog.fromTexts(
        GameConfig.LEVEL_IDS.map { id ->
            id to assets.open("${GameConfig.LEVELS_ASSET_DIR}/$id.txt").bufferedReader().use { it.readText() }
        }
    )
