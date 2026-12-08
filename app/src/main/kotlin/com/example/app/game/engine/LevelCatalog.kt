package com.example.app.game.engine

/**
 * Niveaux du jeu, par identifiant (`GameState.levelId`). Source UNIQUE : le moteur,
 * l'écran de jeu et le simulateur PC lisent tous leurs niveaux ici.
 * Feature 05 : les niveaux viendront des fichiers de `assets/levels/`.
 */
object LevelCatalog {

    /**
     * Niveau de départ, fermé de tous côtés : un saut (3 tuiles de haut) ou un monde
     * retourné ne fait pas sortir le joueur du niveau.
     */
    val start: Level =
        Level(
            listOf(
                "##########",
                "#........#",
                "#........#",
                "#........#",
                "#S......E#",
                "##########"
            )
        )

    private val levels: Map<String, Level> = mapOf(GameConfig.START_LEVEL_ID to start)

    /** Niveau d'identifiant [levelId] ; un identifiant inconnu donne le niveau de départ. */
    fun level(levelId: String): Level = levels[levelId] ?: start
}
