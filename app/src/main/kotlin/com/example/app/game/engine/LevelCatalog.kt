package com.example.app.game.engine

/**
 * Niveaux du jeu, dans l'ordre de la progression, par identifiant (`GameState.levelId`).
 * Source UNIQUE : le moteur, l'écran de jeu et le simulateur PC lisent tous leurs niveaux ici.
 * Dans l'application, le catalogue est lu depuis les fichiers `assets/levels/` ([fromTexts],
 * identifiants [GameConfig.LEVEL_IDS]) ; [demo] sert aux tests.
 */
class LevelCatalog private constructor(entries: List<Pair<String, Level>>) {

    /** Identifiants dans l'ordre de la progression. */
    val ids: List<String> = entries.map { it.first }

    private val levels: Map<String, Level> = entries.toMap()

    init {
        require(ids.isNotEmpty()) { "un catalogue doit contenir au moins un niveau" }
        require(levels.size == ids.size) { "identifiants de niveaux en double : $ids" }
    }

    /** Premier niveau de la progression. */
    val firstId: String = ids.first()

    /** Niveau d'identifiant [levelId] ; un identifiant inconnu donne le premier niveau. */
    fun level(levelId: String): Level = levels[levelId] ?: levels.getValue(firstId)

    /** Niveau qui suit [levelId] (05-niveaux CA4) ; null après le dernier. Inconnu = premier. */
    fun nextId(levelId: String): String? = ids.getOrNull(ids.indexOf(levelId).coerceAtLeast(0) + 1)

    companion object {

        /**
         * Niveau de démonstration, fermé de tous côtés : un saut (3 tuiles de haut) ou un monde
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

        /** Catalogue des niveaux `(identifiant, niveau)`, dans l'ordre de la progression. */
        fun of(entries: List<Pair<String, Level>>): LevelCatalog = LevelCatalog(entries)

        /** Catalogue d'un seul niveau, [start] (tests ; les aperçus et le simulateur PC utilisent [start]). */
        val demo: LevelCatalog = of(listOf(GameConfig.START_LEVEL_ID to start))

        /** Catalogue des textes `(identifiant, texte)` lus par [LevelParser], dans l'ordre donné. */
        fun fromTexts(texts: List<Pair<String, String>>): LevelCatalog =
            of(texts.map { (id, text) -> id to LevelParser.parse(text) })
    }
}
