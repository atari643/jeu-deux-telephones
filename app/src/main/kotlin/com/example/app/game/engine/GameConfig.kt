package com.example.app.game.engine

import com.example.app.game.contract.NetMessage
import kotlin.math.PI

/**
 * Constantes du moteur (jamais de magic number dans [GameEngine]).
 * Le moteur est un pas fixe à [TICK_RATE] pas par seconde, indépendant du
 * temps réel. Toutes les vitesses et accélérations sont exprimées en
 * tuiles / seconde (ou tuiles / seconde²).
 */
object GameConfig {

    /** Nombre de pas de simulation par seconde. */
    const val TICK_RATE: Int = 60

    /** Durée d'un pas de simulation en secondes (1/60, jamais le temps réel). */
    const val STEP_SECONDS: Double = 1.0 / TICK_RATE

    /** Conversion de degrés en radians (rotation du monde, CA4). */
    const val DEG_TO_RAD: Double = PI / 180.0

    /**
     * Zone morte de la rotation (degrés) : à moins de cet écart d'un multiple de 90°, la physique
     * prend le multiple ([Gravity.physicsAngle]) : le joueur ne glisse pas sous le bruit des capteurs.
     */
    const val AXIS_SNAP_DEGREES: Double = 8.0

    /** Accélération gravitaire vers le bas (tuiles/s²) quand le monde n'est pas tourné. */
    const val GRAVITY: Double = 24.0

    /** Vitesse de course horizontale à `moveX = ±1` (tuiles/s). */
    const val RUN_SPEED: Double = 6.0

    /** Vitesse initiale vers le haut d'un saut au sol (tuiles/s). */
    const val JUMP_SPEED: Double = 12.0

    /** Vitesse de chute maximale (tuiles/s), pour rester borné et déterministe. */
    const val MAX_FALL_SPEED: Double = 20.0

    /**
     * Écart (tuiles) laissé entre le joueur et la face gauche d'un mur : le point des
     * pieds reste hors de la tuile solide, sinon le mur serait pris pour un sol.
     */
    const val WALL_GAP_TILES: Double = 1e-6

    /**
     * Composante de gravité (tuiles/s²) en dessous de laquelle la gravité ne plaque pas
     * le joueur contre une paroi (absorbe les restes de sin/cos, ex. cos(90°) ≈ 6e-17).
     */
    const val MIN_GRAVITY_PUSH: Double = 1e-6

    /**
     * Distance (tuiles) entre les pieds et le milieu du corps, mesurée à l'opposé de la
     * gravité : sert à trouver la case où se tient le joueur (victoire sur la sortie).
     */
    const val BODY_PROBE_TILES: Double = 0.5

    /** Départ : le joueur est au milieu de la tuile `S` (décalage horizontal, en tuiles). */
    const val START_X_OFFSET_TILES: Double = 0.5

    /** Départ : les pieds sont sur la face haute de la tuile sous `S` (décalage vertical, en tuiles). */
    const val START_FOOT_OFFSET_TILES: Double = 1.0

    /** Identifiant du niveau de démonstration (aperçus, simulateur PC, tests). */
    const val START_LEVEL_ID: String = "01-flat"

    /** Rotation du monde (degres) par appui sur ⟲ ⟳, boutons de secours du telephone environnement. */
    const val TOUCH_ROTATION_STEP_DEG: Double = 15.0

    /** Dossier des niveaux texte dans `assets/` (05-niveaux). */
    const val LEVELS_ASSET_DIR: String = "levels"

    /** Niveaux du jeu, dans l'ordre : fichiers `assets/levels/<id>.txt` (05-niveaux CA2, CA4). */
    val LEVEL_IDS: List<String> = listOf("level1", "level2", "level3", "level4", "level5")

    /**
     * Frequence a laquelle l'hote (role CHARACTER) envoie un [NetMessage.Snapshot]
     * au telephone environnement (04-rendu CA2) : un snapshot tous les N pas.
     */
    const val SNAPSHOT_EVERY_N_STEPS: Long = 2L

    /**
     * Frequence a laquelle l'environnement (role ENVIRONMENT) envoie un
     * [NetMessage.EnvInput] a l'hote (04-rendu CA3) : un EnvInput tous les N pas,
     * soit ~30 envois/s a [TICK_RATE] = 60 pas/s.
     */
    const val ENV_INPUT_EVERY_N_STEPS: Long = 2L
}
