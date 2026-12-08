package com.example.app.game.engine

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Rotation du monde (CA4) : le niveau ne bouge pas, seul le vecteur gravité
 * tourne avec l'angle du monde imposé par le téléphone B (`Inputs.worldAngleDeg`).
 */
object Gravity {

    /**
     * Vecteur gravité (tuiles/s²) pour un angle de monde [angleDeg] en degrés.
     * 0° -> (0, +GRAVITY) : vers le bas. 90° -> (+GRAVITY, 0) : vers la droite.
     * Les angles positifs tournent dans le sens horaire (l'axe y pointe vers le bas).
     */
    fun vector(angleDeg: Double): GravityVector {
        val frame = frame(angleDeg)
        return GravityVector(x = GameConfig.GRAVITY * frame.downX, y = GameConfig.GRAVITY * frame.downY)
    }

    /**
     * Angle utilisé par la physique : à moins de [GameConfig.AXIS_SNAP_DEGREES] d'un multiple de 90°,
     * on prend ce multiple. Le bruit des capteurs (quelques degrés) ne fait donc pas glisser le joueur ;
     * l'écran, lui, dessine l'angle reçu.
     */
    fun physicsAngle(angleDeg: Double): Double {
        val axis = Math.round(angleDeg / QUARTER_TURN) * QUARTER_TURN
        return if (abs(angleDeg - axis) <= GameConfig.AXIS_SNAP_DEGREES) axis else angleDeg
    }

    private const val QUARTER_TURN = 90.0

    /**
     * Repère du joueur pour un angle [angleDeg], en coordonnées du niveau : `down` = sens
     * de la gravité (le bas de l'écran), `right` = la droite de l'écran. À 0° : down = (0, 1),
     * right = (1, 0). L'écran dessine le niveau tourné de l'angle : la gravité y tire
     * toujours vers le bas.
     */
    fun frame(angleDeg: Double): GravityFrame {
        val rad = angleDeg * GameConfig.DEG_TO_RAD
        val s = sin(rad)
        val c = cos(rad)
        return GravityFrame(downX = s, downY = c, rightX = c, rightY = -s)
    }
}

/** Vecteur gravité en tuiles/s² (x vers la droite, y vers le bas). */
data class GravityVector(val x: Double, val y: Double)

/** Vecteurs unitaires « bas » et « droite » de l'écran, exprimés dans le repère du niveau. */
data class GravityFrame(val downX: Double, val downY: Double, val rightX: Double, val rightY: Double)
