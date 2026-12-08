package com.example.app.ui.game

import com.example.app.data.link.InMemoryGameSession
import com.example.app.data.link.InMemoryLinkPair
import com.example.app.game.contract.GameState
import com.example.app.game.contract.GameStatus
import com.example.app.game.contract.Inputs
import com.example.app.game.contract.Role
import com.example.app.game.engine.GameConfig
import com.example.app.game.engine.GameEngine
import com.example.app.game.engine.Level
import com.example.app.game.engine.LevelFiles
import com.example.app.testing.FakeInputSource
import com.example.app.testing.MainDispatcherRule
import com.example.app.testing.keepCollecting
import java.io.File
import kotlin.math.floor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Partie complète à DEUX téléphones, en JVM : deux vrais [GameViewModel] (hôte CHARACTER et
 * ENVIRONMENT), le vrai moteur, les vrais niveaux de `assets/levels/`, reliés par [InMemoryLinkPair].
 * La rotation part du téléphone environnement, passe par le réseau et fait gagner l'hôte.
 * Trace lisible (états tous les 10 pas + niveau dessiné en texte) : `app/build/sim/<nom>.txt`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TwoPhoneSimulationTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val stepNanos = (GameConfig.STEP_SECONDS * 1_000_000_000L).toLong()
    private val catalog = LevelFiles.catalog()
    private val hostSession = InMemoryGameSession()
    private val envSession = InMemoryGameSession()
    private val hostInputs = FakeInputSource()
    private val envInputs = FakeInputSource()
    private lateinit var host: GameViewModel
    private lateinit var env: GameViewModel
    private val trace = StringBuilder()
    private var frame = 0L

    /** Les ViewModels sont créés APRÈS l'installation du dispatcher Main de test par la règle. */
    @Before
    fun setUp() {
        host = GameViewModel(GameEngine(catalog), hostSession, hostInputs, catalog)
        env = GameViewModel(GameEngine(catalog), envSession, envInputs, catalog)
    }

    private fun TestScope.connect() {
        keepCollecting(host.uiState)
        keepCollecting(env.uiState)
        val pair = InMemoryLinkPair()
        hostSession.start(Role.CHARACTER, pair.a)
        envSession.start(Role.ENVIRONMENT, pair.b)
        runCurrent()
    }

    /**
     * Avance les deux téléphones de [steps] pas (une image par pas) en notant l'état de l'hôte.
     * Après chaque image, les coroutines en attente tournent (réception réseau, entrées), comme
     * entre deux images sur un vrai téléphone.
     */
    private fun TestScope.play(steps: Int) {
        repeat(steps) {
            env.onEvent(GameEvent.Frame(frame * stepNanos))
            host.onEvent(GameEvent.Frame(frame * stepNanos))
            frame += 1
            runCurrent()
            host.uiState.value.game?.let { if (it.tick % TRACE_EVERY == 0L) trace.appendLine(describe(it)) }
        }
    }

    private fun describe(state: GameState): String =
        "tick=%4d niveau=%s x=%6.2f y=%6.2f angle=%5.1f sol=%-5s %s".format(
            state.tick,
            state.levelId,
            state.player.x,
            state.player.y,
            state.worldAngleDeg,
            state.player.onGround,
            state.status
        )

    private fun drawing(level: Level, state: GameState): String =
        (0 until level.height).joinToString("\n") { y ->
            (0 until level.width).joinToString("") { x ->
                val isPlayer = floor(state.player.x).toInt() == x && floor(state.player.y - BODY_TILES).toInt() == y
                when {
                    isPlayer -> "P"
                    level.isSolid(x, y) -> "#"
                    level.exit.x == x && level.exit.y == y -> "E"
                    else -> "."
                }
            }
        }

    private fun saveTrace(name: String) {
        val game = host.uiState.value.game ?: return
        trace.appendLine().appendLine(drawing(catalog.level(game.levelId), game))
        File("build/sim").apply { mkdirs() }.resolve("$name.txt").writeText(trace.toString())
    }

    @Test
    fun `the environment phone tilts the world, the host wins level 1, then both phones go to level 2`() = runTest {
        connect()

        play(SETTLE)
        envInputs.emit(Inputs(worldAngleDeg = 90.0))
        play(2 * SECOND)
        envInputs.emit(Inputs(worldAngleDeg = 0.0))
        play(SECOND)
        saveTrace("two-phones-level1")

        assertEquals("l'hôte gagne grâce à la rotation venue du réseau", GameStatus.WON, host.uiState.value.game?.status)
        assertEquals("l'environnement voit la victoire", GameStatus.WON, env.uiState.value.game?.status)

        env.onEvent(GameEvent.Next)
        runCurrent()

        assertEquals("level2", host.uiState.value.game?.levelId)
        assertEquals("level2", env.uiState.value.game?.levelId)
        assertEquals(GameStatus.RUNNING, env.uiState.value.game?.status)
    }

    @Test
    fun `without the environment tilting the world, the host falls into the ravine of level 1`() = runTest {
        connect()

        hostInputs.emit(Inputs(moveX = 1.0, jump = true))
        play(3 * SECOND)
        saveTrace("two-phones-no-tilt")

        assertEquals(GameStatus.LOST, host.uiState.value.game?.status)
        assertEquals("l'environnement voit la défaite", GameStatus.LOST, env.uiState.value.game?.status)
    }

    private companion object {
        const val SECOND = 60
        const val SETTLE = 10
        const val TRACE_EVERY = 10L

        /** Le corps est une demi-tuile au-dessus des pieds (dessin de la trace). */
        const val BODY_TILES = 0.5
    }
}
