package com.example.app.game.engine

import kotlin.math.floor

/**
 * Fonctions de collision tuile du moteur (pur Kotlin, aucun import Android).
 * Les positions du joueur sont en coordonnées continues (tuiles) ;
 * une tuile (tx, ty) occupe [tx, tx+1) × [ty, ty+1). Le joueur est un point
 * (ses pieds) qui ne doit jamais entrer dans une tuile solide.
 */
object Collisions {

    /**
     * Vrai si la position continue (x, y) est dans une tuile solide du niveau.
     */
    fun isSolidAt(level: Level, x: Double, y: Double): Boolean =
        level.isSolid(floor(x).toInt(), floor(y).toInt())

    /**
     * Résout le déplacement horizontal d'un pas (CA1) : si la position cible
     * [xNew] est dans une tuile solide (y constant), le joueur est arrêté contre
     * la face de la tuile. Vers la droite, il s'arrête [GameConfig.WALL_GAP_TILES]
     * avant la face, pour que `floor(x)` reste hors du mur.
     *
     * [bodyAboveFeet] : vrai quand le corps est au-dessus des pieds (gravité vers le
     * bas du niveau), faux quand il pend sous eux (gravité vers le haut, au plafond).
     *
     * @return la paire (x résolu, true si une paroi a été atteinte).
     */
    fun resolveHorizontal(
        level: Level,
        xOld: Double,
        xNew: Double,
        y: Double,
        bodyAboveFeet: Boolean = true
    ): Pair<Double, Boolean> {
        val target = floor(xNew).toInt()
        val collided = xNew != xOld && level.isSolid(target, rowAt(y, bodyAboveFeet))
        if (!collided) return xNew to false
        val x = if (xNew > xOld) target - GameConfig.WALL_GAP_TILES else (target + 1).toDouble()
        return x to true
    }

    /**
     * Résout le déplacement vertical d'un pas dans la colonne de [x] : une chute dans une
     * tuile solide pose le joueur sur sa face haute ([VerticalMove.hitFloor]) ; une montée le
     * cale sous sa face basse ([VerticalMove.hitCeiling]).
     */
    fun resolveVertical(level: Level, x: Double, yNew: Double, vy: Double): VerticalMove {
        val tileY = floor(yNew).toInt()
        if (!level.isSolid(floor(x).toInt(), tileY)) return VerticalMove(yNew, hitFloor = false, hitCeiling = false)
        return if (vy >= 0.0) {
            VerticalMove(tileY.toDouble(), hitFloor = true, hitCeiling = false)
        } else {
            VerticalMove((tileY + 1).toDouble(), hitFloor = false, hitCeiling = true)
        }
    }

    /**
     * Rangée de tuile sondée pour un déplacement à l'ordonnée y : si y est pile sur
     * une ligne de tuiles (entier), le joueur est posé sur une face. Le corps est
     * alors dans la rangée du dessus (posé sur un sol) ou dans celle du dessous
     * (pendu à un plafond).
     */
    private fun rowAt(y: Double, bodyAboveFeet: Boolean): Int {
        val row = floor(y).toInt()
        return if (y == row.toDouble() && bodyAboveFeet) row - 1 else row
    }

    /**
     * Vrai si la position est sortie des bornes du niveau, par n'importe quel bord :
     * avec la rotation du monde, le joueur peut tomber dans toutes les directions.
     * Les niveaux sont donc fermés par des murs, sauf là où l'on doit pouvoir tomber.
     */
    fun isOutOfBounds(level: Level, x: Double, y: Double): Boolean =
        x < 0.0 || x >= level.width.toDouble() ||
            y < 0.0 || y >= level.height.toDouble()
}

/** Résultat d'un déplacement vertical : nouvelle ordonnée et face éventuellement touchée. */
data class VerticalMove(val y: Double, val hitFloor: Boolean, val hitCeiling: Boolean)
