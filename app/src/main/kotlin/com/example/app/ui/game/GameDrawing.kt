package com.example.app.ui.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.app.game.contract.PlayerState
import com.example.app.game.engine.Gravity
import com.example.app.game.engine.Level

/**
 * Dessin 2D du niveau (feature 04-rendu).
 *
 * Sémantique du moteur : le joueur est un point situé à ses pieds
 * (voir [com.example.app.game.engine.GameEngine]) ; le carré dessiné est
 * posé sur ce point, du côté opposé à la gravité.
 */

object GameColors {
    val Solid: Color = Color(0xFF555555)
    val Exit: Color = Color(0xFF2E9E4F)
    val Player: Color = Color(0xFF0066CC)
}

/** Demi-côté du carré du joueur, en tuiles (le carré fait une tuile de côté). */
private const val PLAYER_HALF_TILES = 0.5

/**
 * Dessine [level] (murs + sortie) + [player] dans le viewport, en appliquant la
 * rotation du monde `worldAngleDeg` autour du centre de l'écran (rotation du
 * téléphone B, CA4). Le niveau est centré et dimensionné pour tenir dans le plus
 * petit côté.
 */
fun DrawScope.drawGame(
    level: Level,
    player: PlayerState,
    worldAngleDeg: Double
) {
    val tileSize = size.minDimension / maxOf(level.width, level.height)
    val origin = Offset(
        (size.width - level.width * tileSize) / 2f,
        (size.height - level.height * tileSize) / 2f
    )
    rotate(degrees = worldAngleDeg.toFloat(), pivot = center) {
        for (y in 0 until level.height) {
            for (x in 0 until level.width) {
                if (level.isSolid(x, y)) {
                    drawRect(
                        color = GameColors.Solid,
                        topLeft = origin + Offset(x * tileSize, y * tileSize),
                        size = Size(tileSize, tileSize)
                    )
                }
            }
        }
        drawRect(
            color = GameColors.Exit,
            topLeft = origin + Offset(level.exit.x * tileSize, level.exit.y * tileSize),
            size = Size(tileSize, tileSize)
        )
        // Le centre du carré est à une demi-tuile des pieds, à l'opposé de la gravité.
        val frame = Gravity.frame(worldAngleDeg)
        val centerX = player.x - frame.downX * PLAYER_HALF_TILES
        val centerY = player.y - frame.downY * PLAYER_HALF_TILES
        drawRect(
            color = GameColors.Player,
            topLeft =
                origin +
                    Offset(
                        ((centerX - PLAYER_HALF_TILES) * tileSize).toFloat(),
                        ((centerY - PLAYER_HALF_TILES) * tileSize).toFloat()
                    ),
            size = Size(tileSize, tileSize)
        )
    }
}
