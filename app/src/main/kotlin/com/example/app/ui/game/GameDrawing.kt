package com.example.app.ui.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.app.game.contract.GameState
import com.example.app.game.contract.GameStatus
import com.example.app.game.engine.Gravity
import com.example.app.game.engine.Level
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Dessin 2D du jeu (feature 04-rendu), partagé par l'écran de jeu, le simulateur PC et le test de jeu.
 *
 * Le niveau est dessiné tourné de l'angle du monde autour du centre de l'écran ; le personnage, lui,
 * reste debout à l'écran (la gravité tire toujours vers le bas de l'écran). Le joueur du moteur est un
 * point (ses pieds) : le corps est dessiné au-dessus, à l'opposé de la gravité.
 */
object GameColors {
    val SkyTop: Color = Color(0xFF141832)
    val SkyBottom: Color = Color(0xFF3A2A5C)
    val Room: Color = Color(0xFF232948)
    val Stone: Color = Color(0xFF5F6C8F)
    val StoneLight: Color = Color(0xFF93A3C8)
    val StoneDark: Color = Color(0xFF3B4463)
    val Spike: Color = Color(0xFFE6EAF2)
    val SpikeBase: Color = Color(0xFFC23B52)
    val Shadow: Color = Color(0xFF9B6BEA)
    val ShadowGhost: Color = Color(0x559B6BEA)
    val ExitGlow: Color = Color(0xFFFFD166)
    val ExitDoor: Color = Color(0xFF1E1830)
    val Player: Color = Color(0xFFFF8A3D)
    val PlayerShade: Color = Color(0xFFD5611B)
    val PlayerWon: Color = Color(0xFFFFD166)
    val PlayerLost: Color = Color(0xFF8A8FA3)
    val Eye: Color = Color.White
    val Pupil: Color = Color(0xFF141832)
    val Night: Color = Color(0xC8050710)
}

private const val HALF = 0.5f

/** Proportions du dessin, en tuiles (sauf mention contraire). */
private object DrawSizes {
    const val FIT_MARGIN = 0.94f
    const val BEVEL = 0.14f
    const val CORNER = 0.12f
    const val SPIKES_PER_TILE = 3
    const val SPIKE_HEIGHT = 0.7f
    const val SPIKE_BASE = 0.18f
    const val SHADOW_INSET = 0.06f
    const val SHADOW_STROKE = 0.08f
    const val SHADOW_DASH = 0.22f
    const val DOOR_SIDE = 0.18f
    const val DOOR_TOP = 0.12f
    const val GLOW_RADIUS = 1.4f
    const val GLOW_SPEED = 0.12
    const val GLOW_MIN = 0.55f
    const val GLOW_RANGE = 0.45f
    const val BODY_WIDTH = 0.72f
    const val BODY_HEIGHT = 0.86f
    const val BODY_CORNER = 0.26f
    const val SHADE_HEIGHT = 0.22f
    const val EYE_Y = 0.30f
    const val EYE_GAP = 0.17f
    const val EYE_RADIUS = 0.12f
    const val PUPIL_RADIUS = 0.06f
    const val PUPIL_SHIFT = 0.05f
    const val CROSS = 0.08f
    const val CROSS_STROKE = 0.05f
    const val LIGHT_RADIUS = 4.5f
    const val FACING_MIN_SPEED = 0.1
}

/**
 * Dessine le jeu : ciel, niveau tourné de [worldAngleDeg] (murs, pics, blocs d'ombre, sortie), personnage
 * debout à l'écran, puis la nuit autour du joueur si [darkWorld]. Le niveau est agrandi au maximum tout en
 * tenant dans l'écran sous cet angle.
 */
fun DrawScope.drawGame(level: Level, state: GameState, worldAngleDeg: Double, darkWorld: Boolean = false) {
    drawRect(Brush.verticalGradient(listOf(GameColors.SkyTop, GameColors.SkyBottom)))
    val tile = tileSizeFor(level, worldAngleDeg)
    val origin = Offset((size.width - level.width * tile) / 2f, (size.height - level.height * tile) / 2f)
    rotate(degrees = worldAngleDeg.toFloat(), pivot = center) {
        drawRect(GameColors.Room, topLeft = origin, size = Size(level.width * tile, level.height * tile))
        for (y in 0 until level.height) {
            for (x in 0 until level.width) {
                val topLeft = origin + Offset(x * tile, y * tile)
                when {
                    level.isSolid(x, y) -> drawStone(topLeft, tile, openAbove = !level.isSolid(x, y - 1))
                    level.isSpike(x, y) -> drawSpikes(topLeft, tile)
                    level.isShadow(x, y) -> drawShadowBlock(topLeft, tile, darkWorld)
                }
            }
        }
        drawExit(origin + Offset(level.exit.x * tile, level.exit.y * tile), tile, state.tick)
    }
    val playerScreen = playerOnScreen(state, origin, tile, worldAngleDeg)
    drawPlayer(playerScreen, tile, state, worldAngleDeg)
    if (darkWorld) {
        drawRect(
            Brush.radialGradient(
                colors = listOf(Color.Transparent, GameColors.Night),
                center = playerScreen,
                radius = DrawSizes.LIGHT_RADIUS * tile
            )
        )
    }
}

/** Taille d'une tuile pour que le niveau tourné de [angleDeg] tienne dans l'écran (boîte englobante). */
private fun DrawScope.tileSizeFor(level: Level, angleDeg: Double): Float {
    val rad = Math.toRadians(angleDeg)
    val c = abs(cos(rad)).toFloat()
    val s = abs(sin(rad)).toFloat()
    val w = level.width * c + level.height * s
    val h = level.width * s + level.height * c
    return min(size.width / w, size.height / h) * DrawSizes.FIT_MARGIN
}

/** Centre du corps du joueur, à l'écran : niveau tourné autour du centre de l'écran. */
private fun DrawScope.playerOnScreen(state: GameState, origin: Offset, tile: Float, angleDeg: Double): Offset {
    val frame = Gravity.frame(angleDeg)
    val bodyX = state.player.x - frame.downX * DrawSizes.BODY_HEIGHT / 2
    val bodyY = state.player.y - frame.downY * DrawSizes.BODY_HEIGHT / 2
    val inLevel = origin + Offset((bodyX * tile).toFloat(), (bodyY * tile).toFloat())
    val rad = Math.toRadians(angleDeg)
    val d = inLevel - center
    return center + Offset((d.x * cos(rad) - d.y * sin(rad)).toFloat(), (d.x * sin(rad) + d.y * cos(rad)).toFloat())
}

private fun DrawScope.drawStone(topLeft: Offset, tile: Float, openAbove: Boolean) {
    val size = Size(tile, tile)
    drawRect(GameColors.Stone, topLeft, size)
    drawRect(GameColors.StoneDark, topLeft + Offset(0f, tile * (1 - DrawSizes.BEVEL)), Size(tile, tile * DrawSizes.BEVEL))
    if (openAbove) drawRect(GameColors.StoneLight, topLeft, Size(tile, tile * DrawSizes.BEVEL))
    drawRect(GameColors.StoneDark, topLeft, size, style = Stroke(width = tile * DrawSizes.BEVEL / 2))
}

private fun DrawScope.drawSpikes(topLeft: Offset, tile: Float) {
    val n = DrawSizes.SPIKES_PER_TILE
    val w = tile / n
    val baseY = topLeft.y + tile
    drawRect(GameColors.SpikeBase, Offset(topLeft.x, baseY - tile * DrawSizes.SPIKE_BASE), Size(tile, tile * DrawSizes.SPIKE_BASE))
    for (i in 0 until n) {
        val path = Path().apply {
            moveTo(topLeft.x + i * w, baseY)
            lineTo(topLeft.x + (i + HALF) * w, baseY - tile * DrawSizes.SPIKE_HEIGHT)
            lineTo(topLeft.x + (i + 1) * w, baseY)
            close()
        }
        drawPath(path, GameColors.Spike)
    }
}

private fun DrawScope.drawShadowBlock(topLeft: Offset, tile: Float, solid: Boolean) {
    val inset = tile * DrawSizes.SHADOW_INSET
    val at = topLeft + Offset(inset, inset)
    val size = Size(tile - 2 * inset, tile - 2 * inset)
    val corner = CornerRadius(tile * DrawSizes.CORNER)
    if (solid) {
        drawRoundRect(GameColors.Shadow, at, size, corner)
    } else {
        drawRoundRect(GameColors.ShadowGhost, at, size, corner)
        val dash = tile * DrawSizes.SHADOW_DASH
        drawRoundRect(
            GameColors.Shadow,
            at,
            size,
            corner,
            style = Stroke(width = tile * DrawSizes.SHADOW_STROKE, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
        )
    }
}

private fun DrawScope.drawExit(topLeft: Offset, tile: Float, tick: Long) {
    val pulse = DrawSizes.GLOW_MIN + DrawSizes.GLOW_RANGE * ((sin(tick * DrawSizes.GLOW_SPEED) + 1) / 2).toFloat()
    val doorCenter = topLeft + Offset(tile / 2, tile / 2)
    drawCircle(
        Brush.radialGradient(listOf(GameColors.ExitGlow.copy(alpha = pulse), Color.Transparent), doorCenter, tile * DrawSizes.GLOW_RADIUS),
        radius = tile * DrawSizes.GLOW_RADIUS,
        center = doorCenter
    )
    val doorTopLeft = topLeft + Offset(tile * DrawSizes.DOOR_SIDE, tile * DrawSizes.DOOR_TOP)
    val doorSize = Size(tile * (1 - 2 * DrawSizes.DOOR_SIDE), tile * (1 - DrawSizes.DOOR_TOP))
    drawRoundRect(GameColors.ExitGlow, doorTopLeft, doorSize, CornerRadius(doorSize.width / 2, doorSize.width / 2))
    val frame = tile * DrawSizes.SHADOW_STROKE
    drawRoundRect(
        GameColors.ExitDoor,
        doorTopLeft + Offset(frame, frame),
        Size(doorSize.width - 2 * frame, doorSize.height - frame),
        CornerRadius(doorSize.width / 2, doorSize.width / 2)
    )
}

/** Personnage debout à l'écran : corps arrondi, yeux tournés vers la course ; croix si perdu, doré si gagné. */
private fun DrawScope.drawPlayer(center: Offset, tile: Float, state: GameState, angleDeg: Double) {
    val bodySize = Size(tile * DrawSizes.BODY_WIDTH, tile * DrawSizes.BODY_HEIGHT)
    val topLeft = center - Offset(bodySize.width / 2, bodySize.height / 2)
    val color = when (state.status) {
        GameStatus.WON -> GameColors.PlayerWon
        GameStatus.LOST -> GameColors.PlayerLost
        else -> GameColors.Player
    }
    val corner = CornerRadius(tile * DrawSizes.BODY_CORNER)
    drawRoundRect(color, topLeft, bodySize, corner)
    drawRoundRect(
        GameColors.PlayerShade,
        topLeft + Offset(0f, bodySize.height * (1 - DrawSizes.SHADE_HEIGHT)),
        Size(bodySize.width, bodySize.height * DrawSizes.SHADE_HEIGHT),
        corner
    )
    val frame = Gravity.frame(angleDeg)
    val screenSpeed = state.player.vx * frame.rightX + state.player.vy * frame.rightY
    val facing = if (abs(screenSpeed) < DrawSizes.FACING_MIN_SPEED) {
        0f
    } else if (screenSpeed > 0) {
        1f
    } else {
        -1f
    }
    val eyeY = topLeft.y + bodySize.height * DrawSizes.EYE_Y
    for (side in listOf(-1f, 1f)) {
        val eye = Offset(center.x + side * tile * DrawSizes.EYE_GAP + facing * tile * DrawSizes.PUPIL_SHIFT, eyeY)
        if (state.status == GameStatus.LOST) {
            val r = tile * DrawSizes.CROSS
            val stroke = tile * DrawSizes.CROSS_STROKE
            drawLine(GameColors.Pupil, eye - Offset(r, r), eye + Offset(r, r), stroke, StrokeCap.Round)
            drawLine(GameColors.Pupil, eye + Offset(-r, r), eye + Offset(r, -r), stroke, StrokeCap.Round)
        } else {
            drawCircle(GameColors.Eye, tile * DrawSizes.EYE_RADIUS, eye)
            drawCircle(GameColors.Pupil, tile * DrawSizes.PUPIL_RADIUS, eye + Offset(facing * tile * DrawSizes.PUPIL_SHIFT, 0f))
        }
    }
}
