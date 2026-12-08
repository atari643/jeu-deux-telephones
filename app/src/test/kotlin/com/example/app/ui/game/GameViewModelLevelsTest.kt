package com.example.app.ui.game

import com.example.app.data.link.InMemoryGameSession
import com.example.app.data.link.InMemoryLinkPair
import com.example.app.game.contract.Engine
import com.example.app.game.contract.GameState
import com.example.app.game.contract.GameStatus
import com.example.app.game.contract.Inputs
import com.example.app.game.contract.NetMessage
import com.example.app.game.contract.Role
import com.example.app.game.engine.GameConfig
import com.example.app.game.engine.Level
import com.example.app.game.engine.LevelCatalog
import com.example.app.testing.FakeInputSource
import com.example.app.testing.MainDispatcherRule
import com.example.app.testing.keepCollecting
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 05-niveaux CA4 : après WON, « Suivant » charge le niveau suivant ; après le dernier, écran de fin. */
class GameViewModelLevelsTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val stepNanos = (GameConfig.STEP_SECONDS * 1_000_000_000L).toLong()

    private val first = Level(listOf("#####", "#S.E#", "#####"))
    private val second = Level(listOf("######", "#S..E#", "######"))
    private val catalog = LevelCatalog.of(listOf("a" to first, "b" to second))

    /** Moteur qui termine la partie avec [result] au premier pas. */
    private class EndingEngine(private val result: GameStatus) : Engine {
        override fun step(state: GameState, inputs: Inputs): GameState = state.copy(tick = state.tick + 1, status = result)
    }

    private val session = InMemoryGameSession()
    private val inputSource = FakeInputSource()

    private fun hostViewModel(result: GameStatus = GameStatus.WON) = GameViewModel(EndingEngine(result), session, inputSource, catalog)

    private fun GameViewModel.finishGame() {
        onEvent(GameEvent.Frame(0L))
        onEvent(GameEvent.Frame(stepNanos))
    }

    @Test
    fun `the host starts on the first level of the catalog`() = runTest {
        val viewModel = hostViewModel()
        keepCollecting(viewModel.uiState)
        session.start(Role.CHARACTER, InMemoryLinkPair().a)

        val state = viewModel.uiState.value
        assertEquals("a", state.game?.levelId)
        assertSame(first, state.level)
        assertTrue(state.hasNextLevel)
    }

    @Test
    fun `after a win Next loads the next level and sends it to the other phone`() = runTest {
        val pair = InMemoryLinkPair()
        val viewModel = hostViewModel()
        keepCollecting(viewModel.uiState)
        val received = mutableListOf<NetMessage>()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) { pair.b.incoming.collect { received += it } }
        session.start(Role.CHARACTER, pair.a)

        try {
            viewModel.finishGame()
            assertEquals(GameStatus.WON, viewModel.uiState.value.game?.status)

            viewModel.onEvent(GameEvent.Next)

            val state = viewModel.uiState.value
            assertEquals("b", state.game?.levelId)
            assertEquals(GameStatus.RUNNING, state.game?.status)
            assertEquals(0L, state.game?.tick)
            assertEquals(second.start.x + GameConfig.START_X_OFFSET_TILES, state.game?.player?.x ?: -1.0, 0.001)
            assertSame(second, state.level)
            assertFalse("b est le dernier niveau", state.hasNextLevel)
            assertEquals("b", received.filterIsInstance<NetMessage.Snapshot>().last().state.levelId)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `after winning the last level Next starts again from the first`() = runTest {
        val viewModel = hostViewModel()
        keepCollecting(viewModel.uiState)
        session.start(Role.CHARACTER, InMemoryLinkPair().a)
        viewModel.finishGame()
        viewModel.onEvent(GameEvent.Next)
        viewModel.finishGame()
        assertEquals("b", viewModel.uiState.value.game?.levelId)
        assertFalse(viewModel.uiState.value.hasNextLevel)

        viewModel.onEvent(GameEvent.Next)

        assertEquals("a", viewModel.uiState.value.game?.levelId)
        assertEquals(GameStatus.RUNNING, viewModel.uiState.value.game?.status)
    }

    @Test
    fun `Next is ignored while the game is running or lost`() = runTest {
        val viewModel = hostViewModel(GameStatus.LOST)
        keepCollecting(viewModel.uiState)
        session.start(Role.CHARACTER, InMemoryLinkPair().a)

        viewModel.onEvent(GameEvent.Next)
        assertEquals("a", viewModel.uiState.value.game?.levelId)

        viewModel.finishGame()
        viewModel.onEvent(GameEvent.Next)
        assertEquals("a", viewModel.uiState.value.game?.levelId)
        assertEquals(GameStatus.LOST, viewModel.uiState.value.game?.status)
    }

    @Test
    fun `Replay after a loss restarts the same level, not the first one`() = runTest {
        val viewModel = hostViewModel()
        keepCollecting(viewModel.uiState)
        session.start(Role.CHARACTER, InMemoryLinkPair().a)
        viewModel.finishGame()
        viewModel.onEvent(GameEvent.Next)
        viewModel.finishGame()

        viewModel.onEvent(GameEvent.Replay)

        assertEquals("b", viewModel.uiState.value.game?.levelId)
        assertEquals(GameStatus.RUNNING, viewModel.uiState.value.game?.status)
    }

    @Test
    fun `when the environment sends Ready after a win the host loads the next level`() = runTest {
        val pair = InMemoryLinkPair()
        val viewModel = hostViewModel()
        keepCollecting(viewModel.uiState)
        session.start(Role.CHARACTER, pair.a)
        viewModel.finishGame()

        pair.b.send(NetMessage.Ready)

        assertEquals("b", viewModel.uiState.value.game?.levelId)
        assertEquals(GameStatus.RUNNING, viewModel.uiState.value.game?.status)
    }

    @Test
    fun `on the environment phone Next asks the host with Ready and replaying a won level is not offered`() = runTest {
        val pair = InMemoryLinkPair()
        val viewModel = hostViewModel()
        keepCollecting(viewModel.uiState)
        val received = mutableListOf<NetMessage>()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) { pair.b.incoming.collect { received += it } }
        session.start(Role.ENVIRONMENT, pair.a)

        try {
            viewModel.onEvent(GameEvent.Next)

            assertEquals(listOf<NetMessage>(NetMessage.Ready), received)
            assertFalse(viewModel.uiState.value.canReplayWonLevel)
        } finally {
            collector.cancel()
        }
    }
}
