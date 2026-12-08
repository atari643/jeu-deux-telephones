package com.example.app.game.engine

import com.example.app.game.contract.Engine
import com.example.app.game.contract.GameState
import com.example.app.game.contract.GameStatus
import com.example.app.game.contract.Inputs
import com.example.app.game.contract.PlayerState
import kotlin.math.floor

/**
 * Moteur du jeu : pas fixe, gravité, saut (CA2), collisions horizontales et
 * verticales avec les tuiles, rotation du monde (CA4), victoire et défaite
 * (CA3, CA5).
 *
 * Le niveau ne bouge pas : la gravité est tournée selon `inputs.worldAngleDeg`
 * et le moteur calcule dans le repère de l'écran ([Gravity.frame]) : la course
 * suit la droite de l'écran, le saut s'oppose à la gravité, et le joueur est
 * « au sol » contre toute tuile vers laquelle la gravité le pousse.
 */
class GameEngine(private val levelFor: (String) -> Level) : Engine {

    /** Moteur d'un seul niveau, quel que soit `state.levelId` (tests du moteur). */
    constructor(level: Level) : this({ level })

    /** Moteur qui lit le niveau de `state.levelId` dans [catalog] (05-niveaux CA4). */
    constructor(catalog: LevelCatalog) : this(catalog::level)

    override fun step(state: GameState, inputs: Inputs): GameState {
        // En WON / LOST, plus rien ne change sauf le tick.
        if (state.status != GameStatus.RUNNING) {
            return state.copy(tick = state.tick + 1)
        }

        val level = levelFor(state.levelId)
        val dt = GameConfig.STEP_SECONDS
        val p = state.player
        val frame = Gravity.frame(inputs.worldAngleDeg)

        // --- Chute le long de la gravité (CA3, CA4), bornée ; saut = impulsion opposée (CA2) ---
        val fall =
            if (inputs.jump && p.onGround) {
                -GameConfig.JUMP_SPEED
            } else {
                (p.vx * frame.downX + p.vy * frame.downY + GameConfig.GRAVITY * dt)
                    .coerceIn(-GameConfig.MAX_FALL_SPEED, GameConfig.MAX_FALL_SPEED)
            }

        // --- Course (CA1) : vers la droite de l'écran, la gravité s'y ajoute ---
        val run = inputs.moveX * GameConfig.RUN_SPEED
        val vx = run * frame.rightX + fall * frame.downX
        val vy = run * frame.rightY + fall * frame.downY

        // --- Collisions : d'abord l'horizontale, puis la verticale dans la colonne atteinte ---
        val (x, hitWall) = Collisions.resolveHorizontal(level, p.x, p.x + vx * dt, p.y, bodyAboveFeet = frame.downY >= 0.0)
        val vertical = Collisions.resolveVertical(level, x, p.y + vy * dt, vy)
        val onGround = isPushedAgainstTile(Gravity.vector(inputs.worldAngleDeg), vertical, hitWall, vx)

        val lost = Collisions.isOutOfBounds(level, x, vertical.y)
        val reachedExit = onGround && isOnExit(level, x, vertical.y, frame)

        return state.copy(
            tick = state.tick + 1,
            player = PlayerState(
                x = x,
                y = vertical.y,
                vx = if (hitWall) 0.0 else vx,
                vy = if (vertical.hitFloor || vertical.hitCeiling) 0.0 else vy,
                onGround = onGround
            ),
            // L'état recopie l'angle reçu : c'est lui que l'écran dessine (CA4).
            worldAngleDeg = inputs.worldAngleDeg,
            status = when {
                reachedExit -> GameStatus.WON
                lost -> GameStatus.LOST
                else -> state.status
            }
        )
    }

    /**
     * Au sol = arrêté par une tuile dans le sens où la gravité [g] pousse :
     * un sol, un plafond (monde retourné) ou un mur (monde tourné de côté).
     */
    private fun isPushedAgainstTile(g: GravityVector, vertical: VerticalMove, hitWall: Boolean, vx: Double): Boolean {
        val min = GameConfig.MIN_GRAVITY_PUSH
        val onFloor = vertical.hitFloor && g.y > min
        val onCeiling = vertical.hitCeiling && g.y < -min
        val onWall = hitWall && ((vx > 0.0 && g.x > min) || (vx < 0.0 && g.x < -min))
        return onFloor || onCeiling || onWall
    }

    /**
     * Victoire (CA5) : le joueur, posé, a le corps dans la case de sortie. Le corps est
     * à [GameConfig.BODY_PROBE_TILES] des pieds, à l'opposé de la gravité. Traverser
     * la sortie en l'air ne compte pas (l'appelant exige `onGround`).
     */
    private fun isOnExit(level: Level, x: Double, y: Double, frame: GravityFrame): Boolean {
        val bodyX = floor(x - frame.downX * GameConfig.BODY_PROBE_TILES).toInt()
        val bodyY = floor(y - frame.downY * GameConfig.BODY_PROBE_TILES).toInt()
        return bodyX == level.exit.x && bodyY == level.exit.y
    }

    companion object {

        /**
         * État de départ sur [level] : pieds sur la tuile sous `S`, au milieu de la tuile,
         * partie en cours. Partagé par l'écran de jeu et le simulateur PC.
         */
        fun startState(level: Level, levelId: String): GameState =
            GameState(
                tick = 0L,
                player = PlayerState(
                    x = level.start.x + GameConfig.START_X_OFFSET_TILES,
                    y = level.start.y + GameConfig.START_FOOT_OFFSET_TILES,
                    vx = 0.0,
                    vy = 0.0,
                    onGround = level.isSolid(level.start.x, level.start.y + 1)
                ),
                worldAngleDeg = 0.0,
                levelId = levelId,
                status = GameStatus.RUNNING
            )
    }
}
