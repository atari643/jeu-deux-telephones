package com.example.app.game.engine

import com.example.app.game.contract.Inputs

/**
 * Suites d'entrées qui GAGNENT chaque niveau de `assets/levels/` : (nombre de pas, entrées).
 * Partagées par [LevelSolvableTest] (CA3) et par le test de jeu dessiné (`GamePlaytestTest`).
 */
object LevelScripts {
    private const val SECOND = 60
    private const val SETTLE = 10

    /** Niveau 4 : marche sur le pont d'ombre jusqu'à x = 11 (bord des pics), puis saut. */
    private const val TO_SPIKES = 95
    private const val JUMP_RUN = 24

    /** Niveau 5 : marche au plafond de x = 1,5 à x = 16,5, au-dessus de la sortie. */
    private const val LONG_CEILING_WALK = 150

    /** ~1,8 s de marche au plafond : de x = 1,5 à x ≈ 12,5 (au-delà du mur, avant le mur de droite). */
    private const val CEILING_WALK = 110

    val winning: Map<String, List<Pair<Int, Inputs>>> = mapOf(
        "level1" to listOf(
            SETTLE to Inputs(),
            2 * SECOND to Inputs(worldAngleDeg = 90.0),
            SECOND to Inputs(worldAngleDeg = 0.0)
        ),
        "level2" to listOf(
            SETTLE to Inputs(),
            2 * SECOND to Inputs(worldAngleDeg = 90.0),
            SECOND to Inputs(worldAngleDeg = 0.0),
            SECOND to Inputs(moveX = -1.0)
        ),
        "level3" to listOf(
            SETTLE to Inputs(),
            SECOND to Inputs(worldAngleDeg = 180.0),
            // Monde retourné : la droite de l'écran est la gauche du niveau.
            CEILING_WALK to Inputs(moveX = -1.0, worldAngleDeg = 180.0),
            SECOND to Inputs(worldAngleDeg = 0.0),
            SECOND to Inputs(moveX = 1.0)
        ),
        "level4" to listOf(
            SETTLE to Inputs(darkWorld = true),
            TO_SPIKES to Inputs(moveX = 1.0, darkWorld = true),
            JUMP_RUN to Inputs(moveX = 1.0, jump = true, darkWorld = true),
            SECOND to Inputs(darkWorld = true)
        ),
        "level5" to listOf(
            SETTLE to Inputs(),
            SECOND to Inputs(worldAngleDeg = 180.0),
            LONG_CEILING_WALK to Inputs(moveX = -1.0, worldAngleDeg = 180.0, darkWorld = true),
            SECOND to Inputs(worldAngleDeg = 0.0)
        )
    )
}
