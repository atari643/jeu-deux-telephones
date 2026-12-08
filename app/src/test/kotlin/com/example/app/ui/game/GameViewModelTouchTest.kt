package com.example.app.ui.game

import com.example.app.data.link.InMemoryGameSession
import com.example.app.data.link.InMemoryLinkPair
import com.example.app.game.contract.Engine
import com.example.app.game.contract.GameState
import com.example.app.game.contract.Inputs
import com.example.app.game.contract.NetMessage
import com.example.app.game.contract.Role
import com.example.app.game.engine.GameConfig
import com.example.app.game.engine.LevelCatalog
import com.example.app.testing.FakeInputSource
import com.example.app.testing.MainDispatcherRule
import com.example.app.testing.keepCollecting
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Boutons tactiles de secours (décision 0003), monde sombre et numéro de niveau exposés à l'écran. */
class GameViewModelTouchTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val stepNanos = (GameConfig.STEP_SECONDS * 1_000_000_000L).toLong()

    private class RecordingEngine : Engine {
        val recorded = mutableListOf<Inputs>()

        override fun step(state: GameState, inputs: Inputs): GameState {
            recorded += inputs
            return state.copy(tick = state.tick + 1)
        }
    }

    private lateinit var engine: RecordingEngine
    private lateinit var session: InMemoryGameSession
    private lateinit var inputSource: FakeInputSource
    private lateinit var viewModel: GameViewModel

    @Before
    fun setUp() {
        engine = RecordingEngine()
        session = InMemoryGameSession()
        inputSource = FakeInputSource()
        viewModel = GameViewModel(engine, session, inputSource, LevelCatalog.demo)
    }

    private fun step() {
        viewModel.onEvent(GameEvent.Frame(0L))
        viewModel.onEvent(GameEvent.Frame(stepNanos))
        viewModel.onEvent(GameEvent.Pause)
    }

    @Test
    fun `held touch buttons drive the character when the sensors are silent`() = runTest {
        keepCollecting(viewModel.uiState)
        session.start(Role.CHARACTER, InMemoryLinkPair().a)

        viewModel.onEvent(GameEvent.TouchMove(-1))
        viewModel.onEvent(GameEvent.TouchJump(true))
        viewModel.onEvent(GameEvent.TouchDark(true))
        step()

        val inputs = engine.recorded.last()
        assertEquals(-1.0, inputs.moveX, 1e-9)
        assertTrue(inputs.jump)
        assertTrue(inputs.darkWorld)
        assertTrue("l'écran dessine le monde sombre", viewModel.uiState.value.darkWorld)

        viewModel.onEvent(GameEvent.TouchMove(0))
        viewModel.onEvent(GameEvent.TouchJump(false))
        viewModel.onEvent(GameEvent.TouchDark(false))
        step()

        assertEquals(Inputs(), engine.recorded.last())
        assertFalse(viewModel.uiState.value.darkWorld)
    }

    @Test
    fun `the sensors win over the touch buttons`() = runTest {
        keepCollecting(viewModel.uiState)
        session.start(Role.CHARACTER, InMemoryLinkPair().a)
        inputSource.emit(Inputs(moveX = 0.5))

        viewModel.onEvent(GameEvent.TouchMove(-1))
        step()

        assertEquals(0.5, engine.recorded.last().moveX, 1e-9)
    }

    @Test
    fun `the environment rotate buttons turn the world by steps and send it to the host`() = runTest {
        val pair = InMemoryLinkPair()
        keepCollecting(viewModel.uiState)
        val received = mutableListOf<NetMessage>()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) { pair.b.incoming.collect { received += it } }
        session.start(Role.ENVIRONMENT, pair.a)

        try {
            viewModel.onEvent(GameEvent.TouchRotate(1))
            viewModel.onEvent(GameEvent.TouchRotate(1))

            assertEquals(2 * GameConfig.TOUCH_ROTATION_STEP_DEG, viewModel.uiState.value.liveWorldAngleDeg ?: -1.0, 1e-9)
            // l'environnement envoie une lecture tous les deux pas
            viewModel.onEvent(GameEvent.Frame(0L))
            viewModel.onEvent(GameEvent.Frame(stepNanos * 2L))
            val sent = received.filterIsInstance<NetMessage.EnvInput>().last()
            assertEquals(2 * GameConfig.TOUCH_ROTATION_STEP_DEG, sent.angleDeg, 1e-9)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `the screen knows which level is played out of how many`() = runTest {
        keepCollecting(viewModel.uiState)
        session.start(Role.CHARACTER, InMemoryLinkPair().a)

        assertEquals(1, viewModel.uiState.value.levelNumber)
        assertEquals(1, viewModel.uiState.value.levelCount)
    }
}
